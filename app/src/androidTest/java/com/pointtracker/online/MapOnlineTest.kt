package com.pointtracker.online

import android.Manifest
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.pointtracker.online.data.map.TileProbe
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot

/**
 * The online part, checked against the real tile server from the device: the server must answer,
 * the map must have fetched tiles, and the distance to a saved destination must be on screen.
 */
@RunWith(AndroidJUnit4::class)
class MapOnlineTest {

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
    fun theTileServerAnswersThisApp() {
        val result = runBlocking { TileProbe.probe(30.0444, 31.2357) }
        println("probe url=" + TileProbe.tileUrl(30.0444, 31.2357) + " ok=" + result.ok + " code=" + result.code + " ms=" + result.millis + " err=" + result.error)
        assertTrue(
            "the tile server did not answer: code=" + result.code + " error=" + result.error,
            result.ok
        )
    }

    @Test
    fun theMapFetchesTilesOverTheNetwork() {
        // A map that never reached the server stays one flat colour; real cartography is not.
        var colours = 0
        val deadline = System.currentTimeMillis() + 90_000
        while (System.currentTimeMillis() < deadline) {
            colours = coloursOnTheMap()
            if (colours > 40) break
            Thread.sleep(3000)
        }
        println("map colours=$colours")
        Shots.capture("00-map-colours")
        assertTrue("the map never painted any map content, colours=$colours", colours > 40)
    }

    @Test
    fun showsTheDistanceToASavedDestination() {
        TestData.clear()
        TestData.seed()
        Ui.openTab(compose, 1)
        assertTrue("the places screen showed no Set as B button", Ui.clickAnyOf(compose, listOf("Set as B")))
        Ui.openTab(compose, 0)
        assertTrue("no GPS fix arrived on the emulator", Ui.waitForGps(compose))
        try {
            compose.waitUntil(30_000) {
                val text = Ui.textOfTag(compose, "distance-value")
                text.isNotBlank() && text != "--"
            }
        } catch (_: Throwable) {
        }
        val distance = Ui.textOfTag(compose, "distance-value")
        val pointA = Ui.textOfTag(compose, "point-a")
        val pointB = Ui.textOfTag(compose, "point-b")
        println("pointA=" + pointA + " pointB=" + pointB + " distance=" + distance)
        Shots.capture("02-map-with-point-b")
        assertTrue("the distance to Point B was not shown: '" + distance + "'", distance.isNotBlank() && distance != "--")
        assertTrue("Point A showed no coordinates: '" + pointA + "'", pointA.contains(","))
    }

    /** How many different colours the map area holds: a blank map holds one. */
    private fun coloursOnTheMap(): Int {
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val seen = HashSet<Int>()
        val stepX = (bitmap.width / 60).coerceAtLeast(1)
        val stepY = (bitmap.height / 60).coerceAtLeast(1)
        var y = bitmap.height / 6
        while (y < bitmap.height * 5 / 6) {
            var x = 0
            while (x < bitmap.width) {
                seen.add(bitmap.getPixel(x, y))
                x += stepX
            }
            y += stepY
        }
        return seen.size
    }
}
