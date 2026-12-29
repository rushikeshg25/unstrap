package org.openstrap.app.device

import org.junit.Assert.assertEquals
import org.junit.Test
import org.openstrap.app.data.GpsRate
import org.openstrap.app.data.Route

class LiveRouteTest {
    @Test fun matchesBatchEvenAfterLateFixesAndJumps() {
        var route = LiveRoute.from()
        val raw = mutableListOf<Route.Point>()
        for (t in (1L..100L) + listOf(99L, 100L, 95L, 101L)) {
            val accuracy = when {
                t == 40L -> Float.NaN
                t % 12 == 0L -> 50f
                else -> 4f
            }
            val fix = Route.Point(t, if (t == 33L) 20.0 else t / 50000.0, 0.0, accuracy)
            raw.add(fix)
            route = route.append(fix)
            assertEquals(Route.clean(raw), Route.clean(route))
            assertEquals(raw, route)
        }
        assertEquals(Route.track(raw), Route.track(route))
        assertEquals(GpsRate.Precision, GpsRate.read("unknown"))
        assertEquals(8000L, GpsRate.read("Endurance").intervalMs)
    }
}
