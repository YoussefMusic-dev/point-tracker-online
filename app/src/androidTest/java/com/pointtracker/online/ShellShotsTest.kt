package com.pointtracker.online

import android.Manifest
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Walks the new map screen and photographs each step, so the shell can be looked at before anything
 * is published. Every step is wrapped: a step that cannot complete still leaves the picture of what
 * the screen actually showed.
 */
@RunWith(AndroidJUnit4::class)
class ShellShotsTest {

    @get:Rule(order = 0)
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun step(name: String, block: () -> Unit) {
        try {
            block()
            compose.waitForIdle()
        } catch (e: Throwable) {
            println("step " + name + " did not finish: " + e.message)
        }
    }

    /**
     * The map has to have painted real cartography before a picture is worth anything: an empty
     * map band is one flat colour, a drawn map is not.
     */
    private fun waitForMapPaint() {
        try {
            compose.waitUntil(45_000) {
                val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
                val seen = HashSet<Int>()
                var y = (bitmap.height * 0.22f).toInt()
                val bottom = (bitmap.height * 0.52f).toInt()
                while (y < bottom) {
                    var x = 0
                    while (x < bitmap.width) {
                        seen.add(bitmap.getPixel(x, y))
                        x += 8
                    }
                    y += 8
                }
                seen.size > 25
            }
        } catch (e: Throwable) {
            println("the map never painted before the picture: " + e.message)
        }
    }

    private fun shot(name: String) {
        try {
            Thread.sleep(600)
            Shots.capture(name)
        } catch (e: Throwable) {
            println("screenshot " + name + " failed: " + e.message)
        }
    }

    @Test
    fun walkTheShellAndPhotographIt() {
        TestData.clear()
        step("english") { Ui.ensureEnglish(compose) }
        assertTrue("no GPS fix arrived on the emulator", Ui.waitForGps(compose))
        // Give the tiles a moment to paint before the first picture.
        Thread.sleep(4_000)
        waitForMapPaint()
        shot("20-shell-en")

        step("wait for the name of where I am") {
            compose.waitUntil(30_000) { Ui.textOfTag(compose, "here-name").isNotBlank() }
        }
        shot("20a-shell-named")

        step("open search") { compose.onNodeWithTag("search-field").performClick() }
        shot("21-search-open")

        step("type and submit") {
            compose.onNodeWithTag("search-input").performTextInput("Talaat Harb")
            compose.waitForIdle()
            compose.onNodeWithTag("search-submit").performClick()
            // Wait for a real answer, not the "Searching" line.
            compose.waitUntil(60_000) {
                compose.onAllNodesWithTag("search-result").fetchSemanticsNodes().isNotEmpty() ||
                    Ui.textOfTag(compose, "search-status").let { it.isNotBlank() && !it.contains("Searching") }
            }
        }
        shot("22-search-results")

        step("pick a result") {
            compose.onAllNodesWithTag("search-result").onFirst().performClick()
            compose.waitForIdle()
        }
        Thread.sleep(3_000)
        shot("23-destination-set")

        step("name where I am") {
            compose.onNodeWithTag("recentre-gps").performClick()
            compose.waitUntil(30_000) { Ui.textOfTag(compose, "here-name").isNotBlank() }
        }
        shot("24-gps-named")

        step("directions") { compose.onNodeWithTag("directions").performClick() }
        shot("25-directions")
        step("close directions") { Ui.clickAnyOf(compose, listOf("Close", "إغلاق")) }

        step("saved place editor") {
            TestData.seed()
            Ui.openTab(compose, 1)
            assertTrue(Ui.clickAnyOf(compose, listOf("Edit", "تعديل")))
        }
        shot("27-edit-place")
        step("back to the map") {
            Ui.clickAnyOf(compose, listOf("Close", "إغلاق"))
            Ui.openTab(compose, 0)
        }

        step("arabic") {
            Ui.openTab(compose, 2)
            assertTrue(Ui.clickAnyOf(compose, listOf("Arabic", "العربية")))
            Ui.openTab(compose, 0)
        }
        step("nudge the map so it paints a fresh frame") {
            compose.onNodeWithTag("recentre-gps").performClick()
            Thread.sleep(2_500)
        }
        Shots.capturePainted("26-shell-ar")

        // The same two states in Arabic, because that is how he reads the app.
        step("search in arabic") {
            compose.onNodeWithTag("search-field").performClick()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithTag("search-input").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("search-input").performTextInput("Talaat Harb")
            compose.waitForIdle()
            compose.onNodeWithTag("search-submit").performClick()
            compose.waitUntil(60_000) {
                compose.onAllNodesWithTag("search-result").fetchSemanticsNodes().isNotEmpty() ||
                    Ui.textOfTag(compose, "search-status").let { it.isNotBlank() && !it.contains("جارٍ") }
            }
        }
        shot("26a-search-results-ar")

        step("pick a result in arabic") {
            compose.onAllNodesWithTag("search-result").onFirst().performClick()
            compose.waitForIdle()
        }
        Thread.sleep(3_000)
        waitForMapPaint()
        Shots.capturePainted("26b-search-destination-ar")

        step("clear the destination, still in arabic") {
            assertTrue(Ui.clickAnyOf(compose, listOf("Clear B", "امسح ب")))
            compose.onNodeWithTag("recentre-gps").performClick()
        }
        Thread.sleep(3_000)
        // The map screen itself in Arabic, with nothing else going on, and the map painted.
        Shots.capturePainted("26c-map-rest-ar")

        step("back to english") {
            Ui.openTab(compose, 2)
            assertTrue(Ui.clickAnyOf(compose, listOf("English", "الإنجليزية")))
            Ui.openTab(compose, 0)
        }

        step("share sheet") {
            compose.onNodeWithTag("share").performClick()
            compose.waitForIdle()
        }
        shot("28-share-chooser")
        step("dismiss the share sheet") {
            InstrumentationRegistry.getInstrumentation().uiAutomation.performGlobalAction(
                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
            )
        }
    }
}
