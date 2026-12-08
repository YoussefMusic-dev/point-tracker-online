package com.pointtracker.online.data.geocode

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Remembers recent searches on the phone. The Nominatim policy says clients that keep asking the
 * same query can be treated as faulty and blocked, so the same search is answered from here and
 * never sent twice.
 */
class GeocodeCache(context: Context) {

    private val prefs = context.getSharedPreferences("pointtracker-online-search", Context.MODE_PRIVATE)

    fun key(query: String, language: String): String =
        language.lowercase(Locale.US) + "|" + query.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")

    fun get(query: String, language: String): List<GeoResult>? {
        val raw = prefs.getString(KEY, null) ?: return null
        return try {
            val entries = JSONArray(raw)
            val wanted = key(query, language)
            for (i in 0 until entries.length()) {
                val entry = entries.getJSONObject(i)
                if (entry.optString("key") != wanted) continue
                val items = entry.optJSONArray("items") ?: return null
                val out = ArrayList<GeoResult>(items.length())
                for (j in 0 until items.length()) {
                    val item = items.getJSONObject(j)
                    out.add(
                        GeoResult(
                            name = item.optString("name"),
                            address = item.optString("address"),
                            displayName = item.optString("display"),
                            lat = item.optDouble("lat"),
                            lon = item.optDouble("lon")
                        )
                    )
                }
                return out
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    fun put(query: String, language: String, results: List<GeoResult>) {
        val items = JSONArray()
        results.forEach { result ->
            items.put(
                JSONObject()
                    .put("name", result.name)
                    .put("address", result.address)
                    .put("display", result.displayName)
                    .put("lat", result.lat)
                    .put("lon", result.lon)
            )
        }
        val entry = JSONObject()
            .put("key", key(query, language))
            .put("at", System.currentTimeMillis())
            .put("items", items)

        val entries = ArrayList<JSONObject>()
        entries.add(entry)
        val raw = prefs.getString(KEY, null)
        if (raw != null) {
            try {
                val existing = JSONArray(raw)
                for (i in 0 until existing.length()) {
                    val old = existing.getJSONObject(i)
                    if (old.optString("key") != entry.optString("key") && entries.size < MAX_ENTRIES) {
                        entries.add(old)
                    }
                }
            } catch (_: Throwable) {
            }
        }
        prefs.edit().putString(KEY, JSONArray(entries).toString()).apply()
    }

    /**
     * The name of a point the user already asked about. The key rounds the coordinates to four
     * decimals, about eleven metres, so standing still never sends a second request.
     */
    fun getHere(lat: Double, lon: Double, language: String): GeoResult? {
        val raw = prefs.getString(HERE_KEY, null) ?: return null
        val wanted = hereKey(lat, lon, language)
        return try {
            val entries = JSONArray(raw)
            for (i in 0 until entries.length()) {
                val entry = entries.getJSONObject(i)
                if (entry.optString("key") != wanted) continue
                return GeoResult(
                    name = entry.optString("name"),
                    address = entry.optString("address"),
                    displayName = entry.optString("display"),
                    lat = entry.optDouble("lat"),
                    lon = entry.optDouble("lon")
                )
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    fun putHere(lat: Double, lon: Double, language: String, result: GeoResult) {
        val entry = JSONObject()
            .put("key", hereKey(lat, lon, language))
            .put("name", result.name)
            .put("address", result.address)
            .put("display", result.displayName)
            .put("lat", result.lat)
            .put("lon", result.lon)
        val entries = ArrayList<JSONObject>()
        entries.add(entry)
        val raw = prefs.getString(HERE_KEY, null)
        if (raw != null) {
            try {
                val existing = JSONArray(raw)
                for (i in 0 until existing.length()) {
                    val old = existing.getJSONObject(i)
                    if (old.optString("key") != entry.optString("key") && entries.size < MAX_HERE) {
                        entries.add(old)
                    }
                }
            } catch (_: Throwable) {
            }
        }
        prefs.edit().putString(HERE_KEY, JSONArray(entries).toString()).apply()
    }

    fun hereKey(lat: Double, lon: Double, language: String): String =
        language.lowercase(Locale.US) + "|" +
            String.format(Locale.US, "%.4f", lat) + "," + String.format(Locale.US, "%.4f", lon)

    fun clear() = prefs.edit().remove(KEY).remove(HERE_KEY).apply()

    private companion object {
        const val KEY = "searches"
        const val MAX_ENTRIES = 50
        const val HERE_KEY = "here"
        const val MAX_HERE = 40
    }
}
