package com.pointtracker.online

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pointtracker.online.data.route.ValhallaRouter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The walking router, asked from the device the way the app asks it. This is the check that the
 * public server is answering this app and that the answer is a real walking route, not a car route
 * with a walking label.
 */
@RunWith(AndroidJUnit4::class)
class RoutingTest {

    private val shape = "giwhx@wmmqz@cBXcEI{DaAs@]cSbBwNpB{BZ}B^eKfEsJdFgGpDgC`A{ClAoEfBkAcAkAgBo@qBw@kCk@qIAa@FgC|@mI|D{T`BgJ`AqF~AgJvHgg@fEmYhL}m@lIep@`@_Dn^xPe@eWy@}XGcI?wBzAgk@dBan@JaDNwDFaB^uC~Fs^rF{]|BaN|@sFpBiMvDaVvC}NbCcQ`P@"

    @Test
    fun thePublicRouterAnswersWithAWalkingRoute() {
        // Tahrir Square to a point about 1.2 km away on foot.
        val result = runBlocking { ValhallaRouter.fetch(30.0444, 31.2357, 30.0438, 31.2441) }
        val route = result.getOrNull()
        assertTrue("the routing server did not answer: ${result.exceptionOrNull()?.message}", route != null)
        println("route distance=${route!!.distanceM} duration=${route.durationS} points=${route.points.size}")
        assertTrue("the route has no shape", route.points.size > 5)
        assertTrue("the route distance looks wrong: ${route.distanceM}", route.distanceM > 200.0)
        // Walking pace: 0.6 to 2.0 metres per second. A car route would come back far faster.
        val speed = route.distanceM / route.durationS.coerceAtLeast(1.0)
        println("route speed=$speed m/s")
        assertTrue("this is not a walking speed ($speed m/s), so it is not a walking route", speed in 0.4..2.5)
    }

    @Test
    fun aRealAnswerBecomesARouteWithItsOwnDistanceAndTime() {
        val json = "{\"trip\":{\"summary\":{\"length\":1.234,\"time\":982.322}," +
            "\"legs\":[{\"summary\":{\"length\":1.234,\"time\":982.322},\"shape\":\"$shape\"}]}}"
        val route = ValhallaRouter.parse(json)
        assertEquals(1234.0, route.distanceM, 1.0)
        assertEquals(982.0, route.durationS, 1.0)
        assertEquals(16, route.minutes)
        assertTrue("the route has no shape to draw", route.points.size > 20)

        val failed = runCatching {
            ValhallaRouter.parse("{\"error_code\":171,\"error\":\"No path could be found\"}")
        }
        assertTrue("a routeless answer was accepted", failed.isFailure)
    }
}
