package com.pointtracker.online

import android.Manifest
import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.UiDevice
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

    private val device: UiDevice
        get() = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    @Before
    fun setUp() {
        Ui.ensureEnglish(compose)
    }

    /** A point in the middle of the visible map, well above the card at the bottom. */
    private fun mapCentre(): Pair<Float, Float> =
        Pair(device.displayWidth / 2f, device.displayHeight * 0.20f)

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

        val before = grab("11-before-pinch")
        Gestures.pinch(cx, cy, 35f, 115f)
        compose.waitForIdle()
        Thread.sleep(4000)
        val zoomedIn = grab("12-after-pinch-in")
        val inChanged = changedShare(before, zoomedIn)

        Gestures.pinch(cx, cy, 115f, 35f)
        compose.waitForIdle()
        Thread.sleep(4000)
        val zoomedOut = grab("13-after-pinch-out")
        val outChanged = changedShare(zoomedIn, zoomedOut)

        val b = setBAtMapCentre()
        println("pinch inChanged=$inChanged outChanged=$outChanged pointB=$b")

        assertTrue(
            "pinching out did not change the map at all (${"%.3f".format(inChanged)} of the picture changed)",
            inChanged > 0.05
        )
        assertTrue(
            "pinching in did not change the map at all (${"%.3f".format(outChanged)} of the picture changed)",
            outChanged > 0.05
        )
        assertTrue("the map stopped responding after the pinches: '$b'", b.contains(","))
    }

    @Test
    fun aLineIsDrawnBetweenPointAAndPointB() {
        assertTrue("no GPS fix arrived on the emulator", Ui.waitForGps(compose))
        Thread.sleep(3000)
        val (cx, cy) = mapCentre()

        // A long press well away from the phone's own position puts Point B somewhere far enough
        // that the line between the two points is visible on screen.
        Gestures.longPress(cx - 110, cy + 30)
        compose.waitForIdle()
        Thread.sleep(2500)

        val pointB = Ui.textOfTag(compose, "point-b")
        val distance = Ui.textOfTag(compose, "distance-value")
        Shots.capture("14-line-between-a-and-b")
        println("longPress pointB=$pointB distance=$distance")

        assertTrue("a long press on the map did not set Point B: '$pointB'", pointB.contains(","))
        val metres = Regex("([0-9.]+)").find(distance)?.groupValues?.get(1)?.toDoubleOrNull()
        assertTrue("Point B landed on top of Point A, so there is no line to see: '$distance'", metres != null && metres > 10.0)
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
