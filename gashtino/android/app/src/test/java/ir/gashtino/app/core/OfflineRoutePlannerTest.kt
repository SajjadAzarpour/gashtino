package ir.gashtino.app.core

import ir.gashtino.app.core.geo.GeoPoint
import ir.gashtino.app.core.geo.OfflineRoutePlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineRoutePlannerTest {
    private val a = GeoPoint(35.0, 51.0)
    private val b = GeoPoint(35.0, 51.01)

    @Test
    fun needsAtLeastTwoWaypoints() {
        assertEquals(null, OfflineRoutePlanner.plan(listOf(a), "car"))
    }

    @Test
    fun transportChangesEstimatedDurationWithoutNetwork() {
        val walk = OfflineRoutePlanner.plan(listOf(a, b), "walk")!!
        val car = OfflineRoutePlanner.plan(listOf(a, b), "car")!!
        assertEquals(1, walk.legCount)
        assertTrue(walk.distanceMeters > 0.0)
        assertTrue(walk.durationMinutes > car.durationMinutes)
    }
}
