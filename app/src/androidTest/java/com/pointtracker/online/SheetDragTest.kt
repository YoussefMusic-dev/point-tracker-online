package com.pointtracker.online

import android.Manifest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The sheet is a real panel, not decoration: grabbing the handle and pulling down has to collapse
 * it, and pulling back up has to bring it back.
 */
@RunWith(AndroidJUnit4::class)
class SheetDragTest {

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
    fun theHandleDragsTheSheetDownAndBackUp() {
        assertTrue("no GPS fix arrived on the emulator", Ui.waitForGps(compose))
        compose.waitUntil(20_000) {
            compose.onAllNodesWithTag("sheet-title").fetchSemanticsNodes().isNotEmpty()
        }
        Thread.sleep(1500)

        val handle = compose.onNodeWithTag("sheet-handle").fetchSemanticsNode().boundsInRoot
        Gestures.swipe(handle.center.x, handle.center.y, handle.center.x, handle.center.y + 430f, steps = 20, durationMs = 600)
        compose.waitForIdle()
        Thread.sleep(900)
        Shots.capture("29-sheet-collapsed")

        val collapsed = runCatching {
            compose.onNodeWithTag("sheet-title").assertIsNotDisplayed()
        }.isSuccess
        assertTrue("the sheet did not collapse when its handle was dragged down", collapsed)

        val handleAgain = compose.onNodeWithTag("sheet-handle").fetchSemanticsNode().boundsInRoot
        Gestures.swipe(
            handleAgain.center.x, handleAgain.center.y,
            handleAgain.center.x, handleAgain.center.y - 430f,
            steps = 20, durationMs = 600
        )
        compose.waitForIdle()
        Thread.sleep(900)
        Shots.capture("29b-sheet-back")

        val back = runCatching {
            compose.onNodeWithTag("sheet-title").assertIsDisplayed()
        }.isSuccess
        assertTrue("the sheet did not come back when its handle was dragged up", back)
    }
}
