package com.pointtracker.online

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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
                        NavigationBar {
                            NavigationBarItem(
                                selected = tab == 0,
                                onClick = { tab = 0 },
                                icon = { Text(if (tab == 0) "\u25cf" else "\u25cb") },
                                label = { Text(tr("Map", "الخريطة")) },
                                modifier = Modifier.testTag("tab-map")
                            )
                            NavigationBarItem(
                                selected = tab == 1,
                                onClick = { tab = 1 },
                                icon = { Text(if (tab == 1) "\u25cf" else "\u25cb") },
                                label = { Text(tr("Places", "الأماكن")) },
                                modifier = Modifier.testTag("tab-places")
                            )
                            NavigationBarItem(
                                selected = tab == 2,
                                onClick = { tab = 2 },
                                icon = { Text(if (tab == 2) "\u25cf" else "\u25cb") },
                                label = { Text(tr("Settings", "الإعدادات")) },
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

/** Kept so a future screen can read the app-wide type scale without a theme lookup. */
@Composable
fun appTypeScale() = MaterialTheme.typography
