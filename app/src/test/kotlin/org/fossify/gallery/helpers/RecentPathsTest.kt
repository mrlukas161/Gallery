package org.fossify.gallery.helpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Posledné na Domove a prehliadač: spoločný filter viditeľnosti a uzavretý zoznam bez visiaceho stavu.
class RecentPathsTest {
    private val root = "/storage/emulated/0"

    private val rules = VisibilityRules(
        lockedFolders = listOf("$root/Doklady"),
        excludedFolders = listOf("$root/Pictures/Vylucene"),
        includedFolders = emptyList(),
        showHidden = false,
        hasNoMedia = { it == "$root/Pictures/Skryte" },
    )

    @Test
    fun recentSkipsLockedSubfoldersExcludedAndHidden() {
        val newestFirst = listOf(
            "$root/DCIM/Camera/1.jpg",
            "$root/Doklady/2026/op.jpg",
            "$root/Doklady/pas.jpg",
            "$root/Pictures/Vylucene/x.jpg",
            "$root/Pictures/Skryte/y.jpg",
            "$root/Pictures/.tajne/z.jpg",
            "$root/DCIM/Camera/2.mp4",
        )
        assertEquals(
            listOf("$root/DCIM/Camera/1.jpg", "$root/DCIM/Camera/2.mp4"),
            RecentPaths.visible(newestFirst, rules::isVisible),
        )
    }

    @Test
    fun recentKeepsOrderAndLimit() {
        val newestFirst = (1..10).map { "$root/DCIM/Camera/$it.jpg" }
        val shown = RecentPaths.visible(newestFirst, rules::isVisible, limit = 3)
        assertEquals(newestFirst.take(3), shown)
        assertEquals(0, RecentPaths.visible(emptyList(), rules::isVisible).size)
    }

    @Test
    fun viewerListIsTakenOnlyOnce() {
        // po zrušení PIN-u alebo zatvorení prehliadača nesmie zoznam ostať pre ďalšie otvorenie fotky
        PathTransfer.forViewer = listOf("$root/DCIM/Camera/1.jpg")
        assertEquals(listOf("$root/DCIM/Camera/1.jpg"), PathTransfer.takeForViewer())
        assertNull(PathTransfer.forViewer)
        assertNull(PathTransfer.takeForViewer())
    }
}
