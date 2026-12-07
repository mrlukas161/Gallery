package org.fossify.gallery.clip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelChecksumTest {
    private val abc = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"

    @Test
    fun sha256OfKnownInput() {
        val d = ModelChecksum.newDigest()
        d.update("a".toByteArray(), 0, 1)
        d.update("bc".toByteArray(), 0, 2) // po častiach ako pri sťahovaní
        val digest = d.digest()
        assertEquals(abc, ModelChecksum.hex(digest))
        assertTrue(ModelChecksum.matches(abc.uppercase(), digest))
    }

    @Test
    fun differentContentDoesNotMatch() {
        val d = ModelChecksum.newDigest()
        d.update("abd".toByteArray(), 0, 3)
        assertFalse(ModelChecksum.matches(abc, d.digest()))
    }
}
