package org.fossify.gallery.sphere

import android.media.AudioManager

/**
 * Smie sa prehrať zvuk spúšte? Povinný zvuk (predpis v niektorých krajinách) hrá vždy,
 * inak len keď ho používateľ nevypol a telefón je v normálnom režime (nie tichý, nie vibrácie).
 */
fun shutterSoundAllowed(ringerMode: Int, userEnabled: Boolean, mustPlay: Boolean): Boolean =
    mustPlay || (userEnabled && ringerMode == AudioManager.RINGER_MODE_NORMAL)
