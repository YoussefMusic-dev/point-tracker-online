package com.pointtracker.online

import android.app.Application
import android.content.Context
import org.osmdroid.config.Configuration

/**
 * Application entry point. osmdroid is configured once here.
 *
 * The tile requests carry this app's own user agent: the OpenStreetMap tile usage policy requires a
 * unique, contactable identifier and blocks library defaults, so it is set before any map is built.
 */
class PointTrackerOnlineApp : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            val prefs = getSharedPreferences("osmdroid", Context.MODE_PRIVATE)
            Configuration.getInstance().load(this, prefs)
            Configuration.getInstance().userAgentValue = USER_AGENT
        } catch (_: Throwable) {
            // A map that cannot be configured must not stop the app from opening.
        }
    }

    companion object {
        /** Required by the OpenStreetMap tile policy: names the app and a contact URL. */
        const val USER_AGENT = "PointTrackerOnline/1.0.1 (+https://github.com/YoussefMusic-dev/point-tracker-online)"

        /** The map tile server. Free, no account, no key, no billing. */
        const val TILE_URL = "https://tile.openstreetmap.org/"

        const val ATTRIBUTION = "\u00a9 OpenStreetMap contributors"
    }
}
