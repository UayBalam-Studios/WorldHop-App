package com.uaybalam.worldhop.data.itinerary

import com.uaybalam.worldhop.core.config.ItineraryConfig
import com.uaybalam.worldhop.platform.NetworkGate
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

internal class PlannerReply(val code: Int, val body: String)

internal object PlannerHttp {
    val OK_RANGE = 200..299

    suspend fun post(
        url: URL,
        headers: Map<String, String>,
        body: String,
        onLine: ((String) -> Unit)? = null,
        kind: String = NetworkGate.PLANNER,
    ): PlannerReply {
        NetworkGate.open(kind, url)
        val connection = url.openConnection() as HttpURLConnection
        try {
            return cancellable(connection) {
                connection.connectTimeout = ItineraryConfig.CONNECT_TIMEOUT_MS
                connection.readTimeout = ItineraryConfig.READ_TIMEOUT_MS
                connection.instanceFollowRedirects = false
                connection.requestMethod = POST
                connection.doOutput = true
                headers.forEach(connection::setRequestProperty)
                val bytes = body.toByteArray(Charsets.UTF_8)
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
                val code = connection.responseCode
                if (code in OK_RANGE && onLine != null) {
                    connection.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines -> lines.forEach(onLine) }
                    PlannerReply(code, "")
                } else {
                    val stream = if (code in OK_RANGE) connection.inputStream else connection.errorStream
                    PlannerReply(code, stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty())
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    suspend fun get(url: URL, headers: Map<String, String>, kind: String, connectTimeoutMs: Int, readTimeoutMs: Int): PlannerReply {
        NetworkGate.open(kind, url)
        val connection = url.openConnection() as HttpURLConnection
        try {
            return cancellable(connection) {
                connection.connectTimeout = connectTimeoutMs
                connection.readTimeout = readTimeoutMs
                connection.instanceFollowRedirects = false
                connection.requestMethod = GET
                headers.forEach(connection::setRequestProperty)
                val code = connection.responseCode
                val stream = if (code in OK_RANGE) connection.inputStream else connection.errorStream
                PlannerReply(code, stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty())
            }
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun <T> cancellable(connection: HttpURLConnection, block: () -> T): T =
        coroutineScope {
            val work = async(Dispatchers.IO) { runCatching(block) }
            try {
                work.await()
            } catch (e: CancellationException) {
                connection.disconnect()
                throw e
            }
        }.getOrThrow()

    private const val POST = "POST"
    private const val GET = "GET"
}
