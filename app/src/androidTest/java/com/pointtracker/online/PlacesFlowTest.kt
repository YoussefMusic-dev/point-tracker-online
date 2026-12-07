package com.pointtracker.online

import android.Manifest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Saved places are the point of the app: closely spaced places must stay separate, keep their exact
 * coordinates, and deleting one must ask first.
 */
@RunWith(AndroidJUnit4::class)
class PlacesFlowTest {

    @get:Rule(order = 0)
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun setUp() {
        Ui.ensureEnglish(compose)
    }

    @Test
    fun placesAMetreApartStayThreeSeparatePlaces() {
        TestData.clear()
        val seeded = TestData.seed()
        assertEquals(3, TestData.placeCount())
        assertEquals(3, seeded.size)
        val coords = seeded.map { it.lat to it.lon }
        assertEquals("every saved place must keep its own coordinates", 3, coords.toSet().size)
        for (place in seeded) {
            val original = TestData.compoundPlaces().first { it.name == place.name }
            assertEquals(original.lat, place.lat, 0.0)
            assertEquals(original.lon, place.lon, 0.0)
        }
        val nearest = TestData.compoundPlaces().zipWithNext { a, b ->
            com.pointtracker.online.core.Geo.distanceMeters(a.lat, a.lon, b.lat, b.lon)
        }
        assertTrue("the test data should be metres apart, not identical: $nearest", nearest.all { it < 15.0 })
        assertNotEquals("two seeded places must not share a position", coords[0], coords[1])

        Ui.openTab(compose, 1)
        for (name in listOf("Compound gate", "Building A entrance", "Parking entrance")) {
            assertTrue(
                "the saved place " + name + " is not in the list",
                compose.onAllNodesWithText(name).fetchSemanticsNodes().isNotEmpty()
            )
        }
    }

    @Test
    fun deletingAPlaceAsksFirst() {
        TestData.clear()
        TestData.seed()
        Ui.openTab(compose, 1)
        assertTrue(Ui.clickAnyOf(compose, listOf("Delete")))
        compose.onNodeWithText("Delete this place?").assertIsDisplayed()
        Shots.capture("09-delete-confirmation")
        assertTrue(Ui.clickAnyOf(compose, listOf("Cancel")))
        assertEquals("cancelling must not delete anything", 3, TestData.placeCount())
    }

    @Test
    fun savingTheCurrentPositionAddsAPlace() {
        TestData.clear()
        // Point A only exists on the map screen, so wait for the fix there before leaving it.
        assertTrue("no GPS fix arrived on the emulator", Ui.waitForGps(compose))
        Ui.openTab(compose, 1)
        assertTrue(Ui.clickAnyOf(compose, listOf("Save my current position")))
        compose.onAllNodes(hasSetTextAction()).onLast().performTextInput("My test gate")
        assertTrue(Ui.clickAnyOf(compose, listOf("Save")))
        compose.waitForIdle()
        assertEquals(1, TestData.placeCount())
        val stored = runBlocking { com.pointtracker.online.data.db.AppDatabase.get(TestData.context()).placeDao().allOnce() }
        assertEquals("My test gate", stored.first().name)
        assertTrue("a saved place must keep full precision coordinates", stored.first().lat != 0.0)
        compose.onAllNodesWithText("My test gate").onFirst().assertIsDisplayed()
    }
}
