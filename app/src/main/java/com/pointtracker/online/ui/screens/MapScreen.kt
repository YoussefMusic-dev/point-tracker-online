package com.pointtracker.online.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pointtracker.online.core.Geo
import com.pointtracker.online.data.db.SavedPlace
import com.pointtracker.online.data.geocode.GeoResult
import com.pointtracker.online.data.geocode.HereState
import com.pointtracker.online.data.geocode.SearchState
import com.pointtracker.online.data.net.NetState
import com.pointtracker.online.data.route.RouteState
import com.pointtracker.online.data.share.ShareIntent
import com.pointtracker.online.ui.AppViewModel
import com.pointtracker.online.ui.TripEnd
import com.pointtracker.online.ui.UiState
import com.pointtracker.online.ui.components.MapHandle
import com.pointtracker.online.ui.components.OnlineMap
import com.pointtracker.online.ui.components.PlaceEditor
import com.pointtracker.online.ui.components.TextEntryDialog
import com.pointtracker.online.ui.ltr
import com.pointtracker.online.ui.tr

/**
 * The map screen: the search field sits at the top of the map itself, full width, and the map runs
 * underneath it. Share, the GPS control and directions float on the right; the bottom sheet names
 * the place the screen is about.
 */
@Composable
fun MapScreen(state: UiState, vm: AppViewModel, onRequestPermission: () -> Unit) {
    val handle = remember { MapHandle() }
    val context = LocalContext.current
    var recentreToken by remember { mutableStateOf(0) }
    var searchOpen by remember { mutableStateOf(false) }
    var directionsOpen by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var pickingStart by remember { mutableStateOf(false) }
    var editingPlace by remember { mutableStateOf<SavedPlace?>(null) }

    val pointA = state.pointA
    val pointACoords = pointA?.let { Pair(it.lat, it.lon) }
    val savedDestination = state.pointB?.placeId?.let { id -> state.places.firstOrNull { it.id == id } }
    val here = state.here as? HereState.Named
    // Read outside the click handlers: a string helper needs a composable context.
    val shareChooser = tr("Share this place", "شارك هذا المكان")
    val shareSubject = tr("Location", "موقع")

    Box(Modifier.fillMaxSize()) {
        OnlineMap(
            modifier = Modifier.fillMaxSize(),
            handle = handle,
            places = state.places,
            pointA = state.activeA,
            aChosen = state.aIsChosen,
            livePoint = pointACoords,
            pointB = state.pointB,
            route = (state.route as? RouteState.Ready)?.route?.points ?: emptyList(),
            routeLabel = (state.route as? RouteState.Ready)?.route?.let { route ->
                "\uD83D\uDEB6 " + route.minutes + if (state.arabic) " دقيقة" else " min"
            },
            initialLat = state.centreLat,
            initialLon = state.centreLon,
            initialZoom = state.zoom,
            recentreToken = recentreToken,
            onCentreChanged = { lat, lon, zoom -> vm.onCentreChanged(lat, lon, zoom) },
            onLongPress = { lat, lon ->
                if (pickingStart) {
                    vm.chooseStartPoint(lat, lon)
                    pickingStart = false
                } else {
                    vm.setPointB("", lat, lon)
                }
            },
            onTap = { lat, lon ->
                if (pickingStart) {
                    vm.chooseStartPoint(lat, lon)
                    pickingStart = false
                }
            }
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SearchBar(
                hint = when {
                    state.editingEnd == TripEnd.FROM -> tr("Search where the trip starts", "ابحث عن بداية الرحلة")
                    else -> tr("Search a place or street", "ابحث عن مكان أو شارع")
                },
                onClick = { searchOpen = true }
            )
            if (pickingStart) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEF6C00))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            tr(
                                "Tap the map where the trip starts",
                                "اضغط على الخريطة عند نقطة بداية الرحلة"
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { pickingStart = false }) {
                            Text(tr("Cancel", "إلغاء"), color = Color.White)
                        }
                    }
                }
            }
            MapStatus(state, onRetry = { vm.probeNow() })
        }

        Column(
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 10.dp).padding(top = 132.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MapButton(
                label = "",
                icon = Icons.Filled.Share,
                tag = "share",
                description = tr("Share this place", "شارك هذا المكان")
            ) {
                val target = shareTarget(state)
                if (target != null) {
                    ShareIntent.show(
                        context = context,
                        chooserTitle = shareChooser,
                        subject = target.first ?: shareSubject,
                        name = target.first,
                        lat = target.second,
                        lon = target.third
                    )
                }
            }
            MapButton(
                label = "",
                icon = Icons.Filled.Send,
                tag = "directions",
                description = tr("Directions from and to", "الاتجاهات من وإلى")
            ) { directionsOpen = true }
            MapButton(
                label = "",
                icon = Icons.Filled.LocationOn,
                tag = "recentre-gps",
                description = tr("Back to my position and name it", "عُد إلى موقعي واذكر اسمه")
            ) {
                recentreToken += 1
                vm.nameHere()
            }
        }

        Column(
            modifier = Modifier.align(Alignment.TopStart).padding(start = 10.dp).padding(top = 132.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MapButton(label = "+", tag = "zoom-in", description = tr("Zoom in", "تكبير"), size = 32.dp) {
                handle.zoomIn()
            }
            MapButton(label = "\u2212", tag = "zoom-out", description = tr("Zoom out", "تصغير"), size = 32.dp) {
                handle.zoomOut()
            }
        }

        Column(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!state.permissionGranted) {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            tr("Location permission is needed", "صلاحية الموقع مطلوبة"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            tr(
                                "Point A is your live position, so the app needs your location to work. Nothing leaves the phone.",
                                "النقطة أ هي موقعك الحالي، فالتطبيق محتاج صلاحية الموقع عشان يشتغل. بياناتك لا تُرسل لأي مكان."
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = onRequestPermission) { Text(tr("Allow location", "اسمح بالموقع")) }
                    }
                }
            }
            PlaceSheet(
                state = state,
                vm = vm,
                onSave = { showSaveDialog = true },
                onShare = {
                    val target = shareTarget(state)
                    if (target != null) {
                        ShareIntent.show(
                            context = context,
                            chooserTitle = shareChooser,
                            subject = target.first ?: shareSubject,
                            name = target.first,
                            lat = target.second,
                            lon = target.third
                        )
                    }
                },
                onEdit = savedDestination?.let { place -> { editingPlace = place } },
                onPickStart = { pickingStart = true }
            )
        }
    }

    if (searchOpen) {
        SearchOverlay(
            state = state,
            vm = vm,
            onClose = { searchOpen = false }
        )
    }

    if (directionsOpen) {
        DirectionsOverlay(
            state = state,
            vm = vm,
            onClose = { directionsOpen = false },
            onSearchFrom = {
                vm.setEditingEnd(TripEnd.FROM)
                directionsOpen = false
                searchOpen = true
            },
            onSearchTo = {
                vm.setEditingEnd(TripEnd.TO)
                directionsOpen = false
                searchOpen = true
            },
            onPickOnMap = {
                directionsOpen = false
                pickingStart = true
            }
        )
    }

    if (showSaveDialog) {
        TextEntryDialog(
            title = tr("Save this position", "احفظ هذا الموقع"),
            label = tr("Name this place", "اسم المكان"),
            confirmLabel = tr("Save", "حفظ"),
            onConfirm = { name ->
                if (name.isNotBlank()) vm.saveCurrentAsPlace(name.trim())
                showSaveDialog = false
            },
            onDismiss = { showSaveDialog = false }
        )
    }

    editingPlace?.let { place ->
        PlaceEditor(
            place = place,
            onSave = { updated ->
                vm.updatePlace(updated)
                editingPlace = null
            },
            onDelete = {
                vm.deletePlace(place)
                editingPlace = null
            },
            onClose = { editingPlace = null }
        )
    }
}

/** What the share sheet carries: the destination if there is one, else where he is. */
private fun shareTarget(state: UiState): Triple<String?, Double, Double>? {
    val b = state.pointB
    if (b != null) return Triple(b.name.takeIf { it.isNotBlank() }, b.lat, b.lon)
    val named = state.here as? HereState.Named
    if (named != null) return Triple(named.name, named.lat, named.lon)
    val a = state.pointA ?: return null
    return Triple(null, a.lat, a.lon)
}

@Composable
private fun SearchBar(hint: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("search-field").clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.Search,
                contentDescription = null,
                tint = com.pointtracker.online.ui.theme.InkSoft,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                hint,
                style = MaterialTheme.typography.bodyLarge,
                color = com.pointtracker.online.ui.theme.InkSoft,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MapButton(
    label: String,
    tag: String,
    description: String,
    icon: ImageVector? = null,
    size: androidx.compose.ui.unit.Dp = 40.dp,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = CircleShape,
        shadowElevation = 3.dp,
        modifier = Modifier.size(size)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag(tag)
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = description,
                    tint = com.pointtracker.online.ui.theme.InkSoft,
                    modifier = Modifier.size(21.dp)
                )
            } else {
                Text(
                    label,
                    fontSize = if (size < 36.dp) 15.sp else 17.sp,
                    modifier = Modifier.testTag(tag + "-label")
                )
            }
        }
    }
}

@Composable
private fun MapStatus(state: UiState, onRetry: () -> Unit) {
    val probe = state.probe
    when {
        state.net == NetState.OFFLINE -> StatusChip(
            text = tr(
                "No internet: the map will not load. Your position and saved places still work.",
                "لا يوجد اتصال بالإنترنت: الخريطة لن تُحمَّل. موقعك والأماكن المحفوظة تعمل."
            ),
            color = Color(0xFFD32F2F),
            action = tr("Retry", "إعادة المحاولة"),
            onAction = onRetry
        )
        probe == null && state.probing -> StatusChip(
            text = tr("Checking the map server\u2026", "جارٍ التحقق من خادم الخريطة\u2026"),
            color = Color(0xFF0B5FA5)
        )
        probe != null && !probe.ok -> StatusChip(
            text = tr(
                "The map could not load. Your position and saved places still work.",
                "تعذّر تحميل الخريطة. موقعك والأماكن المحفوظة تعمل."
            ),
            color = Color(0xFFE0A100),
            action = tr("Retry", "إعادة المحاولة"),
            onAction = onRetry
        )
        probe != null && probe.ok && probe.millis > 4000 -> StatusChip(
            text = tr(
                "Slow connection: the map took " + (probe.millis / 1000) + " s to answer.",
                "الاتصال بطيء: الخريطة استغرقت " + (probe.millis / 1000) + " ثانية للرد."
            ),
            color = Color(0xFFE0A100)
        )
    }
    val accuracy = state.pointA?.accuracyM ?: 0f
    if (state.accuracyWarnings && state.pointA != null && accuracy > 25f) {
        StatusChip(
            text = tr(
                "Weak GPS signal: accuracy is about " + Geo.formatAccuracy(accuracy) + ".",
                "إشارة الـGPS ضعيفة: الدقة حوالي " + Geo.formatAccuracy(accuracy) + "."
            ),
            color = Color(0xFFE0A100)
        )
    }
}

@Composable
private fun StatusChip(text: String, color: Color, action: String? = null, onAction: (() -> Unit)? = null) {
    Surface(
        color = color.copy(alpha = 0.94f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            if (action != null && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(action, color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** The bottom sheet. It always names something: the destination, or the place he is standing in. */
@Composable
private fun PlaceSheet(
    state: UiState,
    vm: AppViewModel,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onEdit: (() -> Unit)?,
    onPickStart: () -> Unit
) {
    val pointA = state.pointA
    val pointB = state.pointB
    val here = state.here
    val named = here as? HereState.Named
    val walking = state.route as? RouteState.Ready

    val headline = when {
        pointB != null && pointB.name.isNotBlank() -> pointB.name
        pointB != null -> sheetCoords(pointB.lat, pointB.lon)
        named != null -> named.name
        pointA != null -> sheetCoords(pointA.lat, pointA.lon)
        else -> tr("Waiting for a GPS fix", "في انتظار إشارة GPS")
    }
    val label = when {
        pointB != null -> tr("DESTINATION", "الوجهة")
        named != null -> tr("WHERE YOU ARE", "أين أنت")
        else -> tr("WHERE YOU ARE", "أين أنت")
    }

    // The sheet is a real draggable panel: it follows the finger and settles on the nearest of
    // three stops. Pulled down past the last stop only the handle is left and the map underneath
    // stays usable; pulled back up it returns.
    val density = LocalDensity.current
    var sheetHeightPx by remember { mutableStateOf(0f) }
    var offsetPx by remember { mutableStateOf(0f) }
    // While a finger is on the sheet it moves with the finger; the animation only settles it after
    // the finger lets go.
    var dragging by remember { mutableStateOf(false) }
    // Pulled fully down, only the handle bar is left on screen: the card slides down by its own
    // height minus that sliver, so the title goes away with the rest of it.
    val handlePx = with(density) { 20.dp.toPx() }
    val collapsedPx = (sheetHeightPx - handlePx).coerceAtLeast(0f)
    val halfPx = collapsedPx * 0.45f
    val stops = listOf(0f, halfPx, collapsedPx)
    com.pointtracker.online.ui.components.MapDebug.sheetCollapsedPx = collapsedPx
    val settled by animateFloatAsState(
        targetValue = offsetPx.coerceIn(0f, collapsedPx),
        animationSpec = androidx.compose.animation.core.tween(220),
        label = "sheet"
    )
    // Pulled all the way down the sheet keeps only its handle: the content is not composed at all,
    // so nothing of the sheet but the bar is left on the screen.
    val shown = if (dragging) offsetPx else settled
    com.pointtracker.online.ui.components.MapDebug.sheetOffsetPx = shown
    val atCollapsed = collapsedPx > 0f && shown >= collapsedPx - 1f

    Card(
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("place-sheet")
            .onSizeChanged { if (offsetPx == 0f) sheetHeightPx = it.height.toFloat() }
            .offset { IntOffset(0, if (atCollapsed) 0 else shown.roundToInt()) }
            .pointerInput(collapsedPx) {
                detectVerticalDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = {
                        dragging = false
                        offsetPx = stops.minBy { stop -> abs(stop - offsetPx) }
                    },
                    onDragCancel = {
                        dragging = false
                        offsetPx = stops.minBy { stop -> abs(stop - offsetPx) }
                    }
                ) { change, dragAmount ->
                    change.consume()
                    dragging = true
                    com.pointtracker.online.ui.components.MapDebug.sheetDrags += 1
                    com.pointtracker.online.ui.components.MapDebug.sheetDragPx += dragAmount
                    offsetPx = (offsetPx + dragAmount).coerceIn(0f, collapsedPx)
                }
            }
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Box(Modifier.fillMaxWidth().testTag("sheet-handle"), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .width(32.dp)
                        .height(4.dp)
                        .background(com.pointtracker.online.ui.theme.Hairline, CircleShape)
                )
            }
            if (!atCollapsed) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        headline,
                        style = rtlAware(MaterialTheme.typography.titleMedium),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("sheet-title")
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        if (state.distanceM != null) ltr(Geo.formatDistance(state.distanceM)) else "--",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("distance-value")
                    )
                    Text(
                        if (walking != null) tr("from A", "من أ")
                        else tr("straight line from A to B", "خط مستقيم من أ إلى ب"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (walking != null) {
                Text(
                    text = "\uD83D\uDEB6 " + ltr(Geo.formatDistance(walking.route.distanceM)) + "  \u00b7  " +
                        tr(
                            walking.route.minutes.toString() + " min",
                            walking.route.minutes.toString() + " دقيقة"
                        ) + "  \u00b7  " + tr("straight line ", "الخط المستقيم ") +
                        ltr(Geo.formatDistance(state.distanceM)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF1565C0),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("route-value")
                )
            } else {
                when (val route = state.route) {
                    is RouteState.Loading -> Text(
                        tr("Working out the walking route\u2026", "جارٍ حساب مسار المشي\u2026"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("route-loading")
                    )
                    is RouteState.Unavailable -> Text(
                        if (!state.sharePosition)
                            tr(
                                "Position sharing is off, so no walking route is asked for. This is the straight line.",
                                "مشاركة الموقع متوقفة، فالتطبيق لا يطلب مسار مشي. المعروض هو الخط المستقيم."
                            )
                        else
                            tr(
                                "No walking route right now (" + route.reason.take(60) +
                                    "), so this is the straight line.",
                                "لا يوجد مسار مشي الآن (" + route.reason.take(60) +
                                    ")، فالمعروض هو الخط المستقيم."
                            ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("route-note")
                    )
                    else -> {}
                }
            }

            if (named != null) {
                Text(
                    tr("You are near ", "أنت قريب من ") + named.name,
                    style = rtlAware(MaterialTheme.typography.labelSmall),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("here-name")
                )
            } else if (here is HereState.Naming) {
                Text(
                    tr("Naming where you are\u2026", "جارٍ معرفة اسم مكانك\u2026"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("here-name")
                )
            } else if (here is HereState.Failed && pointB == null) {
                Text(
                    tr(
                        "No name for this point right now, so the coordinates stand.",
                        "لا يوجد اسم لهذه النقطة الآن، فالإحداثيات هي المعروض."
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("here-name")
                )
            }

            if (!state.sharePosition) {
                Text(
                    tr(
                        "Your position stays on the phone: no place name is asked for, no search box, no route request.",
                        "موقعك يبقى على الهاتف: لا يُطلب اسم المكان، ولا يُرسل مربع بحث، ولا يُطلب مسار."
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("privacy-note")
                )
            }

            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(
                        tr("POINT A \u00b7 FROM", "النقطة أ \u00b7 من"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = when {
                            state.activeA != null -> sheetCoords(state.activeA!!.first, state.activeA!!.second)
                            else -> tr("Waiting for a GPS fix", "في انتظار إشارة GPS")
                        },
                        style = rtlAware(MaterialTheme.typography.bodySmall),
                        modifier = Modifier.testTag("point-a")
                    )
                    if (state.aIsChosen) {
                        Text(
                            if (state.startName.isNotBlank()) {
                                state.startName + tr(" — not where you are", " — وليست موقعك الحالي")
                            } else {
                                tr(
                                    "a point you picked, not where you are",
                                    "نقطة اخترتها أنت، وليست موقعك الحالي"
                                )
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFB26A00),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("a-chosen-note")
                        )
                    } else if (pointA != null) {
                        Text(
                            tr("accuracy ", "الدقة ") + Geo.formatAccuracy(pointA.accuracyM) +
                                if (state.location.frozen) tr("  \u00b7 frozen", "  \u00b7 مثبّت") else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        tr("POINT B \u00b7 TO", "النقطة ب \u00b7 إلى"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = when {
                            pointB == null -> tr("No destination yet", "لا توجد وجهة بعد")
                            pointB.name.isNotBlank() -> pointB.name
                            else -> sheetCoords(pointB.lat, pointB.lon)
                        },
                        style = rtlAware(MaterialTheme.typography.bodySmall),
                        modifier = Modifier.testTag("point-b")
                    )
                }
                if (state.bearingDeg != null) {
                    Canvas(modifier = Modifier.size(26.dp).rotate(arrowRotation(state))) {
                        val w = size.width
                        val h = size.height
                        val path = Path().apply {
                            moveTo(w / 2f, 0f)
                            lineTo(w * 0.85f, h)
                            lineTo(w / 2f, h * 0.78f)
                            lineTo(w * 0.15f, h)
                            close()
                        }
                        drawPath(path, Color(0xFF0B5FA5))
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onSave, modifier = Modifier.weight(1f), enabled = pointA != null) {
                    Text(tr("Save here", "احفظ هنا"), style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onShare,
                    modifier = Modifier.weight(1f).testTag("share-sheet")
                ) {
                    Text(tr("Share", "شارك"), style = MaterialTheme.typography.labelLarge)
                }
                if (onEdit != null) {
                    OutlinedButton(
                        onClick = onEdit,
                        modifier = Modifier.weight(1f).testTag("edit-place")
                    ) {
                        Text(tr("Edit", "تعديل"), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { vm.setPointBAtCentre() },
                    modifier = Modifier.weight(1f).testTag("set-b-centre")
                ) {
                    Text(
                        tr("Set B at map centre", "النقطة ب في وسط الخريطة"),
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center
                    )
                }
                if (state.aIsChosen) {
                    Button(onClick = { vm.useMyPositionAsStart() }, modifier = Modifier.weight(1f)) {
                        Text(
                            tr("Use my position", "استخدم موقعي"),
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("use-my-position")
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = { if (state.location.frozen) vm.unfreezePointA() else vm.freezePointA() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            if (state.location.frozen) tr("Unfreeze A", "ألغِ تثبيت أ") else tr("Freeze A", "ثبّت أ"),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
            if (pointB != null) {
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (!state.aIsChosen) {
                        OutlinedButton(onClick = onPickStart, modifier = Modifier.weight(1f)) {
                            Text(
                                tr("Pick a start on the map", "اختر بداية على الخريطة"),
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.testTag("pick-start")
                            )
                        }
                    }
                    TextButton(onClick = { vm.clearPointB() }) {
                        Text(
                            tr("Clear B", "امسح ب"),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
            Text(
                text = "\u00a9 OpenStreetMap contributors",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            }
        }
    }
}

@Composable
private fun SearchOverlay(state: UiState, vm: AppViewModel, onClose: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) {
        try {
            focus.requestFocus()
        } catch (_: Throwable) {
        }
    }
    Surface(
        modifier = Modifier.fillMaxSize().testTag("search-overlay"),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(Modifier.fillMaxSize().padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClose, modifier = Modifier.testTag("search-back")) {
                    Text("\u2190", fontSize = 20.sp)
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    placeholder = { Text(tr("Place or street name", "اسم مكان أو شارع")) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        // The keyboard goes away so the results have the whole screen.
                        focusManager.clearFocus()
                        vm.search(text)
                    }),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focus)
                        .testTag("search-input")
                )
                TextButton(
                    onClick = {
                        focusManager.clearFocus()
                        vm.search(text)
                    },
                    modifier = Modifier.testTag("search-submit")
                ) {
                    Text(tr("Search", "بحث"))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tr("Add the result as", "أضف النتيجة"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = { vm.setEditingEnd(TripEnd.TO) },
                    modifier = Modifier.testTag("end-to")
                ) {
                    Text(
                        tr("destination", "وجهة"),
                        fontWeight = if (state.editingEnd == TripEnd.TO) FontWeight.Bold else FontWeight.Normal
                    )
                }
                TextButton(
                    onClick = { vm.setEditingEnd(TripEnd.FROM) },
                    modifier = Modifier.testTag("end-from")
                ) {
                    Text(
                        tr("start", "بداية"),
                        fontWeight = if (state.editingEnd == TripEnd.FROM) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
            Text(
                tr(
                    "The search runs when you tap Search, not while you type: the map server does not allow search-as-you-type.",
                    "البحث يعمل عند الضغط على بحث وليس أثناء الكتابة: خادم الخرائط لا يسمح بالبحث أثناء الكتابة."
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            when (val search = state.search) {
                is SearchState.Idle -> Text(
                    tr("Type a place or a street name.", "اكتب اسم مكان أو شارع."),
                    style = MaterialTheme.typography.bodyMedium
                )
                is SearchState.Searching -> Text(
                    tr("Searching\u2026", "جارٍ البحث\u2026"),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("search-status")
                )
                is SearchState.Results -> {
                    if (search.items.isEmpty()) {
                        Text(
                            tr(
                                "Nothing found for \u201c" + search.query + "\u201d. Try another spelling or a nearby landmark.",
                                "لا نتائج عن \u201c" + search.query + "\u201d. جرّب كتابة أخرى أو معلمًا قريبًا."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.testTag("search-status")
                        )
                    } else {
                        if (search.fromCache) {
                            Text(
                                tr("From this phone, so nothing was sent.", "من هذا الهاتف، فلم يُرسل شيء."),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(search.items) { result ->
                                SearchResultRow(result) {
                                    if (state.editingEnd == TripEnd.FROM) vm.useResultAsStart(result)
                                    else vm.useResultAsDestination(result)
                                    onClose()
                                }
                            }
                        }
                    }
                }
                is SearchState.Failed -> Column {
                    Text(
                        tr(
                            "The search did not answer: " + search.message + ".",
                            "لم يستجب البحث: " + search.message + "."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("search-status")
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = { vm.search(search.query) }) {
                        Text(tr("Try again", "حاول مرة أخرى"))
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(result: GeoResult, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth().testTag("search-result").clickable { onClick() }
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                result.name,
                style = rtlAware(MaterialTheme.typography.bodyLarge),
                fontWeight = FontWeight.Medium
            )
            if (result.address.isNotBlank()) {
                Text(
                    result.address,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val where = listOfNotNull(
                result.city.takeIf { it.isNotBlank() },
                result.distanceM?.let { Geo.formatDistance(it) }
            ).joinToString(" \u00b7 ")
            if (where.isNotBlank()) {
                Text(
                    where,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                sheetCoords(result.lat, result.lon),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DirectionsOverlay(
    state: UiState,
    vm: AppViewModel,
    onClose: () -> Unit,
    onSearchFrom: () -> Unit,
    onSearchTo: () -> Unit,
    onPickOnMap: () -> Unit
) {
    val named = state.here as? HereState.Named
    var choosingStart by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxSize().testTag("directions-overlay"),
        color = Color(0x99000000)
    ) {
        Column(
            Modifier.fillMaxSize().padding(10.dp),
            verticalArrangement = Arrangement.Bottom
        ) {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            tr("Directions", "الاتجاهات"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onClose, modifier = Modifier.testTag("directions-close")) {
                            Text(tr("Close", "إغلاق"))
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("directions-from-row")
                            .clickable { choosingStart = !choosingStart }
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                tr("FROM", "من"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                when {
                                    state.aIsChosen && state.startName.isNotBlank() -> state.startName
                                    state.aIsChosen -> tr("A point you picked on the map", "نقطة اخترتها على الخريطة")
                                    named != null -> named.name
                                    else -> tr("My position", "موقعي")
                                },
                                style = rtlAware(MaterialTheme.typography.bodyLarge),
                                modifier = Modifier.testTag("directions-from")
                            )
                        }
                    }
                    if (choosingStart) {
                        Spacer(Modifier.height(4.dp))
                        StartChoice(
                            state = state,
                            onMyPosition = {
                                vm.useMyPositionAsStart()
                                choosingStart = false
                            },
                            onSavedPlace = { place ->
                                vm.usePlaceAsStart(place)
                                choosingStart = false
                            },
                            onSearch = {
                                choosingStart = false
                                onSearchFrom()
                            },
                            onPickOnMap = {
                                choosingStart = false
                                onPickOnMap()
                            }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth().clickable { onSearchTo() }
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                tr("TO", "إلى"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                state.pointB?.let { b ->
                                    if (b.name.isNotBlank()) b.name else sheetCoords(b.lat, b.lon)
                                } ?: tr("Search for a destination", "ابحث عن وجهة"),
                                style = rtlAware(MaterialTheme.typography.bodyLarge),
                                modifier = Modifier.testTag("directions-to")
                            )
                        }
                    }
                    if (state.aIsChosen) {
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                vm.useMyPositionAsStart()
                                onClose()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(tr("Use my position as the start", "استخدم موقعي كبداية"))
                        }
                    }
                }
            }
        }
    }
}

/**
 * A place name is often Latin even when the interface is Arabic. Without this the paragraph takes
 * its direction from the name itself and lines up on the wrong side of a right-to-left screen.
 */
private fun rtlAware(style: TextStyle): TextStyle = style.copy(textDirection = TextDirection.ContentOrRtl)

/** Five decimals is about a metre: enough to name a spot, short enough to stay on one line. */
private fun sheetCoords(lat: Double, lon: Double): String =
    ltr(String.format(java.util.Locale.US, "%.5f, %.5f", lat, lon))

/**
 * The four things the start of a trip can be: his position, a saved place, a place he searched for,
 * or a point he taps on the map.
 */
@Composable
private fun StartChoice(
    state: UiState,
    onMyPosition: () -> Unit,
    onSavedPlace: (SavedPlace) -> Unit,
    onSearch: () -> Unit,
    onPickOnMap: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 190.dp)
    ) {
        StartOption(
            text = tr("My position", "موقعي"),
            tag = "start-my-position",
            onClick = onMyPosition
        )
        StartOption(
            text = tr("Search for a place", "ابحث عن مكان"),
            tag = "start-search",
            onClick = onSearch
        )
        StartOption(
            text = tr("Pick a point on the map", "اختر نقطة على الخريطة"),
            tag = "start-map-pick",
            onClick = onPickOnMap
        )
        if (state.places.isNotEmpty()) {
            Text(
                tr("A saved place", "مكان محفوظ"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(state.places) { place ->
                    StartOption(
                        text = place.name,
                        tag = "start-place-" + place.id,
                        onClick = { onSavedPlace(place) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StartOption(text: String, tag: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp)
            .testTag(tag)
            .clickable { onClick() }
    ) {
        Text(
            text,
            style = rtlAware(MaterialTheme.typography.bodyMedium),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}

private fun arrowRotation(state: UiState): Float {
    val arrow = (state.bearingDeg ?: 0.0).toFloat()
    val heading = state.headingDeg
    return if (heading != null) ((arrow - heading) + 360f) % 360f else arrow
}
