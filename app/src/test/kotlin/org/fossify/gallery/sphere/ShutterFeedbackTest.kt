package org.fossify.gallery.sphere

import android.media.AudioManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShutterFeedbackTest {
    @Test fun normalAndEnabled_plays() =
        assertTrue(shutterSoundAllowed(AudioManager.RINGER_MODE_NORMAL, userEnabled = true))

    @Test fun silent_noSound() =
        assertFalse(shutterSoundAllowed(AudioManager.RINGER_MODE_SILENT, userEnabled = true))

    @Test fun vibrate_noSound() =
        assertFalse(shutterSoundAllowed(AudioManager.RINGER_MODE_VIBRATE, userEnabled = true))

    @Test fun disabledByUser_neverPlays() {
        for (mode in listOf(AudioManager.RINGER_MODE_NORMAL, AudioManager.RINGER_MODE_SILENT, AudioManager.RINGER_MODE_VIBRATE)) {
            assertFalse(shutterSoundAllowed(mode, userEnabled = false))
        }
    }
}
