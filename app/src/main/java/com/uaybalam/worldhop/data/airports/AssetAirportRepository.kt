package com.uaybalam.worldhop.data.airports

import com.uaybalam.worldhop.core.airports.AirportCodec
import com.uaybalam.worldhop.core.airports.AirportNamesCodec
import com.uaybalam.worldhop.core.airports.LocalName
import com.uaybalam.worldhop.core.airports.AirportSearch
import com.uaybalam.worldhop.core.airports.AirportsFailure
import com.uaybalam.worldhop.core.airports.AirportsState
import com.uaybalam.worldhop.core.airports.Tier
import com.uaybalam.worldhop.core.config.AirportConfig
import com.uaybalam.worldhop.log.GhLog
import com.uaybalam.worldhop.platform.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream

fun interface AirportSource {
    fun open(path: String): InputStream
}

class AssetAirportRepository(private val source: AirportSource, scope: CoroutineScope, private val clock: Clock) {
    private val _state = MutableStateFlow<AirportsState>(AirportsState.Loading)
    val state: StateFlow<AirportsState> = _state.asStateFlow()

    @Volatile var search: AirportSearch? = null
        private set

    @Volatile var snapshotDate: String? = null
        private set

    init {
        scope.launch { _state.value = withContext(Dispatchers.IO) { load() } }
    }

    private fun load(): AirportsState {
        val start = clock.elapsedRealtimeMs()
        val result =
            try {
                snapshotDate = JSONObject(read(AirportConfig.META_ASSET)).optString("date").ifEmpty { null }
                AirportCodec.load(read(AirportConfig.TSV_ASSET))
            } catch (e: FileNotFoundException) {
                AirportsState.Failed(AirportsFailure.MISSING_FILE)
            } catch (e: IOException) {
                AirportsState.Failed(AirportsFailure.READ_ERROR)
            } catch (e: JSONException) {
                AirportsState.Failed(AirportsFailure.READ_ERROR)
            }
        val named = if (result is AirportsState.Ready) AirportsState.Ready(AirportNamesCodec.apply(result.index, zhNames()), result.skipped) else result
        if (named is AirportsState.Ready) search = AirportSearch(named.index)
        val ms = clock.elapsedRealtimeMs() - start
        when (named) {
            is AirportsState.Ready ->
                GhLog.evt(
                    "airports_loaded",
                    "count" to named.index.size,
                    "t1" to named.index.tier(Tier.T1).size,
                    "t2" to named.index.tier(Tier.T2).size,
                    "t3" to named.index.tier(Tier.T3).size,
                    "skipped" to named.skipped,
                    "zh" to named.index.airports.count { it.local != null },
                    "ms" to ms,
                )
            is AirportsState.Failed -> GhLog.evt("airports_failed", "reason" to named.reason, "ms" to ms)
            AirportsState.Loading -> Unit
        }
        return named
    }

    private fun zhNames(): Map<String, LocalName> =
        try {
            val decoded = AirportNamesCodec.decode(read(AirportConfig.ZH_NAMES_ASSET))
            if (decoded == null) GhLog.evt("airport_names_failed", "reason" to "header")
            decoded?.names.orEmpty().also { if (decoded != null && decoded.skipped > 0) GhLog.evt("airport_names_skipped", "count" to decoded.skipped) }
        } catch (e: IOException) {
            GhLog.evt("airport_names_failed", "reason" to e.javaClass.simpleName)
            emptyMap()
        }

    private fun read(path: String): String = source.open(path).use { it.readBytes().toString(Charsets.UTF_8) }
}
