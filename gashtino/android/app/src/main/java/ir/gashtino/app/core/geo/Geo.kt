package ir.gashtino.app.core.geo

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import java.time.Duration
import java.time.Instant

data class GeoPoint(val lat: Double, val lng: Double)

object Geo {
    private const val EARTH_R_M = 6_371_000.0

    /** Great-circle distance in meters. Labelled as straight-line in UI. */
    fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) *
            sin(dLng / 2) * sin(dLng / 2)
        return 2 * EARTH_R_M * asin(sqrt(h).coerceAtMost(1.0))
    }

    /**
     * Ray-casting point-in-polygon test; polygon is a closed ring of points.
     * Used for per-destination check-in zones (spec §5.3). Boundary tolerance is
     * applied by callers via the configured margin so a sample at the edge resolves
     * consistently across devices.
     */
    fun containsPoint(ring: List<GeoPoint>, p: GeoPoint, bufferMeters: Double = 0.0): Boolean {
        if (ring.size < 3) return false
        // Buffer via bounding-box expansion fallback: exact geodesic buffering is not
        // required; instead we test against the ring and additionally accept a point
        // within bufferMeters of any edge.
        if (pointInRing(ring, p)) return true
        if (bufferMeters <= 0.0) return false
        for (i in ring.indices) {
            val a = ring[i]
            val b = ring[(i + 1) % ring.size]
            if (distanceToSegmentMeters(p, a, b) <= bufferMeters) return true
        }
        return false
    }

    private fun pointInRing(ring: List<GeoPoint>, p: GeoPoint): Boolean {
        var inside = false
        var j = ring.lastIndex
        for (i in ring.indices) {
            val ri = ring[i]
            val rj = ring[j]
            if ((ri.lat > p.lat) != (rj.lat > p.lat) &&
                p.lng < (rj.lng - ri.lng) * (p.lat - ri.lat) / (rj.lat - ri.lat) + ri.lng
            ) inside = !inside
            j = i
        }
        return inside
    }

    /** Equirectangular approximation is sufficient for short segments (<2 km zones). */
    private fun distanceToSegmentMeters(p: GeoPoint, a: GeoPoint, b: GeoPoint): Double {
        val mPerDegLat = EARTH_R_M * Math.PI / 180
        val cosLat = cos(Math.toRadians(p.lat))
        val mPerDegLng = mPerDegLat * cosLat
        val px = p.lng * mPerDegLng; val py = p.lat * mPerDegLat
        val ax = a.lng * mPerDegLng; val ay = a.lat * mPerDegLat
        val bx = b.lng * mPerDegLng; val by = b.lat * mPerDegLat
        val dx = bx - ax; val dy = by - ay
        val len2 = dx * dx + dy * dy
        if (len2 == 0.0) return kotlin.math.hypot(px - ax, py - ay)
        val t = (((px - ax) * dx + (py - ay) * dy) / len2).coerceIn(0.0, 1.0)
        return kotlin.math.hypot(px - (ax + t * dx), py - (ay + t * dy))
    }
}

/**
 * A location observation captured by the app. Provenance distinguishes real
 * foreground fixes from simulated fixtures; offline wall-clock is untrusted so the
 * receipt timestamp anchors verification when available (spec §5.5-5.7).
 */
data class LocationSample(
    val point: GeoPoint,
    val accuracyMeters: Double,
    val capturedAt: Instant,
    val simulated: Boolean = false,
)

/** Freshness/accuracy policy — defaults from spec §5.3, configurable per destination. */
data class LocationPolicy(
    val maxAgeSeconds: Long = 60,
    val maxAccuracyMeters: Double = 100.0,
    val zoneBufferMeters: Double = 0.0,
) {
    companion object {
        val Default = LocationPolicy()
    }
}

/** Age of a sample at evaluation time. */
fun LocationSample.ageSeconds(now: Instant): Long =
    Duration.between(capturedAt, now).seconds
