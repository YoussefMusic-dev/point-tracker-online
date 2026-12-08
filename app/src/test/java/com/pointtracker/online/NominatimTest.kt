package com.pointtracker.online

import com.pointtracker.online.data.geocode.Nominatim
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The search and reverse calls have to obey the Nominatim policy exactly: an identifying client, a
 * language the user actually reads, coordinates rounded before they leave the phone, and a server
 * address that can be changed without shipping a new build.
 */
class NominatimTest {

    @After
    fun putTheServerBack() {
        Nominatim.baseUrl = Nominatim.DEFAULT_URL
    }

    @Test
    fun aSearchIsASubmitAndCarriesTheClientIdentityAndTheLanguage() {
        val url = Nominatim.searchUrl("Talaat Harb", "en")
        assertTrue(url.startsWith("https://nominatim.openstreetmap.org/search?"))
        assertTrue(url.contains("q=Talaat+Harb"))
        assertTrue(url.contains("format=jsonv2"))
        assertTrue(url.contains("accept-language=en%2Car"))
        val headers = Nominatim.headers()
        assertEquals("github.com/YoussefMusic-dev/point-tracker-online", headers["X-Client-Id"])
        assertTrue(
            "the user agent has to name this app",
            headers["User-Agent"]!!.startsWith("PointTrackerOnline/")
        )
    }

    @Test
    fun anArabicSearchAsksTheServerForArabicFirst() {
        assertTrue(Nominatim.searchUrl("التحرير", "ar").contains("accept-language=ar%2Cen"))
    }

    @Test
    fun theReverseCallIsTheSameServerAndRoundsTheCoordinates() {
        val url = Nominatim.reverseUrl(30.044412345, 31.235701234, "en")
        assertTrue(url.startsWith("https://nominatim.openstreetmap.org/reverse?"))
        assertTrue("four decimals, no more: " + url, url.contains("lat=30.0444&"))
        assertTrue("four decimals, no more: " + url, url.contains("lon=31.2357&"))
        assertTrue(url.contains("zoom=18"))
    }

    @Test
    fun theServerAddressCanBeSwitchedWithoutANewBuild() {
        Nominatim.baseUrl = "https://example.invalid/nominatim/search"
        assertEquals("https://example.invalid/nominatim/reverse", Nominatim.reverseBase())
        assertTrue(Nominatim.searchUrl("x", "en").startsWith("https://example.invalid/nominatim/search?"))
    }

    @Test
    fun aPointThatSitsInTheSameRoundedCellProducesTheSameRequest() {
        // Four decimals is a grid of about eleven metres: drift inside one cell must not change the
        // request, because the cache is keyed on that cell.
        val a = Nominatim.reverseUrl(30.04441, 31.23570, "en")
        val b = Nominatim.reverseUrl(30.04442, 31.23571, "en")
        assertEquals(a, b)
    }
}
