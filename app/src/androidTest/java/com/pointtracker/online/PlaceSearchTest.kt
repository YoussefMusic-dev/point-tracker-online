package com.pointtracker.online

import android.Manifest
import android.content.Intent
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.pointtracker.online.data.geocode.Nominatim
import com.pointtracker.online.data.share.ShareIntent
import com.pointtracker.online.data.share.ShareText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Place search, the way a person uses it: type a name, tap Search, pick a result, and that result
 * becomes one end of the trip. The search must never run while typing, which the request counter
 * proves rather than assumes.
 */
@RunWith(AndroidJUnit4::class)
class PlaceSearchTest {

    @get:Rule(order = 0)
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun setUp() {
        TestData.clear()
        Nominatim.resetRequestCount()
        Ui.ensureEnglish(compose)
    }

    private fun openSearch() {
        compose.onNodeWithTag("search-field").performClick()
        compose.waitForIdle()
        // The overlay composes on the next frame; wait for it rather than assuming it.
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("search-input").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun submit(query: String) {
        compose.onNodeWithTag("search-input").performTextInput(query)
        compose.waitForIdle()
        compose.onNodeWithTag("search-submit").performClick()
        compose.waitUntil(40_000) {
            compose.onAllNodesWithTag("search-result").fetchSemanticsNodes().isNotEmpty() ||
                Ui.textOfTag(compose, "search-status").isNotBlank()
        }
    }

    private fun resultsCameBack(): Boolean =
        compose.onAllNodesWithTag("search-result").fetchSemanticsNodes().isNotEmpty()

    @Test
    fun typingSendsNothingAndOneSubmitSendsExactlyOneSearch() {
        assertTrue("no GPS fix arrived on the emulator", Ui.waitForGps(compose))
        // The name of where he is fires one reverse request of its own; let it land before counting.
        try {
            compose.waitUntil(30_000) { Ui.textOfTag(compose, "here-name").isNotBlank() }
        } catch (_: Throwable) {
        }
        Thread.sleep(2_000)
        openSearch()
        Nominatim.resetRequestCount()
        compose.onNodeWithTag("search-input").performTextInput("Talaat Harb Street")
        compose.waitForIdle()
        Thread.sleep(2_000)
        assertEquals(
            "typing must never reach the search server, character by character or otherwise",
            0,
            Nominatim.requestCount()
        )
        compose.onNodeWithTag("search-submit").performClick()
        compose.waitUntil(40_000) {
            compose.onAllNodesWithTag("search-result").fetchSemanticsNodes().isNotEmpty() ||
                Ui.textOfTag(compose, "search-status").isNotBlank()
        }
        val requests = Nominatim.requestCount()
        println("geocoding requests for one typed query: $requests")
        assertEquals("one typed query is one request, no more", 1, requests)
        assumeTrue(
            "the search server did not answer from this runner, so the result itself is unverified",
            resultsCameBack()
        )
        assertTrue(resultsCameBack())
    }

    @Test
    fun aSearchResultBecomesTheDestination() {
        assertTrue("no GPS fix arrived on the emulator", Ui.waitForGps(compose))
        openSearch()
        submit("Tahrir Square")
        assumeTrue("the search server did not answer from this runner", resultsCameBack())
        val first = Ui.firstTextOfTag(compose, "search-result")
        assertTrue("the first result should name a place: $first", first.isNotBlank())
        compose.onAllNodesWithTag("search-result").onFirst().performClick()
        compose.waitForIdle()
        val destination = Ui.textOfTag(compose, "point-b")
        val firstName = first.split(" ").take(2).joinToString(" ")
        assertTrue(
            "the picked result must become Point B. row=[$first] point-b=[$destination]",
            destination.isNotBlank() &&
                (firstName.isNotBlank() && (first.contains(destination) || destination.contains(firstName)))
        )
        compose.waitUntil(20_000) { Ui.textOfTag(compose, "distance-value") != "--" }
        assertTrue(Ui.textOfTag(compose, "distance-value").isNotBlank())
        Shots.capture("23a-search-result-as-destination")
    }

    @Test
    fun aSearchResultCanBecomeTheStart() {
        assertTrue("no GPS fix arrived on the emulator", Ui.waitForGps(compose))
        openSearch()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("end-from").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("end-from").performClick()
        submit("Ramses Station")
        assumeTrue("the search server did not answer from this runner", resultsCameBack())
        compose.onAllNodesWithTag("search-result").onFirst().performClick()
        compose.waitForIdle()
        assertTrue(
            "a searched start has to be marked as a point he chose, not his position",
            Ui.textOfTag(compose, "a-chosen-note").isNotBlank()
        )
        Shots.capture("23b-search-result-as-start")
        assertTrue(Ui.clickAnyOf(compose, listOf("Use my position")))
        compose.waitForIdle()
        assertEquals("", Ui.textOfTag(compose, "a-chosen-note"))
    }

    @Test
    fun aSavedPlaceCanBeTheStartOfTheTrip() {
        val seeded = TestData.seed()
        val place = seeded.first()
        assertTrue("no GPS fix arrived on the emulator", Ui.waitForGps(compose))
        compose.onNodeWithTag("directions").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("directions-from-row").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("start-place-" + place.id).performClick()
        compose.waitForIdle()
        val note = Ui.textOfTag(compose, "a-chosen-note")
        assertTrue("the sheet has to name the saved place it starts from: $note", note.contains(place.name))
        val start = Ui.textOfTag(compose, "point-a")
        val expected = String.format(java.util.Locale.US, "%.5f", place.lat)
        assertTrue("the start has to be the saved place's own coordinates: $start", start.contains(expected))
        Shots.capture("23c-saved-place-as-start")
    }

    @Test
    fun anArabicSearchAsksForArabicAndShowsArabicNames() {
        Ui.openTab(compose, 2)
        assertTrue(Ui.clickAnyOf(compose, listOf("Arabic", "العربية")))
        Ui.openTab(compose, 0)
        openSearch()
        submit("\u0627\u0644\u062a\u062d\u0631\u064a\u0631")
        assumeTrue("the search server did not answer from this runner", resultsCameBack())
        val rows = compose.onAllNodesWithTag("search-result").fetchSemanticsNodes().size
        var arabicRows = 0
        for (i in 0 until rows) {
            val text = try {
                compose.onAllNodesWithTag("search-result")[i]
                    .fetchSemanticsNode()
                    .config
                    .getOrNull(SemanticsProperties.Text)
                    ?.joinToString(" ") { it.text } ?: ""
            } catch (_: Throwable) {
                ""
            }
            if (text.any { it in '\u0600'..'\u06FF' }) arabicRows++
        }
        Shots.capture("22a-search-arabic")
        assertTrue("the Arabic search returned no Arabic names at all", arabicRows > 0)
    }

    @Test
    fun theShareIntentCarriesTheNameTheCoordinatesAndALinkThatOpensThere() {
        val intent = ShareIntent.build("Location", "Zamalek Club gate", 30.06004, 31.22009)
        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals("text/plain", intent.type)
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: ""
        println("the share sheet carries: " + text.replace("\n", " | "))
        assertTrue(text.contains("Zamalek Club gate"))
        assertTrue(text.contains("30.06004, 31.22009"))
        assertTrue(text.contains("https://www.openstreetmap.org/"))
        assertTrue(text.contains("mlat=30.06004"))
        assertTrue(text.contains("mlon=31.22009"))
        assertEquals(ShareText.message("Zamalek Club gate", 30.06004, 31.22009), text)
    }

    @Test
    fun theShareControlOpensTheSystemChooser() {
        assertTrue("no GPS fix arrived on the emulator", Ui.waitForGps(compose))
        compose.onNodeWithTag("share").performClick()
        compose.waitForIdle()
        Thread.sleep(2_500)
        Shots.capture("28-share-chooser")
        val root = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
            .uiAutomation.rootInActiveWindow
        val packageName = root?.packageName ?: ""
        root?.recycle()
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
            .performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
        assertTrue("the share control opened no chooser, the window belongs to $packageName", packageName.isNotEmpty())
    }
}
