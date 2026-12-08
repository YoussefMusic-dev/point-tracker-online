package com.pointtracker.online

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pointtracker.online.data.db.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A saved place is not a note: its name, its category, its notes and its coordinates can all be
 * changed, and what is stored afterwards is exactly what was typed.
 */
@RunWith(AndroidJUnit4::class)
class PlaceEditTest {

    @get:Rule(order = 0)
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun setUp() {
        TestData.clear()
        Ui.ensureEnglish(compose)
    }

    private fun place(id: Long) = runBlocking {
        AppDatabase.get(TestData.context()).placeDao().allOnce().first { it.id == id }
    }

    @Test
    fun aSavedPlaceOpensAndEveryDetailCanBeChanged() {
        val seeded = TestData.seed()
        val target = seeded.first()
        Ui.openTab(compose, 1)
        assertTrue("no Edit control on the saved place", Ui.clickAnyOf(compose, listOf("Edit")))
        compose.waitForIdle()
        Shots.capture("27-edit-place")

        compose.onNodeWithTag("edit-name").performTextClearance()
        compose.onNodeWithTag("edit-name").performTextInput("Gate by the pharmacy")
        compose.onNodeWithTag("edit-category").performTextClearance()
        compose.onNodeWithTag("edit-category").performTextInput("Gate")
        compose.onNodeWithTag("edit-notes").performTextInput("Opens until 11 pm")
        compose.onNodeWithTag("edit-lat").performTextClearance()
        compose.onNodeWithTag("edit-lat").performTextInput("30.0445000")
        compose.onNodeWithTag("edit-lon").performTextClearance()
        compose.onNodeWithTag("edit-lon").performTextInput("31.2358000")
        compose.waitForIdle()
        compose.onNodeWithTag("edit-save").performClick()
        compose.waitForIdle()

        val stored = place(target.id)
        assertEquals("Gate by the pharmacy", stored.name)
        assertEquals("Gate", stored.category)
        assertEquals("Opens until 11 pm", stored.notes)
        assertEquals(30.0445, stored.lat, 0.0)
        assertEquals(31.2358, stored.lon, 0.0)
        assertNotEquals("the coordinates really changed", target.lat, stored.lat)
        assertTrue(
            "the list has to show the new name",
            compose.onAllNodesWithText("Gate by the pharmacy").fetchSemanticsNodes().isNotEmpty()
        )
    }

    @Test
    fun aCoordinateThatIsNotACoordinateCannotBeSaved() {
        val seeded = TestData.seed()
        val target = seeded.first()
        Ui.openTab(compose, 1)
        assertTrue(Ui.clickAnyOf(compose, listOf("Edit")))
        compose.waitForIdle()
        compose.onNodeWithTag("edit-lat").performTextClearance()
        compose.onNodeWithTag("edit-lat").performTextInput("200")
        compose.waitForIdle()
        compose.onNodeWithTag("edit-save").performClick()
        compose.waitForIdle()
        assertEquals(
            "a latitude of 200 must never be stored",
            target.lat,
            place(target.id).lat,
            0.0
        )
    }
}
