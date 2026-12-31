package com.uaybalam.worldhop.data.itinerary

interface PlanCapture {
    fun onStreamStart()

    fun onStreamLine(line: String)

    fun onClaudeError(code: Int, body: String)
}
