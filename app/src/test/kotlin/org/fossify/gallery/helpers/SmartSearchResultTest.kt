package org.fossify.gallery.helpers

import org.fossify.gallery.clip.DescribedPage
import org.fossify.gallery.clip.DescribedPlan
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
        val first = parts.plan.page(0)
        assertEquals(listOf("header", "/x/m1.jpg"), parts.compose(emptyList(), "header", "less", first) { it })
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
        assertNull(person.notice(false, hasExact = true))
        val missing = person.copy(description = DescriptionStatus(DescriptionStatus.State.MODEL_MISSING))
        assertNull(missing.notice(false, hasExact = true))
        // bez osoby (a bez presných zhôd) sa to isté slovo hlási
        assertEquals(
            DescriptionNotice.UnknownWords(listOf("lukáš"), true),
            person.copy(namedPerson = false).notice(false, hasExact = false),
        )
    }

    // brana2: „lidl" na bločkoch (presné zhody z textu na fotke) — „Slovo „lidl" nepoznám" by odporovalo
    // fotkám pod riadkom; bez presných zhôd sa hlási ako doteraz
    @Test
    fun unknownWordIsNotReportedAboveExactMatches() {
        val unknown = DescriptionStatus(DescriptionStatus.State.OK, 10, 20, listOf("lidl"))
        val r = result(listOf("/x/blocek.jpg"), emptyList()).copy(description = unknown)
        assertNull(r.notice(false, hasExact = true))
        assertEquals(DescriptionNotice.UnknownWords(listOf("lidl"), true), r.notice(false, hasExact = false))
    }

    // chýbajúci model a neúplný index sa hlásia aj nad presnými zhodami (je čo ponúknuť)
    @Test
    fun otherNoticesStayAboveExactMatches() {
        val r = result(listOf("/x/blocek.jpg"), emptyList())
        val missing = r.copy(description = DescriptionStatus(DescriptionStatus.State.MODEL_MISSING))
        assertEquals(DescriptionNotice.ModelMissing, missing.notice(false, hasExact = true))
        val empty = r.copy(description = DescriptionStatus(DescriptionStatus.State.INDEX_EMPTY, total = 120))
        assertEquals(DescriptionNotice.Incomplete(0, 120), empty.notice(false, hasExact = true))
        val partial = r.copy(description = DescriptionStatus(DescriptionStatus.State.OK, 10, 120))
        assertEquals(DescriptionNotice.Incomplete(10, 120), partial.notice(false, hasExact = true))
    }

    @Test
    fun composeAddsHeaderOnlyAboveDescribed() {
        val withDescribed = GridParts(listOf("e"), listOf("d1", "d2"))
        val all = withDescribed.plan.page(0)
        assertEquals(
            listOf("2024", "e", "header", "d1", "d2"),
            withDescribed.compose(listOf("2024", "e"), "header", "less", all) { it },
        )
        // bez nadpisu (vodorovné posúvanie)
        assertEquals(listOf("e", "d1", "d2"), withDescribed.compose(listOf("e"), null, null, all) { it })
        // bez zhôd podľa popisu žiadny prázdny oddiel
        val none = GridParts(listOf("e"), emptyList<String>())
        assertEquals(listOf("e"), none.compose(listOf("e"), "header", "less", none.plan.page(0)) { it })
    }

    @Test
    fun composeShowsPageWithLessSureSeparator() {
        val parts = GridParts(emptyList(), listOf("s1", "s2", "w1", "w2", "w3"), DescribedPlan(2, 1, 2, 2))
        // prvá dávka: 2 isté, 1 doplnená pod „Menej isté"
        val first = parts.plan.page(0)
        assertEquals(listOf("H", "s1", "s2", "L", "w1"), parts.compose(emptyList(), "H", "L", first) { it })
        // po „Zobraziť ďalšie" všetko, oddeľovač stále za istými
        assertEquals(
            listOf("H", "s1", "s2", "L", "w1", "w2", "w3"),
            parts.compose(emptyList(), "H", "L", parts.plan.page(1)) { it },
        )
        // prvá dávka prázdna: žiadny nadpis ani oddeľovač
        assertEquals(listOf("e"), parts.compose(listOf("e"), "H", "L", DescribedPage(0, 0, 5)) { it })
        // len slabé zhody po ťuku: nadpis oddielu a hneď „Menej isté"
        assertEquals(listOf("H", "L", "s1"), parts.compose(emptyList(), "H", "L", DescribedPage(1, 0, 4)) { it })
    }

    @Test
    fun planIsComputedFromShownDescribedScores() {
        // isté 0,30 a 0,29, slabšie 0,26 a 0,24; „/x/box.jpg" (0,30) je medzi presnými, takže sa nepočíta
        val described = listOf("/x/box.jpg" to 0.30f, "/x/a.jpg" to 0.29f, "/x/b.jpg" to 0.26f, "/x/c.jpg" to 0.24f)
        val r = SmartSearchResult(
            exact = mapOf("/x/box.jpg" to setOf(ExactKind.TEXT)),
            described = described.map { ScoredPath(it.first, it.second) },
            description = status,
            namedPerson = false,
        )
        val grid = listOf("/x/box.jpg", "/x/a.jpg", "/x/b.jpg", "/x/c.jpg")
        val parts = r.splitForGrid(grid, "zzz") { name(it) }
        assertEquals(listOf("/x/a.jpg", "/x/b.jpg", "/x/c.jpg"), parts.described)
        assertEquals(DescribedPlan(1, 1, 1, 1), parts.plan)
        // viacjazyčný model: prahy neplatia, prvých 40 bez oddeľovača
        val ml = r.copy(description = status.copy(multilingual = true)).splitForGrid(grid, "zzz") { name(it) }
        assertEquals(DescribedPlan(3, 0, 0, 3), ml.plan)
    }

    @Test
    fun nonPhotoItemsAreSkipped() {
        val r = result(emptyList(), listOf("/x/m1.jpg"))
        val parts = r.splitForGrid(listOf("section", "/x/m1.jpg"), "m") { if (it.startsWith("/")) name(it) else null }
        assertEquals(listOf("/x/m1.jpg"), parts.exact) // názov „m1.jpg" obsahuje „m"
        assertTrue(parts.described.isEmpty())
    }
}
