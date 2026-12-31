package com.uaybalam.worldhop.domain

import com.uaybalam.worldhop.core.airports.Airport
import com.uaybalam.worldhop.core.config.DestinationConfig
import com.uaybalam.worldhop.core.destination.About
import com.uaybalam.worldhop.core.destination.Destination
import com.uaybalam.worldhop.core.destination.DestinationCodec
import com.uaybalam.worldhop.core.destination.DestinationFreshness
import com.uaybalam.worldhop.core.destination.Place
import com.uaybalam.worldhop.core.destination.SerpApiPlaces
import com.uaybalam.worldhop.core.destination.WikivoyageSummary
import com.uaybalam.worldhop.core.math.LatLon
import com.uaybalam.worldhop.core.saved.SavedTrip
import com.uaybalam.worldhop.data.destination.DestinationResponse
import com.uaybalam.worldhop.data.destination.DestinationSource
import com.uaybalam.worldhop.data.store.FileDestinationStore
import com.uaybalam.worldhop.data.store.StoreRead
import com.uaybalam.worldhop.log.GhLog
import com.uaybalam.worldhop.platform.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

data class DestinationKey(val iata: String, val language: String)

data class DestinationState(
    val about: About? = null,
    val aboutLoading: Boolean = false,
    val places: List<Place> = emptyList(),
    val placesLoading: Boolean = false,
    val placesLoaded: Boolean = false,
    val placesFailed: Boolean = false,
)

class DestinationRepository(
    private val store: FileDestinationStore,
    private val scope: CoroutineScope,
    private val clock: Clock,
    source: DestinationSource?,
    private val live: () -> Boolean = { true },
) {
    var source: DestinationSource? = source
        private set

    private val _states = MutableStateFlow<Map<DestinationKey, DestinationState>>(emptyMap())
    val states: StateFlow<Map<DestinationKey, DestinationState>> = _states.asStateFlow()

    private val _revision = MutableStateFlow(0)

    val revision: StateFlow<Int> = _revision.asStateFlow()

    private val records = HashMap<DestinationKey, Destination>()
    private val fakeKeys = HashSet<DestinationKey>()
    private val readKeys = HashSet<DestinationKey>()
    private val failed = HashSet<Pair<DestinationKey, Part>>()
    private val jobs = HashMap<DestinationKey, Job>()

    private enum class Part(val code: String) { ABOUT("about"), PLACES("places") }

    fun key(trip: SavedTrip): DestinationKey =
        DestinationKey(trip.query.link.to, WikivoyageSummary.language(trip.query.language))

    fun placesOff(): Boolean = source?.placesOn != true || !live()

    fun onWindowOpened() = failed.clear()

    fun load(trip: SavedTrip, airport: Airport?, withPlaces: Boolean): Job {
        if (!live()) return Job().apply { complete() }
        val key = key(trip)
        val previous = jobs[key]
        val job =
            scope.launch {
                previous?.join()
                refresh(key, trip, airport, withPlaces)
            }
        jobs[key] = job
        return job
    }

    fun use(source: DestinationSource?) {
        this.source = source
        forget()
    }

    fun clear() {
        forget()
        scope.launch { withContext(NonCancellable + Dispatchers.IO) { store.clear() } }
    }

    private fun forget() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        records.clear()
        fakeKeys.clear()
        readKeys.clear()
        failed.clear()
        _states.value = emptyMap()
        _revision.value += 1
    }

    private fun about(source: DestinationSource, key: DestinationKey, titles: List<String>, airport: Airport?): DestinationResponse<About?> {
        val first = source.about(key.iata, key.language, titles)
        val english = listOfNotNull(airport?.displayCity)
        if (key.language == DestinationConfig.WIKIVOYAGE_FALLBACK || first !is DestinationResponse.Ok || first.value != null || english.isEmpty()) return first
        return source.about(key.iata, DestinationConfig.WIKIVOYAGE_FALLBACK, english)
    }

    private suspend fun refresh(key: DestinationKey, trip: SavedTrip, airport: Airport?, withPlaces: Boolean) {
        val source = source ?: return
        val startMs = clock.uptimeMs()
        val fromDisk = source.cached && readKeys.add(key) && readFile(key)
        var record = records[key] ?: Destination(key.iata, key.language)
        val now = clock.nowEpochMs()
        val titles =
            if (key.language == ZH) {
                listOfNotNull(airport?.local?.displayCity, trip.destination?.city) + airport?.local?.aliases.orEmpty()
            } else {
                listOfNotNull(trip.destination?.city, airport?.displayCity)
            }
        val location = airport?.let { LatLon(it.lat, it.lon) }
        val wantAbout =
            titles.isNotEmpty() && !DestinationFreshness.isFresh(record.aboutFetchedAtEpochMs, now) &&
                (key to Part.ABOUT) !in failed
        val wantPlaces =
            withPlaces && location != null && !placesOff() &&
                !DestinationFreshness.isFresh(record.placesFetchedAtEpochMs, now) && (key to Part.PLACES) !in failed
        if (!wantAbout && !wantPlaces) {
            publish(key, record)
            if (fromDisk) loaded(key, record, SOURCE_DISK, startMs)
            return
        }
        publish(key, record, aboutLoading = wantAbout, placesLoading = wantPlaces)
        val parts = listOfNotNull(Part.ABOUT.takeIf { wantAbout }, Part.PLACES.takeIf { wantPlaces })
        GhLog.evt("destination_requested", "iata" to key.iata, "lang" to key.language, "parts" to parts.joinToString(",") { it.code })
        var fetched = false
        if (wantAbout) {
            when (val response = withContext(Dispatchers.IO) { about(source, key, titles, airport) }) {
                is DestinationResponse.Ok -> {
                    record = record.copy(about = response.value, aboutFetchedAtEpochMs = now)
                    fetched = true
                }
                is DestinationResponse.Failed -> fail(key, Part.ABOUT, response)
            }
        }
        if (wantPlaces) {
            val query = DestinationConfig.PLACES_QUERY
            when (val response = withContext(Dispatchers.IO) { source.places(key.iata, location, query, DestinationConfig.PLACES_LANGUAGE) }) {
                is DestinationResponse.Ok -> {
                    record = record.copy(places = SerpApiPlaces.nearby(response.value, location), placesFetchedAtEpochMs = now)
                    fetched = true
                }
                is DestinationResponse.Failed -> fail(key, Part.PLACES, response)
            }
        }
        records[key] = record
        if (fetched) {
            if (source.cached) save(record) else fakeKeys.add(key)
        }
        publish(key, record)
        when {
            fetched -> loaded(key, record, source.name, startMs)
            fromDisk -> loaded(key, record, SOURCE_DISK, startMs)
        }
    }

    private suspend fun readFile(key: DestinationKey): Boolean {
        val name = DestinationConfig.DESTINATION_DIR + "/" + DestinationCodec.fileName(key.iata, key.language)
        return when (val read = withContext(Dispatchers.IO) { store.load(key.iata, key.language, clock.nowEpochMs()) }) {
            is StoreRead.Ok -> {
                records[key] = read.value
                true
            }
            is StoreRead.Corrupt -> {
                GhLog.evt("store_corrupt", "file" to name, "renamed" to read.renamedTo, "reason" to read.reason)
                false
            }
            StoreRead.Absent -> false
        }
    }

    private suspend fun save(record: Destination) {
        try {
            withContext(NonCancellable + Dispatchers.IO) { store.save(record) }
        } catch (e: IOException) {
            val name = DestinationConfig.DESTINATION_DIR + "/" + DestinationCodec.fileName(record.iata, record.language)
            GhLog.evt("store_write_failed", "file" to name, "reason" to e.javaClass.simpleName)
        }
    }

    private fun fail(key: DestinationKey, part: Part, response: DestinationResponse.Failed) {
        failed.add(key to part)
        GhLog.evt("destination_failed", "iata" to key.iata, "part" to part.code, "reason" to response.failure.code)
    }

    private fun loaded(key: DestinationKey, record: Destination, source: String, startMs: Long) {
        GhLog.evt(
            "destination_loaded",
            "iata" to key.iata,
            "lang" to key.language,
            "about" to (record.about != null),
            "places" to record.places.size,
            "source" to source,
            "ms" to clock.uptimeMs() - startMs,
        )
    }

    private fun publish(key: DestinationKey, record: Destination, aboutLoading: Boolean = false, placesLoading: Boolean = false) {
        val state =
            DestinationState(
                about = record.about,
                aboutLoading = aboutLoading,
                places = record.places,
                placesLoading = placesLoading,
                placesLoaded = record.placesFetchedAtEpochMs != null,
                placesFailed = (key to Part.PLACES) in failed,
            )
        _states.value = _states.value + (key to state)
    }

    private companion object {
        const val ZH = "zh"
        const val SOURCE_DISK = "disk"
    }
}
