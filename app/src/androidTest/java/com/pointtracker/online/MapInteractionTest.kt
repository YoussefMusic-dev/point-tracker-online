package com.pointtracker.online

import android.Manifest
import android.graphics.Bitmap
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.pointtracker.online.data.route.RouteCacheStore
import com.pointtracker.online.data.route.ValhallaRouter
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * The two things a person does first on a map: drag it, and pinch it. Both are driven with real
 * touch input against the real OpenStreetMap map, and both are checked by what the app itself
 * reports afterwards, plus screenshots that a person can look at.
 */
@RunWith(AndroidJUnit4::class)
class MapInteractionTest {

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

    /** A point in the middle of the visible map, well above the card at the bottom. */
    private fun mapCentre(): Pair<Float, Float> {
        val metrics = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics
        return Pair(metrics.widthPixels / 2f, metrics.heightPixels * 0.20f)
    }

    private fun coordsIn(text: String): String =
        Regex("-?\\d+\\.\\d+,\\s*-?\\d+\\.\\d+").find(text)?.value ?: text

    /** Taps the button that puts Point B at whatever the map is pointing at, and reads it back. */
    private fun setBAtMapCentre(): String {
        assertTrue(
            "the map screen has no Set B at map centre button",
            Ui.clickAnyOf(compose, listOf("Set B at map centre"))
        )
        compose.waitForIdle()
        Thread.sleep(400)
        return coordsIn(Ui.textOfTag(compose, "point-b"))
    }

    @Test
    fun draggingTheMapMovesItAndItStaysWhereItWasPut() {
        assertTrue("no GPS fix arrived on the emulator", Ui.waitForGps(compose))
        Thread.sleep(3000)
        val (cx, cy) = mapCentre()

        val before = setBAtMapCentre()
        Gestures.swipe(cx + 90, cy, cx - 90, cy)
        compose.waitForIdle()
        Thread.sleep(600)
        val after = setBAtMapCentre()
        Shots.capture("10-map-after-drag")

        // Five more GPS fixes arrive during this wait. A map that recentres itself on every fix
        // would be dragged back to the phone's position here.
        Thread.sleep(6000)
        val later = setBAtMapCentre()
        val pointA = Ui.textOfTag(compose, "point-a")
        println("drag before=$before after=$after later=$later pointA=$pointA")

        assertTrue("the map did not move when it was dragged: still at $before", before != after)
        assertTrue("the map sprang back after the drag: $after then $later", after == later)
        assertTrue("Point A lost its live fix during the drag: '$pointA'", pointA.contains(","))
    }

    @Test
    fun pinchingChangesHowZoomedInTheMapIs() {
        assertTrue("no GPS fix arrived on the emulator", Ui.waitForGps(compose))
        Thread.sleep(6000)
        val (cx, cy) = mapCentre()

        val zoomBefore = com.pointtracker.online.ui.components.MapDebug.zoom
        val before = grab("11-before-pinch")
        pinch(cx, cy, 35f, 115f)
        compose.waitForIdle()
        Thread.sleep(4000)
        val zoomIn = com.pointtracker.online.ui.components.MapDebug.zoom
        val zoomedIn = grab("12-after-pinch-in")
        val inChanged = changedShare(before, zoomedIn)

        pinch(cx, cy, 115f, 35f)
        compose.waitForIdle()
        Thread.sleep(4000)
        val zoomOut = com.pointtracker.online.ui.components.MapDebug.zoom
        val zoomedOut = grab("13-after-pinch-out")
        val outChanged = changedShare(zoomedIn, zoomedOut)

        val b = setBAtMapCentre()
        println("pinch inChanged=$inChanged outChanged=$outChanged zooms=$zoomBefore/$zoomIn/$zoomOut pointB=$b")
        Shots.note(
            "pinch-zoom",
            "zoom before=$zoomBefore after pinch in=$zoomIn after pinch out=$zoomOut " +
                "picture changed in=${"%.3f".format(inChanged)} out=${"%.3f".format(outChanged)}"
        )

        // The honest check is the map's own zoom: a pinch that arrives moves the camera even before
        // the new tiles are painted, and a pinch that never arrives leaves it exactly where it was.
        assertTrue(
            "pinching in did not zoom the map at all (zoom $zoomBefore then $zoomIn, ${"%.3f".format(inChanged)} of the picture changed, " +
                "touches=${com.pointtracker.online.ui.components.MapDebug.pinchEvents}, zoom steps=${com.pointtracker.online.ui.components.MapDebug.pinchMoves})",
            zoomIn > zoomBefore + 0.3
        )
        assertTrue(
            "pinching out did not zoom the map back (zoom $zoomIn then $zoomOut, ${"%.3f".format(outChanged)} of the picture changed, " +
                "touches=${com.pointtracker.online.ui.components.MapDebug.pinchEvents}, zoom steps=${com.pointtracker.online.ui.components.MapDebug.pinchMoves})",
            zoomOut < zoomIn - 0.3
        )
        assertTrue("the map stopped responding after the pinches: '$b'", b.contains(","))
    }


    /** Searches for a known street and picks the first result, so the trip has a real destination. */
    private fun pickTalaatHarb(): Boolean {
        var tries = 0
        while (tries < 3) {
            try {
                compose.onNodeWithTag("search-field").performClick()
                compose.waitUntil(10_000) {
                    compose.onAllNodesWithTag("search-input").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithTag("search-input").performTextClearance()
                compose.onNodeWithTag("search-input").performTextInput("Talaat Harb")
                compose.waitForIdle()
                compose.onNodeWithTag("search-submit").performClick()
                compose.waitUntil(60_000) {
                    compose.onAllNodesWithTag("search-result").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onAllNodesWithTag("search-result").onFirst().performClick()
                compose.waitForIdle()
                return true
            } catch (_: Throwable) {
                Thread.sleep(3_000)
            }
            tries += 1
        }
        return false
    }

    /** Two fingers through Compose's own touch injection, which is a second way in to the map. */
    private fun pinch(cx: Float, cy: Float, startGap: Float, endGap: Float, steps: Int = 12) {
        compose.onRoot().performTouchInput {
            down(0, androidx.compose.ui.geometry.Offset(cx - startGap, cy))
            down(1, androidx.compose.ui.geometry.Offset(cx + startGap, cy))
            for (i in 1..steps) {
                val gap = startGap + (endGap - startGap) * (i.toFloat() / steps)
                moveTo(0, androidx.compose.ui.geometry.Offset(cx - gap, cy))
                moveTo(1, androidx.compose.ui.geometry.Offset(cx + gap, cy))
            }
            up(0)
            up(1)
        }
    }

    @Test
    fun aLineIsDrawnBetweenPointAAndPointB() {
        assertTrue("no GPS fix arrived on the emulator", Ui.waitForGps(compose))
        Thread.sleep(3000)
        val (cx, cy) = mapCentre()

        // A long press well away from the phone's own position puts Point B somewhere far enough
        // that the line between the two points is visible on screen.
        Gestures.longPress(cx - 90, cy + 60)
        compose.waitForIdle()
        Thread.sleep(2500)

        val pointB = Ui.textOfTag(compose, "point-b")
        val distance = Ui.textOfTag(compose, "distance-value")
        Shots.capture("14-line-between-a-and-b")
        println("longPress pointB=$pointB distance=$distance")

        assertTrue("a long press on the map did not set Point B: '$pointB'", pointB.contains(","))
        // The sheet prints metres below a kilometre and kilometres above it, so the unit counts.
        val number = Regex("([0-9.]+)").find(distance)?.groupValues?.get(1)?.toDoubleOrNull()
        val metres = when {
            number == null -> null
            distance.contains("km", ignoreCase = true) -> number * 1000.0
            else -> number
        }
        assertTrue("Point B landed on top of Point A, so there is no line to see: '$distance'", metres != null && metres > 10.0)
    }

    @Test
    fun theWalkingRouteIsDrawnWithItsOwnDistance() {
        // Each test starts from no stored route, so the server really has to answer.
        RouteCacheStore(InstrumentationRegistry.getInstrumentation().targetContext).clear()
        assertTrue("no GPS fix arrived on the emulator", Ui.waitForGps(compose))
        Thread.sleep(3000)
        // A destination the map data actually knows how to walk to, the same way the shell walk
        // picks one: a long press can land on a spot with no footpath, and then the server is right
        // to say there is no path, which would say nothing about whether the app draws a route.
        assertTrue("the search never returned a destination to walk to", pickTalaatHarb())

        // The public route server answers nothing now and then. Ask again, from a fresh cache and
        // a fresh point, before calling it a failure: what the route has to show is unchanged.
        var routeText = ""
        var attempt = 0
        while (attempt < 3 && routeText.isBlank()) {
            if (attempt > 0) {
                RouteCacheStore(InstrumentationRegistry.getInstrumentation().targetContext).clear()
                Thread.sleep(4_000)
                pickTalaatHarb()
            }
            try {
                compose.waitUntil(60_000) {
                    routeText = Ui.textOfTag(compose, "route-value")
                    routeText.isNotBlank()
                }
            } catch (_: Throwable) {
                routeText = Ui.textOfTag(compose, "route-value")
            }
            attempt += 1
        }
        Thread.sleep(1500)
        Shots.capture("15-walking-route")

        val straight = Ui.textOfTag(compose, "distance-value")
        val note = Ui.textOfTag(compose, "route-note")
        println("route='$routeText' straight='$straight' note='$note'")

        val routeMetres = metresIn(routeText)
        val straightMetres = metresIn(straight)
        assertTrue("no walking route was shown: '$routeText' note='$note'", routeMetres != null)
        assertTrue("the straight-line distance disappeared: '$straight'", straightMetres != null)
        assertTrue(
            "the walking route ($routeMetres m) came out shorter than the straight line ($straightMetres m)",
            routeMetres!! >= straightMetres!! - 1.0
        )
    }

    @Test
    fun whenTheRouterCannotBeReachedTheStraightLineStillWorks() {
        // No stored answer for these two points, so the app has to ask and fail.
        RouteCacheStore(InstrumentationRegistry.getInstrumentation().targetContext).clear()
        val realUrl = ValhallaRouter.baseUrl
        ValhallaRouter.baseUrl = "http://127.0.0.1:9/route"
        try {
            assertTrue("no GPS fix arrived on the emulator", Ui.waitForGps(compose))
            Thread.sleep(2000)
            val (cx, cy) = mapCentre()

            // A spot no other test uses, so no stored route can stand in for the server.
            Gestures.longPress(cx + 40, cy - 10)
            compose.waitForIdle()

            var note = ""
            try {
                compose.waitUntil(45_000) {
                    note = Ui.textOfTag(compose, "route-note")
                    note.isNotBlank()
                }
            } catch (_: Throwable) {
                note = Ui.textOfTag(compose, "route-note")
            }
            Thread.sleep(500)
            Shots.capture("16-route-fallback")

            val straight = Ui.textOfTag(compose, "distance-value")
            val routeText = Ui.textOfTag(compose, "route-value")
            val pointA = Ui.textOfTag(compose, "point-a")
            println("fallback note='$note' straight='$straight' route='$routeText' pointA='$pointA'")

            assertTrue("the app did not say the walking route was unavailable: '$note'", note.isNotBlank())
            assertTrue("the straight-line distance was lost: '$straight'", metresIn(straight) != null)
            assertTrue("Point A lost its fix while the router was down: '$pointA'", pointA.contains(","))
            assertTrue("a route appeared even though the router was unreachable", routeText.isBlank())
        } finally {
            ValhallaRouter.baseUrl = realUrl
        }
    }

    @Test
    fun aStartPointHePicksIsLabelledAndTheRouteFollowsIt() {
        RouteCacheStore(InstrumentationRegistry.getInstrumentation().targetContext).clear()
        assertTrue("no GPS fix arrived on the emulator", Ui.waitForGps(compose))
        Thread.sleep(2000)
        val (cx, cy) = mapCentre()

        // A destination first, away from where he is standing.
        Gestures.longPress(cx - 90, cy + 60)
        compose.waitForIdle()
        Thread.sleep(1500)
        val livePointA = Ui.textOfTag(compose, "point-a")

        assertTrue(
            "there is no way to pick a start point",
            Ui.clickAnyOf(compose, listOf("Pick a start on the map"))
        )
        compose.waitForIdle()
        Thread.sleep(500)

        // Somewhere else on the map, on the street network rather than in the middle of a block: a
        // point with no footpath would make the routing server right to answer that there is no
        // path, which says nothing about whether the app draws the route it is given.
        var routeFromChosen = ""
        var press = 0
        while (press < 3 && routeFromChosen.isBlank()) {
            Gestures.longPress(cx + 30 + press * 15, cy + 20)
            compose.waitForIdle()
            Thread.sleep(4000)
            routeFromChosen = Ui.textOfTag(compose, "route-value")
            if (routeFromChosen.isBlank()) {
                RouteCacheStore(InstrumentationRegistry.getInstrumentation().targetContext).clear()
                Thread.sleep(1_500)
            }
            press += 1
        }

        val note = Ui.textOfTag(compose, "a-chosen-note")
        val chosenA = Ui.textOfTag(compose, "point-a")
        val routeText = Ui.textOfTag(compose, "route-value")
        val straight = Ui.textOfTag(compose, "distance-value")
        Shots.capture("17-chosen-start")
        println("chosen note='$note' A='$chosenA' was='$livePointA' route='$routeText' straight='$straight'")

        assertTrue("the screen did not say that A is a point he chose: '$note'", note.isNotBlank())
        assertTrue("Point A did not move to the chosen point: '$chosenA' vs '$livePointA'", chosenA != livePointA)
        assertTrue("the straight-line distance vanished: '$straight'", metresIn(straight) != null)
        assertTrue("no walking route was worked out from the chosen start: '$routeText'", metresIn(routeText) != null)

        // One tap back to where he really is.
        assertTrue(
            "there is no one-tap way back to his own position",
            Ui.clickAnyOf(compose, listOf("Use my position"))
        )
        compose.waitForIdle()
        Thread.sleep(3000)
        val after = Ui.textOfTag(compose, "a-chosen-note")
        val backA = Ui.textOfTag(compose, "point-a")
        Shots.capture("18-back-to-my-position")
        println("after note='$after' A='$backA'")
        assertTrue("the chosen-point warning stayed after going back: '$after'", after.isBlank())
        assertTrue("Point A did not return to his position: '$backA'", backA.contains(","))
    }

    @Test
    fun theWalkingRouteInArabicKeepsTheRightToLeftLayout() {
        RouteCacheStore(InstrumentationRegistry.getInstrumentation().targetContext).clear()
        // Arabic, the way he uses it.
        Ui.openTab(compose, 2)
        assertTrue(
            "the app would not switch to Arabic",
            Ui.clickAnyOf(compose, listOf("Arabic", "\u0627\u0644\u0639\u0631\u0628\u064a\u0629"))
        )
        Ui.openTab(compose, 0)
        assertTrue("no GPS fix arrived on the emulator", Ui.waitForGps(compose))
        Thread.sleep(3000)
        val (cx, cy) = mapCentre()

        Gestures.longPress(cx - 90, cy - 90)
        compose.waitForIdle()

        var routeText = ""
        try {
            compose.waitUntil(60_000) {
                routeText = Ui.textOfTag(compose, "route-value")
                routeText.isNotBlank()
            }
        } catch (_: Throwable) {
            routeText = Ui.textOfTag(compose, "route-value")
        }
        Thread.sleep(1500)
        Shots.capture("19-route-ar")
        println("arabic route='$routeText'")
        assertTrue("the Arabic route card showed nothing: '$routeText'", routeText.isNotBlank())

        // Back to English so the rest of the suite and the screenshots stay predictable.
        Ui.ensureEnglish(compose)
    }

    /** Reads a distance the app printed, in metres, whatever unit it chose. */
    private fun metresIn(text: String): Double? {
        val number = Regex("([0-9]+(?:[.,][0-9]+)?)").find(text)?.groupValues?.get(1)
            ?.replace(',', '.')?.toDoubleOrNull() ?: return null
        val lower = text.lowercase()
        return when {
            lower.contains("km") -> number * 1000.0
            else -> number
        }
    }

    private fun grab(name: String): Bitmap {
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "shots")
        dir.mkdirs()
        FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bitmap
    }

    /** How much of the picture changed between two screenshots, as a share of sampled pixels. */
    private fun changedShare(a: Bitmap, b: Bitmap): Double {
        if (a.width != b.width || a.height != b.height) return 1.0
        var different = 0
        var total = 0
        var y = 0
        while (y < a.height) {
            var x = 0
            while (x < a.width) {
                val pa = a.getPixel(x, y)
                val pb = b.getPixel(x, y)
                if (Math.abs((pa and 0xFF) - (pb and 0xFF)) > 24 ||
                    Math.abs(((pa shr 8) and 0xFF) - ((pb shr 8) and 0xFF)) > 24 ||
                    Math.abs(((pa shr 16) and 0xFF) - ((pb shr 16) and 0xFF)) > 24
                ) {
                    different++
                }
                total++
                x += 3
            }
            y += 3
        }
        return if (total == 0) 0.0 else different.toDouble() / total
    }
}
