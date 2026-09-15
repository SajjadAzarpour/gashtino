package ir.gashtino.app.core.verify

import ir.gashtino.app.core.geo.GeoPoint
import ir.gashtino.app.core.geo.LocationPolicy
import ir.gashtino.app.core.geo.LocationSample
import ir.gashtino.app.core.geo.ageSeconds
import ir.gashtino.app.core.geo.Geo
import java.time.Instant

/**
 * Deterministic evidence evaluation for a visit capture (spec §5).
 *
 * The UI treats this as "the server": it never trusts client score flags, the logic
 * is pure data-in/data-out so a future remote `VerificationService` adapter can
 * replace the local engine without touching screens (per the replaceable-adapters
 * rule). No single weak signal ever hard-fails an otherwise valid user:
 * mock-location state or poor accuracy produce REVIEW, not REJECT. Rejection is
 * reserved for demonstrated invalid submissions (stale sample + outside zone +
 * wrong destination).
 */

/** Server decision states (spec §5 state machine). */
enum class Decision { PENDING, APPROVED, NEEDS_REVIEW, REJECTED }

/** Local sync states (spec §5). */
enum class SyncState { DRAFT, QUEUED, UPLOADING, SUBMITTED, RETRYABLE_ERROR }

data class DestinationZone(
    val polygon: List<GeoPoint>,
    val policy: LocationPolicy = LocationPolicy.Default,
    val closed: Boolean = false,
    val photographyRestricted: Boolean = false,
)

data class VisitEvidence(
    val destinationId: String,
    val samples: List<LocationSample>,
    /** Wall-clock capture time of the photo (device clock — untrusted offline). */
    val capturedAt: Instant,
    /** Time the submission was accepted locally/server. Trusted anchor. */
    val receiptAt: Instant,
    /** Photo taken live in CameraX (true) vs imported from gallery (false). */
    val liveCamera: Boolean,
    val mockLocationFlag: Boolean = false,
    val duplicatePhotoChecksums: Int = 0,
    val impossibleTravel: Boolean = false,
    val checksum: String,
)

data class Evaluation(
    val decision: Decision,
    /** Stable Persian-reason keys rendered via strings.xml, never hostile fraud language. */
    val reasonKeys: List<ReasonKey>,
)

enum class ReasonKey {
    OUTSIDE_ZONE, STALE_SAMPLE, POOR_ACCURACY, CLOSED_PLACE, GALLERY_ONLY,
    DUPLICATE_PHOTO, IMPOSSIBLE_TRAVEL, MOCK_LOCATION, SIMULATED, UNCERTAIN_BOUNDARY,
}

class VerificationEngine(
    private val now: () -> Instant = Instant::now,
) {
    fun evaluate(zone: DestinationZone, evidence: VisitEvidence): Evaluation {
        val reasons = mutableListOf<ReasonKey>()
        if (zone.closed) {
            return Evaluation(Decision.REJECTED, listOf(ReasonKey.CLOSED_PLACE))
        }
        if (!evidence.liveCamera) {
            // Gallery photos may be memories but cannot alone establish a verified visit.
            return Evaluation(Decision.REJECTED, listOf(ReasonKey.GALLERY_ONLY))
        }

        // Freshness/accuracy policy applied to recent samples; a single stale
        // or noisy fix among several is not an accusation.
        val t = evidence.receiptAt
        val maxAge = maxOf(zone.policy.maxAgeSeconds, 120)
        val fresh = evidence.samples.filter { it.ageSeconds(t) in 0..maxAge }
        val inSpec = fresh.filter { it.accuracyMeters <= zone.policy.maxAccuracyMeters }
        if (fresh.isEmpty()) reasons += ReasonKey.STALE_SAMPLE
        if (inSpec.isEmpty() && fresh.isNotEmpty()) reasons += ReasonKey.POOR_ACCURACY
        val usable = fresh

        var insideAny = false
        var uncertain = false
        for (s in usable) {
            val p = zone.policy
            val inside = Geo.containsPoint(zone.polygon, s.point, p.zoneBufferMeters)
            val maybeInside = Geo.containsPoint(
                zone.polygon, s.point,
                (p.zoneBufferMeters + s.accuracyMeters).coerceAtMost(300.0),
            )
            when {
                inside -> insideAny = true
                maybeInside -> { insideAny = true; uncertain = true }
            }
        }
        // Outside-zone is demonstrated from every sample (incl. stale ones): a clearly
        // far location beyond its own accuracy circle is invalid evidence even if old.
        val anyNear = evidence.samples.any {
            Geo.containsPoint(zone.polygon, it.point,
                (zone.policy.zoneBufferMeters + it.accuracyMeters).coerceAtMost(300.0))
        }
        if (!anyNear) reasons += ReasonKey.OUTSIDE_ZONE

        if (evidence.duplicatePhotoChecksums > 1) reasons += ReasonKey.DUPLICATE_PHOTO
        if (evidence.impossibleTravel) reasons += ReasonKey.IMPOSSIBLE_TRAVEL
        if (evidence.mockLocationFlag) reasons += ReasonKey.MOCK_LOCATION
        if (evidence.samples.any { it.simulated }) reasons += ReasonKey.SIMULATED
        if (uncertain) reasons += ReasonKey.UNCERTAIN_BOUNDARY

        val decision = when {
            reasons.contains(ReasonKey.STALE_SAMPLE) && reasons.contains(ReasonKey.OUTSIDE_ZONE) ->
                Decision.REJECTED
            // Only hard-reject a clearly-outside zone when the fix itself was good;
            // uncertain accuracy near the boundary always goes to review instead.
            reasons.contains(ReasonKey.OUTSIDE_ZONE) &&
                !reasons.contains(ReasonKey.POOR_ACCURACY) &&
                !reasons.contains(ReasonKey.STALE_SAMPLE) ->
                Decision.REJECTED
            else -> if (reasons.isEmpty()) Decision.APPROVED else Decision.NEEDS_REVIEW
        }
        return Evaluation(decision, reasons)
    }
}
