package org.openstrap.app.device

import org.junit.Assert.assertEquals
import org.junit.Test
import org.openstrap.app.data.Route
import org.openstrap.app.data.SportTypes
import org.openstrap.app.data.db.AppWorkout

class RouteDistanceWorkTest {
    @Test fun onePassOverRawFixesPerSnapshot() {
        val points = (0L..3600L).map { Route.Point(it, 0.0, it * 3.0 / 111_195, 5f) }
        var reads = 0
        val raw = object : AbstractList<Route.Point>() {
            override val size get() = points.size
            override fun get(index: Int): Route.Point {
                reads++
                return points[index]
            }
        }
        val track = WorkoutDistance.Track(raw, emptyList(), null, 0, 0)
        val walk = AppWorkout(0, 3600, SportTypes.WALK).withPause(900, 1200)
        val result = requireNotNull(WorkoutDistance.shown(walk, 3600, track))
        assertEquals(9900f, result.first, 2f)
        assertEquals(false, result.second)
        assertEquals(points.size, reads)
    }
}
