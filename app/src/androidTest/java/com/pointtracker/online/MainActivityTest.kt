package com.pointtracker.online

import android.Manifest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Drives the installed app on a device: it must open, every tab must show its own screen, and the
 * two points the whole app is about must be on the main screen.
 */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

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
    fun opensOnTheMapWithPointAAndPointB() {
        compose.onNodeWithText("POINT A \u2014 CURRENT LOCATION").assertIsDisplayed()
        compose.onNodeWithText("POINT B \u2014 DESTINATION").assertIsDisplayed()
        Shots.capture("01-map-en")
    }

    @Test
    fun everyTabOpensItsOwnScreen() {
        Ui.openTab(compose, 1)
        compose.onNodeWithText("Saved places").assertIsDisplayed()
        Shots.capture("03-places-en")

        Ui.openTab(compose, 2)
        compose.onNodeWithText("Language and appearance").assertIsDisplayed()
        compose.onNodeWithText("OpenStreetMap standard").assertIsDisplayed()
        Shots.capture("04-settings-en")

        Ui.openTab(compose, 0)
        compose.onNodeWithText("POINT A \u2014 CURRENT LOCATION").assertIsDisplayed()
    }

    @Test
    fun settingsStateTheMapIsFreeAndNeedsNoKey() {
        Ui.openTab(compose, 2)
        compose.onNodeWithText("Account or key needed").assertIsDisplayed()
        compose.onNodeWithText("Free").assertIsDisplayed()
        compose.onNodeWithText("Cost").assertIsDisplayed()
    }
}
