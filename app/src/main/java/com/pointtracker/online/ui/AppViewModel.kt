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
import com.pointtracker.online.data.net.NetState
import com.pointtracker.online.data.net.NetWatcher
import com.pointtracker.online.location.LivePosition
import com.pointtracker.online.location.LocationEngine
import com.pointtracker.online.location.LocationState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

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
    val headingDeg: Float? = null,
    val centreLat: Double = 30.0444,
    val centreLon: Double = 31.2357,
    val zoom: Double = 15.0,
    val accuracyWarnings: Boolean = true
) {
    val pointA: LivePosition? get() = location.displayed
}

/**
 * Everything the screens show. Point A is always the live GPS fix (or the fix the user froze on
 * purpose); Point B only changes when the user picks it.
 */
class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val ctx: Context = app.applicationContext
    private val db = AppDatabase.get(ctx)
    private val placesDao = db.placeDao()
    private val settingsDao = db.settingsDao()
    private val netWatcher = NetWatcher(ctx)
    val engine = LocationEngine(ctx)
    private val prefs = ctx.getSharedPreferences("pointtracker-online", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var settings = UserSettings()
    private var probeJob: Job? = null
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
            }
        }
        viewModelScope.launch {
            netWatcher.watch().collect { net ->
                _state.update { it.copy(net = net) }
                if (net == NetState.ONLINE) probeNow()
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
        _state.update { it.copy(pointB = null, distanceM = null, bearingDeg = null) }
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
        val a = s.pointA
        val b = s.pointB
        if (a == null || b == null) {
            _state.update { it.copy(distanceM = null, bearingDeg = null) }
            return
        }
        val distance = Geo.distanceMeters(a.lat, a.lon, b.lat, b.lon)
        val bearing = Geo.bearingDeg(a.lat, a.lon, b.lat, b.lon)
        _state.update { it.copy(distanceM = distance, bearingDeg = bearing) }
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
        sensorManager?.let { manager ->
            try {
                manager.unregisterListener(null as SensorEventListener?)
            } catch (_: Throwable) {
            }
        }
        persistCentre()
    }
}
