package com.pointtracker.online

import com.pointtracker.online.core.Geo
import com.pointtracker.online.data.map.TileProbe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoTest {

    @Test
    fun fiveMetreSeparationIsNotCollapsed() {
        // Two points five metres apart north-south at the latitude of Cairo.
        val lat = 30.0444
        val lon = 31.2357
        val north = Geo.destination(lat, lon, 0.0, 5.0)
        val distance = Geo.distanceMeters(lat, lon, north.first, north.second)
        assertEquals(5.0, distance, 0.05)
    }

    @Test
    fun threeMetreSeparationStaysThreeMetres() {
        val lat = 30.0444
        val lon = 31.2357
        val east = Geo.destination(lat, lon, 90.0, 3.0)
        assertEquals(3.0, Geo.distanceMeters(lat, lon, east.first, east.second), 0.05)
    }

    @Test
    fun bearingToNorthIsZeroAndToEastIsNinety() {
        val lat = 30.0
        val lon = 31.0
        val north = Geo.destination(lat, lon, 0.0, 20.0)
        val east = Geo.destination(lat, lon, 90.0, 20.0)
        assertEquals(0.0, Geo.bearingDeg(lat, lon, north.first, north.second), 0.5)
        assertEquals(90.0, Geo.bearingDeg(lat, lon, east.first, east.second), 0.5)
    }

    @Test
    fun distanceTextUsesOneDecimalUnderTenMetres() {
        val text = Geo.formatDistance(4.26)
        assertTrue("expected one decimal in $text", text.contains("4.3 m"))
    }

    @Test
    fun distanceTextUsesKilometresAboveOneThousandMetres() {
        assertTrue(Geo.formatDistance(1234.0).contains("1.23 km"))
    }

    @Test
    fun coordinatesKeepSevenDecimals() {
        assertEquals("30.0444000", Geo.formatCoord(30.0444))
    }

    @Test
    fun tileNumbersForCairoAreInRange() {
        val (x, y) = TileProbe.tileXY(30.0444, 31.2357, 15)
        val n = 1 shl 15
        assertTrue(x in 0 until n)
        assertTrue(y in 0 until n)
        assertTrue(TileProbe.tileUrl(30.0444, 31.2357).startsWith("https://tile.openstreetmap.org/15/"))
    }
}
