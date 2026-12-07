package com.pointtracker.online.ui.components

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import com.pointtracker.online.data.db.SavedPlace
import com.pointtracker.online.data.map.OsmStandardTileSource
import com.pointtracker.online.ui.PointB
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

/** Lets the screen move the real map and read where it is pointing. */
class MapHandle {
    var mapView: MapView? = null
    var onCentreChanged: ((Double, Double, Double) -> Unit)? = null
    var onLongPress: ((Double, Double) -> Unit)? = null

    fun centre(): Pair<Double, Double>? {
        val view = mapView ?: return null
        val point = view.mapCenter ?: return null
        return Pair(point.latitude, point.longitude)
    }

    fun zoomLevel(): Double = mapView?.zoomLevelDouble ?: 15.0

    fun moveTo(lat: Double, lon: Double) {
        val view = mapView ?: return
        view.controller.setCenter(GeoPoint(lat, lon))
        view.invalidate()
    }

    fun zoomIn() {
        mapView?.controller?.zoomIn()
    }

    fun zoomOut() {
        mapView?.controller?.zoomOut()
    }
}

/**
 * The online map. Tiles come from the OpenStreetMap tile server over the internet; nothing is
 * downloaded in advance and nothing is stored except the normal tile cache the tile policy asks for.
 */
@Composable
fun OnlineMap(
    modifier: Modifier,
    handle: MapHandle,
    places: List<SavedPlace>,
    pointA: Pair<Double, Double>?,
    pointB: PointB?,
    initialLat: Double,
    initialLon: Double,
    initialZoom: Double,
    recentreToken: Int,
    onCentreChanged: (Double, Double, Double) -> Unit,
    onLongPress: (Double, Double) -> Unit
) {
    SideEffect {
        handle.onCentreChanged = onCentreChanged
        handle.onLongPress = onLongPress
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            MapView(ctx).apply {
                setTileSource(OsmStandardTileSource())
                setMultiTouchControls(true)
                setUseDataConnection(true)
                minZoomLevel = 3.0
                maxZoomLevel = 19.0
                controller.setZoom(initialZoom)
                controller.setCenter(GeoPoint(initialLat, initialLon))
                addMapListener(object : MapListener {
                    override fun onScroll(event: ScrollEvent?): Boolean {
                        val centre = mapCenter
                        if (centre != null) {
                            handle.onCentreChanged?.invoke(centre.latitude, centre.longitude, zoomLevelDouble)
                        }
                        return false
                    }

                    override fun onZoom(event: ZoomEvent?): Boolean {
                        val centre = mapCenter
                        if (centre != null) {
                            handle.onCentreChanged?.invoke(centre.latitude, centre.longitude, zoomLevelDouble)
                        }
                        return false
                    }
                })
                overlays.add(
                    MapEventsOverlay(object : org.osmdroid.events.MapEventsReceiver {
                        override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean = false
                        override fun longPressHelper(p: GeoPoint?): Boolean {
                            if (p != null) handle.onLongPress?.invoke(p.latitude, p.longitude)
                            return true
                        }
                    })
                )
                handle.mapView = this
            }
        },
        update = { view -> drawOverlays(view, places, pointA, pointB) }
    )

    LaunchedEffect(recentreToken) {
        if (recentreToken > 0 && pointA != null) {
            handle.moveTo(pointA.first, pointA.second)
        }
    }
}

private fun drawOverlays(view: MapView, places: List<SavedPlace>, pointA: Pair<Double, Double>?, pointB: PointB?) {
    val events = view.overlays.firstOrNull()
    view.overlays.clear()
    if (events != null) view.overlays.add(events)

    if (pointA != null && pointB != null) {
        val line = Polyline(view)
        line.setPoints(listOf(GeoPoint(pointA.first, pointA.second), GeoPoint(pointB.lat, pointB.lon)))
        line.outlinePaint.color = android.graphics.Color.parseColor("#0B5FA5")
        line.outlinePaint.strokeWidth = 6f
        line.infoWindow = null
        view.overlays.add(line)
    }

    for (place in places) {
        val marker = Marker(view)
        marker.position = GeoPoint(place.lat, place.lon)
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        marker.icon = dot(view.context, android.graphics.Color.parseColor("#6A1B9A"), 16)
        marker.title = place.name
        marker.infoWindow = null
        view.overlays.add(marker)
    }

    if (pointB != null) {
        val marker = Marker(view)
        marker.position = GeoPoint(pointB.lat, pointB.lon)
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        marker.icon = dot(view.context, android.graphics.Color.parseColor("#D32F2F"), 22)
        marker.title = "B"
        marker.infoWindow = null
        view.overlays.add(marker)
    }

    if (pointA != null) {
        val marker = Marker(view)
        marker.position = GeoPoint(pointA.first, pointA.second)
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        marker.icon = dot(view.context, android.graphics.Color.parseColor("#2E7D32"), 24)
        marker.title = "A"
        marker.infoWindow = null
        view.overlays.add(marker)
    }

    view.invalidate()
}

private fun dot(context: Context, color: Int, sizeDp: Int): Drawable {
    val density = context.resources.displayMetrics.density
    val size = (sizeDp * density).toInt().coerceAtLeast(8)
    return GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
        setStroke((2 * density).toInt().coerceAtLeast(2), android.graphics.Color.WHITE)
        setSize(size, size)
    }
}
