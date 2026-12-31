package com.uaybalam.worldhop.platform

import android.annotation.SuppressLint
import android.app.Application
import android.provider.Settings
import androidx.compose.runtime.staticCompositionLocalOf
import com.uaybalam.worldhop.BuildConfig
import com.uaybalam.worldhop.R
import com.uaybalam.worldhop.core.airports.AirportsState
import com.uaybalam.worldhop.core.companion.quota.GateUrl
import com.uaybalam.worldhop.core.companion.quota.HeadsetId
import com.uaybalam.worldhop.core.config.ChupiChatConfig
import com.uaybalam.worldhop.core.config.DestinationConfig
import com.uaybalam.worldhop.core.config.GlobeConfig
import com.uaybalam.worldhop.core.finder.GuideLines
import com.uaybalam.worldhop.core.globe.GlobeAction
import com.uaybalam.worldhop.core.globe.LevelReason
import com.uaybalam.worldhop.core.itinerary.BundledPlanPrompt
import com.uaybalam.worldhop.core.keys.ApiKind
import com.uaybalam.worldhop.core.keys.KeyCheckOutcome
import com.uaybalam.worldhop.data.airports.AirportSource
import com.uaybalam.worldhop.data.airports.AssetAirportRepository
import com.uaybalam.worldhop.data.basemap.SelectedBasemap
import com.uaybalam.worldhop.data.companion.ChatSource
import com.uaybalam.worldhop.data.companion.ChupiGate
import com.uaybalam.worldhop.data.companion.GateChatSource
import com.uaybalam.worldhop.data.companion.NetworkChupiGate
import com.uaybalam.worldhop.data.destination.DestinationSource
import com.uaybalam.worldhop.data.destination.NetworkDestinationSource
import com.uaybalam.worldhop.data.destination.PhotoCache
import com.uaybalam.worldhop.data.destination.PhotoLoader
import com.uaybalam.worldhop.data.destination.SerpApiPlacesSource
import com.uaybalam.worldhop.data.destination.WikivoyageSource
import com.uaybalam.worldhop.data.fares.FareSource
import com.uaybalam.worldhop.data.fares.LogoCache
import com.uaybalam.worldhop.data.fares.SerpApiAccountCheck
import com.uaybalam.worldhop.data.fares.SerpApiFareSource
import com.uaybalam.worldhop.data.finder.AssetFinderGuide
import com.uaybalam.worldhop.data.itinerary.ClaudeKeyCheck
import com.uaybalam.worldhop.data.itinerary.ClaudePlanner
import com.uaybalam.worldhop.data.itinerary.GuideItinerarySource
import com.uaybalam.worldhop.data.itinerary.ItinerarySource
import com.uaybalam.worldhop.data.itinerary.NetworkItinerarySource
import com.uaybalam.worldhop.data.itinerary.PlanCapture
import com.uaybalam.worldhop.data.landmarks.AssetLandmarkRepository
import com.uaybalam.worldhop.data.landmarks.LandmarkSource
import com.uaybalam.worldhop.data.landmarks.LandmarkThumbnails
import com.uaybalam.worldhop.data.links.ExternalLinkOpener
import com.uaybalam.worldhop.data.links.LinkOpener
import com.uaybalam.worldhop.data.store.FileDestinationStore
import com.uaybalam.worldhop.data.store.FileItineraryStore
import com.uaybalam.worldhop.data.store.FileRecentsStore
import com.uaybalam.worldhop.data.store.FileSavedTripsStore
import com.uaybalam.worldhop.data.store.FileTripStore
import com.uaybalam.worldhop.data.store.KeystoreCipher
import com.uaybalam.worldhop.data.store.PrefsApiKeyStore
import com.uaybalam.worldhop.data.store.PrefsSettingsStore
import com.uaybalam.worldhop.data.store.PrefsTourStore
import com.uaybalam.worldhop.debug.DebugHooksImpl
import com.uaybalam.worldhop.domain.ApiKeysRepository
import com.uaybalam.worldhop.domain.ChupiChat
import com.uaybalam.worldhop.domain.CompanionSession
import com.uaybalam.worldhop.domain.DatesSession
import com.uaybalam.worldhop.domain.DestinationRepository
import com.uaybalam.worldhop.domain.FareRepository
import com.uaybalam.worldhop.domain.FinderSession
import com.uaybalam.worldhop.domain.GlobeSession
import com.uaybalam.worldhop.domain.ItineraryRepository
import com.uaybalam.worldhop.domain.KeyChecker
import com.uaybalam.worldhop.domain.LandmarkDirector
import com.uaybalam.worldhop.domain.RecentsRepository
import com.uaybalam.worldhop.domain.SavedTripsRepository
import com.uaybalam.worldhop.domain.SearchCoordinator
import com.uaybalam.worldhop.domain.SettingsRepository
import com.uaybalam.worldhop.domain.ShelfSession
import com.uaybalam.worldhop.domain.TourSession
import com.uaybalam.worldhop.domain.TripRepository
import com.uaybalam.worldhop.domain.TripsSession
import com.uaybalam.worldhop.ecs.CompanionAudio
import com.uaybalam.worldhop.ecs.FadeMaterial
import com.uaybalam.worldhop.ecs.GlobeHandle
import com.uaybalam.worldhop.ecs.MaterialBundle
import com.uaybalam.worldhop.ecs.OceanTuning
import com.uaybalam.worldhop.ecs.ReliefTuning
import com.uaybalam.worldhop.ecs.SharpTextures
import com.uaybalam.worldhop.ecs.SurfaceMaterial
import com.uaybalam.worldhop.log.GhLog
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppContainer(val app: Application) {
    val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val clock = AppClock()

    val locale: AppLocale = AppLocale.read(app)
    val activities = ActivityTracker().also { app.registerActivityLifecycleCallbacks(it) }

    val airports = AssetAirportRepository(AirportSource { app.assets.open(it) }, mainScope, clock)

    val settings = SettingsRepository(PrefsSettingsStore(app), mainScope)

    @Volatile var keyCheckOverride: KeyChecker? = null

    val apiKeys =
        ApiKeysRepository(
            store = PrefsApiKeyStore(app),
            cipher = KeystoreCipher(),
            checker =
                object : KeyChecker {
                    override suspend fun check(kind: ApiKind, key: String): KeyCheckOutcome =
                        keyCheckOverride?.check(kind, key)
                            ?: when (kind) {
                                ApiKind.SERPAPI -> SerpApiAccountCheck.check(key)
                                ApiKind.ANTHROPIC -> ClaudeKeyCheck.check(key)
                            }
                },
            scope = mainScope,
            clock = clock,
            online = { NetworkGate.allowed },
        )

    val live: StateFlow<Boolean> =
        combine(settings.state, apiKeys.state) { settings, keys -> settings.liveServices && keys.liveReady }
            .stateIn(mainScope, SharingStarted.Eagerly, false)
    val recents = RecentsRepository(FileRecentsStore { app.filesDir }, mainScope, clock)
    val tripRepository = TripRepository(FileTripStore { app.filesDir }, mainScope, clock)

    val dates = DatesSession(tripRepository)

    val globeSession = GlobeSession(tripRepository, settings.state, clock, mainScope, region = { locale.region })
    val containers = ContainerController(app, activities, globeSession, clock)

    val restart = AppRestart(this)

    val basemapSource = SelectedBasemap(app.assets)

    val sharpTextures = SharpTextures(app.assets) { basemapSource.sharpImagery to basemapSource.sharpRelief }

    val globeVolumeM = MutableStateFlow(GlobeConfig.VOLUME_M.toFloat())

    fun onGlobeClosed() {
        globeSession.dispatch(GlobeAction.SetLevel(0, LevelReason.RESET, clock.uptimeMs()))
        globeVolumeM.value = GlobeConfig.VOLUME_M.toFloat()
    }

    val fares =
        FareRepository(
            trip = tripRepository,
            clock = clock,
            scope = mainScope,
            source = null,
            locale = { locale.locale },
            live = { live.value },
        )

    val logos = LogoCache(cacheDir = { app.cacheDir }, clock = clock, scope = mainScope)

    val savedTrips = SavedTripsRepository(FileSavedTripsStore { app.filesDir }, mainScope, clock)
    val tripsSession = TripsSession(savedTrips, mainScope)

    private val wikivoyage = WikivoyageSource(String.format(Locale.ROOT, DestinationConfig.USER_AGENT_FORMAT, BuildConfig.VERSION_NAME))

    val destinations =
        DestinationRepository(
            store = FileDestinationStore { app.filesDir },
            scope = mainScope,
            clock = clock,
            source = destinationSource(),
            live = { live.value },
        )

    fun serpFareSource(): FareSource? = apiKeys.secret(ApiKind.SERPAPI)?.let(::SerpApiFareSource)

    fun destinationSource(): DestinationSource = NetworkDestinationSource(wikivoyage, apiKeys.secret(ApiKind.SERPAPI)?.let(::SerpApiPlacesSource))

    @Volatile var planCapture: PlanCapture? = null

    val guidePlanner = GuideItinerarySource(currentGuide = { finderGuide.guide.value }, lines = { guideLines })

    private val guideLines: GuideLines by lazy {
        GuideLines(
            freeDay = app.getString(R.string.guide_free_day),
            checkIn = app.getString(R.string.guide_check_in),
            checkOut = app.getString(R.string.guide_check_out),
            checkOutNote = app.getString(R.string.guide_check_out_note),
            breakfastAnywhere = app.getString(R.string.guide_breakfast_anywhere),
            lunchIn = app.getString(R.string.guide_lunch_in),
            lunchAnywhere = app.getString(R.string.guide_lunch_anywhere),
            dinnerIn = app.getString(R.string.guide_dinner_in),
        )
    }

    val itineraries =
        ItineraryRepository(
            store = FileItineraryStore { app.filesDir },
            destinations = destinations,
            scope = mainScope,
            clock = clock,
            source = guidePlanner,
            language = { locale.tag },
        )

    fun networkPlanner(): ItinerarySource? {
        val claudeKey = apiKeys.secret(ApiKind.ANTHROPIC) ?: return null
        return NetworkItinerarySource(BundledPlanPrompt.template, ClaudePlanner(claudeKey) { planCapture })
    }

    @Volatile private var cachedHeadsetId: String? = null

    @SuppressLint("HardwareIds")
    private fun headsetId(): String? =
        cachedHeadsetId ?: HeadsetId.of(Settings.Secure.getString(app.contentResolver, Settings.Secure.ANDROID_ID))?.also { cachedHeadsetId = it }

    private val gateBase: String? = GateUrl.parse(BuildConfig.CHUPI_GATE_URL)

    private val gateUserAgent: String = String.format(Locale.ROOT, DestinationConfig.USER_AGENT_FORMAT, BuildConfig.VERSION_NAME)

    fun companionChat(): ChatSource? = gateBase?.let { GateChatSource(it, gateUserAgent, ::headsetId) }

    fun chupiGate(): ChupiGate? = gateBase?.let { NetworkChupiGate(it, gateUserAgent, ::headsetId) }

    var photos: PhotoLoader = PhotoCache(cacheDir = { app.cacheDir }, clock = clock, scope = mainScope)

    var linkOpener: LinkOpener = ExternalLinkOpener()
    val searchCoordinator =
        SearchCoordinator(
            tripRepository,
            recents,
            settings.state,
            clock,
            fares,
            containers,
            savedTrips,
            tripsSession,
            mainScope,
            opener = { linkOpener },
            live = { live.value },
            locale = { locale.locale },
        )

    val debugCommands = MutableSharedFlow<DebugCommand>(extraBufferCapacity = DEBUG_COMMAND_BUFFER)

    val materialBundle = MaterialBundle()

    val fade = FadeMaterial(materialBundle)

    val ocean = OceanTuning()

    val surface = SurfaceMaterial(materialBundle, ocean)

    val relief = ReliefTuning()

    val landmarks = AssetLandmarkRepository(LandmarkSource { app.assets.open(it) }, mainScope, clock, locale.ui)

    val thumbnails: PhotoLoader = LandmarkThumbnails(LandmarkSource { app.assets.open(it) })

    val shelf =
        ShelfSession(landmarks.shelf, landmarks.loaded, containers, globeSession, airports.state, tripRepository, clock, debugCommands, mainScope)
    val landmarkDirector = LandmarkDirector(landmarks.catalog, settings.state, containers, savedTrips, tripsSession, debugCommands, mainScope)

    val tour =
        TourSession(
            store = PrefsTourStore(app),
            trip = tripRepository,
            recents = recents,
            savedTrips = savedTrips,
            airports = airports.state,
            globe = globeSession,
            search = searchCoordinator,
            fares = fares,
            containers = containers,
            shelf = shelf,
            trips = tripsSession,
            settings = settings.state,
            clock = clock,
            debugCommands = debugCommands,
            scope = mainScope,
        )

    val globe = MutableStateFlow<GlobeHandle?>(null)

    val globeForeground = MutableStateFlow(false)

    val companionAudio = CompanionAudio(app.assets)

    val chupiChat =
        ChupiChat(
            source = if (ChupiChatConfig.CHAT_ON) companionChat() else null,
            gate = if (ChupiChatConfig.CHAT_ON) chupiGate() else null,
            clock = clock,
            scope = mainScope,
        )

    val finderGuide =
        AssetFinderGuide(LandmarkSource { app.assets.open(it) }, airports.state, landmarks.shelf, landmarks.loaded, mainScope, clock, locale.ui)

    val finder =
        FinderSession(
            guide = finderGuide.guide,
            airports = airports.state,
            airportSearch = { airports.search },
            landmarks = landmarks.shelf,
            shelf = shelf,
            trip = tripRepository,
            recents = recents,
            containers = containers,
            globeSession = globeSession,
            search = searchCoordinator,
            chat = chupiChat,
            tourCard = tour.card,
            walkthrough = tour.running,
            dates = dates,
            clock = clock,
            debugCommands = debugCommands,
            scope = mainScope,
            region = { locale.region },
            ui = { locale.ui },
        )

    val companion =
        CompanionSession(
            settings = settings,
            containers = containers,
            globeSession = globeSession,
            globe = globe,
            globeForeground = globeForeground,
            trip = tripRepository.state,
            fares = fares.state,
            savedTripAdded = tripsSession.newId,
            previewShown = shelf.preview.map { it?.landmarkId },
            tourShowing = tour.card.map { it != null },
            tourDone = { tour.endedByDone && (ChupiChatConfig.CHAT_ON || finder.state.value.hasPicks) },
            walkthrough = tour.running,
            debugCommands = debugCommands,
            audio = companionAudio,
            chat = chupiChat,
            scope = mainScope,
        )
    val debugHooks: DebugHooks = DebugHooksImpl(app)

    var launchHandled = false

    fun start() {
        GhLog.evt(
            "app_locale",
            "ui" to locale.ui.code,
            "region" to (locale.region ?: "-"),
            "tag" to locale.tag,
            "choice" to restart.choice().code,
            "system" to restart.systemLocales().joinToString(",").ifEmpty { "-" },
        )
        mainScope.launch { live.collect(::onLiveChanged) }
        mainScope.launch {
            combine(settings.state, apiKeys.state) { settings, keys -> settings.liveServices && keys.loaded && !keys.liveReady }
                .distinctUntilChanged()
                .collect { blocked ->
                    if (blocked) {
                        GhLog.evt("live_services_off", "reason" to REASON_NO_KEYS)
                        settings.setLiveServices(false)
                    }
                }
        }
        mainScope.launch {
            apiKeys.state.filter { it.loaded }.map { it.slot(ApiKind.SERPAPI).generation }.distinctUntilChanged().collect { onSerpApiKey() }
        }
        mainScope.launch {
            combine(live, apiKeys.state) { on, keys -> if (on && keys.loaded) keys.slot(ApiKind.ANTHROPIC).generation else NO_PLANNER }
                .distinctUntilChanged()
                .collect { planner -> itineraries.use(if (planner != NO_PLANNER) networkPlanner() ?: guidePlanner else guidePlanner) }
        }
        sharpTextures.start(mainScope)
        mainScope.launch { fade.load() }
        mainScope.launch { surface.load(withContext(Dispatchers.IO) { basemapSource.terrain?.rampStops.orEmpty() }) }
        fares.start()
        landmarkDirector.start()
        shelf.start()
        tour.start()
        companion.start()
        finder.openBox = { companion.openBox(FinderSession.REASON_FINDER) }
        finder.searchNow = { searchCoordinator.search(app, SearchCoordinator.PLAN_CHUPI) }
        finder.start()
        mainScope.launch { fares.cleared.collect(containers::closeFares) }
        mainScope.launch {
            if (savedTrips.readCleanly()) itineraries.prune(savedTrips.items.value.map { it.id }.toSet())
        }
        mainScope.launch {
            tripRepository.restore()
            val ready = airports.state.first { it !is AirportsState.Loading } as? AirportsState.Ready ?: return@launch
            tripRepository.dropUnknownAirports(ready.index)
            globeSession.onAirportsReady(ready.index)
        }
    }

    suspend fun flushStores() {
        tripRepository.flush()
        savedTrips.flush()
        recents.flush()
        itineraries.flush()
    }

    private fun onLiveChanged(on: Boolean) {
        NetworkGate.allowed = on
        GhLog.evt("live_services", "on" to on)
        apiKeys.onLiveChanged(on)
        if (!on) containers.closeFares(REASON_OFFLINE)
    }

    private var serpApiWired = false

    private fun onSerpApiKey() {
        val first = !serpApiWired
        serpApiWired = true
        if (first && apiKeys.secret(ApiKind.SERPAPI) == null) return GhLog.evt("fares_skipped", "reason" to REASON_NO_KEY)
        fares.use(serpFareSource(), REASON_KEY)
        destinations.use(destinationSource())
    }

    private companion object {
        const val DEBUG_COMMAND_BUFFER = 32
        const val REASON_OFFLINE = "offline"
        const val REASON_KEY = "key"
        const val REASON_NO_KEY = "no_key"
        const val REASON_NO_KEYS = "no_keys"

        const val NO_PLANNER = -1
    }
}

val LocalAppContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer not provided") }
