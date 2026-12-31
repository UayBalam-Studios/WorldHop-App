package com.uaybalam.worldhop.domain

import com.uaybalam.worldhop.core.keys.ApiKeyText
import com.uaybalam.worldhop.core.keys.ApiKind
import com.uaybalam.worldhop.core.keys.KeyBlob
import com.uaybalam.worldhop.core.keys.KeyCheckOutcome
import com.uaybalam.worldhop.core.keys.KeyCheckResult
import com.uaybalam.worldhop.core.keys.KeyRefusal
import com.uaybalam.worldhop.core.keys.KeySlot
import com.uaybalam.worldhop.core.keys.LiveGate
import com.uaybalam.worldhop.data.store.KeyCipher
import com.uaybalam.worldhop.data.store.PrefsApiKeyStore
import com.uaybalam.worldhop.data.store.StoredKey
import com.uaybalam.worldhop.log.GhLog
import com.uaybalam.worldhop.platform.Clock
import java.util.EnumMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class KeysState(
    val loaded: Boolean = false,
    val slots: Map<ApiKind, KeySlot> = ApiKind.entries.associateWith { KeySlot(it) },
) {
    fun slot(kind: ApiKind): KeySlot = slots.getValue(kind)

    val liveReady: Boolean get() = loaded && LiveGate.ready(slots)
}

sealed interface SaveOutcome {
    data class Saved(val slot: KeySlot) : SaveOutcome

    data class Refused(val reason: KeyRefusal) : SaveOutcome

    data object Rejected : SaveOutcome

    data class Failed(val reason: String) : SaveOutcome
}

fun interface KeyChecker {
    suspend fun check(kind: ApiKind, key: String): KeyCheckOutcome
}

class ApiKeysRepository(
    private val store: PrefsApiKeyStore,
    private val cipher: KeyCipher,
    private val checker: KeyChecker,
    private val scope: CoroutineScope,
    private val clock: Clock,
    private val online: () -> Boolean,
) {
    private val mutex = Mutex()
    private val secrets = EnumMap<ApiKind, String>(ApiKind::class.java)
    private val checkedThisProcess = HashSet<ApiKind>()

    private val _state = MutableStateFlow(KeysState())
    val state: StateFlow<KeysState> = _state.asStateFlow()

    init {
        scope.launch { load() }
    }

    fun secret(kind: ApiKind): String? = secrets[kind]

    suspend fun save(kind: ApiKind, raw: String): SaveOutcome {
        val normalized = ApiKeyText.normalize(kind, raw)
        if (normalized is ApiKeyText.Normalized.Refused) {
            GhLog.evt("api_key_refused", "kind" to kind.code, "reason" to normalized.reason.code)
            return SaveOutcome.Refused(normalized.reason)
        }
        val key = (normalized as ApiKeyText.Normalized.Ok).key
        return mutex.withLock {
            val outcome = if (online()) timed(kind) { checker.check(kind, key) } else null
            if (outcome?.result == KeyCheckResult.REJECTED) {
                GhLog.evt("api_key_refused", "kind" to kind.code, "reason" to KeyCheckResult.REJECTED.code)
                return@withLock SaveOutcome.Rejected
            }
            val nowMs = clock.nowEpochMs()
            val (blob, renewed) =
                try {
                    withContext(Dispatchers.IO) { encrypt(kind, key) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    GhLog.evt("api_key_store_failed", "kind" to kind.code, "reason" to e.javaClass.simpleName)
                    return@withLock SaveOutcome.Failed(e.javaClass.simpleName)
                }
            val slot = slot(kind).saved(ApiKeyText.shown(key), outcome, nowMs)
            withContext(NonCancellable + Dispatchers.IO) {
                store.save(kind, StoredKey(blob, slot.check, slot.checkedAtMs, slot.searchesLeft))
                if (renewed) reencryptOthers(kind)
            }
            secrets[kind] = key
            if (outcome != null && outcome.result != KeyCheckResult.OFFLINE) checkedThisProcess += kind else checkedThisProcess -= kind
            publish(slot)
            GhLog.evt("api_key_saved", "kind" to kind.code, "checked" to (outcome?.result?.code ?: "no"), "warnings" to normalized.warnings.joinToString(",") { it.code }.ifEmpty { "-" })
            SaveOutcome.Saved(slot)
        }
    }

    suspend fun remove(kind: ApiKind) {
        mutex.withLock {
            withContext(NonCancellable + Dispatchers.IO) { store.clear(kind) }
            secrets.remove(kind)
            checkedThisProcess -= kind
            publish(slot(kind).removed())
            GhLog.evt("api_key_removed", "kind" to kind.code)
        }
    }

    suspend fun check(kind: ApiKind) {
        if (online()) mutex.withLock { checkLocked(kind) }
    }

    fun onLiveChanged(on: Boolean) {
        if (on && state.value.loaded) scope.launch { checkWaiting() }
    }

    private suspend fun checkWaiting() {
        mutex.withLock {
            for (kind in ApiKind.entries) {
                if (online() && slot(kind).needsCheck && kind !in checkedThisProcess) checkLocked(kind)
            }
        }
    }

    private suspend fun checkLocked(kind: ApiKind) {
        val key = secrets[kind] ?: return
        val asked = slot(kind).generation
        val outcome = timed(kind) { checker.check(kind, key) }
        if (outcome.result != KeyCheckResult.OFFLINE) checkedThisProcess += kind
        val slot = slot(kind).checked(asked, outcome, clock.nowEpochMs())
        if (slot == slot(kind)) return
        publish(slot)
        withContext(NonCancellable + Dispatchers.IO) {
            val stored = store.load(kind)
            if (stored.blob != null) store.save(kind, stored.copy(check = slot.check, checkedAtMs = slot.checkedAtMs, searchesLeft = slot.searchesLeft))
        }
    }

    private suspend fun timed(kind: ApiKind, block: suspend () -> KeyCheckOutcome): KeyCheckOutcome {
        val startMs = clock.elapsedRealtimeMs()
        val outcome = block()
        GhLog.evt(
            "api_key_checked",
            "kind" to kind.code,
            "result" to outcome.result.code,
            "ms" to clock.elapsedRealtimeMs() - startMs,
            "searches_left" to (outcome.searchesLeft ?: "-"),
        )
        return outcome
    }

    private suspend fun load() {
        val startMs = clock.elapsedRealtimeMs()
        val read = withContext(Dispatchers.IO) { ApiKind.entries.associateWith(::read) }
        mutex.withLock {
            val slots = HashMap<ApiKind, KeySlot>()
            for ((kind, loaded) in read) {
                slots[kind] =
                    when (loaded) {
                        is Loaded.None -> KeySlot(kind)
                        is Loaded.Key -> {
                            secrets[kind] = loaded.key
                            KeySlot(kind, set = true, shown = ApiKeyText.shown(loaded.key), check = loaded.stored.check, checkedAtMs = loaded.stored.checkedAtMs, searchesLeft = loaded.stored.searchesLeft)
                        }
                        is Loaded.Unreadable -> {
                            GhLog.evt("api_key_unreadable", "kind" to kind.code, "reason" to loaded.reason)
                            withContext(NonCancellable + Dispatchers.IO) { store.clear(kind) }
                            KeySlot(kind).lost()
                        }
                    }
            }
            _state.value = KeysState(loaded = true, slots = slots)
        }
        GhLog.evt(
            "api_keys_loaded",
            "serpapi" to code(read.getValue(ApiKind.SERPAPI)),
            "anthropic" to code(read.getValue(ApiKind.ANTHROPIC)),
            "ms" to clock.elapsedRealtimeMs() - startMs,
        )
        if (online()) checkWaiting()
    }

    private sealed interface Loaded {
        data object None : Loaded

        class Key(val key: String, val stored: StoredKey) : Loaded {
            override fun toString(): String = "Key"
        }

        data class Unreadable(val reason: String) : Loaded
    }

    private fun read(kind: ApiKind): Loaded {
        val stored = store.load(kind)
        val blob = stored.blob ?: return Loaded.None
        val (iv, ciphertext) = KeyBlob.decode(blob) ?: return Loaded.Unreadable(REASON_BLOB)
        return try {
            val key = String(cipher.decrypt(iv, ciphertext, kind.code.toByteArray(Charsets.UTF_8)), Charsets.UTF_8)
            when (val normalized = ApiKeyText.normalize(kind, key)) {
                is ApiKeyText.Normalized.Ok -> Loaded.Key(normalized.key, stored)
                is ApiKeyText.Normalized.Refused -> Loaded.Unreadable(normalized.reason.code)
            }
        } catch (e: Exception) {
            Loaded.Unreadable(e.javaClass.simpleName)
        }
    }

    private fun encrypt(kind: ApiKind, key: String): Pair<String, Boolean> {
        val aad = kind.code.toByteArray(Charsets.UTF_8)
        val plain = key.toByteArray(Charsets.UTF_8)
        return try {
            KeyBlob.encode(cipher.encrypt(plain, aad)) to false
        } catch (e: java.security.GeneralSecurityException) {
            cipher.reset()
            KeyBlob.encode(cipher.encrypt(plain, aad)) to true
        }
    }

    private fun reencryptOthers(saved: ApiKind) {
        for ((other, key) in secrets.toMap()) {
            if (other == saved) continue
            val stored = store.load(other)
            store.save(other, stored.copy(blob = encrypt(other, key).first))
        }
    }

    private fun KeyBlob.encode(parts: Pair<ByteArray, ByteArray>): String = encode(parts.first, parts.second)

    private fun slot(kind: ApiKind): KeySlot = _state.value.slot(kind)

    private fun publish(slot: KeySlot) {
        _state.value = _state.value.copy(slots = _state.value.slots + (slot.kind to slot))
    }

    private fun code(loaded: Loaded): String =
        when (loaded) {
            is Loaded.None -> "none"
            is Loaded.Key -> "set"
            is Loaded.Unreadable -> "unreadable"
        }

    private companion object {
        const val REASON_BLOB = "blob"
    }
}
