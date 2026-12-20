package org.fossify.gallery.sphere

import android.media.AudioManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShutterFeedbackTest {
    @Test fun normalAndEnabled_plays() =
        assertTrue(shutterSoundAllowed(AudioManager.RINGER_MODE_NORMAL, userEnabled = true, mustPlay = false))

    @Test fun silent_noSound() =
        assertFalse(shutterSoundAllowed(AudioManager.RINGER_MODE_SILENT, userEnabled = true, mustPlay = false))

    @Test fun vibrate_noSound() =
        assertFalse(shutterSoundAllowed(AudioManager.RINGER_MODE_VIBRATE, userEnabled = true, mustPlay = false))

    @Test fun disabledByUser_noSound() =
        assertFalse(shutterSoundAllowed(AudioManager.RINGER_MODE_NORMAL, userEnabled = false, mustPlay = false))

    @Test fun mustPlay_alwaysPlays() {
        for (mode in listOf(AudioManager.RINGER_MODE_NORMAL, AudioManager.RINGER_MODE_SILENT, AudioManager.RINGER_MODE_VIBRATE)) {
            for (user in listOf(true, false)) assertTrue(shutterSoundAllowed(mode, user, mustPlay = true))
        }
    }
}
