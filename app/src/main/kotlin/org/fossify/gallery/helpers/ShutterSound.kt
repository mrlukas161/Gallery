package org.fossify.gallery.helpers

import android.content.Context
import android.media.AudioManager
import android.media.MediaActionSound
import android.os.Build

/**
 * Zvuk spúšte, ktorý rešpektuje tichý režim telefónu.
 * Zahrá sa len pri normálnom zvonení, alebo keď ho región/výrobca vyžaduje (mustPlayShutterSound).
 */
class ShutterSound(context: Context) {
    private val appContext = context.applicationContext
    private var sound: MediaActionSound? = null

    fun load() {
        if (sound == null) sound = MediaActionSound().also { it.load(MediaActionSound.SHUTTER_CLICK) }
    }

    fun play() {
        val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val ringer = audio?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        if (!shouldPlay(ringer, mustPlay())) return
        load()
        sound?.play(MediaActionSound.SHUTTER_CLICK)
    }

    fun release() {
        sound?.release()
        sound = null
    }

    private fun mustPlay(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && MediaActionSound.mustPlayShutterSound()

    companion object {
        /** Čistá rozhodovacia logika: hrať len pri normálnom režime alebo keď je zvuk povinný. */
        fun shouldPlay(ringerMode: Int, mustPlay: Boolean): Boolean =
            ringerMode == AudioManager.RINGER_MODE_NORMAL || mustPlay
    }
}
