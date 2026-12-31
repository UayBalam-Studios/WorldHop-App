package com.uaybalam.worldhop.data.companion

import com.uaybalam.worldhop.core.companion.chat.ChatHistory
import com.uaybalam.worldhop.core.companion.quota.GateError
import com.uaybalam.worldhop.core.itinerary.PlanFailure
import com.uaybalam.worldhop.core.itinerary.PlanStage

sealed interface ChatAnswer {
    data class Ok(
        val text: String,
        val model: String,
        val promptVersion: Int?,
        val inputTokens: Int? = null,
        val outputTokens: Int? = null,
        val cacheReadTokens: Int? = null,
    ) : ChatAnswer

    data class Failed(val failure: PlanFailure, val stage: PlanStage, val detail: String?, val reachedClaude: Boolean = false) : ChatAnswer

    data class Refused(val error: GateError) : ChatAnswer
}

interface ChatSource {
    val name: String

    suspend fun answer(history: ChatHistory, onText: (String) -> Unit): ChatAnswer
}
