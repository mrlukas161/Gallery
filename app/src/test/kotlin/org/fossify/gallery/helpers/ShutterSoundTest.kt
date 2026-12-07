package org.fossify.gallery.helpers

import android.media.AudioManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShutterSoundTest {
    @Test
    fun silentModeStaysQuiet() {
        assertFalse(ShutterSound.shouldPlay(AudioManager.RINGER_MODE_SILENT, false))
    }

    @Test
    fun vibrateModeStaysQuiet() {
        assertFalse(ShutterSound.shouldPlay(AudioManager.RINGER_MODE_VIBRATE, false))
    }

    @Test
    fun normalModePlays() {
        assertTrue(ShutterSound.shouldPlay(AudioManager.RINGER_MODE_NORMAL, false))
    }

    @Test
    fun mandatorySoundPlaysEvenWhenSilent() {
        assertTrue(ShutterSound.shouldPlay(AudioManager.RINGER_MODE_SILENT, true))
        assertTrue(ShutterSound.shouldPlay(AudioManager.RINGER_MODE_VIBRATE, true))
    }
}
