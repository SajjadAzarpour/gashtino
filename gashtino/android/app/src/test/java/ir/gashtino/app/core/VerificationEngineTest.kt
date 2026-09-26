package ir.gashtino.app.core

import ir.gashtino.app.core.geo.Geo
import ir.gashtino.app.core.geo.GeoPoint
import ir.gashtino.app.core.geo.LocationPolicy
import ir.gashtino.app.core.geo.LocationSample
import ir.gashtino.app.core.verify.Decision
import ir.gashtino.app.core.verify.DestinationZone
import ir.gashtino.app.core.verify.ReasonKey
import ir.gashtino.app.core.verify.VerificationEngine
import ir.gashtino.app.core.verify.VisitEvidence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

/**
 * Location/verification scenarios from spec §13: approximate only; stale sample;
 * poor accuracy; geometry boundary; closed destination. And §6 rule: no single weak
 * signal (mock flag alone) hard-disqualifies an otherwise valid user.
 */
class VerificationEngineTest {

    // 250m square around (35.70, 51.40) — a fixture zone.
    private val zone = DestinationZone(
        polygon = listOf(
            GeoPoint(35.6989, 51.3982), GeoPoint(35.7011, 51.3982),
            GeoPoint(35.7011, 51.4018), GeoPoint(35.6989, 51.4018),
        ),
    )
    private val inside = GeoPoint(35.7000, 51.4000)
    private val outside = GeoPoint(35.7300, 51.4000) // ~3.3 km away

    private fun sample(p: GeoPoint, acc: Double, age: Duration, sim: Boolean = false) =
        LocationSample(p, acc, Instant.parse("2026-01-01T12:00:00Z").minus(age), simulated = sim)

    private fun evidence(vararg samples: LocationSample, live: Boolean = true, duplicates: Int = 0,
                         mock: Boolean = false, impossible: Boolean = false) = VisitEvidence(
        destinationId = "pl", samples = samples.toList(),
        capturedAt = Instant.parse("2026-01-01T12:00:00Z"),
        receiptAt = Instant.parse("2026-01-01T12:00:00Z"),
        liveCamera = live, mockLocationFlag = mock, duplicatePhotoChecksums = duplicates,
        impossibleTravel = impossible, checksum = "abc",
    )

    private fun fresh(p: GeoPoint, acc: Double = 12.0) = sample(p, acc, Duration.ofSeconds(20))

    private val engine = VerificationEngine()

    @Test fun clean_capture_inside_zone_approves() {
        val r = engine.evaluate(zone, evidence(fresh(inside)))
        assertEquals(Decision.APPROVED, r.decision)
    }

    @Test fun stale_sample_with_outside_location_rejects() {
        val r = engine.evaluate(zone, evidence(sample(outside, 20.0, Duration.ofMinutes(30))))
        assertEquals(Decision.REJECTED, r.decision)
        assertTrue(r.reasonKeys.containsAll(listOf(ReasonKey.STALE_SAMPLE, ReasonKey.OUTSIDE_ZONE)))
    }

    @Test fun poor_accuracy_outside_goes_to_review_not_reject() {
        // One bad-accuracy fix far outside → uncertain, human review, never an accusation.
        val r = engine.evaluate(zone, evidence(fresh(outside, acc = 250.0)))
        assertEquals(Decision.NEEDS_REVIEW, r.decision)
        assertTrue(r.reasonKeys.contains(ReasonKey.POOR_ACCURACY))
    }

    @Test fun stale_but_inside_zone_is_uncertain_not_rejected() {
        // Stale sample inside the zone: needs review (late offline approvals recomputed later).
        val r = engine.evaluate(zone, evidence(sample(inside, 20.0, Duration.ofMinutes(30))))
        assertEquals(Decision.NEEDS_REVIEW, r.decision)
    }

    @Test fun geometry_boundary_within_accuracy_uncertainty_review() {
        // Point just outside the ring but inside the accuracy uncertainty circle.
        val edge = GeoPoint(35.69885, 51.4000) // ~6m outside the 35.6989 ring edge
        val r = engine.evaluate(zone, evidence(sample(edge, 60.0, Duration.ofSeconds(10))))
        assertEquals(Decision.NEEDS_REVIEW, r.decision)
        assertTrue(r.reasonKeys.contains(ReasonKey.UNCERTAIN_BOUNDARY))
    }

    @Test fun closed_destination_rejects() {
        val r = engine.evaluate(zone.copy(closed = true), evidence(fresh(inside)))
        assertEquals(Decision.REJECTED, r.decision)
        assertEquals(listOf(ReasonKey.CLOSED_PLACE), r.reasonKeys)
    }

    @Test fun gallery_photo_cannot_verify_a_visit() {
        val r = engine.evaluate(zone, evidence(fresh(inside), live = false))
        assertEquals(Decision.REJECTED, r.decision)
        assertTrue(r.reasonKeys.contains(ReasonKey.GALLERY_ONLY))
    }

    @Test fun mock_location_alone_never_rejects() {
        // Weak signal + otherwise valid evidence → review, not rejection (spec §5.7).
        val r = engine.evaluate(zone, evidence(fresh(inside), mock = true))
        assertEquals(Decision.NEEDS_REVIEW, r.decision)
        assertTrue(r.reasonKeys.contains(ReasonKey.MOCK_LOCATION))
    }

    @Test fun duplicate_photo_and_impossible_travel_go_to_review() {
        assertEquals(Decision.NEEDS_REVIEW, engine.evaluate(zone, evidence(fresh(inside), duplicates = 2)).decision)
        assertEquals(Decision.NEEDS_REVIEW, engine.evaluate(zone, evidence(fresh(inside), impossible = true)).decision)
    }

    @Test fun one_prior_duplicate_photo_also_goes_to_review() {
        assertEquals(Decision.NEEDS_REVIEW, engine.evaluate(zone, evidence(fresh(inside), duplicates = 1)).decision)
    }

    @Test fun multiple_samples_any_good_one_counts() {
        // Noisy first fix, clean second fix: valid overall.
        val r = engine.evaluate(zone, evidence(
            sample(outside, 250.0, Duration.ofSeconds(30)),
            fresh(inside),
        ))
        assertEquals(Decision.APPROVED, r.decision)
        assertFalse(r.reasonKeys.contains(ReasonKey.OUTSIDE_ZONE))
    }

    @Test fun approximate_only_zone_still_uses_geometry_and_reviews_low_accuracy() {
        // Coarse (~1 km) permission: accuracy exceeds 100m policy → review, not reject.
        val r = engine.evaluate(zone, evidence(fresh(inside, acc = 900.0)))
        assertEquals(Decision.NEEDS_REVIEW, r.decision)
    }

    @Test fun haversine_sanity() {
        // Distance between two known points ≈ 111 km per degree of latitude.
        val d = Geo.distanceMeters(GeoPoint(35.0, 51.0), GeoPoint(36.0, 51.0))
        assertTrue("got $d", d in 110_500.0..111_500.0)
    }
}
