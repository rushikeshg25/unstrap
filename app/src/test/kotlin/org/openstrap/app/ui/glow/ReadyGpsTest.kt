package org.openstrap.app.ui.glow

import android.Manifest
import android.app.Application
import android.location.LocationManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.openstrap.app.testing.ComposeRules
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReadyGpsTest {
    @get:Rule val rules = ComposeRules()

    @Test fun onlyAnOutdoorReadyScreenInFrontWarmsUpGps() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        val manager = shadowOf(app.getSystemService(LocationManager::class.java))
        manager.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        manager.setProviderEnabled("fused", false)
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry.createUnsafe(this)
        }
        val outdoor = mutableStateOf(true)
        rules.compose.setContent {
            CompositionLocalProvider(LocalContext provides app, LocalLifecycleOwner provides owner) {
                rememberReadyAccuracy(outdoor.value)
            }
        }
        fun checkRequests(state: Lifecycle.State, count: Int) {
            rules.compose.runOnIdle { owner.lifecycle.currentState = state }
            rules.compose.waitForIdle()
            assertEquals(count, manager.getLocationRequests(LocationManager.GPS_PROVIDER).size)
        }
        checkRequests(Lifecycle.State.STARTED, 0)
        checkRequests(Lifecycle.State.RESUMED, 1)
        checkRequests(Lifecycle.State.STARTED, 0)
        checkRequests(Lifecycle.State.RESUMED, 1)
        rules.compose.runOnIdle { outdoor.value = false }
        checkRequests(Lifecycle.State.RESUMED, 0)
        checkRequests(Lifecycle.State.DESTROYED, 0)
    }
}
