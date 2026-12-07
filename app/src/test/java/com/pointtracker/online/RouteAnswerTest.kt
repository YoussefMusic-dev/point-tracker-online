package com.pointtracker.online

import com.pointtracker.online.data.route.ValhallaRouter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The routing answer, checked against a real one captured from the server. If the decoder or the
 * field names ever drift, this fails here rather than on the phone.
 */
@RunWith(RobolectricTestRunner::class)
class RouteAnswerTest {

    // A real pedestrian route: Tahrir Square to the other side of it, 1.234 km, 982 s.
    private val shape = "giwhx@wmmqz@cBXcEI{DaAs@]cSbBwNpB{BZ}B^eKfEsJdFgGpDgC`A{ClAoEfBkAcAkAgBo@qBw@kCk@qIAa@FgC|@mI|D{T`BgJ`AqF~AgJvHgg@fEmYhL}m@lIep@`@_Dn^xPe@eWy@}XGcI?wBzAgk@dBan@JaDNwDFaB^uC~Fs^rF{]|BaN|@sFpBiMvDaVvC}N"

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
    fun aRealAnswerBecomesARouteWithItsOwnDistanceAndTime() {
        val json = """
            {"trip":{"summary":{"length":1.234,"time":982.322},
            "legs":[{"summary":{"length":1.234,"time":982.322},"shape":"$shape"}]}}
        """.trimIndent()
        val route = ValhallaRouter.parse(json)
        assertEquals(1234.0, route.distanceM, 1.0)
        assertEquals(982.0, route.durationS, 1.0)
        assertEquals(16, route.minutes)
        assertTrue("the route has no shape to draw", route.points.size > 20)
    }

    @Test
    fun anAnswerWithNoRouteIsRejectedInsteadOfDrawn() {
        val failed = runCatching { ValhallaRouter.parse("""{"error_code":171,"error":"No path could be found"}""") }
        assertTrue("a routeless answer was accepted", failed.isFailure)
    }
}
