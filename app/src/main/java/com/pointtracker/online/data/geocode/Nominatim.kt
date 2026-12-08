package com.pointtracker.online.data.geocode

import com.pointtracker.online.PointTrackerOnlineApp
import com.pointtracker.online.core.Geo
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/**
 * Place search, from OpenStreetMap's Nominatim server: free, no account, no key.
 *
 * Their usage policy (https://operations.osmfoundation.org/policies/nominatim/) is strict and this
 * client follows it exactly:
 *  - one request per second at most, enforced here, not hoped for;
 *  - a user agent and an X-Client-Id that name this app, because a stock library user agent is
 *    explicitly not enough;
 *  - no auto-complete: the policy forbids search-as-you-type outright, so a search only runs when
 *    the user submits it, never on every keystroke;
 *  - results are cached on the phone so the same search is never sent twice;
 *  - the server address is a setting, because the policy asks that the service can be switched
 *    without shipping a new build.
 */
object Nominatim {

    const val DEFAULT_URL = "https://nominatim.openstreetmap.org/search"

    /** Reverse geocoding: the same server, the other direction. */
    const val REVERSE_URL = "https://nominatim.openstreetmap.org/reverse"
    const val CLIENT_ID = "github.com/YoussefMusic-dev/point-tracker-online"

    /** Their absolute maximum is one request a second; we leave a margin on top of it. */
    const val MIN_GAP_MS = 1_100L

    @Volatile
    var baseUrl: String = DEFAULT_URL

    /** Counts the real network searches this process has made, so the cadence can be shown. */
    private val requests = AtomicInteger(0)

    private val lock = Any()
    private var lastRequestAtMs = 0L

    fun requestCount(): Int = requests.get()

    fun resetRequestCount() = requests.set(0)

    fun headers(): Map<String, String> = linkedMapOf(
        "Accept" to "application/json",
        "User-Agent" to PointTrackerOnlineApp.USER_AGENT,
        "X-Client-Id" to CLIENT_ID
    )

    fun searchUrl(
        query: String,
        language: String,
        limit: Int = 8,
        near: Pair<Double, Double>? = null
    ): String {
        val languageTag = if (language == "ar") "ar,en" else "en,ar"
        val bias = if (near == null) "" else {
            // A viewbox only leans the answer toward where he is standing; it never hides the rest,
            // so a street in another city is still found, it just cannot win by accident.
            val lat = near.first
            val lon = near.second
            "&viewbox=" + String.format(java.util.Locale.US, "%.4f,%.4f,%.4f,%.4f", lon - 0.7, lat + 0.5, lon + 0.7, lat - 0.5) +
                "&bounded=0"
        }
        return baseUrl +
            "?q=" + URLEncoder.encode(query, "UTF-8") +
            "&format=jsonv2&addressdetails=1&limit=" + limit + bias +
            "&accept-language=" + URLEncoder.encode(languageTag, "UTF-8")
    }

    /**
     * Runs one search. Call it from a background thread; it waits out the one-second rule itself
     * rather than firing early and hoping the server does not mind.
     */
    fun search(
        query: String,
        language: String,
        limit: Int = 8,
        connectTimeoutMs: Int = 5_000,
        readTimeoutMs: Int = 8_000,
        near: Pair<Double, Double>? = null
    ): Result<List<GeoResult>> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return Result.success(emptyList())
        return try {
            waitForTheRateLimit()
            val connection = (URL(searchUrl(trimmed, language, limit, near)).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                headers().forEach { (name, value) -> setRequestProperty(name, value) }
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    val text = connection.errorStream?.bufferedReader()?.use(BufferedReader::readText) ?: ""
                    return Result.failure(GeocodeException("the search server answered $code $text"))
                }
                val text = connection.inputStream.bufferedReader().use(BufferedReader::readText)
                Result.success(rankFor(parse(text), near))
            } finally {
                connection.disconnect()
            }
        } catch (e: Throwable) {
            Result.failure(GeocodeException(e.message ?: e.javaClass.simpleName, e))
        }
    }

    private fun waitForTheRateLimit() {
        synchronized(lock) {
            val since = System.currentTimeMillis() - lastRequestAtMs
            if (since < MIN_GAP_MS) Thread.sleep(MIN_GAP_MS - since)
            lastRequestAtMs = System.currentTimeMillis()
            requests.incrementAndGet()
        }
    }


    /** The reverse endpoint that belongs to whichever server the settings point at. */
    fun reverseBase(): String {
        val clean = baseUrl.trim().trimEnd('/')
        return when {
            clean.endsWith("/search") -> clean.dropLast("/search".length) + "/reverse"
            clean.contains("/search?") -> clean.substringBefore("/search?") + "/reverse"
            clean.endsWith("/reverse") -> clean
            else -> clean.substringBeforeLast('/') + "/reverse"
        }
    }

    fun reverseUrl(lat: Double, lon: Double, language: String): String {
        val languageTag = if (language == "ar") "ar,en" else "en,ar"
        return reverseBase() +
            "?lat=" + String.format(Locale.US, "%.4f", lat) +
            "&lon=" + String.format(Locale.US, "%.4f", lon) +
            "&format=jsonv2&addressdetails=1&zoom=18" +
            "&accept-language=" + URLEncoder.encode(languageTag, "UTF-8")
    }

    /**
     * Names the point the user is standing on. The coordinates are rounded to four decimals before
     * they are sent, so a few metres of GPS drift cannot fire a second request. Call it from a
     * background thread. A point with no name comes back as success with null, not as a failure.
     */
    fun reverse(
        lat: Double,
        lon: Double,
        language: String,
        connectTimeoutMs: Int = 4_000,
        readTimeoutMs: Int = 6_000
    ): Result<GeoResult?> {
        return try {
            waitForTheRateLimit()
            val connection = (URL(reverseUrl(lat, lon, language)).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                headers().forEach { (name, value) -> setRequestProperty(name, value) }
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    val text = connection.errorStream?.bufferedReader()?.use(BufferedReader::readText) ?: ""
                    return Result.failure(GeocodeException("the place server answered $code $text"))
                }
                val text = connection.inputStream.bufferedReader().use(BufferedReader::readText)
                Result.success(parseOne(text))
            } finally {
                connection.disconnect()
            }
        } catch (e: Throwable) {
            Result.failure(GeocodeException(e.message ?: e.javaClass.simpleName, e))
        }
    }

    /** The reverse endpoint answers with one object, not a list; it is parsed by the same rules. */
    fun parseOne(json: String): GeoResult? {
        val trimmed = json.trim()
        if (trimmed.isEmpty() || trimmed == "{}") return null
        if (trimmed.startsWith("{")) {
            val single = org.json.JSONObject(trimmed)
            if (single.has("error") || single.optString("lat").isBlank()) return null
            return parse("[" + trimmed + "]").firstOrNull()
        }
        return parse(trimmed).firstOrNull()
    }

    /**
     * Fills in the distance for every result and puts the places near him first, so a street of the
     * same name in another city cannot be the row he taps by accident. The rest keep the server's
     * own order underneath.
     */
    fun rankFor(items: List<GeoResult>, near: Pair<Double, Double>?): List<GeoResult> {
        if (near == null) return items
        val withDistance = items.map { item ->
            item.copy(distanceM = Geo.distanceMeters(near.first, near.second, item.lat, item.lon))
        }
        val (close, far) = withDistance.partition { (it.distanceM ?: Double.MAX_VALUE) <= 25_000.0 }
        return close.sortedBy { it.distanceM } + far
    }

    fun parse(json: String): List<GeoResult> {
        val array = JSONArray(json)
        val out = ArrayList<GeoResult>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val lat = item.optString("lat").toDoubleOrNull() ?: continue
            val lon = item.optString("lon").toDoubleOrNull() ?: continue
            val display = item.optString("display_name").ifBlank { item.optString("name") }
            if (display.isBlank()) continue
            val addressObject = item.optJSONObject("address")
            out.add(
                GeoResult(
                    name = nameOf(item, addressObject, display),
                    address = shortAddress(addressObject, display),
                    displayName = display,
                    lat = lat,
                    lon = lon,
                    city = cityOf(addressObject)
                )
            )
        }
        return out
    }

    /** The city, town, village or district a result sits in, whichever the server gave. */
    private fun cityOf(address: JSONObject?): String {
        if (address == null) return ""
        for (key in listOf("city", "town", "village", "municipality", "suburb", "district", "county", "state")) {
            val value = address.optString(key)
            if (value.isNotBlank()) return value
        }
        return ""
    }

    /** The name a person would use: the place's own name, else the first part of the address. */
    private fun nameOf(item: JSONObject, address: JSONObject?, display: String): String {
        val own = item.optString("name")
        if (own.isNotBlank()) return own
        address?.let { a ->
            for (key in listOf("amenity", "shop", "tourism", "building", "road", "neighbourhood", "suburb")) {
                val value = a.optString(key)
                if (value.isNotBlank()) return value
            }
        }
        return display.split(",").firstOrNull()?.trim() ?: display
    }

    /** A short second line so two places with the same name can be told apart. */
    private fun shortAddress(address: JSONObject?, display: String): String {
        if (address == null) {
            return display.split(",").drop(1).take(2).joinToString(",") { it.trim() }
        }
        val parts = ArrayList<String>()
        for (key in listOf("road", "suburb", "neighbourhood", "city", "town", "village", "state", "country")) {
            val value = address.optString(key)
            if (value.isNotBlank() && parts.none { it == value }) parts.add(value)
            if (parts.size >= 3) break
        }
        return if (parts.isEmpty()) display.split(",").drop(1).take(2).joinToString(",") { it.trim() }
        else parts.joinToString(", ")
    }
}

class GeocodeException(message: String, cause: Throwable? = null) : Exception(message, cause)
