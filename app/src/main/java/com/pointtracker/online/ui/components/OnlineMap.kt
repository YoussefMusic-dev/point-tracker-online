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
    var onTap: ((Double, Double) -> Unit)? = null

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
    route: List<Pair<Double, Double>> = emptyList(),
    routeLabel: String? = null,
    aChosen: Boolean = false,
    livePoint: Pair<Double, Double>? = null,
    initialLat: Double,
    initialLon: Double,
    initialZoom: Double,
    recentreToken: Int,
    onCentreChanged: (Double, Double, Double) -> Unit,
    onLongPress: (Double, Double) -> Unit,
    onTap: (Double, Double) -> Unit = { _, _ -> }
) {
    SideEffect {
        handle.onCentreChanged = onCentreChanged
        handle.onLongPress = onLongPress
        handle.onTap = onTap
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
                        override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                            if (p != null) handle.onTap?.invoke(p.latitude, p.longitude)
                            return false
                        }
                        override fun longPressHelper(p: GeoPoint?): Boolean {
                            if (p != null) handle.onLongPress?.invoke(p.latitude, p.longitude)
                            return true
                        }
                    })
                )
                handle.mapView = this
            }
        },
        update = { view ->
            drawOverlays(view, places, pointA, pointB, route, routeLabel, aChosen, livePoint)
        }
    )

    LaunchedEffect(recentreToken) {
        if (recentreToken > 0 && pointA != null) {
            handle.moveTo(pointA.first, pointA.second)
        }
    }
}

private fun drawOverlays(
    view: MapView,
    places: List<SavedPlace>,
    pointA: Pair<Double, Double>?,
    pointB: PointB?,
    route: List<Pair<Double, Double>>,
    routeLabel: String?,
    aChosen: Boolean,
    livePoint: Pair<Double, Double>?
) {
    val events = view.overlays.firstOrNull()
    view.overlays.clear()
    if (events != null) view.overlays.add(events)

    // The walking route: a dotted blue line along the streets, the way a person reads a walking
    // route at a glance. Drawn first so the two points sit on top of it.
    if (route.size >= 2) {
        val path = Polyline(view)
        path.setPoints(route.map { GeoPoint(it.first, it.second) })
        path.outlinePaint.color = android.graphics.Color.parseColor("#1565C0")
        path.outlinePaint.strokeWidth = 12f
        path.outlinePaint.strokeCap = android.graphics.Paint.Cap.ROUND
        path.outlinePaint.strokeJoin = android.graphics.Paint.Join.ROUND
        path.outlinePaint.pathEffect = android.graphics.DashPathEffect(floatArrayOf(1f, 20f), 0f)
        path.infoWindow = null
        view.overlays.add(path)

        // A small pill on the route with the walking time, like a sign on the pavement.
        if (!routeLabel.isNullOrBlank()) {
            val pill = Marker(view)
            val middle = route[route.size / 2]
            pill.position = GeoPoint(middle.first, middle.second)
            pill.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            pill.icon = pillDrawable(view.context, routeLabel)
            pill.title = null
            pill.infoWindow = null
            view.overlays.add(pill)
        }
    }

    // The straight line from A to B, dashed so it never reads as the walking route.
    if (pointA != null && pointB != null) {
        val line = Polyline(view)
        line.setPoints(listOf(GeoPoint(pointA.first, pointA.second), GeoPoint(pointB.lat, pointB.lon)))
        line.outlinePaint.color = android.graphics.Color.parseColor("#0B5FA5")
        line.outlinePaint.strokeWidth = 6f
        line.outlinePaint.pathEffect = android.graphics.DashPathEffect(floatArrayOf(18f, 12f), 0f)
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

    // Where he actually is, always, even when Point A is a point he picked himself.
    if (aChosen && livePoint != null) {
        val me = Marker(view)
        me.position = GeoPoint(livePoint.first, livePoint.second)
        me.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        me.icon = dot(view.context, android.graphics.Color.parseColor("#1E88E5"), 18)
        me.title = "you"
        me.infoWindow = null
        view.overlays.add(me)
    }

    // The destination: the red teardrop pin everyone reads as "the place I am going to".
    if (pointB != null) {
        val marker = Marker(view)
        marker.position = GeoPoint(pointB.lat, pointB.lon)
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        marker.icon = pin(view.context, android.graphics.Color.parseColor("#D32F2F"), 30)
        marker.title = "B"
        marker.infoWindow = null
        view.overlays.add(marker)
    }

    if (pointA != null) {
        val marker = Marker(view)
        marker.position = GeoPoint(pointA.first, pointA.second)
        if (aChosen) {
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            marker.icon = pin(view.context, android.graphics.Color.parseColor("#EF6C00"), 30)
            marker.title = "A chosen"
        } else {
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            marker.icon = dot(view.context, android.graphics.Color.parseColor("#2E7D32"), 24)
            marker.title = "A"
        }
        marker.infoWindow = null
        view.overlays.add(marker)
    }

    view.invalidate()
}

/** A teardrop map pin: round head with a white ring, point at the bottom on the place itself. */
private fun pin(context: Context, color: Int, sizeDp: Int): Drawable {
    val density = context.resources.displayMetrics.density
    val radius = sizeDp * density / 2f
    val width = radius * 2f + 4f * density
    val height = radius * 2f + radius * 1.7f + 4f * density
    val bitmap = android.graphics.Bitmap.createBitmap(
        width.toInt().coerceAtLeast(1), height.toInt().coerceAtLeast(1),
        android.graphics.Bitmap.Config.ARGB_8888
    )
    val canvas = android.graphics.Canvas(bitmap)
    val cx = width / 2f
    val cy = radius + 2f * density
    val shape = android.graphics.Path().apply {
        addCircle(cx, cy, radius, android.graphics.Path.Direction.CW)
        moveTo(cx - radius * 0.72f, cy + radius * 0.55f)
        lineTo(cx, height - 2f * density)
        lineTo(cx + radius * 0.72f, cy + radius * 0.55f)
        close()
    }
    val fill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = android.graphics.Paint.Style.FILL
    }
    canvas.drawPath(shape, fill)
    val ring = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = android.graphics.Color.WHITE
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 2f * density
    }
    canvas.drawPath(shape, ring)
    val hole = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = android.graphics.Color.WHITE
    }
    canvas.drawCircle(cx, cy, radius * 0.40f, hole)
    return android.graphics.drawable.BitmapDrawable(context.resources, bitmap)
}

private fun pillDrawable(context: Context, text: String): Drawable {
    val density = context.resources.displayMetrics.density
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#0B3D91")
        textSize = 13f * context.resources.displayMetrics.scaledDensity
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    val padH = 10f * density
    val padV = 6f * density
    val width = (paint.measureText(text) + padH * 2f).coerceAtLeast(20f)
    val metrics = paint.fontMetrics
    val height = ((metrics.descent - metrics.ascent) + padV * 2f).coerceAtLeast(20f)
    val bitmap = android.graphics.Bitmap.createBitmap(
        width.toInt(), height.toInt(), android.graphics.Bitmap.Config.ARGB_8888
    )
    val canvas = android.graphics.Canvas(bitmap)
    val radius = height / 2f
    val background = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
    }
    canvas.drawRoundRect(0f, 0f, width, height, radius, radius, background)
    val border = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#1565C0")
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 2f * density
    }
    canvas.drawRoundRect(0f, 0f, width, height, radius, radius, border)
    canvas.drawText(text, padH, padV - metrics.ascent, paint)
    return android.graphics.drawable.BitmapDrawable(context.resources, bitmap)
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
