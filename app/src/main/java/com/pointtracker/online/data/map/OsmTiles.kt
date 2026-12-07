package com.pointtracker.online.data.map

import com.pointtracker.online.PointTrackerOnlineApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.tan
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.MapTileIndex

/**
 * The OpenStreetMap standard raster tiles: free, no account, no API key, no billing.
 *
 * The tile usage policy asks for a unique user agent, visible attribution and a local cache, and
 * forbids prefetching. The user agent is set once in [PointTrackerOnlineApp], the attribution is
 * drawn on the map, and the app never downloads tiles the user is not looking at.
 */
class OsmStandardTileSource : OnlineTileSourceBase(
    "OSM Standard",
    0,
    19,
    256,
    ".png",
    arrayOf(PointTrackerOnlineApp.TILE_URL)
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        return baseUrl + z + "/" + x + "/" + y + mImageFilenameEnding
    }
}

data class ProbeResult(
    val ok: Boolean,
    val millis: Long,
    val code: Int,
    val error: String?,
    val atMs: Long = System.currentTimeMillis()
)

/**
 * Fetches one tile for the current map centre to find out whether the map server is reachable and
 * how fast it answers. This is the only extra request the app makes, it is made only when the map
 * opens, when the connection changes, when the user asks again, or after a failure, and it is the
 * same tile the map itself is showing.
 */
object TileProbe {

    fun tileXY(lat: Double, lon: Double, z: Int): Pair<Int, Int> {
        val n = 1 shl z
        val x = (((lon + 180.0) / 360.0) * n).toInt().coerceIn(0, n - 1)
        val latRad = Math.toRadians(lat.coerceIn(-85.05, 85.05))
        val y = ((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n).toInt().coerceIn(0, n - 1)
        return Pair(x, y)
    }

    fun tileUrl(lat: Double, lon: Double, z: Int = 15): String {
        val (x, y) = tileXY(lat, lon, z)
        return PointTrackerOnlineApp.TILE_URL + z + "/" + x + "/" + y + ".png"
    }

    suspend fun probe(lat: Double, lon: Double, z: Int = 15, timeoutMs: Int = 8000): ProbeResult =
        withContext(Dispatchers.IO) {
            val url = tileUrl(lat, lon, z)
            val started = System.currentTimeMillis()
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = timeoutMs
                    readTimeout = timeoutMs
                    instanceFollowRedirects = true
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", PointTrackerOnlineApp.USER_AGENT)
                    setRequestProperty("Accept", "image/png,image/*;q=0.8")
                }
                val code = conn.responseCode
                val bytes = conn.inputStream.use { it.readBytes() }
                val ok = code in 200..299 && bytes.size > 200
                ProbeResult(ok, System.currentTimeMillis() - started, code, if (ok) null else "HTTP $code")
            } catch (t: Throwable) {
                ProbeResult(false, System.currentTimeMillis() - started, -1, t.message ?: t::class.java.simpleName)
            } finally {
                try {
                    conn?.disconnect()
                } catch (_: Throwable) {
                }
            }
        }
}
