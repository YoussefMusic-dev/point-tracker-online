package com.pointtracker.online.data.geocode

/**
 * One place the search found: the name to show, a short address so two similar names can be told
 * apart, and the exact coordinates the server gave for it.
 */
data class GeoResult(
    val name: String,
    val address: String,
    val displayName: String,
    val lat: Double,
    val lon: Double,
    /** The city, town or district the place sits in, so a far match cannot be picked blind. */
    val city: String = "",
    /** How far the place is from the person searching, when the app knows where he is. */
    val distanceM: Double? = null
)

/** What the search is doing right now. Failure is a sentence, never a dialog. */
sealed class SearchState {
    object Idle : SearchState()
    object Searching : SearchState()
    data class Results(
        val query: String,
        val items: List<GeoResult>,
        val fromCache: Boolean
    ) : SearchState()
    data class Failed(val query: String, val message: String) : SearchState()
}

/**
 * The name of the place the user is standing in, asked for when he taps the GPS control. The sheet
 * falls back to the coordinates when there is no name, so it is never blank.
 */
sealed class HereState {
    object Idle : HereState()
    object Naming : HereState()
    data class Named(val name: String, val address: String, val lat: Double, val lon: Double) : HereState()
    data class Failed(val message: String) : HereState()
}
