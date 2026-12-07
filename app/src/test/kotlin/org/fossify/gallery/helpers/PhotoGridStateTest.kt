package org.fossify.gallery.helpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoGridStateTest {
    // 29: otočenie hneď po otvorení, kým filter ešte beží — uloží sa pôvodný zoznam, nie prázdny
    @Test
    fun savesIncomingUntilFilterFinished() {
        val incoming = listOf("/a", "/b")
        assertEquals(incoming, PhotoGridState.toSave(emptyList(), incoming, filtered = false))
        assertEquals(listOf("/a"), PhotoGridState.toSave(listOf("/a"), incoming, filtered = true))
        // po filtri môže byť zoznam právom prázdny
        assertEquals(emptyList<String>(), PhotoGridState.toSave(emptyList(), incoming, filtered = true))
    }

    @Test
    fun emptyOrMissingSavedFileFallsBackToTransfer() {
        assertEquals(listOf("/t"), PhotoGridState.restore("", listOf("/t")))
        assertEquals(listOf("/t"), PhotoGridState.restore(null, listOf("/t")))
        assertEquals(emptyList<String>(), PhotoGridState.restore("", null))
    }

    @Test
    fun savedFileWinsOverTransfer() {
        assertEquals(listOf("/a", "/b"), PhotoGridState.restore("/a\n/b\n", listOf("/t")))
    }

    // 30: overenie zmazaných fotiek mapy len pri prvom načítaní
    @Test
    fun onceGatePassesOnlyFirstTime() {
        val gate = OnceGate()
        assertTrue(gate.first())
        assertFalse(gate.first())
        assertFalse(gate.first())
    }
}
