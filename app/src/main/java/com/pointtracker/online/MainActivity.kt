package com.pointtracker.online

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.pointtracker.online.ui.AppViewModel
import com.pointtracker.online.ui.screens.MapScreen
import com.pointtracker.online.ui.screens.PlacesScreen
import com.pointtracker.online.ui.screens.SettingsScreen
import com.pointtracker.online.ui.theme.PointTrackerTheme
import com.pointtracker.online.ui.tr

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result.values.any { it }) vm.startTracking() else vm.onPermissionDenied()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val state by vm.state.collectAsState()
            val dark = when (state.theme) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            PointTrackerTheme(darkTheme = dark, arabic = state.arabic) {
                var tab by remember { mutableStateOf(0) }
                Scaffold(
                    bottomBar = {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            modifier = Modifier.height(62.dp)
                        ) {
                            NavigationBarItem(
                                selected = tab == 0,
                                onClick = { tab = 0 },
                                icon = { TabIcon(0, tab == 0) },
                                label = { TabLabel(tr("Map", "الخريطة")) },
                                colors = tabColours(),
                                modifier = Modifier.testTag("tab-map")
                            )
                            NavigationBarItem(
                                selected = tab == 1,
                                onClick = { tab = 1 },
                                icon = { TabIcon(1, tab == 1) },
                                label = { TabLabel(tr("Places", "الأماكن")) },
                                colors = tabColours(),
                                modifier = Modifier.testTag("tab-places")
                            )
                            NavigationBarItem(
                                selected = tab == 2,
                                onClick = { tab = 2 },
                                icon = { TabIcon(2, tab == 2) },
                                label = { TabLabel(tr("Settings", "الإعدادات")) },
                                colors = tabColours(),
                                modifier = Modifier.testTag("tab-settings")
                            )
                        }
                    }
                ) { padding ->
                    Box(Modifier.padding(padding)) {
                        when (tab) {
                            0 -> MapScreen(state, vm, onRequestPermission = { requestLocation() })
                            1 -> PlacesScreen(state, vm)
                            else -> SettingsScreen(state, vm)
                        }
                    }
                }
            }
        }
        startWhenPermitted()
    }

    override fun onResume() {
        super.onResume()
        if (hasLocationPermission()) vm.startTracking()
    }

    override fun onPause() {
        super.onPause()
        vm.persistCentre()
    }

    private fun requestLocation() {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    private fun startWhenPermitted() {
        if (hasLocationPermission()) vm.startTracking() else requestLocation()
    }
}

@Composable
private fun TabLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall, maxLines = 1)
}

@Composable
private fun tabColours() = NavigationBarItemDefaults.colors(
    selectedIconColor = MaterialTheme.colorScheme.primary,
    selectedTextColor = MaterialTheme.colorScheme.primary,
    unselectedIconColor = com.pointtracker.online.ui.theme.InkSoft,
    unselectedTextColor = com.pointtracker.online.ui.theme.InkSoft,
    indicatorColor = Color.Transparent
)

/**
 * The three tab glyphs, drawn here with plain shapes so the app carries no one else's icon artwork:
 * a folded map, a map pin and a settings gear.
 */
@Composable
private fun TabIcon(kind: Int, selected: Boolean) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else com.pointtracker.online.ui.theme.InkSoft
    Canvas(Modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val hair = w * 0.085f
        val stroke = Stroke(width = hair, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (kind) {
            0 -> {
                val outline = Path().apply {
                    moveTo(w * 0.12f, h * 0.22f)
                    lineTo(w * 0.38f, h * 0.12f)
                    lineTo(w * 0.62f, h * 0.22f)
                    lineTo(w * 0.88f, h * 0.12f)
                    lineTo(w * 0.88f, h * 0.78f)
                    lineTo(w * 0.62f, h * 0.88f)
                    lineTo(w * 0.38f, h * 0.78f)
                    lineTo(w * 0.12f, h * 0.88f)
                    close()
                }
                drawPath(outline, tint, style = stroke)
                drawLine(tint, Offset(w * 0.38f, h * 0.12f), Offset(w * 0.38f, h * 0.78f), strokeWidth = hair)
                drawLine(tint, Offset(w * 0.62f, h * 0.22f), Offset(w * 0.62f, h * 0.88f), strokeWidth = hair)
            }
            1 -> {
                val pin = Path().apply {
                    moveTo(w * 0.5f, h * 0.92f)
                    cubicTo(w * 0.18f, h * 0.60f, w * 0.16f, h * 0.10f, w * 0.5f, h * 0.10f)
                    cubicTo(w * 0.84f, h * 0.10f, w * 0.82f, h * 0.60f, w * 0.5f, h * 0.92f)
                    close()
                }
                drawPath(pin, tint, style = if (selected) Fill else stroke)
                drawCircle(
                    color = if (selected) Color.White else tint,
                    radius = w * 0.10f,
                    center = Offset(w * 0.5f, h * 0.38f),
                    style = if (selected) Fill else stroke
                )
            }
            else -> {
                for (i in 0 until 8) {
                    val angle = Math.toRadians((i * 45).toDouble())
                    val inner = w * 0.28f
                    val outer = w * 0.44f
                    drawLine(
                        tint,
                        Offset(w / 2 + (inner * Math.cos(angle)).toFloat(), h / 2 + (inner * Math.sin(angle)).toFloat()),
                        Offset(w / 2 + (outer * Math.cos(angle)).toFloat(), h / 2 + (outer * Math.sin(angle)).toFloat()),
                        strokeWidth = hair * 1.2f,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(tint, radius = w * 0.26f, center = Offset(w / 2, h / 2), style = stroke)
            }
        }
    }
}

/** Kept so a future screen can read the app-wide type scale without a theme lookup. */
@Composable
fun appTypeScale() = MaterialTheme.typography
