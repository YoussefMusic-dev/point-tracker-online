package com.pointtracker.online

import android.Manifest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Switches the app to Arabic through the Settings screen and captures every screen, so the
 * right-to-left layout and the Arabic copy are looked at instead of assumed.
 */
@RunWith(AndroidJUnit4::class)
class ArabicLayoutTest {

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
    fun arabicCoversTheWholeApp() {
        TestData.clear()
        TestData.seed()

        Ui.openTab(compose, 2)
        assertTrue("the Arabic language chip was not found", Ui.clickAnyOf(compose, listOf("Arabic")))
        compose.onNodeWithText("اللغة والمظهر").assertIsDisplayed()
        Shots.capture("07-settings-ar")

        Ui.openTab(compose, 0)
        compose.onNodeWithText("النقطة أ \u00b7 من").assertIsDisplayed()
        compose.onNodeWithText("النقطة ب \u00b7 إلى").assertIsDisplayed()
        // A picture of the map is only worth anything once the map has painted.
        runCatching { compose.onNodeWithTag("recentre-gps").performClick() }
        Thread.sleep(3_000)
        Shots.capturePainted("05-map-ar")

        Ui.openTab(compose, 1)
        compose.onNodeWithText("الأماكن المحفوظة").assertIsDisplayed()
        Shots.capture("06-places-ar")
    }

    @Test
    fun arabicCopyCoversTheOnlineStates() {
        Ui.openTab(compose, 2)
        assertTrue(Ui.clickAnyOf(compose, listOf("Arabic")))
        assertTrue("the Arabic map label is missing", compose.onAllNodesWithText("الخريطة").fetchSemanticsNodes().isNotEmpty())
        for (label in listOf("مصدر الخريطة", "بياناتك", "التكلفة")) {
            assertTrue(
                "the Arabic settings copy is missing: " + label,
                compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
            )
        }
        Ui.openTab(compose, 0)
        assertTrue(
            "the Arabic distance caption is missing",
            compose.onAllNodesWithText("خط مستقيم من أ إلى ب").fetchSemanticsNodes().isNotEmpty()
        )
    }
}
