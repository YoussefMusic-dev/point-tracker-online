package com.pointtracker.online.ui

import android.app.Application
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pointtracker.online.core.Geo
import com.pointtracker.online.data.db.AppDatabase
import com.pointtracker.online.data.db.SavedPlace
import com.pointtracker.online.data.db.UserSettings
import com.pointtracker.online.data.map.ProbeResult
import com.pointtracker.online.data.map.TileProbe
import com.pointtracker.online.data.geocode.GeoResult
import com.pointtracker.online.data.geocode.GeocodeCache
import com.pointtracker.online.data.geocode.HereState
import com.pointtracker.online.data.geocode.Nominatim
import com.pointtracker.online.data.geocode.SearchState
import com.pointtracker.online.data.net.NetState
import com.pointtracker.online.data.net.NetWatcher
import com.pointtracker.online.data.route.RouteCacheStore
import com.pointtracker.online.data.route.RouteState
import com.pointtracker.online.data.route.ValhallaRouter
import com.pointtracker.online.location.LivePosition
import com.pointtracker.online.location.LocationEngine
import com.pointtracker.online.location.LocationState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Which end of the trip the next choice fills. */
enum class TripEnd { FROM, TO }

/** The destination. Its name is what the user chose; the coordinates are never rounded. */
data class PointB(val name: String, val lat: Double, val lon: Double, val placeId: Long? = null)

data class UiState(
    val arabic: Boolean = false,
    val theme: String = "system",
    val places: List<SavedPlace> = emptyList(),
    val pointB: PointB? = null,
    val location: LocationState = LocationState(),
    val net: NetState = NetState.UNKNOWN,
    val probe: ProbeResult? = null,
    val probing: Boolean = false,
    val permissionGranted: Boolean = false,
    val distanceM: Double? = null,
    val bearingDeg: Double? = null,
    val route: RouteState = RouteState.None,
    val headingDeg: Float? = null,
    val centreLat: Double = 30.0444,
    val centreLon: Double = 31.2357,
    val zoom: Double = 15.0,
    val accuracyWarnings: Boolean = true,
    /**
     * A start point the user picked on the map instead of his own position. When it is set, Point A
     * is that chosen point and the screen says so, because the whole point of the app is where he
     * actually is.
     */
    val chosenA: Pair<Double, Double>? = null,
    val search: SearchState = SearchState.Idle,
    val editingEnd: TripEnd = TripEnd.TO,
    val startName: String = "",
    /** The name of the place he is standing in, asked for when he taps the GPS control. */
    val here: HereState = HereState.Idle,
    /**
     * Whether his position may leave the phone at all. Off means no reverse lookup, no walking
     * route, and no box around his position on a search. The map and the straight line still work.
     */
    val sharePosition: Boolean = true
) {
    val pointA: LivePosition? get() = location.displayed

    /** The Point A the distance, the compass and the walking route are measured from. */
    val activeA: Pair<Double, Double>? get() = chosenA ?: pointA?.let { Pair(it.lat, it.lon) }

    val aIsChosen: Boolean get() = chosenA != null
}

/**
 * Everything the screens show. Point A is always the live GPS fix (or the fix the user froze on
 * purpose); Point B only changes when the user picks it.
 */
class AppViewModel(app: Application) : AndroidViewModel(app) {

    private companion object {
        /** The routing server asks for no more than one request a second; we stay well under it. */
        const val MIN_ROUTE_GAP_MS = 2_000L
    }

    private val ctx: Context = app.applicationContext
    private val db = AppDatabase.get(ctx)
    private val placesDao = db.placeDao()
    private val settingsDao = db.settingsDao()
    private val netWatcher = NetWatcher(ctx)
    val engine = LocationEngine(ctx)
    private val prefs = ctx.getSharedPreferences("pointtracker-online", Context.MODE_PRIVATE)
    private val routeCache = RouteCacheStore(ctx)
    private val geocodeCache = GeocodeCache(ctx)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var settings = UserSettings()
    private var probeJob: Job? = null
    private var routeJob: Job? = null
    private var routeKey: String? = null
    private var lastRouteRequestAtMs = 0L
    private var searchJob: Job? = null
    private var hereJob: Job? = null
    private var hereAt: Pair<Double, Double>? = null
    private var sensorManager: SensorManager? = null

    init {
        viewModelScope.launch {
            val stored = settingsDao.get()
            if (stored != null) settings = stored
            _state.update {
                it.copy(
                    arabic = settings.language == "ar",
                    theme = settings.theme,
                    centreLat = settings.lastCentreLat,
                    centreLon = settings.lastCentreLon,
                    zoom = settings.lastZoom,
                    accuracyWarnings = settings.accuracyWarnings,
                    sharePosition = sharesPosition(),
                    pointB = loadPointB()
                )
            }
            recompute()
        }
        viewModelScope.launch {
            placesDao.flow().collect { list ->
                _state.update { it.copy(places = list) }
                recompute()
            }
        }
        viewModelScope.launch {
            engine.state.collect { locationState ->
                _state.update {
                    it.copy(location = locationState, permissionGranted = locationState.permissionGranted)
                }
                recompute()
                maybeNameHere()
            }
        }
        viewModelScope.launch {
            netWatcher.watch().collect { net ->
                _state.update { it.copy(net = net) }
                if (net == NetState.ONLINE) {
                    probeNow()
                    // A connection that came back is worth another try at the walking route.
                    routeKey = null
                    recompute()
                }
            }
        }
        startSensors()
    }

    // ---- location ----

    fun startTracking() {
        if (!engine.hasPermission()) {
            _state.update { it.copy(permissionGranted = false) }
            return
        }
        engine.start(intervalMs = 1000)
        _state.update { it.copy(permissionGranted = true) }
        probeNow()
    }

    fun onPermissionDenied() {
        _state.update { it.copy(permissionGranted = false) }
    }

    fun chooseStartPoint(lat: Double, lon: Double) {
        _state.update { it.copy(chosenA = Pair(lat, lon), startName = "") }
        recompute()
    }

    /** A saved place as the start of the trip: one of the four things an end of the trip can be. */
    fun usePlaceAsStart(place: SavedPlace) {
        _state.update {
            it.copy(
                chosenA = Pair(place.lat, place.lon),
                startName = place.name,
                editingEnd = TripEnd.FROM
            )
        }
        recompute()
    }

    /** One tap back to the real position, so a chosen A can never be mistaken for it. */
    fun useMyPositionAsStart() {
        _state.update { it.copy(chosenA = null, startName = "") }
        recompute()
    }

    // ---- place search ----

    fun setEditingEnd(end: TripEnd) = _state.update { it.copy(editingEnd = end) }

    fun clearSearch() = _state.update { it.copy(search = SearchState.Idle) }

    fun searchServerUrl(): String = prefs.getString("geocode_url", null) ?: Nominatim.DEFAULT_URL

    /** Whether a request may carry his position. Stored on the phone, on by default. */
    fun sharesPosition(): Boolean = prefs.getBoolean("share_position", true)

    /**
     * Turning sharing off stops the reverse lookup and the walking route and drops the box around
     * his position from a search. Nothing else changes: the map, the distance and the compass are
     * worked out on the phone.
     */
    fun setSharePosition(on: Boolean) {
        prefs.edit().putBoolean("share_position", on).apply()
        if (!on) {
            // An answer already on its way is dropped rather than shown: sharing is off now, and a
            // name that arrived after the switch was turned off would still have cost a request.
            hereJob?.cancel()
            routeJob?.cancel()
            hereAt = null
        }
        _state.update {
            it.copy(
                sharePosition = on,
                here = HereState.Idle,
                route = RouteState.None
            )
        }
        recompute()
    }

    fun setSearchServer(url: String) {
        val clean = url.trim()
        if (clean.isBlank()) prefs.edit().remove("geocode_url").apply()
        else prefs.edit().putString("geocode_url", clean).apply()
        Nominatim.baseUrl = searchServerUrl()
    }

    /**
     * Runs one search. It is only ever called when the user submits, never while typing: the
     * Nominatim policy forbids auto-complete outright. A search already answered is served from the
     * phone and never sent again.
     */
    fun search(query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _state.update { it.copy(search = SearchState.Idle) }
            return
        }
        searchJob?.cancel()
        val language = if (_state.value.arabic) "ar" else "en"
        val cached = geocodeCache.get(trimmed, language)
        if (cached != null) {
            _state.update { it.copy(search = SearchState.Results(trimmed, cached, fromCache = true)) }
            return
        }
        _state.update { it.copy(search = SearchState.Searching) }
        // No box around his position goes into a search when sharing is off: the words he typed
        // are the whole request.
        val here = if (!_state.value.sharePosition) null else
            _state.value.pointA?.let { Pair(it.lat, it.lon) }
                ?: Pair(_state.value.centreLat, _state.value.centreLon)
        searchJob = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { Nominatim.search(trimmed, language, near = here) }
            result.fold(
                onSuccess = { items ->
                    geocodeCache.put(trimmed, language, items)
                    _state.update { it.copy(search = SearchState.Results(trimmed, items, fromCache = false)) }
                },
                onFailure = { error ->
                    _state.update {
                        it.copy(search = SearchState.Failed(trimmed, error.message ?: "no answer"))
                    }
                }
            )
        }
    }

    /** A search result becomes the destination, whichever end was being edited. */
    fun useResultAsDestination(result: GeoResult) {
        setPointB(result.name, result.lat, result.lon, null)
        _state.update { it.copy(editingEnd = TripEnd.TO, search = SearchState.Idle) }
    }

    /** A search result becomes the start, which is the chosen-Point-A state with its orange label. */
    fun useResultAsStart(result: GeoResult) {
        _state.update {
            it.copy(
                chosenA = Pair(result.lat, result.lon),
                startName = result.name,
                editingEnd = TripEnd.FROM,
                search = SearchState.Idle
            )
        }
        recompute()
    }

    // ---- the name of where he is ----

    /** The GPS control names the place he is in as well as bringing the map back to him. */
    fun nameHere() = requestHereName()

    /**
     * Asks the place server what this point is called. A point already named on this phone is
     * answered from the phone; the coordinates are rounded to four decimals before they are sent, so
     * GPS drift alone never fires a second request. When there is no name the sheet keeps the
     * coordinates, so it is never blank.
     */
    private fun requestHereName() {
        val position = _state.value.pointA ?: return
        if (!_state.value.sharePosition) {
            _state.update { it.copy(here = HereState.Idle) }
            return
        }
        val language = if (_state.value.arabic) "ar" else "en"
        val cached = geocodeCache.getHere(position.lat, position.lon, language)
        if (cached != null) {
            hereAt = Pair(position.lat, position.lon)
            _state.update {
                it.copy(here = HereState.Named(cached.name, cached.address, cached.lat, cached.lon))
            }
            return
        }
        hereJob?.cancel()
        _state.update { it.copy(here = HereState.Naming) }
        hereJob = viewModelScope.launch {
            val answer = withContext(Dispatchers.IO) {
                Nominatim.reverse(position.lat, position.lon, language)
            }
            answer.fold(
                onSuccess = { named ->
                    if (named == null) {
                        _state.update { it.copy(here = HereState.Failed("this point has no name")) }
                    } else {
                        geocodeCache.putHere(position.lat, position.lon, language, named)
                        hereAt = Pair(position.lat, position.lon)
                        _state.update {
                            it.copy(here = HereState.Named(named.name, named.address, named.lat, named.lon))
                        }
                    }
                },
                onFailure = { error ->
                    _state.update { it.copy(here = HereState.Failed(error.message ?: "no answer")) }
                }
            )
        }
    }

    /** The name follows him: after a couple of hundred metres it is no longer his place. */
    private fun maybeNameHere() {
        val position = _state.value.pointA ?: return
        val known = hereAt
        if (known != null) {
            val moved = Geo.distanceMeters(known.first, known.second, position.lat, position.lon)
            if (moved <= 250.0) return
            hereAt = null
            _state.update { it.copy(here = HereState.Idle) }
        }
        if (_state.value.here is HereState.Idle) requestHereName()
    }

    fun freezePointA() = engine.freezePointA()

    fun unfreezePointA() = engine.unfreezePointA()

    // ---- Point B ----

    fun setPointB(name: String, lat: Double, lon: Double, placeId: Long? = null) {
        val b = PointB(name = name, lat = lat, lon = lon, placeId = placeId)
        prefs.edit()
            .putString("pb_name", b.name)
            .putLong("pb_lat", java.lang.Double.doubleToRawLongBits(b.lat))
            .putLong("pb_lon", java.lang.Double.doubleToRawLongBits(b.lon))
            .putLong("pb_place", b.placeId ?: -1L)
            .apply()
        _state.update { it.copy(pointB = b) }
        recompute()
    }

    fun setPointBFromPlace(place: SavedPlace) = setPointB(place.name, place.lat, place.lon, place.id)

    fun setPointBAtCentre() {
        val s = _state.value
        setPointB("", s.centreLat, s.centreLon, null)
    }

    fun clearPointB() {
        prefs.edit().remove("pb_name").remove("pb_lat").remove("pb_lon").remove("pb_place").apply()
        routeJob?.cancel()
        routeKey = null
        _state.update { it.copy(pointB = null, distanceM = null, bearingDeg = null, route = RouteState.None) }
    }

    private fun loadPointB(): PointB? {
        if (!prefs.contains("pb_lat") || !prefs.contains("pb_lon")) return null
        val lat = java.lang.Double.longBitsToDouble(prefs.getLong("pb_lat", 0L))
        val lon = java.lang.Double.longBitsToDouble(prefs.getLong("pb_lon", 0L))
        val id = prefs.getLong("pb_place", -1L)
        return PointB(
            name = prefs.getString("pb_name", "") ?: "",
            lat = lat,
            lon = lon,
            placeId = if (id >= 0) id else null
        )
    }

    // ---- saved places ----

    fun saveCurrentAsPlace(name: String, category: String = "", notes: String = "") {
        val a = _state.value.pointA ?: return
        viewModelScope.launch {
            placesDao.insert(
                SavedPlace(
                    name = name,
                    lat = a.lat,
                    lon = a.lon,
                    accuracyAtSaveM = a.accuracyM,
                    category = category,
                    notes = notes
                )
            )
        }
    }

    fun updatePlace(place: SavedPlace) {
        viewModelScope.launch { placesDao.update(place) }
    }

    fun deletePlace(place: SavedPlace) {
        viewModelScope.launch {
            placesDao.delete(place)
            val b = _state.value.pointB
            if (b?.placeId == place.id) {
                _state.update { it.copy(pointB = it.pointB?.copy(placeId = null)) }
            }
        }
    }

    fun deleteAllPlaces() {
        viewModelScope.launch {
            placesDao.clear()
            clearPointB()
        }
    }

    // ---- map centre ----

    fun onCentreChanged(lat: Double, lon: Double, zoom: Double) {
        _state.update { it.copy(centreLat = lat, centreLon = lon, zoom = zoom) }
    }

    fun persistCentre() {
        val s = _state.value
        settings = settings.copy(lastCentreLat = s.centreLat, lastCentreLon = s.centreLon, lastZoom = s.zoom)
        viewModelScope.launch { settingsDao.upsert(settings) }
    }

    // ---- settings ----

    fun setLanguage(tag: String) {
        settings = settings.copy(language = tag)
        _state.update { it.copy(arabic = tag == "ar") }
        viewModelScope.launch { settingsDao.upsert(settings) }
    }

    fun setTheme(theme: String) {
        settings = settings.copy(theme = theme)
        _state.update { it.copy(theme = theme) }
        viewModelScope.launch { settingsDao.upsert(settings) }
    }

    fun setAccuracyWarnings(on: Boolean) {
        settings = settings.copy(accuracyWarnings = on)
        _state.update { it.copy(accuracyWarnings = on) }
        viewModelScope.launch { settingsDao.upsert(settings) }
    }

    // ---- map health ----

    fun probeNow() {
        probeJob?.cancel()
        probeJob = viewModelScope.launch {
            while (isActive) {
                _state.update { it.copy(probing = true) }
                val s = _state.value
                val result = TileProbe.probe(s.centreLat, s.centreLon)
                _state.update { it.copy(probe = result, probing = false) }
                if (result.ok) break
                delay(30_000)
            }
        }
    }

    // ---- internals ----

    private fun recompute() {
        val s = _state.value
        val a = s.activeA
        val b = s.pointB
        if (a == null || b == null) {
            routeJob?.cancel()
            routeKey = null
            _state.update { it.copy(distanceM = null, bearingDeg = null, route = RouteState.None) }
            return
        }
        val distance = Geo.distanceMeters(a.first, a.second, b.lat, b.lon)
        val bearing = Geo.bearingDeg(a.first, a.second, b.lat, b.lon)
        _state.update { it.copy(distanceM = distance, bearingDeg = bearing) }
        requestWalkingRoute(a.first, a.second, b.lat, b.lon)
    }

    /**
     * Asks the routing server for the walking route, but only when the two points have actually
     * changed, never twice for the same pair, and never on the main thread. Every failure leaves
     * the straight line and the compass exactly as they are.
     */
    private fun requestWalkingRoute(aLat: Double, aLon: Double, bLat: Double, bLon: Double) {
        val key = routeCache.key(aLat, aLon, bLat, bLon)
        if (key == routeKey && _state.value.route !is RouteState.None) return
        routeKey = key
        routeJob?.cancel()

        val cached = routeCache.get(key)
        if (cached != null) {
            _state.update { it.copy(route = RouteState.Ready(cached)) }
            return
        }

        if (!_state.value.sharePosition) {
            // A route would send the start and the destination; with sharing off it is not asked for.
            _state.update { it.copy(route = RouteState.Unavailable("position sharing is off")) }
            return
        }

        _state.update { it.copy(route = RouteState.Loading) }
        routeJob = viewModelScope.launch {
            // Let the position settle first: walking a few metres must not fire a request per fix.
            delay(1200)
            if (!isActive) return@launch
            // And never more than one request every two seconds, whatever the user does.
            val since = System.currentTimeMillis() - lastRouteRequestAtMs
            if (since < MIN_ROUTE_GAP_MS) delay(MIN_ROUTE_GAP_MS - since)
            if (!isActive) return@launch
            lastRouteRequestAtMs = System.currentTimeMillis()
            val result = withContext(Dispatchers.IO) {
                ValhallaRouter.fetch(aLat, aLon, bLat, bLon)
            }
            result.fold(
                onSuccess = { route ->
                    routeCache.put(key, route)
                    _state.update { it.copy(route = RouteState.Ready(route)) }
                },
                onFailure = { error ->
                    _state.update { it.copy(route = RouteState.Unavailable(error.message ?: "no answer")) }
                }
            )
        }
    }

    init {
        Nominatim.baseUrl = searchServerUrl()
    }

    private fun startSensors() {
        val manager = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        sensorManager = manager
        val rotation = manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) ?: return
        manager.registerListener(object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val matrix = FloatArray(9)
                SensorManager.getRotationMatrixFromVector(matrix, event.values)
                val orientation = FloatArray(3)
                SensorManager.getOrientation(matrix, orientation)
                val azimuth = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                _state.update { it.copy(headingDeg = azimuth) }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }, rotation, SensorManager.SENSOR_DELAY_UI)
    }

    override fun onCleared() {
        super.onCleared()
        engine.stop()
        probeJob?.cancel()
        routeJob?.cancel()
        hereJob?.cancel()
        sensorManager?.let { manager ->
            try {
                manager.unregisterListener(null as SensorEventListener?)
            } catch (_: Throwable) {
            }
        }
        persistCentre()
    }
}
