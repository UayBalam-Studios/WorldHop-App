package com.uaybalam.worldhop.ecs

import android.content.res.AssetManager
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.audio.AudioPlayerController
import com.pico.spatial.core.ecs.resource.AudioResource
import com.uaybalam.worldhop.core.companion.SoundBank
import com.uaybalam.worldhop.core.companion.SoundBankCodec
import com.uaybalam.worldhop.core.companion.SoundPicker
import com.uaybalam.worldhop.core.config.CompanionConfig
import com.uaybalam.worldhop.log.GhLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class SoundSlot { HUM, MOOD }

class CompanionAudio(private val assets: AssetManager) {
    private var bank = SoundBank.EMPTY
    private val picker = SoundPicker()
    private val resources = HashMap<String, AudioResource>()
    private val playing = HashSet<AudioPlayerController>()
    private val loops = HashMap<SoundSlot, Pair<String, AudioPlayerController>>()
    private val wantedLoops = HashMap<SoundSlot, String>()

    var source: Entity? = null
        set(value) {
            if (field == value) return
            stopAll()
            field = value
            if (value != null) restartLoops()
        }

    var enabled = true
        set(value) {
            if (field == value) return
            field = value
            if (value) restartLoops() else stopAll()
        }

    suspend fun load() {
        if (bank.sounds.isNotEmpty()) return
        val text = withContext(Dispatchers.IO) { runCatching { assets.open(CompanionConfig.SOUND_MANIFEST).bufferedReader().use { it.readText() } }.getOrNull() }
        when (val result = text?.let(SoundBankCodec::decode)) {
            is SoundBankCodec.Result.Ok -> {
                bank = result.bank
                GhLog.evt("chupi_sounds_loaded", "sounds" to bank.sounds.size, "files" to bank.sounds.values.sumOf { it.files.size })
            }
            is SoundBankCodec.Result.Bad -> GhLog.evt("chupi_sounds_failed", "reason" to result.reason)
            null -> GhLog.evt("chupi_sounds_failed", "reason" to "read")
        }
    }

    fun longestMs(id: String): Long? = bank[id]?.files?.maxOf { it.ms }

    fun play(id: String) {
        if (!enabled) return
        val controller = start(id, loop = false) ?: return
        playing += controller
    }

    fun loop(slot: SoundSlot, id: String?) {
        if (id == null) wantedLoops -= slot else wantedLoops[slot] = id
        if (loops[slot]?.first == id) return
        loops.remove(slot)?.second?.let(::release)
        if (id == null || !enabled || source == null) return
        start(id, loop = true)?.let { loops[slot] = id to it }
    }

    fun onCompleted(controller: AudioPlayerController) {
        AfterCallback.post { if (playing.remove(controller)) runCatching { controller.close() } }
    }

    fun stopAll() {
        playing.forEach(::release)
        playing.clear()
        loops.values.forEach { release(it.second) }
        loops.clear()
    }

    fun close() {
        stopAll()
        resources.values.forEach { runCatching { it.close() } }
        resources.clear()
    }

    private fun restartLoops() {
        for ((slot, id) in wantedLoops.toMap()) {
            loops.remove(slot)?.second?.let(::release)
            loop(slot, id)
        }
    }

    private fun start(id: String, loop: Boolean): AudioPlayerController? {
        val entity = source ?: return null
        val file = picker.pick(bank, id) ?: return null.also { GhLog.evt("chupi_sound", "id" to id, "result" to "unknown") }
        val res = resources[file.file] ?: runCatching { AudioResource.load(file.file, "asset://${CompanionConfig.SOUND_DIR}/${file.file}") }
            .onFailure { GhLog.evt("chupi_sound", "id" to id, "file" to file.file, "result" to "load_failed") }
            .getOrNull()?.also {
                it.toGlobal()
                resources[file.file] = it
            } ?: return null
        val controller = runCatching { entity.playAudio(res) }.getOrNull() ?: return null.also { GhLog.evt("chupi_sound", "id" to id, "result" to "error") }
        if (loop) controller.setLoop(true)
        GhLog.evt("chupi_sound", "id" to id, "file" to file.file, "loop" to loop)
        return controller
    }

    private fun release(controller: AudioPlayerController) {
        runCatching { controller.stop() }
        runCatching { controller.close() }
    }
}
