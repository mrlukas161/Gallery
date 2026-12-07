package org.fossify.gallery.helpers

import org.fossify.gallery.clip.DescriptionStatus
import org.fossify.gallery.clip.ScoredPath
import org.junit.Assert.assertEquals
import org.junit.Test

class SmartSearchResultTest {
    private val status = DescriptionStatus(DescriptionStatus.State.OK, indexed = 10, total = 20)

    private fun result(exact: List<String>, described: List<String>, person: Boolean = false) = SmartSearchResult(
        exact = exact.associateWith { setOf(ExactKind.TEXT) },
        described = described.mapIndexed { i, p -> ScoredPath(p, 0.3f - i * 0.01f) },
        description = status,
        namedPerson = person,
    )

    @Test
    fun exactFirstThenDescribedBySimilarity() {
        val r = result(listOf("/x/box.jpg"), listOf("/x/m2.jpg", "/x/box.jpg", "/x/m1.jpg"))
        assertEquals(listOf("/x/box.jpg", "/x/m2.jpg", "/x/m1.jpg"), r.rankForGrid().keys.toList())
    }

    @Test
    fun personQueryDoesNotMixInSimilarPhotos() {
        val r = result(listOf("/x/peter.jpg"), listOf("/x/cat.jpg"), person = true)
        assertEquals(listOf("/x/peter.jpg"), r.rankForGrid().keys.toList())
    }

    @Test
    fun gridKeepsFilenameMatchesOnTopAndSimilarityOrder() {
        // mriežka je zoradená podľa dátumu; výsledok podľa popisu má vlastné poradie
        val grid = listOf("/x/a.jpg", "/x/m1.jpg", "/x/mikroskop.jpg", "/x/m2.jpg", "/x/box.jpg", "/x/other.jpg")
        val r = result(listOf("/x/box.jpg"), listOf("/x/m2.jpg", "/x/m1.jpg"))
        val out = r.forGrid(grid, "mikroskop") { it to it.substringAfterLast('/') }
        assertEquals(listOf("/x/mikroskop.jpg", "/x/box.jpg", "/x/m2.jpg", "/x/m1.jpg"), out)
    }

    @Test
    fun nonPhotoItemsAreSkipped() {
        val r = result(emptyList(), listOf("/x/m1.jpg"))
        val out = r.forGrid(listOf("section", "/x/m1.jpg"), "m") { if (it.startsWith("/")) it to "m1.jpg" else null }
        assertEquals(listOf("/x/m1.jpg"), out)
    }
}
