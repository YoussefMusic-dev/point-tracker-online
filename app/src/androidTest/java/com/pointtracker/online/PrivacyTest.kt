package com.pointtracker.online

import android.Manifest
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.pointtracker.online.data.geocode.Nominatim
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * With position sharing off the app still works, and nothing about where he is standing reaches a
 * server. The count of real requests is what proves it: the app itself keeps that number.
 */
@RunWith(AndroidJUnit4::class)
class PrivacyTest {

    @get:Rule(order = 0)
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun withSharingOffNothingCarriesHisPosition() {
        Ui.ensureEnglish(compose)
        assertTrue("no GPS fix arrived on the emulator", Ui.waitForGps(compose))
        Thread.sleep(2500)

        // Turn sharing off, the way a person would: in Settings.
        Ui.openTab(compose, 2)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("share-position").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("share-position").performClick()
        compose.waitForIdle()
        Ui.openTab(compose, 0)

        // The sheet says plainly that his position stays on the phone.
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("privacy-note").fetchSemanticsNodes().isNotEmpty()
        }
        Shots.capture("30-sharing-off")

        // Tapping the GPS control normally asks the place server what this spot is called. With
        // sharing off it must not ask at all.
        val before = Nominatim.requestCount()
        compose.onNodeWithTag("recentre-gps").performClick()
        compose.waitForIdle()
        Thread.sleep(4000)
        assertEquals(
            "a request went out with position sharing off",
            before,
            Nominatim.requestCount()
        )

        // And the sheet names the spot by its coordinates, not by a name that came from a server.
        val headline = Ui.textOfTag(compose, "sheet-title")
        assertTrue("the sheet did not fall back to coordinates: '$headline'", headline.contains(","))

        // Turn it back on, so the setting is left as it was found.
        Ui.openTab(compose, 2)
        compose.onNodeWithTag("share-position").performClick()
        compose.waitForIdle()
        Ui.openTab(compose, 0)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("privacy-note").fetchSemanticsNodes().isEmpty()
        }
    }
}
