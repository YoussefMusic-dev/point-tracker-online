package com.pointtracker.online

import android.Manifest
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs only in the offline pass, with the emulator's network switched off: the map cannot load, the
 * app has to say so plainly, and the GPS plus the saved places must keep working.
 */
@RunWith(AndroidJUnit4::class)
class OfflineModeTest {

    @get:Rule(order = 0)
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun onlyInTheOfflinePass() {
        val offline = InstrumentationRegistry.getArguments().getString("offline")
        assumeTrue("this test runs only when the network is switched off", offline == "true")
        Ui.ensureEnglish(compose)
    }

    @Test
    fun saysTheMapCannotLoadAndKeepsTheDistance() {
        TestData.clear()
        TestData.seed()
        Ui.openTab(compose, 1)
        assertTrue(Ui.clickAnyOf(compose, listOf("Set as B")))
        Ui.openTab(compose, 0)

        val bannerShown = Ui.waitForAnyOf(
            compose,
            listOf(
                "No internet: the map will not load. Your position and saved places still work.",
                "The map could not load. Your position and saved places still work."
            ),
            60_000
        )
        assertTrue("the app did not say the map cannot load", bannerShown)

        assertTrue("no GPS fix arrived with the network off", Ui.waitForGps(compose))
        try {
            compose.waitUntil(30_000) {
                val text = Ui.textOfTag(compose, "distance-value")
                text.isNotBlank() && text != "--"
            }
        } catch (_: Throwable) {
        }
        val distance = Ui.textOfTag(compose, "distance-value")
        val pointA = Ui.textOfTag(compose, "point-a")
        println("offline pointA=" + pointA + " distance=" + distance)
        Shots.capture("08-map-offline")
        assertTrue("the distance stopped working without the map", distance.isNotBlank() && distance != "--")
    }
}
