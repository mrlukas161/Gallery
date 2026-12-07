package org.fossify.gallery.faces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrUprightRedoTest {
    // nález 26: EXIF sa číta len z povolených priečinkov, zmaže sa len otočená fotka
    @Test
    fun readsExifOnlyForAllowedPaths() {
        val read = ArrayList<String>()
        val deleted = ArrayList<List<String>>()
        val result = OcrUprightRedo.run(
            empty = listOf("/a", "/locked/b", "/c", "/d"),
            allowed = setOf("/a", "/c", "/d", "/x"),
            chunk = 10,
            running = { true },
            isTransformed = { read.add(it); it == "/c" },
            delete = { deleted.add(it) },
        )
        assertEquals(listOf("/a", "/c", "/d"), read)
        assertEquals(listOf(listOf("/c")), deleted)
        assertEquals(setOf("/c"), result.removed)
        assertTrue(result.complete)
    }

    // zastavenie medzi dávkami: vráti len dovtedy zmazané, prechod nie je úplný (verzia sa nezapíše)
    @Test
    fun stopReturnsOnlyWhatWasDeleted() {
        var batches = 0
        val read = ArrayList<String>()
        val result = OcrUprightRedo.run(
            empty = listOf("/a", "/b", "/c", "/d", "/e"),
            allowed = setOf("/a", "/b", "/c", "/d", "/e"),
            chunk = 2,
            running = { batches++ < 1 },
            isTransformed = { read.add(it); true },
            delete = {},
        )
        assertEquals(setOf("/a", "/b"), result.removed)
        assertFalse(result.complete)
        // ďalšia dávka sa po zastavení už nečítala
        assertEquals(listOf("/a", "/b"), read)
    }

    // zmazané záznamy sa v tomto behu nepreskakujú — spracujú sa znova
    @Test
    fun deletedPathsAreNotProcessed() {
        val processed = OcrUprightRedo.processed(setOf("/a", "/b", "/c"), setOf("/b"))
        assertEquals(setOf("/a", "/c"), processed)
    }

    @Test
    fun deletesInBatches() {
        val deleted = ArrayList<List<String>>()
        OcrUprightRedo.run(listOf("/a", "/b", "/c"), setOf("/a", "/b", "/c"), 2, { true }, { true }) { deleted.add(it) }
        assertEquals(listOf(listOf("/a", "/b"), listOf("/c")), deleted)
    }
}
