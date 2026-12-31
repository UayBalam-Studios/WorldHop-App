package com.uaybalam.worldhop.core.companion.chat

import com.uaybalam.worldhop.core.config.ChupiChatConfig
import com.uaybalam.worldhop.core.itinerary.PlanFailure
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class ChatRole(val wire: String) {
    USER("user"),
    SYSTEM("system"),
    ASSISTANT("assistant"),
}

data class ChatTurn(val role: ChatRole, val text: String)

data class ChatHistory(
    val turns: List<ChatTurn> = emptyList(),
    val questions: Int = 0,
    val toldDate: LocalDate? = null,
    val lastActivityMs: Long? = null,
)

enum class FreshReason(val code: String) {
    FIRST("first"),
    TURNS("turns"),
    IDLE("idle"),
}

object ChatConversation {
    fun freshReason(history: ChatHistory, nowMs: Long): FreshReason? =
        when {
            history.turns.isEmpty() -> FreshReason.FIRST
            history.questions >= ChupiChatConfig.MAX_TURNS -> FreshReason.TURNS
            idle(history, nowMs) -> FreshReason.IDLE
            else -> null
        }

    fun idle(history: ChatHistory, nowMs: Long): Boolean {
        val last = history.lastActivityMs ?: return false
        return nowMs - last >= ChupiChatConfig.IDLE_RESET_MS
    }

    fun ask(history: ChatHistory, question: String, today: LocalDate, nowMs: Long): ChatHistory {
        val turns = history.turns.toMutableList()
        turns += ChatTurn(ChatRole.USER, question)
        if (history.toldDate != today) turns += ChatTurn(ChatRole.SYSTEM, dateLine(today))
        return history.copy(turns = turns, toldDate = today, lastActivityMs = nowMs)
    }

    fun answered(pending: ChatHistory, reply: String, nowMs: Long): ChatHistory =
        pending.copy(turns = pending.turns + ChatTurn(ChatRole.ASSISTANT, reply), questions = pending.questions + 1, lastActivityMs = nowMs)

    fun dateLine(date: LocalDate): String = DATE_PREFIX + date.format(DATE_FORMAT) + "."

    private const val DATE_PREFIX = "Today is "
    private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, MMMM d, uuuu", Locale.US)
}

enum class ChatTrouble(val code: String) {
    OFFLINE("offline"),
    BUSY("busy"),
    TANGLED("tangled"),
    DECLINED("declined"),
    TOO_LONG("too_long"),
    ;

    companion object {
        fun of(failure: PlanFailure): ChatTrouble =
            when (failure) {
                PlanFailure.OFFLINE -> OFFLINE
                PlanFailure.HTTP_429, PlanFailure.OVERLOADED -> BUSY
                PlanFailure.DECLINED -> DECLINED
                PlanFailure.TOO_LONG -> TOO_LONG
                PlanFailure.HTTP_401, PlanFailure.HTTP, PlanFailure.TIMEOUT, PlanFailure.PROMPT, PlanFailure.PARSE, PlanFailure.NO_GUIDE -> TANGLED
            }
    }
}
