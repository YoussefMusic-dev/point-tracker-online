package com.pointtracker.online.data.route

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Keeps the last few walking routes on the phone, so asking again for the same two points costs
 * nothing and an answer that already arrived still works when the server is having a bad day.
 * Ten entries is a few kilobytes and covers walking back and forth between the same places.
 */
class RouteCacheStore(context: Context) {

    private val prefs = context.getSharedPreferences("pointtracker-online-routes", Context.MODE_PRIVATE)

    fun key(aLat: Double, aLon: Double, bLat: Double, bLon: Double): String = String.format(
        Locale.US,
        "%.4f,%.4f|%.5f,%.5f",
        aLat, aLon, bLat, bLon
    )

    fun get(key: String): WalkingRoute? {
        val raw = prefs.getString(KEY, null) ?: return null
        return try {
            val entries = JSONArray(raw)
            for (i in 0 until entries.length()) {
                val entry = entries.getJSONObject(i)
                if (entry.optString("key") != key) continue
                val pointsJson = entry.optJSONArray("points") ?: return null
                val points = ArrayList<Pair<Double, Double>>(pointsJson.length())
                for (p in 0 until pointsJson.length()) {
                    val pair = pointsJson.getJSONArray(p)
                    points.add(Pair(pair.getDouble(0), pair.getDouble(1)))
                }
                if (points.size < 2) return null
                return WalkingRoute(
                    points = points,
                    distanceM = entry.optDouble("distance", 0.0),
                    durationS = entry.optDouble("duration", 0.0),
                    fromCache = true
                )
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    fun put(key: String, route: WalkingRoute) {
        val entries = ArrayList<JSONObject>()
        val points = JSONArray()
        route.points.forEach { points.put(JSONArray().put(it.first).put(it.second)) }
        entries.add(
            JSONObject()
                .put("key", key)
                .put("distance", route.distanceM)
                .put("duration", route.durationS)
                .put("points", points)
                .put("at", System.currentTimeMillis())
        )
        val raw = prefs.getString(KEY, null)
        if (raw != null) {
            try {
                val existing = JSONArray(raw)
                for (i in 0 until existing.length()) {
                    val entry = existing.getJSONObject(i)
                    if (entry.optString("key") != key && entries.size < MAX_ENTRIES) entries.add(entry)
                }
            } catch (_: Throwable) {
            }
        }
        prefs.edit().putString(KEY, JSONArray(entries).toString()).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY).apply()
    }

    private companion object {
        const val KEY = "routes"
        const val MAX_ENTRIES = 10
    }
}
