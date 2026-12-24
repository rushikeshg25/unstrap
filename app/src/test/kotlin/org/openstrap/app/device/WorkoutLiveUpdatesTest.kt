package org.openstrap.app.device

import android.app.NotificationManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowBuild
import org.robolectric.shadows.ShadowNotificationManager

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [WorkoutLiveUpdatesTest.PromotionManager::class])
class WorkoutLiveUpdatesTest {
    @Implements(NotificationManager::class)
    class PromotionManager : ShadowNotificationManager() {
        @Implementation(minSdk = 36)
        fun canPostPromotedNotifications(): Boolean = checkNotNull(allowed)

        companion object {
            var allowed: Boolean? = null
        }
    }

    @Test @Config(sdk = [36])
    fun samsungUsesThePlatformDecisionAndFallsBackIfItCannotBeRead() {
        ShadowBuild.setManufacturer("samsung")
        val service = Robolectric.buildService(StrapService::class.java).get()
        PromotionManager.allowed = true
        assertTrue(service.liveUpdatesShown())
        PromotionManager.allowed = false
        assertFalse(service.liveUpdatesShown())
        PromotionManager.allowed = null
        assertFalse(service.liveUpdatesShown())
    }

    @Test @Config(sdk = [35])
    fun olderAndroidUsesTheRegularCard() {
        PromotionManager.allowed = true
        assertFalse(Robolectric.buildService(StrapService::class.java).get().liveUpdatesShown())
    }
}
