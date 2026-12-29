package org.openstrap.app.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.openstrap.app.ui.components.GlassHost
import org.openstrap.app.ui.components.LocalGlassHost
import org.openstrap.app.ui.glow.live.SessionHeart
import org.openstrap.app.ui.glow.live.SessionSamples
import org.openstrap.app.ui.workout.ZoneSeconds

class SessionHeartShots : ScreenshotTest() {
    @Test fun pulseAndZonesWithGap() {
        val host = GlassHost()
        val series = (0L..600L).filterNot { it in 240L..359L }.map { it to (112 + (it % 240 / 4).toInt()) }
        shoot("session_heart", "zones") {
            CompositionLocalProvider(LocalGlassHost provides host) {
                Box(Modifier.fillMaxWidth().height(760.dp)) {
                    val zones = ZoneSeconds(listOf(60, 120, 220, 80, 0))
                    SessionHeart(0, 190, 142, zones, SessionSamples(series, emptyList())) {}
                    host.layers.forEach { layer -> key(layer) { layer.content.value() } }
                }
            }
        }
    }
}
