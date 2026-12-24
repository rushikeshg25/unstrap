package org.openstrap.app

import org.junit.Assert.assertFalse
import org.junit.Test
import org.openstrap.app.export.SettingsBackup
import org.openstrap.app.net.Http
import org.openstrap.app.testing.SourceTree

class PersonalBuildTest {
    @Test fun noPhoneMonitoringOrPackageInstaller() {
        val manifest = SourceTree.root.resolve("AndroidManifest.xml").readText()
        val prohibited = listOf(
            "REQUEST_INSTALL_PACKAGES", "BIND_NOTIFICATION_LISTENER_SERVICE", "READ_PHONE_STATE",
            "BIND_ACCESSIBILITY_SERVICE", "READ_SMS", "RECEIVE_SMS", "REQUEST_COMPANION_USE_DATA_IN_BACKGROUND",
        )
        for (permission in prohibited) {
            assertFalse(permission, permission in manifest)
        }
    }

    @Test fun restoringSettingsCannotEnableNetworkRequests() {
        assertFalse(SettingsBackup.carries("route_roads"))
        assertFalse(SettingsBackup.carries("update_auto"))
    }

    @Test fun requestsNeverForwardZeppCredentialsThroughRedirects() {
        val conn = Http.open("https://api-mifit.zepp.com/", 1000, mapOf("apptoken" to "test"))
        try {
            assertFalse(conn.instanceFollowRedirects)
        } finally {
            conn.disconnect()
        }
    }
}
