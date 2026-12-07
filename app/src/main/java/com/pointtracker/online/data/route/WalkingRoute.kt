package com.pointtracker.online.data.route

/** A walking route between the two points, as the routing server drew it. */
data class WalkingRoute(
    val points: List<Pair<Double, Double>>,
    val distanceM: Double,
    val durationS: Double,
    val fromCache: Boolean = false
) {
    val minutes: Int get() = Math.round(durationS / 60.0).toInt()
}

/**
 * What the app currently knows about the walking route. [Unavailable] is not an error state: the
 * straight line and the compass carry on, and the card says one plain sentence about it.
 */
sealed class RouteState {
    object None : RouteState()
    object Loading : RouteState()
    data class Ready(val route: WalkingRoute) : RouteState()
    data class Unavailable(val reason: String) : RouteState()
}
