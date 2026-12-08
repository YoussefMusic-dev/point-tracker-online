package com.pointtracker.online.data.route

import com.pointtracker.online.PointTrackerOnlineApp
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * The walking route, from a free public routing server that needs no account and no key.
 *
 * It is Valhalla rather than OSRM because the public OSRM demo server only carries the car
 * profile: ask it for a foot route and it answers with driving distance and driving speed.
 *
 * The server is run by FOSSGIS on donations. Its terms ask for an identifying user agent, the
 * OpenStreetMap credit (already on the map), at most one request per second, and no bulk use, so
 * the app asks once when the two points change, never while the user is only looking around, and
 * keeps the answer. It can throttle or vanish without notice, which is why every caller has to
 * cope with [Result.failure] and fall back to the straight line.
 */
object ValhallaRouter {

    /** One place to change the server. Not spread through the UI. */
    @Volatile
    var baseUrl: String = "https://valhalla1.openstreetmap.de/route"

    /**
     * The Valhalla project asks every published app that uses the public demo server to identify
     * itself with an X-Client-Id header (and to say hello in their Github Discussions). This is the
     * app's own address, not an invented domain.
     */
    const val CLIENT_ID = "github.com/YoussefMusic-dev/point-tracker-online"

    private const val CONNECT_TIMEOUT_MS = 5_000
    private const val READ_TIMEOUT_MS = 8_000

    /**
     * Every request carries who we are: a user agent that names the app, and the X-Client-Id the
     * Valhalla project asks published apps to send.
     */
    fun headers(): Map<String, String> = linkedMapOf(
        "Content-Type" to "application/json; charset=utf-8",
        "Accept" to "application/json",
        "User-Agent" to PointTrackerOnlineApp.USER_AGENT,
        "X-Client-Id" to CLIENT_ID
    )

    /**
     * A walking route, with one retry: the public routing server drops a request now and then, and
     * a person tapping for a route should not be told there is none because of one bad answer.
     */
    fun fetch(
        aLat: Double,
        aLon: Double,
        bLat: Double,
        bLon: Double,
        connectTimeoutMs: Int = CONNECT_TIMEOUT_MS,
        readTimeoutMs: Int = READ_TIMEOUT_MS
    ): Result<WalkingRoute> {
        val first = attempt(aLat, aLon, bLat, bLon, connectTimeoutMs, readTimeoutMs)
        if (first.isSuccess) return first
        Thread.sleep(1_500)
        val second = attempt(aLat, aLon, bLat, bLon, connectTimeoutMs, readTimeoutMs)
        return if (second.isSuccess) second else first
    }

    private fun attempt(
        aLat: Double,
        aLon: Double,
        bLat: Double,
        bLon: Double,
        connectTimeoutMs: Int = CONNECT_TIMEOUT_MS,
        readTimeoutMs: Int = READ_TIMEOUT_MS
    ): Result<WalkingRoute> {
        return try {
            val body = JSONObject()
                .put(
                    "locations",
                    org.json.JSONArray()
                        .put(JSONObject().put("lat", aLat).put("lon", aLon))
                        .put(JSONObject().put("lat", bLat).put("lon", bLon))
                )
                .put("costing", "pedestrian")
                .put("directions_options", JSONObject().put("units", "kilometers"))
                .toString()

            val connection = (URL(baseUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                doOutput = true
                headers().forEach { (name, value) -> setRequestProperty(name, value) }
            }
            try {
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                if (code !in 200..299) {
                    val text = connection.errorStream?.bufferedReader()?.use(BufferedReader::readText) ?: ""
                    return Result.failure(RouteException("the server answered $code $text"))
                }
                val text = connection.inputStream.bufferedReader().use(BufferedReader::readText)
                Result.success(parse(text))
            } finally {
                connection.disconnect()
            }
        } catch (e: Throwable) {
            Result.failure(RouteException(e.message ?: e.javaClass.simpleName, e))
        }
    }

    fun parse(json: String): WalkingRoute {
        val trip = JSONObject(json).optJSONObject("trip") ?: throw RouteException("no route in the answer")
        val summary = trip.optJSONObject("summary")
        val legs = trip.optJSONArray("legs") ?: throw RouteException("no legs in the answer")
        if (legs.length() == 0) throw RouteException("empty route")

        val points = ArrayList<Pair<Double, Double>>()
        var distanceKm = 0.0
        var durationS = 0.0
        for (i in 0 until legs.length()) {
            val leg = legs.getJSONObject(i)
            val legSummary = leg.optJSONObject("summary")
            distanceKm += legSummary?.optDouble("length", 0.0) ?: 0.0
            durationS += legSummary?.optDouble("time", 0.0) ?: 0.0
            val shape = leg.optString("shape", "")
            if (shape.isNotEmpty()) points.addAll(decodePolyline6(shape))
        }
        if (summary != null) {
            if (distanceKm <= 0.0) distanceKm = summary.optDouble("length", 0.0)
            if (durationS <= 0.0) durationS = summary.optDouble("time", 0.0)
        }
        if (points.size < 2) throw RouteException("the route had no shape")
        return WalkingRoute(points = points, distanceM = distanceKm * 1000.0, durationS = durationS)
    }

    /**
     * Valhalla sends the shape as an encoded polyline with six decimals, latitude first.
     * Standard algorithm, no library needed.
     */
    fun decodePolyline6(encoded: String): List<Pair<Double, Double>> {
        val out = ArrayList<Pair<Double, Double>>()
        var index = 0
        var lat = 0
        var lon = 0
        while (index < encoded.length) {
            var shift = 0
            var result = 0
            var b: Int
            do {
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20)
            lat += if (result and 1 != 0) (result shr 1).inv() else (result shr 1)

            shift = 0
            result = 0
            do {
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20)
            lon += if (result and 1 != 0) (result shr 1).inv() else (result shr 1)

            out.add(Pair(lat / 1e6, lon / 1e6))
        }
        return out
    }
}

class RouteException(message: String, cause: Throwable? = null) : Exception(message, cause)
