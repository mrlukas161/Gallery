package org.fossify.gallery.clip

import java.security.MessageDigest

// Kontrola SHA-256 stiahnutého modelu (ClipModels, ClipMlModels): odtlačok sa počíta počas sťahovania
// a súbor sa prijme len pri zhode — useknutý, podvrhnutý alebo iný súbor sa zahodí. Čistá logika (test).
// Už nainštalované modely sa nekontrolujú ani nesťahujú znova (stačí im kontrola veľkosti).
object ModelChecksum {
    private const val ALGORITHM = "SHA-256"
    private const val BYTE_MASK = 0xff
    private const val HEX_PAD = 0x100 // vždy dve číslice: 0x100 | bajt, prvá „1" sa odreže

    fun newDigest(): MessageDigest = MessageDigest.getInstance(ALGORITHM)

    fun hex(digest: ByteArray): String = buildString(digest.size * 2) {
        digest.forEach { append(Integer.toHexString((it.toInt() and BYTE_MASK) or HEX_PAD).substring(1)) }
    }

    fun matches(expectedHex: String, digest: ByteArray): Boolean = expectedHex.equals(hex(digest), ignoreCase = true)
}
