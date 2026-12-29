package org.openstrap.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle

class StravaReturnActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.action == Intent.ACTION_VIEW) {
            intent.data?.let { (application as OpenStrapApp).container.strava.receive(it) }
        }
        finish()
    }
}
