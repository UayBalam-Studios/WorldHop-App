package com.uaybalam.worldhop.data.itinerary

import com.uaybalam.worldhop.core.config.ItineraryConfig
import com.uaybalam.worldhop.core.itinerary.ClaudeMessages
import com.uaybalam.worldhop.core.itinerary.ClaudeStream
import com.uaybalam.worldhop.core.itinerary.PlanFailure
import com.uaybalam.worldhop.core.itinerary.PlanFailures
import com.uaybalam.worldhop.core.itinerary.PlanPrompt
import com.uaybalam.worldhop.core.itinerary.StreamResult
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URL

sealed interface ClaudeOutcome {
    data class Answer(val result: StreamResult, val textSeen: Boolean) : ClaudeOutcome

    data class Failed(val failure: PlanFailure, val detail: String?, val textSeen: Boolean) : ClaudeOutcome
}

class ClaudePlanner(private val apiKey: String, private val capture: () -> PlanCapture? = { null }) {
    suspend fun stream(prompt: PlanPrompt): ClaudeOutcome = stream(ClaudeMessages.body(prompt))

    suspend fun stream(body: String, onText: ((String) -> Unit)? = null): ClaudeOutcome {
        val stream = ClaudeStream()
        val tap = capture()
        tap?.onStreamStart()
        var shown = 0
        val onLine: (String) -> Unit = { line ->
            tap?.onStreamLine(line)
            stream.onLine(line)
            if (onText != null) {
                val text = stream.textSoFar
                if (text.length != shown) {
                    shown = text.length
                    onText(text)
                }
            }
        }
        return try {
            val reply = PlannerHttp.post(URL(ItineraryConfig.CLAUDE_MESSAGES_URL), ClaudeMessages.headers(apiKey), body, onLine)
            if (reply.code in PlannerHttp.OK_RANGE) {
                ClaudeOutcome.Answer(stream.result(), stream.textSeen)
            } else {
                tap?.onClaudeError(reply.code, reply.body)
                val type = ClaudeMessages.errorType(reply.body)
                ClaudeOutcome.Failed(PlanFailures.claude(reply.code, type), type ?: reply.code.toString(), textSeen = false)
            }
        } catch (e: SocketTimeoutException) {
            ClaudeOutcome.Failed(PlanFailure.TIMEOUT, null, stream.textSeen)
        } catch (e: IOException) {
            ClaudeOutcome.Failed(PlanFailure.OFFLINE, e.javaClass.simpleName, stream.textSeen)
        }
    }
}
