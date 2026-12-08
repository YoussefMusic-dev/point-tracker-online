package com.pointtracker.online.data.share

import android.content.Context
import android.content.Intent
import java.util.Locale

/**
 * What the share sheet carries: the name if there is one, the exact coordinates, and a map link
 * that opens at that point. Nothing else, so the person receiving it has what they need to find
 * the place.
 */
object ShareText {

    fun coords(lat: Double, lon: Double): String =
        String.format(Locale.US, "%.5f, %.5f", lat, lon)

    fun mapLink(lat: Double, lon: Double, zoom: Int = 18): String = String.format(
        Locale.US,
        "https://www.openstreetmap.org/?mlat=%.5f&mlon=%.5f#map=%d/%.5f/%.5f",
        lat,
        lon,
        zoom,
        lat,
        lon
    )

    fun message(name: String?, lat: Double, lon: Double): String {
        val clean = name?.trim().orEmpty()
        val builder = StringBuilder()
        if (clean.isNotEmpty()) {
            builder.append(clean).append('\n')
        }
        builder.append(coords(lat, lon)).append('\n')
        builder.append(mapLink(lat, lon))
        return builder.toString()
    }
}

/** Builds the share intent. Kept apart from the screen so a test can read exactly what it carries. */
object ShareIntent {

    fun build(subject: String, name: String?, lat: Double, lon: Double): Intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, ShareText.message(name, lat, lon))
        }

    fun show(context: Context, chooserTitle: String, subject: String, name: String?, lat: Double, lon: Double) {
        val chooser = Intent.createChooser(build(subject, name, lat, lon), chooserTitle)
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }
}
