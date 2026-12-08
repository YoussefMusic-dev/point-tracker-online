package com.pointtracker.online

import com.pointtracker.online.data.geocode.Nominatim
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The search request itself: with no position to share, the request carries the words he typed and
 * nothing about where he is standing.
 */
class PrivacyUrlTest {

    @Test
    fun aSearchWithoutAPositionCarriesNoBoxAroundIt() {
        Nominatim.baseUrl = Nominatim.DEFAULT_URL
        val plain = Nominatim.searchUrl("Talaat Harb", "en", near = null)
        assertFalse("a search with no position still carried a box: $plain", plain.contains("viewbox"))
        assertTrue(plain.contains("Talaat"))
    }

    @Test
    fun aSearchWithAPositionStillLeansTowardIt() {
        Nominatim.baseUrl = Nominatim.DEFAULT_URL
        val biased = Nominatim.searchUrl("Talaat Harb", "en", near = Pair(30.0444, 31.2357))
        assertTrue("a search with a position lost its box: $biased", biased.contains("viewbox"))
        assertTrue("the box stopped being a lean rather than a filter", biased.contains("bounded=0"))
    }
}
