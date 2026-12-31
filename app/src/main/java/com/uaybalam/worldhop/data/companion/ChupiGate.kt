package com.uaybalam.worldhop.data.companion

import com.uaybalam.worldhop.core.companion.quota.GateError
import com.uaybalam.worldhop.core.companion.quota.HeadsetId
import com.uaybalam.worldhop.core.companion.quota.QuotaAnswer
import com.uaybalam.worldhop.core.companion.quota.QuotaCodec
import com.uaybalam.worldhop.core.companion.quota.QuotaTrouble
import com.uaybalam.worldhop.core.config.ChupiQuotaConfig
import com.uaybalam.worldhop.platform.NetworkGate
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

sealed interface GateReply {
    data class Quota(val answer: QuotaAnswer) : GateReply

    data class Failed(val trouble: QuotaTrouble, val detail: String?) : GateReply
}

interface ChupiGate {
    val name: String

    suspend fun quota(): GateReply
}

interface QuestionCounter {
    suspend fun take(atMs: Long): Boolean

    suspend fun giveBack(atMs: Long)
}

class NetworkChupiGate(
    private val base: String,
    private val userAgent: String,
    private val headsetId: () -> String?,
) : ChupiGate {
    override val name = "network"

    override suspend fun quota(): GateReply {
        val url = URL(base + ChupiQuotaConfig.QUOTA_PATH)
        if (!NetworkGate.isOpen(NetworkGate.CHUPI, url)) return GateReply.Failed(QuotaTrouble.OFFLINE, NetworkGate.OFFLINE_MODE)
        val connection = url.openConnection() as HttpURLConnection
        return try {
            cancellable(connection) { read(connection) }
        } catch (e: SocketTimeoutException) {
            GateReply.Failed(QuotaTrouble.TIMEOUT, e.javaClass.simpleName)
        } catch (e: IOException) {
            GateReply.Failed(QuotaTrouble.OFFLINE, e.javaClass.simpleName)
        } finally {
            connection.disconnect()
        }
    }

    private fun read(connection: HttpURLConnection): GateReply {
        val id = headsetId()?.takeIf(HeadsetId::valid) ?: return GateReply.Failed(QuotaTrouble.NO_ID, null)
        connection.connectTimeout = ChupiQuotaConfig.CONNECT_TIMEOUT_MS
        connection.readTimeout = ChupiQuotaConfig.READ_TIMEOUT_MS
        connection.instanceFollowRedirects = false
        connection.useCaches = false
        connection.requestMethod = GET
        connection.setRequestProperty(ChupiQuotaConfig.HEADSET_HEADER, id)
        connection.setRequestProperty(USER_AGENT, userAgent)
        connection.setRequestProperty(ACCEPT, JSON)
        val code = connection.responseCode
        if (code !in OK_RANGE) {
            val body = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText().take(ChupiQuotaConfig.MAX_ERROR_CHARS) }.orEmpty()
            return GateReply.Failed(QuotaTrouble.HTTP, "http_$code:" + (GateError.of(body)?.code ?: "-"))
        }
        val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        return QuotaCodec.decode(body)?.let { GateReply.Quota(it) } ?: GateReply.Failed(QuotaTrouble.PARSE, null)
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

    private companion object {
        val OK_RANGE = 200..299
        const val GET = "GET"
        const val USER_AGENT = "User-Agent"
        const val ACCEPT = "Accept"
        const val JSON = "application/json"
    }
}
