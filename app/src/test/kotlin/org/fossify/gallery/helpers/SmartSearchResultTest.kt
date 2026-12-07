package org.fossify.gallery.helpers

import org.fossify.gallery.clip.DescriptionNotice
import org.fossify.gallery.clip.DescriptionStatus
import org.fossify.gallery.clip.ScoredPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartSearchResultTest {
    private val status = DescriptionStatus(DescriptionStatus.State.OK, indexed = 10, total = 20)

    private fun result(exact: List<String>, described: List<String>, person: Boolean = false) = SmartSearchResult(
        exact = exact.associateWith { setOf(ExactKind.TEXT) },
        described = described.mapIndexed { i, p -> ScoredPath(p, 0.3f - i * 0.01f) },
        description = status,
        namedPerson = person,
    )

    private fun name(path: String) = path to path.substringAfterLast('/')

    @Test
    fun exactKeepGridOrderAndDescribedKeepSimilarityOrder() {
        // mriežka je zoradená podľa dátumu; výsledok podľa popisu má vlastné poradie
        val grid = listOf("/x/a.jpg", "/x/m1.jpg", "/x/box.jpg", "/x/mikroskop.jpg", "/x/m2.jpg", "/x/other.jpg")
        val r = result(listOf("/x/box.jpg"), listOf("/x/m2.jpg", "/x/m1.jpg"))
        val parts = r.splitForGrid(grid, "mikroskop") { name(it) }
        // názov začínajúci dopytom navrchu, ostatné presné v poradí mriežky
        assertEquals(listOf("/x/mikroskop.jpg", "/x/box.jpg"), parts.exact)
        assertEquals(listOf("/x/m2.jpg", "/x/m1.jpg"), parts.described)
    }

    @Test
    fun nothingIsShownTwice() {
        val grid = listOf("/x/box.jpg", "/x/m1.jpg", "/x/m1.jpg")
        val r = result(listOf("/x/box.jpg"), listOf("/x/box.jpg", "/x/m1.jpg", "/x/m1.jpg"))
        val parts = r.splitForGrid(grid, "zzz") { name(it) }
        assertEquals(listOf("/x/box.jpg"), parts.exact)
        assertEquals(listOf("/x/m1.jpg"), parts.described)
    }

    @Test
    fun onlyDescribedWhenNoExactMatch() {
        val r = result(emptyList(), listOf("/x/m1.jpg"))
        val parts = r.splitForGrid(listOf("/x/a.jpg", "/x/m1.jpg"), "mikroskop") { name(it) }
        assertTrue(parts.exact.isEmpty())
        assertEquals(listOf("header", "/x/m1.jpg"), parts.compose(emptyList(), "header") { it })
    }

    @Test
    fun describedOutsideGridAreSkipped() {
        // cesta mimo mriežky (iný priečinok, skrytá) sa neukáže
        val r = result(emptyList(), listOf("/y/elsewhere.jpg", "/x/m1.jpg"))
        val parts = r.splitForGrid(listOf("/x/m1.jpg"), "q") { name(it) }
        assertEquals(listOf("/x/m1.jpg"), parts.described)
    }

    @Test
    fun personQueryDoesNotMixInSimilarPhotos() {
        val r = result(listOf("/x/peter.jpg"), listOf("/x/cat.jpg"), person = true)
        val parts = r.splitForGrid(listOf("/x/cat.jpg", "/x/peter.jpg"), "zzz") { name(it) }
        assertEquals(listOf("/x/peter.jpg"), parts.exact)
        assertTrue(parts.described.isEmpty())
    }

    // „Lukáš" (meno osoby s diakritikou) nie je v slovníku — nad fotkami osoby sa nesmie ukázať
    // „Slovo „lukáš" nepoznám…" s ponukou stiahnuť 540 MB
    @Test
    fun personQueryHasNoStatusLine() {
        val unknown = DescriptionStatus(DescriptionStatus.State.OK, 10, 20_000, listOf("lukáš"))
        val person = result(listOf("/x/lukas.jpg"), emptyList(), person = true).copy(description = unknown)
        assertNull(person.notice(false))
        assertNull(person.copy(description = DescriptionStatus(DescriptionStatus.State.MODEL_MISSING)).notice(false))
        // bez osoby sa to isté slovo hlási
        assertEquals(
            DescriptionNotice.UnknownWords(listOf("lukáš"), true),
            person.copy(namedPerson = false).notice(false),
        )
    }

    @Test
    fun composeAddsHeaderOnlyAboveDescribed() {
        val withDescribed = GridParts(listOf("e"), listOf("d1", "d2"))
        assertEquals(
            listOf("2024", "e", "header", "d1", "d2"),
            withDescribed.compose(listOf("2024", "e"), "header") { it },
        )
        // bez nadpisu (vodorovné posúvanie)
        assertEquals(listOf("e", "d1", "d2"), withDescribed.compose(listOf("e"), null) { it })
        // bez zhôd podľa popisu žiadny prázdny oddiel
        assertEquals(listOf("e"), GridParts(listOf("e"), emptyList<String>()).compose(listOf("e"), "header") { it })
    }

    @Test
    fun nonPhotoItemsAreSkipped() {
        val r = result(emptyList(), listOf("/x/m1.jpg"))
        val parts = r.splitForGrid(listOf("section", "/x/m1.jpg"), "m") { if (it.startsWith("/")) name(it) else null }
        assertEquals(listOf("/x/m1.jpg"), parts.exact) // názov „m1.jpg" obsahuje „m"
        assertTrue(parts.described.isEmpty())
    }
}
