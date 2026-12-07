package org.fossify.gallery.clip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClipUprightRedoTest {
    @Test
    fun selectReadsExifOnlyForAllowedPaths() {
        val read = ArrayList<String>()
        val result = ClipUprightRedo.select(
            old = listOf("/a", "/locked/b", "/c"),
            allowed = setOf("/a", "/c"),
            running = { true },
        ) { read.add(it); it == "/c" }
        assertEquals(listOf("/c"), result)
        // zamknutý priečinok sa vôbec neotvoril
        assertEquals(listOf("/a", "/c"), read)
    }

    @Test
    fun interruptedSelectionIsNotComplete() {
        var calls = 0
        val result = ClipUprightRedo.select(listOf("/a", "/b", "/c"), setOf("/a", "/b", "/c"), { calls++ < 1 }) { true }
        assertNull(result)
    }

    // 27: uložený výber sa ďalej len zužuje dopytom do databázy, EXIF sa už nečíta
    @Test
    fun remainingDropsRedoneAndNoLongerAllowedPaths() {
        val saved = listOf("/a", "/b", "/c", "/d")
        // /a už má nový vektor (nie je medzi starými), /c je medzitým zamknutá
        val remaining = ClipUprightRedo.remaining(saved, setOf("/b", "/c", "/d"), setOf("/a", "/b", "/d"))
        assertEquals(listOf("/b", "/d"), remaining)
    }

    @Test
    fun remainingIsEmptyWhenEverythingIsRedone() {
        assertEquals(emptyList<String>(), ClipUprightRedo.remaining(listOf("/a"), emptySet(), setOf("/a")))
    }
}
