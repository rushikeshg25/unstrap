package org.openstrap.app.device

import org.openstrap.app.data.catching
import org.openstrap.app.data.settings.SettingsStore
import org.openstrap.protocol.ChannelSession
import org.openstrap.protocol.services.Endpoints
import org.openstrap.protocol.services.SettingsCodec

/**
 * HR during activity (HEALTH key 4, Zepp's "Active Heart Rate Monitor"): the strap measures harder while it senses
 * movement. Zepp writes it on together with the continuous interval when it sets a strap up, and locks it on at
 * continuous. unstrap wrote it only when Continuous was picked, so a strap already on continuous kept it off.
 */
internal object ActivityHeartRate {
    private const val SENT = "activity_hr"

    /**
     * Turns the switch on for a strap that measures continuously with it off. Checked once per paired strap, on a
     * connect: after that only the interval picker changes it. Runs in the connect job.
     */
    suspend fun repair(s: ChannelSession, commands: StrapCommands, settings: SettingsStore, log: (String) -> Unit, ready: () -> Boolean) {
        if (!s.services.has(Endpoints.SETTINGS)) return
        if (catching { settings.sentToStrap(SENT) }.getOrNull() == 1L) return
        catching {
            if (!ready()) return@catching
            val keys = listOf(SettingsCodec.KEY_HR_INTERVAL, SettingsCodec.KEY_ACTIVITY_HR)
            val reply = commands.settingsQuery(SettingsCodec.GROUP_HEALTH, keys, withOptions = false)
            val group = SettingsCodec.parse(reply, commands.settingsProtocol()?.version) ?: return@catching
            if (!ready() || group.group != SettingsCodec.GROUP_HEALTH) return@catching
            val write = SettingsCodec.activityHrRepair(group)
            if (write != null) {
                val ack = commands.command(Endpoints.SETTINGS, write)
                if (!SettingsCodec.isWriteSuccess(ack)) return@catching log("activity heart rate refused")
                log("activity heart rate turned on: measuring is continuous and it was off")
            } else {
                log("activity heart rate: nothing to change")
            }
            if (ready()) settings.setSentToStrap(SENT, 1)
        }.onFailure { log("activity heart rate check failed") }
    }
}
