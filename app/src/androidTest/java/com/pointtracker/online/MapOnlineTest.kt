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
import org.osmdroid.config.Configuration
import java.io.File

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
        var files = 0
        val deadline = System.currentTimeMillis() + 90_000
        while (System.currentTimeMillis() < deadline) {
            files = countFiles(Configuration.getInstance().osmdroidTileCache)
            if (files > 0) break
            Thread.sleep(2000)
        }
        println("tile cache dir=" + Configuration.getInstance().osmdroidTileCache + " files=" + files)
        assertTrue("no map tiles were downloaded", files > 0)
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

    private fun countFiles(dir: File?): Int {
        if (dir == null || !dir.exists()) return 0
        var count = 0
        dir.walkTopDown().forEach { if (it.isFile) count++ }
        return count
    }
}
