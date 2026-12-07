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

    /**
     * Zahrá zvuk spúšte, ak ho používateľ nevypol ([userOn]) a telefón nie je v tichom ani vibračnom režime
     * (alebo je zvuk povinný). Vráti, či zvuk zaznel – inak treba záber potvrdiť inak (hmatovo, viditeľne).
     */
    fun play(userOn: Boolean = true): Boolean {
        val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val ringer = audio?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        if (!shouldPlay(ringer, mustPlay(), userOn)) return false
        load()
        val s = sound ?: return false
        s.play(MediaActionSound.SHUTTER_CLICK)
        return true
    }

    fun release() {
        sound?.release()
        sound = null
    }

    private fun mustPlay(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && MediaActionSound.mustPlayShutterSound()

    companion object {
        /**
         * Čistá rozhodovacia logika: povinný zvuk (napr. Japonsko, Kórea) hrá vždy, inak len keď ho používateľ
         * nevypol a telefón je v normálnom režime zvonenia.
         */
        fun shouldPlay(ringerMode: Int, mustPlay: Boolean, userOn: Boolean = true): Boolean =
            mustPlay || (userOn && ringerMode == AudioManager.RINGER_MODE_NORMAL)
    }
}
