package ir.gashtino.app.core.geo

import kotlin.math.ceil

/** A deliberately approximate route estimate that never needs a network or map tiles. */
data class OfflineRoutePlan(
    val legCount: Int,
    val distanceMeters: Double,
    val durationMinutes: Int,
)

object OfflineRoutePlanner {
    /**
     * Estimates a route from ordered waypoints. Great-circle legs are inflated slightly
     * to avoid presenting straight-line distance as road distance; no turn instructions
     * or live traffic are implied.
     */
    fun plan(points: List<GeoPoint>, transport: String): OfflineRoutePlan? {
        if (points.size < 2) return null
        val straightMeters = points.zipWithNext().sumOf { (a, b) -> Geo.distanceMeters(a, b) }
        val roadFactor = when (transport) {
            "walk" -> 1.12
            "bicycle" -> 1.18
            else -> 1.28
        }
        val speedKmh = when (transport) {
            "walk" -> 4.5
            "bicycle" -> 15.0
            else -> 55.0
        }
        val distanceMeters = straightMeters * roadFactor
        val durationMinutes = ceil(distanceMeters / 1_000.0 / speedKmh * 60.0).toInt().coerceAtLeast(1)
        return OfflineRoutePlan(points.size - 1, distanceMeters, durationMinutes)
    }
}
