package org.openstrap.app.device

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import org.openstrap.app.R

/** Only initialize on explicit opt-in. Never fall back to a network voice. */
internal class SpokenKm(private val context: Context) {
    @Volatile private var ready = false
    private val engine = TextToSpeech(context) { ready = it == TextToSpeech.SUCCESS }

    fun announce(km: Int) {
        val audio = context.getSystemService(AudioManager::class.java)
        val filter = context.getSystemService(NotificationManager::class.java).currentInterruptionFilter
        if (ready && audio.ringerMode == AudioManager.RINGER_MODE_NORMAL && filter == NotificationManager.INTERRUPTION_FILTER_ALL) {
            val voice = engine.voice
            if (voice != null && !voice.isNetworkConnectionRequired) {
                engine.speak(context.getString(R.string.guide_spoken, km), TextToSpeech.QUEUE_FLUSH, null, "km")
            }
        }
    }

    fun close() {
        engine.stop()
        engine.shutdown()
    }
}
