package org.openstrap.app.device

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinkStatsTest {
    private val up = ConnectionState.Connected(65, null)
    private val down = ConnectionState.Disconnected

    @Test fun retriesAndBatteryEventsDoNotCountAsAdditionalLosses() {
        var s = LinkStats().next(down, 10, 10).next(ConnectionState.Connecting, 11, 11)
        assertEquals(0, s.losses)
        s = s.next(up, 20, 30).next(up.copy(batteryPercent = 64), 21, 31)
        s = s.next(down, 30, 40).next(ConnectionState.BluetoothOff, 31, 41).next(ConnectionState.Authenticating, 32, 42)
        assertEquals(1, s.losses)
        assertNull(s.averageDuration)
        s = s.next(up, 38, 1)
        assertEquals(8L, s.lastDuration)
        assertEquals(30L, s.firstConnection)
        s = s.next(down, 40, 3)
        assertEquals(8L, s.averageDuration)
        s = s.next(up, 52, 15)
        assertEquals(10L, s.averageDuration)
        assertEquals(LinkStats(), s.next(ConnectionState.NotPaired, 53, 16))
    }
}
