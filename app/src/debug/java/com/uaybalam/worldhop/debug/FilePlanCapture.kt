package com.uaybalam.worldhop.debug

import com.uaybalam.worldhop.data.itinerary.PlanCapture
import com.uaybalam.worldhop.platform.Clock
import java.io.File
import java.util.concurrent.Executors

class FilePlanCapture(private val dir: File, private val clock: Clock) : PlanCapture {
    private val writer = Executors.newSingleThreadExecutor()

    @Volatile private var startMs = 0L

    override fun onStreamStart() {
        startMs = clock.elapsedRealtimeMs()
        writer.execute {
            dir.mkdirs()
            File(dir, STREAM).writeText("")
            File(dir, STREAM_MS).writeText("")
        }
    }

    override fun onStreamLine(line: String) {
        val at = clock.elapsedRealtimeMs() - startMs
        writer.execute {
            File(dir, STREAM).appendText(line + "\n")
            File(dir, STREAM_MS).appendText("$at\n")
        }
    }

    override fun onClaudeError(code: Int, body: String) = write("claude_error_$code.json", body)

    private fun write(name: String, body: String) {
        writer.execute {
            dir.mkdirs()
            File(dir, name).writeText(body)
        }
    }

    private companion object {
        const val STREAM = "stream.txt"
        const val STREAM_MS = "stream_ms.txt"
    }
}
