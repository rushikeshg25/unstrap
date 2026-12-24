package org.openstrap.app.ui.zepp

import android.net.Uri
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.openstrap.app.zepp.ZeppCloud
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SignInOriginsTest {
    @Test fun onlyExpectedHttpsPagesCanReplaceTheLoginPage() {
        assertTrue(trustedSignInPage(Uri.parse(ZeppCloud.SIGN_IN_URL)))
        assertTrue(trustedSignInPage(Uri.parse("https://watchface.zepp.com/create")))
        for (page in listOf("http://user.zepp.com", "https://user.zepp.com.example.org",
            "https://example.org@user.zepp.com", "https://user.zepp.com:444", "file:///index.html")) {
            assertFalse(page, trustedSignInPage(Uri.parse(page)))
        }
    }
}
