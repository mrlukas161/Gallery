package org.fossify.gallery.sphere

import android.media.AudioManager

/**
 * Smie sa prehrať zvuk spúšte? Len keď ho používateľ nevypol a telefón je v normálnom režime
 * (nie tichý, nie vibrácie). Na `MediaActionSound.mustPlayShutterSound()` sa zámerne nepozeráme:
 * mobily Xiaomi ho hlásia ako povinný aj mimo krajín s takým predpisom a zvuk potom hral
 * bez ohľadu na prepínač, tichý režim aj hlasitosť (0.67.6).
 */
fun shutterSoundAllowed(ringerMode: Int, userEnabled: Boolean): Boolean =
    userEnabled && ringerMode == AudioManager.RINGER_MODE_NORMAL
