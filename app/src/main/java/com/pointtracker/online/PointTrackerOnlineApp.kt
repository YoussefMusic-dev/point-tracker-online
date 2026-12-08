package com.pointtracker.online

import android.app.Application
/**
 * Application entry point.
 *
 * The map requests carry this app's own user agent, the way the tile server's terms ask for.
 */
class PointTrackerOnlineApp : Application() {
    override fun onCreate() {
        super.onCreate()
    }

    companion object {
        /** Names the app and a contact URL on every map request. */
        const val USER_AGENT = "PointTrackerOnline/1.0.2 (+https://github.com/YoussefMusic-dev/point-tracker-online)"

        /** The vector tile source. Free, no account, no key, no card, no limit. */
        const val TILE_URL = "https://tiles.openfreemap.org/planet"

        const val ATTRIBUTION = "OpenFreeMap \u00b7 \u00a9 OpenStreetMap contributors"
    }
}
