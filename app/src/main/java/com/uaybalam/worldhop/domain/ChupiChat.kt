package com.uaybalam.worldhop.domain

import com.uaybalam.worldhop.core.companion.chat.ChatConversation
import com.uaybalam.worldhop.core.companion.chat.ChatHistory
import com.uaybalam.worldhop.core.companion.chat.ChatTrouble
import com.uaybalam.worldhop.core.companion.chat.FreshReason
import com.uaybalam.worldhop.core.companion.chat.TalkPhrase
import com.uaybalam.worldhop.core.companion.chat.TalkPhrases
import com.uaybalam.worldhop.core.companion.quota.QuotaState
import com.uaybalam.worldhop.core.companion.quota.QuotaTrouble
import com.uaybalam.worldhop.core.companion.quota.QuotaView
import com.uaybalam.worldhop.core.config.ChupiChatConfig
import com.uaybalam.worldhop.core.config.ChupiQuotaConfig
import com.uaybalam.worldhop.data.companion.ChatAnswer
import com.uaybalam.worldhop.data.companion.ChatSource
import com.uaybalam.worldhop.data.companion.ChupiGate
import com.uaybalam.worldhop.data.companion.GateReply
import com.uaybalam.worldhop.data.companion.QuestionCounter
import com.uaybalam.worldhop.log.GhLog
import com.uaybalam.worldhop.platform.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class Speaker { YOU, CHUPI }

data class ChatLine(val id: Long, val from: Speaker, val text: String, val trouble: ChatTrouble? = null)

data class ChatUi(
    val open: Boolean = false,
    val guide: Boolean = false,
    val available: Boolean = false,
    val quota: QuotaView = QuotaView.NONE,
    val lines: List<ChatLine> = emptyList(),
    val waiting: Boolean = false,
    val streaming: Boolean = false,
) {
    val canAsk: Boolean get() = available && quota.canAsk
}

interface ChatHost {
    fun onChatThinking(on: Boolean)

    fun onChatPhrases(soundIds: List<String>)

    fun onChatTrouble()

    fun onChatClosed(reason: String)
}

class ChupiChat(
    source: ChatSource?,
    gate: ChupiGate?,
    private val clock: Clock,
    private val scope: CoroutineScope,
) {
    private val _ui = MutableStateFlow(ChatUi(available = source != null, quota = QuotaView.of(QuotaState(gate = gate != null), 0L)))
    val ui: StateFlow<ChatUi> = _ui.asStateFlow()

    var host: ChatHost? = null

    var source: ChatSource? = source
        private set

    var gate: ChupiGate? = gate
        private set

    private var history = ChatHistory()
    private var job: Job? = null
    private var nextId = 0L

    private var request = 0L

    private var quota = QuotaState(gate = gate != null)
    private var quotaJob: Job? = null
    private var ticker: Job? = null

    private var quotaRequest = 0L

    val turns: Int get() = history.questions

    private val _focusRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    val focusRequests: SharedFlow<Unit> = _focusRequests

    fun requestFocus() {
        _focusRequests.tryEmit(Unit)
    }

    fun show(open: Boolean, reason: String, guide: Boolean = false) {
        val s = _ui.value
        val showsGuide = open && guide
        if (s.open == open && s.guide == showsGuide) return
        if (open && !s.open && job == null && ChatConversation.idle(history, clock.elapsedRealtimeMs())) startFresh(REASON_IDLE)
        _ui.value = _ui.value.copy(open = open, guide = showsGuide)
        GhLog.evt("chupi_chat", "state" to if (open) "open" else "closed", "reason" to reason, "guide" to showsGuide)
        if (open && !showsGuide) conversationShown() else stopTicker()
    }

    fun say(line: String) {
        chirp(TalkPhrases().take(line, true))
    }

    fun close(reason: String) {
        if (!_ui.value.open) return
        show(false, reason)
        host?.onChatClosed(reason)
    }

    fun use(next: ChatSource?) {
        source = next
        reset(REASON_DEBUG)
        _ui.value = _ui.value.copy(available = next != null)
    }

    fun useGate(next: ChupiGate?) {
        gate = next
        quotaRequest += 1
        quotaJob?.cancel()
        quotaJob = null
        quota = QuotaState(gate = next != null)
        publishQuota()
        if (conversationOpen()) checkQuota(REASON_DEBUG)
    }

    fun reset(reason: String) {
        request += 1
        job?.cancel()
        job = null
        startFresh(reason)
    }

    fun retryQuota() {
        checkQuota(REASON_RETRY)
    }

    fun checkQuota(reason: String) {
        val g = gate ?: return
        if (quotaJob != null) return
        quota = quota.checking()
        publishQuota()
        val id = ++quotaRequest
        val startMs = clock.uptimeMs()
        quotaJob =
            scope.launch {
                val reply =
                    try {
                        g.quota()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: RuntimeException) {
                        GateReply.Failed(QuotaTrouble.HTTP, e.javaClass.simpleName)
                    }
                if (id != quotaRequest) return@launch
                quotaJob = null
                val ms = clock.uptimeMs() - startMs
                when (reply) {
                    is GateReply.Quota -> {
                        quota = quota.answered(reply.answer, clock.elapsedRealtimeMs())
                        val a = reply.answer
                        GhLog.evt(
                            "chupi_quota",
                            "result" to "ok",
                            "open" to a.open,
                            "limit" to a.limit,
                            "used" to a.used,
                            "left" to a.left,
                            "wait_ms" to (a.waitMs ?: -1L),
                            "paused" to a.paused,
                            "source" to g.name,
                            "reason" to reason,
                            "ms" to ms,
                        )
                    }
                    is GateReply.Failed -> {
                        quota = quota.failed(reply.trouble)
                        GhLog.evt(
                            "chupi_quota",
                            "result" to "failed",
                            "trouble" to reply.trouble.code,
                            "detail" to (reply.detail ?: "-"),
                            "source" to g.name,
                            "reason" to reason,
                            "ms" to ms,
                        )
                    }
                }
                publishQuota()
            }
    }

    fun send(raw: String): Boolean {
        val question = raw.trim().take(ChupiChatConfig.MAX_QUESTION_CHARS)
        val src = source
        if (question.isEmpty() || job != null) return false
        val view = QuotaView.of(quota, clock.elapsedRealtimeMs())
        if (src == null || !view.canAsk) {
            GhLog.evt("chupi_ask_refused", "reason" to if (src == null) REFUSED_NO_SOURCE else view.line.code, "gate" to (gate?.name ?: NO_GATE))
            publishQuota()
            return false
        }
        val nowMs = clock.elapsedRealtimeMs()
        val countAtMs = quota.gateNowMs(nowMs)
        ChatConversation.freshReason(history, nowMs)?.let { startFresh(it.code, clear = it != FreshReason.FIRST) }
        val pending = ChatConversation.ask(history, question, clock.today(), nowMs)
        val turn = pending.questions + 1
        val reply = ChatLine(nextId++, Speaker.CHUPI, "")
        _ui.value = _ui.value.copy(lines = _ui.value.lines + ChatLine(nextId++, Speaker.YOU, question) + reply, waiting = true, streaming = false)
        GhLog.evt("chupi_asked", "turn" to turn, "chars" to question.length)
        host?.onChatThinking(true)
        val id = ++request
        val counter = gate as? QuestionCounter
        job = scope.launch { answer(src, pending, turn, reply.id, id, counter, countAtMs) }
        return true
    }

    private suspend fun answer(src: ChatSource, pending: ChatHistory, turn: Int, replyId: Long, id: Long, counter: QuestionCounter?, countAtMs: Long?) {
        if (counter != null && (countAtMs == null || !counter.take(countAtMs))) {
            host?.onChatThinking(false)
            _ui.value = _ui.value.copy(lines = _ui.value.lines.dropLast(2))
            GhLog.evt("chupi_ask_refused", "reason" to REFUSED_COUNT, "gate" to (gate?.name ?: NO_GATE))
            if (id == request) {
                job = null
                _ui.value = _ui.value.copy(waiting = false, streaming = false)
                checkQuota(REASON_ANSWER)
            }
            return
        }
        if (counter != null) GhLog.evt("chupi_counted", "turn" to turn, "gate" to (gate?.name ?: NO_GATE))
        val startMs = clock.uptimeMs()
        val phrases = TalkPhrases()
        val partial = MutableStateFlow("")
        var firstMs: Long? = null
        var sentences = 0
        val follower =
            scope.launch {
                partial.collect { text ->
                    if (text.isEmpty()) return@collect
                    if (firstMs == null) {
                        firstMs = clock.uptimeMs() - startMs
                        host?.onChatThinking(false)
                        _ui.value = _ui.value.copy(streaming = true)
                    }
                    setReply(replyId, text, null)
                    sentences += chirp(phrases.take(text, final = false))
                }
            }
        try {
            when (val answer = src.answer(pending) { partial.value = it }) {
                is ChatAnswer.Ok -> {
                    follower.cancel()
                    if (firstMs == null) host?.onChatThinking(false)
                    setReply(replyId, answer.text, null)
                    sentences += chirp(phrases.take(answer.text, final = true))
                    history = ChatConversation.answered(pending, answer.text, clock.elapsedRealtimeMs())
                    GhLog.evt(
                        "chupi_answer",
                        "turn" to turn,
                        "model" to answer.model,
                        "ms" to clock.uptimeMs() - startMs,
                        "first_ms" to (firstMs ?: -1L),
                        "chars" to answer.text.length,
                        "sentences" to sentences,
                        "tokens_in" to (answer.inputTokens ?: -1),
                        "tokens_out" to (answer.outputTokens ?: -1),
                        "cache_read" to (answer.cacheReadTokens ?: -1),
                    )
                }
                is ChatAnswer.Failed -> {
                    follower.cancel()
                    if (counter != null && countAtMs != null && !answer.reachedClaude) {
                        counter.giveBack(countAtMs)
                        GhLog.evt("chupi_given_back", "turn" to turn, "reason" to answer.failure.code)
                    }
                    host?.onChatThinking(false)
                    if (_ui.value.open) host?.onChatTrouble()
                    val trouble = ChatTrouble.of(answer.failure)
                    setReply(replyId, "", trouble)
                    GhLog.evt(
                        "chupi_failed",
                        "turn" to turn,
                        "stage" to answer.stage.code,
                        "reason" to answer.failure.code,
                        "detail" to (answer.detail ?: "-"),
                        "ms" to clock.uptimeMs() - startMs,
                    )
                }
                is ChatAnswer.Refused -> {
                    follower.cancel()
                    if (counter != null && countAtMs != null) counter.giveBack(countAtMs)
                    host?.onChatThinking(false)
                    _ui.value = _ui.value.copy(lines = _ui.value.lines.filter { it.id != replyId && it.id != replyId + 1 })
                    GhLog.evt("chupi_ask_refused", "reason" to answer.error.code, "gate" to (gate?.name ?: NO_GATE))
                }
            }
        } catch (e: CancellationException) {
            follower.cancel()
            host?.onChatThinking(false)
            throw e
        } finally {
            if (id == request) {
                job = null
                _ui.value = _ui.value.copy(waiting = false, streaming = false)
            }
        }
        if (id == request) checkQuota(REASON_ANSWER)
    }

    private fun conversationShown() {
        val now = clock.elapsedRealtimeMs()
        if (quota.needsCheck(now) || quota.trouble != null) checkQuota(REASON_OPEN) else publishQuota()
        if (ticker != null || gate == null) return
        ticker =
            scope.launch {
                while (true) {
                    delay(ChupiQuotaConfig.TICK_MS)
                    publishQuota()
                    if (quota.needsCheck(clock.elapsedRealtimeMs())) checkQuota(REASON_TICK)
                }
            }
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
    }

    private fun conversationOpen(): Boolean = _ui.value.open && !_ui.value.guide

    private fun publishQuota() {
        _ui.value = _ui.value.copy(quota = QuotaView.of(quota, clock.elapsedRealtimeMs()))
    }

    private fun chirp(found: List<TalkPhrase>): Int {
        if (found.isNotEmpty() && _ui.value.open) host?.onChatPhrases(found.map { it.soundId })
        return found.size
    }

    private fun setReply(id: Long, text: String, trouble: ChatTrouble?) {
        val shown = text.take(ChupiChatConfig.MAX_REPLY_CHARS)
        _ui.value = _ui.value.copy(lines = _ui.value.lines.map { if (it.id == id) it.copy(text = shown, trouble = trouble) else it })
    }

    private fun startFresh(reason: String, clear: Boolean = true) {
        history = ChatHistory()
        if (clear) _ui.value = _ui.value.copy(lines = emptyList(), waiting = false, streaming = false)
        GhLog.evt("chupi_conversation", "reason" to reason)
    }

    companion object {
        const val REASON_OFF = "off"
        const val REASON_DEBUG = "debug"
        const val REASON_IDLE = "idle"

        const val REASON_OPEN = "open"
        const val REASON_TICK = "tick"
        const val REASON_ANSWER = "answer"
        const val REASON_RETRY = "retry"

        const val REFUSED_NO_SOURCE = "no_source"

        const val REFUSED_COUNT = "count_full"
        const val NO_GATE = "none"

        const val CLOSE_BUTTON = "close"
        const val CLOSE_SETTINGS = "settings"
        const val CLOSE_GLOBE = "globe"
    }
}
