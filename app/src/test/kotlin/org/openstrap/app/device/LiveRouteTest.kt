package org.openstrap.app.device

import org.junit.Assert.assertEquals
import org.junit.Test
import org.openstrap.app.data.GpsRate
import org.openstrap.app.data.Route

class LiveRouteTest {
    @Test fun rollingDistanceStaysCloseAndRestartsExactlyOnLatePoints() {
        val rolling = RollingTrack()
        var route = LiveRoute.from()
        for (t in 0L..1200L) {
            val lon = if (t > 600) (t - 600) / 38000.0 else 0.0
            route = route.append(Route.Point(t, t.coerceAtMost(600) / 38000.0, lon, 4f))
            if (t % 10L == 0L) rolling.update(route)
        }
        val preview = Route.distanceOnTrack(rolling.update(route), emptyList())
        assertEquals(Route.distance(route), preview, 0.5)
        route = route.append(Route.Point(300, 2.0, 3.0, 3f))
        assertEquals(Route.track(route), rolling.update(route))
        assertEquals(emptyList<Route.Point>(), rolling.update(LiveRoute.from()))
    }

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
