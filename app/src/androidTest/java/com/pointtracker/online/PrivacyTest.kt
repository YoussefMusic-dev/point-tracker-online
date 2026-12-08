package com.pointtracker.online

import android.Manifest
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
        // Start from a clean phone: a Point B left by another test would put that place's name on
        // the sheet, and this test is about where he is standing.
        TestData.clear()
        Ui.ensureEnglish(compose)
        assertTrue("no GPS fix arrived on the emulator", Ui.waitForGps(compose))
        Thread.sleep(2500)

        // The same map area with sharing on, painted, so the pair can be compared.
        assertTrue(
            "the map did not paint with position sharing on",
            Shots.capturePaintedStrict("30-sharing-on")
        )

        // Turn sharing off, the way a person would: in Settings.
        Ui.openTab(compose, 2)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("share-position").fetchSemanticsNodes().isNotEmpty()
        }
        // The privacy switch sits below the fold on this screen, so scroll to it the way a person
        // would before tapping it.
        compose.onNodeWithTag("share-position").performScrollTo()
        compose.waitForIdle()
        Shots.capture("31-privacy-en")
        compose.onNodeWithTag("privacy-details").performScrollTo()
        compose.waitForIdle()
        Shots.capture("32-privacy-details-en")
        compose.onNodeWithTag("share-position").performClick()
        compose.waitForIdle()
        Ui.openTab(compose, 0)

        // The sheet says plainly that his position stays on the phone.
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("privacy-note").fetchSemanticsNodes().isNotEmpty()
        }
        // Coming back from Settings the map is drawn again from scratch, so give it the time a
        // person would give it before deciding the map is broken.
        Thread.sleep(3_000)

        // The map must still draw with sharing off: the tile server sees the area being looked at,
        // never his position, so nothing about the switch should starve the map.
        assertTrue(
            "the map did not paint with position sharing off",
            Shots.capturePaintedStrict("30-sharing-off")
        )

        // An answer that was already on its way when the switch went off must not land on the
        // sheet, so give it a moment to be dropped.
        Thread.sleep(2_000)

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

        // And nothing names the spot he is standing on, because nothing asked: the coordinates are
        // what the sheet has, with no place name beside them.
        assertTrue(
            "a place name for his own position appeared with sharing off",
            compose.onAllNodesWithTag("here-name").fetchSemanticsNodes().isEmpty()
        )

        // Turn it back on, so the setting is left as it was found.
        Ui.openTab(compose, 2)
        compose.onNodeWithTag("share-position").performScrollTo().performClick()
        compose.waitForIdle()
        Ui.openTab(compose, 0)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("privacy-note").fetchSemanticsNodes().isEmpty()
        }
    }

    /** The same disclosure in Arabic, because that is how he reads the app. */
    @Test
    fun theDisclosureIsInArabicToo() {
        Ui.ensureEnglish(compose)
        Ui.openTab(compose, 2)
        assertTrue(
            "the Arabic language chip was not found",
            Ui.clickAnyOf(compose, listOf("Arabic", "العربية"))
        )
        compose.waitForIdle()
        compose.onNodeWithTag("share-position").performScrollTo()
        compose.waitForIdle()
        Shots.capture("31-privacy-ar")
        compose.onNodeWithTag("privacy-details").performScrollTo()
        compose.waitForIdle()
        Shots.capture("32-privacy-details-ar")
        assertTrue(Ui.clickAnyOf(compose, listOf("English", "الإنجليزية")))
        compose.waitForIdle()
    }
}
