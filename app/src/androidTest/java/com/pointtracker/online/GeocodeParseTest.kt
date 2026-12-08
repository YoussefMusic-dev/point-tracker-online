package com.pointtracker.online

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pointtracker.online.data.geocode.GeocodeCache
import com.pointtracker.online.data.geocode.GeoResult
import com.pointtracker.online.data.geocode.Nominatim
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The answers the place server really sends, parsed on a device: a search is a list, a reverse
 * lookup is one place, and a point with no name is no place rather than a crash.
 */
@RunWith(AndroidJUnit4::class)
class GeocodeParseTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun aReverseAnswerIsOnePlaceWithAShortAddress() {
        val json = """
            {"place_id": 1, "lat": "30.04441", "lon": "31.23570",
             "display_name": "Tahrir Square, Qasr El Nil, Cairo, Egypt",
             "name": "Tahrir Square",
             "address": {"road": "Tahrir Square", "suburb": "Qasr El Nil", "city": "Cairo", "country": "Egypt"}}
        """.trimIndent()
        val place = Nominatim.parseOne(json)
        assertEquals("Tahrir Square", place?.name)
        assertEquals(30.04441, place!!.lat, 0.000001)
        assertEquals(31.23570, place.lon, 0.000001)
        assertTrue("a short address so two similar names can be told apart: " + place.address, place.address.contains("Cairo"))
    }

    @Test
    fun aPointWithNoNameComesBackAsNoPlaceNotAsACrash() {
        assertNull(Nominatim.parseOne("{\"error\":\"Unable to geocode\"}"))
        assertNull(Nominatim.parseOne("{}"))
        assertNull(Nominatim.parseOne(""))
    }

    @Test
    fun aSearchAnswerIsAListOfPlaces() {
        val json = """
            [{"lat": "30.0459", "lon": "31.2243", "name": "Talaat Harb",
              "display_name": "Talaat Harb, Cairo, Egypt",
              "address": {"road": "Talaat Harb", "city": "Cairo", "country": "Egypt"}},
             {"lat": "30.0461", "lon": "31.2240", "name": "",
              "display_name": "Talaat Harb Street, Abdin, Cairo, Egypt",
              "address": {"road": "Talaat Harb Street", "suburb": "Abdin", "city": "Cairo"}}]
        """.trimIndent()
        val places = Nominatim.parse(json)
        assertEquals(2, places.size)
        assertEquals("Talaat Harb", places[0].name)
        assertTrue(places[0].address.contains("Cairo"))
        assertEquals("a place with no name of its own falls back to its street", "Talaat Harb Street", places[1].name)
    }

    @Test
    fun thePhoneRemembersANameForTheCellItWasAskedAbout() {
        val cache = GeocodeCache(context)
        cache.clear()
        val named = GeoResult("Tahrir Square", "Tahrir Square, Cairo", "Tahrir Square, Cairo, Egypt", 30.04441, 31.23570)
        cache.putHere(30.04441, 31.23570, "en", named)
        assertEquals("Tahrir Square", cache.getHere(30.04441, 31.23570, "en")?.name)
        assertEquals(
            "a few metres of drift must be answered from the phone, not from the server",
            "Tahrir Square",
            cache.getHere(30.04442, 31.23571, "en")?.name
        )
        assertNull("a different language is a different answer", cache.getHere(30.04441, 31.23570, "ar"))
        cache.clear()
        assertNull("clearing really clears", cache.getHere(30.04441, 31.23570, "en"))
    }

    @Test
    fun aSearchAlreadyAnsweredIsNotSentAgain() {
        val cache = GeocodeCache(context)
        cache.clear()
        val results = listOf(GeoResult("Talaat Harb", "Talaat Harb, Cairo", "Talaat Harb, Cairo, Egypt", 30.0459, 31.2243))
        cache.put("Talaat Harb", "en", results)
        assertEquals(1, cache.get("talaat harb", "en")?.size)
        assertEquals("the same search in another language is a different question", null, cache.get("Talaat Harb", "ar"))
        cache.clear()
    }
}
