package org.openstrap.app.device

import android.companion.AssociationInfo
import android.companion.CompanionDeviceService
import android.companion.DevicePresenceEvent
import android.os.Build
import androidx.annotation.RequiresApi
import org.openstrap.app.OpenStrapApp

/**
 * Android binds this while the associated strap is in range (see [CompanionLink]), starting the process if it
 * was killed. Appearance requests a connection. Disappearance is only a hint for idle retry timing.
 * Android 11 has no CompanionDeviceService, so there the manifest entry is ignored and this never runs.
 */
@RequiresApi(Build.VERSION_CODES.S)
class StrapPresenceService : CompanionDeviceService() {

    private fun presence(missing: AbsentStrap?) {
        if (!BlePermissions.granted(this)) return
        val strap = (application as OpenStrapApp).container.strap
        (strap as? StrapManager)?.reportAbsence(missing)
        if (missing == null) {
            (strap as? StrapManager)?.log("companion: strap appeared")
            strap.backgroundConnect()
        }
    }

    // Which of these Android calls varies by version (Android 16 can call more than one for the same event);
    // autoConnect is a no-op while a connection is up or under way, so a repeat is harmless.
    @Deprecated("Android 12")
    override fun onDeviceAppeared(address: String) = presence(null)

    @Deprecated("Android 12")
    override fun onDeviceDisappeared(address: String) = presence(AbsentStrap(address = address))

    @Deprecated("Android 13 to 15")
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onDeviceAppeared(associationInfo: AssociationInfo) = presence(null)

    @Deprecated("Android 13 to 15")
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onDeviceDisappeared(associationInfo: AssociationInfo) = presence(AbsentStrap(id = associationInfo.id))

    @RequiresApi(Build.VERSION_CODES.BAKLAVA)
    override fun onDevicePresenceEvent(event: DevicePresenceEvent) {
        when (event.event) {
            DevicePresenceEvent.EVENT_BLE_APPEARED -> presence(null)
            DevicePresenceEvent.EVENT_BLE_DISAPPEARED -> presence(AbsentStrap(id = event.associationId))
        }
    }
}
