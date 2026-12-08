package com.pointtracker.online.ui.components

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

/** Lets the screen move the real map and read where it is pointing. */
class MapHandle {
    var mapView: MapView? = null
    var onCentreChanged: ((Double, Double, Double) -> Unit)? = null
    var onLongPress: ((Double, Double) -> Unit)? = null
    var onTap: ((Double, Double) -> Unit)? = null

    fun centre(): Pair<Double, Double>? {
        val position = mapView?.cameraPosition ?: return null
        return Pair(position.target.latitude, position.target.longitude)
    }

    fun zoomLevel(): Double = mapView?.cameraPosition?.zoom ?: 15.0

    fun moveTo(lat: Double, lon: Double) {
        val map = mapView ?: return
        map.cameraPosition = CameraPosition.Builder()
            .target(LatLng(lat, lon))
            .zoom(map.cameraPosition?.zoom ?: 15.0)
            .build()
    }

    fun zoomIn() {
        mapView?.animateCamera(CameraUpdateFactory.zoomIn(), 220)
    }

    fun zoomOut() {
        mapView?.animateCamera(CameraUpdateFactory.zoomOut(), 220)
    }
}

/**
 * The online map. The tiles are OpenStreetMap data served as vector tiles by OpenFreeMap's free
 * public instance, drawn with this app's own style file, so the look is ours and nothing is
 * downloaded ahead of time.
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

    val lifecycleOwner = LocalLifecycleOwner.current

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            MapLibre.getInstance(ctx)
            MapView(ctx).apply {
                onCreate(null)
                onStart()
                onResume()
                getMapAsync { map ->
                    map.cameraPosition = CameraPosition.Builder()
                        .target(LatLng(initialLat, initialLon))
                        .zoom(initialZoom)
                        .build()
                    map.setStyle(Style.Builder().fromUri("asset://map_style.json")) {
                        drawOverlays(ctx, map, places, pointA, pointB, route, routeLabel, aChosen, livePoint)
                    }
                    map.addOnCameraIdleListener {
                        val position = map.cameraPosition
                        handle.onCentreChanged?.invoke(
                            position.target.latitude,
                            position.target.longitude,
                            position.zoom
                        )
                    }
                    map.addOnMapClickListener { point ->
                        handle.onTap?.invoke(point.latitude, point.longitude)
                        false
                    }
                    map.addOnMapLongClickListener { point ->
                        handle.onLongPress?.invoke(point.latitude, point.longitude)
                        true
                    }
                }
                handle.mapView = this
            }
        },
        update = { view ->
            val map = view.map ?: return@AndroidView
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
    map: org.maplibre.android.maps.MapLibreMap,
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
            .addAll(route.map { LatLng(it.first, it.second) })
            .color(android.graphics.Color.parseColor("#1A73E8"))
            .width(7f)
        map.addPolyline(line)

        if (!routeLabel.isNullOrBlank()) {
            val middle = route[route.size / 2]
            val pill = MarkerOptions()
                .position(LatLng(middle.first, middle.second))
                .icon(icons.fromDrawable(pillDrawable(context, routeLabel)))
            map.addMarker(pill)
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
                .icon(icons.fromDrawable(dot(context, android.graphics.Color.parseColor("#9334E6"), 16)))
        )
    }

    // Where he actually is, always, even when Point A is a point he picked himself.
    if (aChosen && livePoint != null) {
        map.addMarker(
            MarkerOptions()
                .position(LatLng(livePoint.first, livePoint.second))
                .icon(icons.fromDrawable(dot(context, android.graphics.Color.parseColor("#1A73E8"), 18)))
        )
    }

    // The destination: the red teardrop pin everyone reads as "the place I am going to".
    if (pointB != null) {
        map.addMarker(
            MarkerOptions()
                .position(LatLng(pointB.lat, pointB.lon))
                .icon(icons.fromDrawable(pin(context, android.graphics.Color.parseColor("#EA4335"), 30)))
        )
    }

    if (pointA != null) {
        val chosen = aChosen
        map.addMarker(
            MarkerOptions()
                .position(LatLng(pointA.first, pointA.second))
                .icon(
                    if (chosen) icons.fromDrawable(pin(context, android.graphics.Color.parseColor("#F9AB00"), 30))
                    else icons.fromDrawable(dot(context, android.graphics.Color.parseColor("#188038"), 24))
                )
        )
    }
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
        color = android.graphics.Color.parseColor("#3C4043")
        textSize = 12f * context.resources.displayMetrics.scaledDensity
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    val padH = 9f * density
    val padV = 5f * density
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
        color = android.graphics.Color.parseColor("#DADCE0")
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 1.5f * density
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
