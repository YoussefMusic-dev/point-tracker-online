package com.pointtracker.online

import com.pointtracker.online.data.route.ValhallaRouter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The shape decoder, checked against a real answer captured from the routing server. If the
 * decoding ever drifts, this fails here rather than on the phone.
 */
class RouteAnswerTest {

    // A real pedestrian route: Tahrir Square to the other side of it, 1.234 km, 982 s.
    private val shape = "giwhx@wmmqz@cBXcEI{DaAs@]cSbBwNpB{BZ}B^eKfEsJdFgGpDgC`A{ClAoEfBkAcAkAgBo@qBw@kCk@qIAa@FgC|@mI|D{T`BgJ`AqF~AgJvHgg@fEmYhL}m@lIep@`@_Dn^xPe@eWy@}XGcI?wBzAgk@dBan@JaDNwDFaB^uC~Fs^rF{]|BaN|@sFpBiMvDaVvC}NbCcQ`P@"

    @Test
    fun theShapeDecodesToThePlaceItStartsAndEnds() {
        val points = ValhallaRouter.decodePolyline6(shape)
        assertTrue("the shape decoded to almost nothing", points.size > 20)
        assertEquals(30.044324, points.first().first, 0.00001)
        assertEquals(31.235308, points.first().second, 0.00001)
        assertEquals(30.043801, points.last().first, 0.00001)
        assertEquals(31.243935, points.last().second, 0.00001)
    }

    @Test
    fun everyRequestSaysWhoIsAsking() {
        val headers = ValhallaRouter.headers()
        assertEquals(
            "the request does not identify the app with X-Client-Id",
            ValhallaRouter.CLIENT_ID,
            headers["X-Client-Id"]
        )
        assertTrue("the client id is empty", !headers["X-Client-Id"].isNullOrBlank())
        assertTrue(
            "the user agent does not name the app: " + headers["User-Agent"],
            headers["User-Agent"]?.contains("PointTrackerOnline") == true
        )
    }

    @Test
    fun everyDecodedPointIsInsideCairo() {
        val points = ValhallaRouter.decodePolyline6(shape)
        points.forEach { point ->
            assertTrue("a decoded point fell outside Cairo: $point", point.first in 29.9..30.2)
            assertTrue("a decoded point fell outside Cairo: $point", point.second in 31.1..31.4)
        }
    }
}
