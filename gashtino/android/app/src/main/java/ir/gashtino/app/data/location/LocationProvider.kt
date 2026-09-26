package ir.gashtino.app.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import androidx.annotation.RequiresPermission
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.gashtino.app.core.geo.GeoPoint
import ir.gashtino.app.core.geo.LocationSample
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * One-shot foreground location only (rule: never background location).
 *
 * Uses the platform LocationManager (no Google Play Services dependency, so the core
 * loop works on devices without it). GPS is the only provider used: the offline app
 * never asks Android for a network-derived location. Approximate permission is accepted
 * — coarse still powers discovery; visit capture requests precise at action time (S10/S11).
 * Returns null on timeout/denial so the UI shows measured uncertainty, never an accusation.
 */
@Singleton
class LocationProvider @Inject constructor(@ApplicationContext private val context: Context) {

    val hasLocationPermission: Boolean
        get() = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    /** Fresh foreground sample with age/accuracy/provenance. */
    @SuppressLint("MissingPermission") // guarded by hasLocationPermission + RequiresPermission
    @RequiresPermission(anyOf = [Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION])
    suspend fun requestFresh(timeoutMs: Long = 8_000): LocationSample? {
        if (!hasLocationPermission) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.GPS_PROVIDER)
            .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        val fresh = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<LocationSample?> { cont ->
                if (providers.isEmpty()) {
                    cont.resume(null)
                    return@suspendCancellableCoroutine
                }
                val l = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        if (cont.isActive) cont.resume(location.toSample())
                        runCatching { lm.removeUpdates(this) }
                    }
                }
                for (p in providers) {
                    runCatching { lm.requestSingleUpdate(p, l, null) }
                }
                cont.invokeOnCancellation { runCatching { lm.removeUpdates(l) } }
            }
        }
        if (fresh != null) return fresh
        // Fall back to the freshest last-known fix; age policy flags it as stale.
        var sample: LocationSample? = null
        for (p in providers) {
            runCatching {
                val loc = lm.getLastKnownLocation(p) ?: return@runCatching
                if (sample == null || loc.time > (sample?.capturedAt?.toEpochMilli() ?: 0)) {
                    sample = loc.toSample()
                }
            }
        }
        return sample
    }

    private fun Location.toSample() = LocationSample(
        point = GeoPoint(latitude, longitude),
        accuracyMeters = if (hasAccuracy()) accuracy.toDouble() else Double.MAX_VALUE,
        capturedAt = Instant.ofEpochMilli(time),
    )

    /**
     * Simulated sample for emulator/dev testing — marked `simulated=true` in evidence
     * so it can never masquerade as a real field fix (spec §13: marked as simulation).
     */
    fun simulated(point: GeoPoint): LocationSample =
        LocationSample(point, accuracyMeters = 12.0, capturedAt = Instant.now(), simulated = true)
}
