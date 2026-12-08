package com.pointtracker.online.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.pointtracker.online.data.db.SavedPlace
import com.pointtracker.online.ui.PointB
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.IconFactory
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.PolylineOptions
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import kotlin.math.abs
import kotlin.math.log2

/**
 * What the map is actually doing right now. A device test can then tell a dead gesture from a dead
 * repaint instead of guessing from pixels.
 */
object MapDebug {
    @Volatile var zoom: Double = 0.0
    @Volatile var styleLoaded: Boolean = false
    @Volatile var longPresses: Int = 0
    @Volatile var pinchEvents: Int = 0
    @Volatile var pinchMoves: Int = 0
    @Volatile var sheetDrags: Int = 0
    @Volatile var sheetDragPx: Float = 0f
    @Volatile var sheetCollapsedPx: Float = 0f
    @Volatile var sheetOffsetPx: Float = 0f
}

/** Lets the screen move the real map and read where it is pointing. */
class MapHandle {
    var mapView: MapView? = null
    var map: MapLibreMap? = null
    var onCentreChanged: ((Double, Double, Double) -> Unit)? = null
    var onLongPress: ((Double, Double) -> Unit)? = null
    var onTap: ((Double, Double) -> Unit)? = null

    fun centre(): Pair<Double, Double>? {
        val target = map?.cameraPosition?.target ?: return null
        return Pair(target.latitude, target.longitude)
    }

    fun zoomLevel(): Double = map?.cameraPosition?.zoom ?: 15.0

    fun moveTo(lat: Double, lon: Double) {
        val map = map ?: return
        map.cameraPosition = CameraPosition.Builder()
            .target(LatLng(lat, lon))
            .zoom(map.cameraPosition?.zoom ?: 15.0)
            .build()
    }

    fun zoomIn() {
        map?.animateCamera(CameraUpdateFactory.zoomIn(), 220)
    }

    fun zoomOut() {
        map?.animateCamera(CameraUpdateFactory.zoomOut(), 220)
    }
}

/**
 * The online map. The tiles are OpenStreetMap data served as vector tiles by OpenFreeMap's free
 * public instance and drawn with this app's own style file, so the look is ours, nothing is
 * downloaded ahead of time, and there is no account, key or card anywhere in the path.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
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

    val lifecycleOwner = LocalLifecycleOwner.current

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            MapLibre.getInstance(ctx)
            MapView(ctx).apply {
                onCreate(null as android.os.Bundle?)
                onStart()
                onResume()
                getMapAsync { map ->
                    handle.map = map
                    map.cameraPosition = CameraPosition.Builder()
                        .target(LatLng(initialLat, initialLon))
                        .zoom(initialZoom)
                        .build()
                    map.uiSettings.isZoomGesturesEnabled = true
                    map.uiSettings.isDoubleTapGesturesEnabled = true
                    map.uiSettings.isScrollGesturesEnabled = true
                    map.setStyle(Style.Builder().fromUri("asset://map_style.json")) {
                        MapDebug.styleLoaded = true
                        MapDebug.zoom = map.cameraPosition.zoom
                        drawOverlays(ctx, map, places, pointA, pointB, route, routeLabel, aChosen, livePoint)
                    }
                    map.addOnCameraIdleListener {
                        val position = map.cameraPosition
                        MapDebug.zoom = position.zoom
                        val target = position.target
                        if (target != null) {
                            handle.onCentreChanged?.invoke(target.latitude, target.longitude, position.zoom)
                        }
                    }
                    map.addOnMapClickListener { point ->
                        if (point != null) handle.onTap?.invoke(point.latitude, point.longitude)
                        false
                    }
                    map.addOnMapLongClickListener { point ->
                        if (point != null) {
                            MapDebug.longPresses += 1
                            handle.onLongPress?.invoke(point.latitude, point.longitude)
                        }
                        true
                    }
                }
                setOnTouchListener { _, event -> handle.pinchToZoom(event) }
                handle.mapView = this
            }
        },
        update = { view ->
            val map = handle.map ?: return@AndroidView
            if (map.style == null) return@AndroidView
            drawOverlays(view.context, map, places, pointA, pointB, route, routeLabel, aChosen, livePoint)
        }
    )

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val view = handle.mapView ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_START -> view.onStart()
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                Lifecycle.Event.ON_STOP -> view.onStop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            handle.mapView?.onPause()
            handle.mapView?.onStop()
            handle.mapView?.onDestroy()
            handle.mapView = null
            handle.map = null
        }
    }

    LaunchedEffect(recentreToken) {
        if (recentreToken > 0 && pointA != null) {
            handle.moveTo(pointA.first, pointA.second)
        }
    }
}

private fun drawOverlays(
    context: Context,
    map: MapLibreMap,
    places: List<SavedPlace>,
    pointA: Pair<Double, Double>?,
    pointB: PointB?,
    route: List<Pair<Double, Double>>,
    routeLabel: String?,
    aChosen: Boolean,
    livePoint: Pair<Double, Double>?
) {
    map.clear()
    val icons = IconFactory.getInstance(context)

    // The walking route: a solid blue line along the streets, the way a person reads a walking
    // route at a glance. Drawn first so the two points sit on top of it.
    if (route.size >= 2) {
        val line = PolylineOptions()
            .color(android.graphics.Color.parseColor("#1A73E8"))
            .width(7f)
        for (step in route) line.add(LatLng(step.first, step.second))
        map.addPolyline(line)

        if (!routeLabel.isNullOrBlank()) {
            val middle = route[route.size / 2]
            map.addMarker(
                MarkerOptions()
                    .position(LatLng(middle.first, middle.second))
                    .icon(icons.fromBitmap(pillBitmap(context, routeLabel)))
            )
        }
    }

    // The straight line from A to B, thinner and lighter so it never reads as the walking route.
    if (pointA != null && pointB != null) {
        map.addPolyline(
            PolylineOptions()
                .add(LatLng(pointA.first, pointA.second))
                .add(LatLng(pointB.lat, pointB.lon))
                .color(android.graphics.Color.parseColor("#8AB4F8"))
                .width(4f)
        )
    }

    for (place in places) {
        map.addMarker(
            MarkerOptions()
                .position(LatLng(place.lat, place.lon))
                .icon(icons.fromBitmap(dotBitmap(context, android.graphics.Color.parseColor("#9334E6"), 16)))
        )
    }

    // Where he actually is, always, even when Point A is a point he picked himself.
    if (aChosen && livePoint != null) {
        map.addMarker(
            MarkerOptions()
                .position(LatLng(livePoint.first, livePoint.second))
                .icon(icons.fromBitmap(dotBitmap(context, android.graphics.Color.parseColor("#1A73E8"), 18)))
        )
    }

    // The destination: the red teardrop pin everyone reads as "the place I am going to".
    if (pointB != null) {
        map.addMarker(
            MarkerOptions()
                .position(LatLng(pointB.lat, pointB.lon))
                .icon(icons.fromBitmap(pinBitmap(context, android.graphics.Color.parseColor("#EA4335"), 30)))
        )
    }

    if (pointA != null) {
        map.addMarker(
            MarkerOptions()
                .position(LatLng(pointA.first, pointA.second))
                .icon(
                    if (aChosen) icons.fromBitmap(pinBitmap(context, android.graphics.Color.parseColor("#F9AB00"), 30))
                    else icons.fromBitmap(dotBitmap(context, android.graphics.Color.parseColor("#188038"), 24))
                )
        )
    }
}

/** How far apart the first two fingers are, in pixels. */
/**
 * Two-finger zoom, handled on the map view itself. The map library's own scale detector never
 * fires in this setup, and Compose's interop filter never saw the second finger, but the view does
 * receive every touch, so the zoom is worked out here from the distance between the fingers.
 */
private var lastSpan = 0f

private fun MapHandle.pinchToZoom(event: MotionEvent): Boolean {
    MapDebug.pinchEvents += 1
    when (event.actionMasked) {
        MotionEvent.ACTION_POINTER_DOWN -> {
            lastSpan = spanOf(event)
            return true
        }
        MotionEvent.ACTION_POINTER_UP -> {
            lastSpan = spanOf(event)
            return event.pointerCount > 2
        }
        MotionEvent.ACTION_MOVE -> {
            if (event.pointerCount < 2) return false
            val span = spanOf(event)
            val map = map
            if (map != null && lastSpan > 1f && span > 1f) {
                val steps = log2(span / lastSpan)
                if (abs(steps) > 0.005) {
                    // The pinch centre is the point the person is pinching around.
                    val focus = android.graphics.Point(
                        ((event.getX(0) + event.getX(1)) / 2f).toInt(),
                        ((event.getY(0) + event.getY(1)) / 2f).toInt()
                    )
                    map.moveCamera(CameraUpdateFactory.zoomBy(steps.toDouble(), focus))
                    MapDebug.zoom = map.cameraPosition.zoom
                    MapDebug.pinchMoves += 1
                }
            }
            lastSpan = span
            return true
        }
        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
            lastSpan = 0f
            return false
        }
        else -> return false
    }
}

private fun spanOf(event: MotionEvent): Float {
    if (event.pointerCount < 2) return 0f
    val dx = event.getX(0) - event.getX(1)
    val dy = event.getY(0) - event.getY(1)
    return kotlin.math.sqrt(dx * dx + dy * dy)
}

/** A teardrop map pin: round head with a white ring, point at the bottom on the place itself. */
private fun pinBitmap(context: Context, color: Int, sizeDp: Int): Bitmap {
    val density = context.resources.displayMetrics.density
    val radius = sizeDp * density / 2f
    val width = radius * 2f + 4f * density
    val height = radius * 2f + radius * 1.7f + 4f * density
    val bitmap = Bitmap.createBitmap(
        width.toInt().coerceAtLeast(1), height.toInt().coerceAtLeast(1),
        Bitmap.Config.ARGB_8888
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
    return bitmap
}

private fun pillBitmap(context: Context, text: String): Bitmap {
    val density = context.resources.displayMetrics.density
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#3C4043")
        textSize = 12f * context.resources.displayMetrics.scaledDensity
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    val padH = 9f * density
    val padV = 5f * density
    val width = (paint.measureText(text) + padH * 2f).coerceAtLeast(20f)
    val metrics = paint.fontMetrics
    val height = ((metrics.descent - metrics.ascent) + padV * 2f).coerceAtLeast(20f)
    val bitmap = Bitmap.createBitmap(width.toInt(), height.toInt(), Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val radius = height / 2f
    val background = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
    }
    canvas.drawRoundRect(0f, 0f, width, height, radius, radius, background)
    val border = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#DADCE0")
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 1.5f * density
    }
    canvas.drawRoundRect(0f, 0f, width, height, radius, radius, border)
    canvas.drawText(text, padH, padV - metrics.ascent, paint)
    return bitmap
}

private fun dotBitmap(context: Context, color: Int, sizeDp: Int): Bitmap {
    val density = context.resources.displayMetrics.density
    val size = (sizeDp * density).toInt().coerceAtLeast(8)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val centre = size / 2f
    val white = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = android.graphics.Color.WHITE
    }
    canvas.drawCircle(centre, centre, centre, white)
    val fill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
    }
    canvas.drawCircle(centre, centre, centre - 2f * density, fill)
    return bitmap
}
