package ir.gashtino.app.core.recommend

import ir.gashtino.app.core.geo.Geo
import ir.gashtino.app.core.geo.GeoPoint
import ir.gashtino.app.data.repo.Place

/**
 * Deterministic recommendation engine (spec F07): filtering/ranking first, no LLM.
 * Honest about unknowns — unknown opening hours, straight-line distance, and
 * estimated visit duration are labeled as such by the UI. A routing adapter would
 * supply real travel times; without it we never pretend straight lines are drivable.
 */

enum class AccessRank { OPEN, UNKNOWN, CLOSED }

data class RecommendRequest(
    val origin: GeoPoint?,
    val availableMinutes: Int? = null,
    val interests: Set<String> = emptySet(), // category ids
    val excludeVisited: Set<String> = emptySet(),
    val maxDetourKm: Double = 60.0,
    val differentCategoryNudge: String? = null,
    val transport: String = "car",
)

data class Recommendation(
    val place: Place,
    val distanceKm: Double?,
    val score: Double,
    val reasonKeys: List<String>, // rendered with Persian in UI
    val routingBacked: Boolean = false,
)

class RecommendEngine {
    fun rank(candidates: List<Place>, req: RecommendRequest): List<Recommendation> {
        val out = candidates.filter { it.id !in req.excludeVisited }.mapNotNull { p ->
            when (accessRank(p.accessStatus)) {
                AccessRank.CLOSED -> return@mapNotNull null // never route to closed places
                else -> {}
            }
            val distKm = req.origin?.let { Geo.distanceMeters(it, p.point) / 1000.0 }
            if (distKm != null && distKm > req.maxDetourKm) return@mapNotNull null
            val speedKmPerHour = when (req.transport) {
                "walk" -> 5.0
                "bicycle" -> 16.0
                else -> 50.0
            }
            val travelMinutes = distKm?.let { (it / speedKmPerHour * 60.0).toInt() } ?: 0
            var score = 0.0
            val reasons = mutableListOf<String>()
            if (p.interestCategoryMatches(req.interests)) { score += 5.0; reasons += "interest" }
            if (distKm != null) {
                score += (10.0 - distKm / 10.0).coerceAtLeast(0.5)
                reasons += if (distKm <= 5) "nearby" else "nearby_region"
            }
            if (p.accessStatus == "open") score += 1.5 else if (p.accessStatus == "unknown") score += 0.3
            if (req.availableMinutes != null && (p.typicalMinutes ?: 60) + travelMinutes <= req.availableMinutes) {
                score += 1.0; reasons += "time_fit"
            } else if (req.availableMinutes != null && (p.typicalMinutes ?: 60) + travelMinutes > req.availableMinutes) {
                score -= 2.0 // too long for the window
            }
            if (req.excludeVisited.contains(p.id)) score -= 100.0
            Recommendation(
                place = p, distanceKm = distKm, score = score,
                reasonKeys = reasons, routingBacked = false,
            )
        }.sortedByDescending { it.score }

        // Occasional explainable different-category suggestion (spec F07): keep the
        // ranked order and append one nudge item labelled "novelty" at the end.
        val nudge = req.differentCategoryNudge?.let { want -> out.firstOrNull { it.place.categoryId == want } }
        if (nudge != null && out.size > 3) {
            return out + nudge.copy(reasonKeys = nudge.reasonKeys + "novelty")
        }
        return out
    }

    private fun accessRank(s: String) = when (s) {
        "open" -> AccessRank.OPEN
        "closed", "temp_closed" -> AccessRank.CLOSED
        else -> AccessRank.UNKNOWN
    }
}

private fun Place.interestCategoryMatches(interests: Set<String>) =
    interests.isEmpty() || categoryId in interests
