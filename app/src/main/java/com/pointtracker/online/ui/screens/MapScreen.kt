package com.pointtracker.online.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pointtracker.online.core.Geo
import com.pointtracker.online.data.net.NetState
import com.pointtracker.online.ui.AppViewModel
import com.pointtracker.online.ui.UiState
import com.pointtracker.online.ui.components.MapHandle
import com.pointtracker.online.ui.components.OnlineMap
import com.pointtracker.online.ui.components.TextEntryDialog
import com.pointtracker.online.ui.ltr
import com.pointtracker.online.ui.tr

@Composable
fun MapScreen(state: UiState, vm: AppViewModel, onRequestPermission: () -> Unit) {
    val handle = remember { MapHandle() }
    var recentreToken by remember { mutableStateOf(0) }
    var showSaveDialog by remember { mutableStateOf(false) }
    val pointA = state.pointA
    val pointACoords = pointA?.let { Pair(it.lat, it.lon) }

    Box(Modifier.fillMaxSize()) {
        OnlineMap(
            modifier = Modifier.fillMaxSize(),
            handle = handle,
            places = state.places,
            pointA = pointACoords,
            pointB = state.pointB,
            initialLat = state.centreLat,
            initialLon = state.centreLon,
            initialZoom = state.zoom,
            recentreToken = recentreToken,
            onCentreChanged = { lat, lon, zoom -> vm.onCentreChanged(lat, lon, zoom) },
            onLongPress = { lat, lon -> vm.setPointB("", lat, lon) }
        )

        Column(
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MapStatus(state, onRetry = { vm.probeNow() })
        }

        Text(
            text = "\u00a9 OpenStreetMap contributors",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 6.dp, bottom = 4.dp)
                .background(Color(0xB3000000), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )

        Column(
            modifier = Modifier.align(Alignment.CenterEnd).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MapButton("+") { handle.zoomIn() }
            MapButton("\u2212") { handle.zoomOut() }
            MapButton("\u25ce") { recentreToken += 1 }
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
            PointCard(
                state = state,
                vm = vm,
                onSave = { showSaveDialog = true },
                onRecentre = { recentreToken += 1 }
            )
        }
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

@Composable
private fun MapButton(label: String, onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        shape = CircleShape,
        shadowElevation = 2.dp,
        modifier = Modifier.size(40.dp)
    ) {
        TextButton(onClick = onClick, modifier = Modifier.fillMaxSize()) {
            Text(label, fontSize = 18.sp)
        }
    }
}

@Composable
private fun PointCard(state: UiState, vm: AppViewModel, onSave: () -> Unit, onRecentre: () -> Unit) {
    val pointA = state.pointA
    val pointB = state.pointB
    val arabic = state.arabic
    val arrow = (state.bearingDeg ?: 0.0).toFloat()
    val heading = state.headingDeg
    val rotation = if (heading != null) ((arrow - heading) + 360f) % 360f else arrow

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        tr("POINT A \u2014 CURRENT LOCATION", "النقطة أ \u2014 موقعك الحالي"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (pointA != null) ltr(Geo.formatLatLon(pointA.lat, pointA.lon))
                        else tr("Waiting for a GPS fix", "في انتظار إشارة GPS"),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("point-a")
                    )
                    if (pointA != null) {
                        Text(
                            tr("accuracy ", "الدقة ") + Geo.formatAccuracy(pointA.accuracyM) +
                                if (state.location.frozen) tr("  \u00b7 frozen", "  \u00b7 مثبّت") else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(modifier = Modifier.size(34.dp).rotate(rotation)) {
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
                    if (state.bearingDeg != null) {
                        Text(
                            ltr(Geo.formatDistance(state.distanceM)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Text(
                tr("POINT B \u2014 DESTINATION", "النقطة ب \u2014 الوجهة"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = when {
                    pointB == null -> tr("No destination chosen yet", "لم تحدد وجهة بعد")
                    pointB.name.isNotBlank() -> pointB.name + "  " + ltr(Geo.formatLatLon(pointB.lat, pointB.lon))
                    else -> ltr(Geo.formatLatLon(pointB.lat, pointB.lon))
                },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("point-b")
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = ltr(Geo.formatDistance(state.distanceM)),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("distance-value")
            )
            Text(
                tr("straight line from A to B", "خط مستقيم من أ إلى ب"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (state.bearingDeg != null) {
                Text(
                    tr("direction ", "الاتجاه ") + bearingLabel(state.bearingDeg, arabic) + "  " + arrowLabel(state.bearingDeg),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (state.accuracyWarnings && pointA != null && state.distanceM != null &&
                pointA.accuracyM > 5f && state.distanceM < pointA.accuracyM
            ) {
                Spacer(Modifier.height(4.dp))
                Text(
                    tr(
                        "The GPS accuracy is wider than the distance, so the separation between these two points is not reliable right now.",
                        "دقة إشارة الـGPS أكبر من المسافة نفسها، فالفارق بين النقطتين غير موثوق حاليًا."
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onSave, modifier = Modifier.weight(1f), enabled = pointA != null) {
                    Text(tr("Save my position", "احفظ موقعي"), style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(onClick = { vm.setPointBAtCentre() }, modifier = Modifier.weight(1f)) {
                    Text(
                        tr("Set B at map centre", "النقطة ب في وسط الخريطة"),
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { if (state.location.frozen) vm.unfreezePointA() else vm.freezePointA() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        if (state.location.frozen) tr("Unfreeze A", "ألغِ تثبيت أ") else tr("Freeze A", "ثبّت أ"),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                OutlinedButton(onClick = onRecentre, modifier = Modifier.weight(1f)) {
                    Text(tr("Centre on me", "تمركز عليّ"), style = MaterialTheme.typography.labelLarge)
                }
                if (pointB != null) {
                    TextButton(onClick = { vm.clearPointB() }, modifier = Modifier.width(70.dp)) {
                        Text(tr("Clear B", "امسح ب"), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

private fun arrowLabel(bearing: Double?): String {
    if (bearing == null) return "--"
    return String.format(java.util.Locale.US, "%.0f\u00b0", bearing)
}

private fun bearingLabel(bearing: Double?, arabic: Boolean): String {
    if (bearing == null) return "--"
    val names = if (arabic) {
        arrayOf("شمال", "شمال شرق", "شرق", "جنوب شرق", "جنوب", "جنوب غرب", "غرب", "شمال غرب")
    } else {
        arrayOf("north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west")
    }
    val index = (((bearing + 22.5) % 360.0) / 45.0).toInt().coerceIn(0, 7)
    return names[index]
}
