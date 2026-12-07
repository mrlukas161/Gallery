package org.fossify.gallery.clip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DescriptionSearchTest {
    @Test
    fun englishModelWhenEveryWordIsKnown() {
        assertEquals(listOf(TextModel.ENGLISH, TextModel.MULTILINGUAL), DescriptionLogic.modelOrder(true, true, true))
        assertEquals(listOf(TextModel.ENGLISH), DescriptionLogic.modelOrder(true, true, false))
        // všetko preložené, ale anglický model chýba -> viacjazyčný
        assertEquals(listOf(TextModel.MULTILINGUAL), DescriptionLogic.modelOrder(true, false, true))
    }

    @Test
    fun multilingualModelForUnknownWords() {
        assertEquals(listOf(TextModel.MULTILINGUAL, TextModel.ENGLISH), DescriptionLogic.modelOrder(false, true, true))
        // viacjazyčný nie je -> aspoň anglický (nepreložené slová oznámi stav)
        assertEquals(listOf(TextModel.ENGLISH), DescriptionLogic.modelOrder(false, true, false))
        assertTrue(DescriptionLogic.modelOrder(false, false, false).isEmpty())
    }

    private val vectors = listOf(
        "a.jpg" to floatArrayOf(1f, 0f),
        "b.jpg" to floatArrayOf(0.6f, 0.8f),
        "c.jpg" to floatArrayOf(0f, 1f),
        "d.jpg" to floatArrayOf(0.8f, 0.6f),
    )

    @Test
    fun rankKeepsSimilarityOrderAboveThreshold() {
        val ranked = DescriptionLogic.rank(vectors, floatArrayOf(1f, 0f), 0.5f)
        assertEquals(listOf("a.jpg", "d.jpg", "b.jpg"), ranked.map { it.path })
        assertEquals(0.8f, ranked[1].score, 1e-6f)
    }

    @Test
    fun topNIsTakenAfterFilter() {
        val ranked = DescriptionLogic.rank(vectors, floatArrayOf(1f, 0f), 0f)
        // a.jpg je skrytá / mimo priečinka: miesto v top-2 dostanú ďalšie v poradí
        val picked = DescriptionLogic.select(ranked, { it != "a.jpg" }, 2)
        assertEquals(listOf("d.jpg", "b.jpg"), picked.map { it.path })
        assertEquals(4, DescriptionLogic.select(ranked, { true }, 40).size)
    }

    @Test
    fun coverageCountsOnlyAllowedPhotos() {
        val indexed = listOf("/dcim/a.jpg", "/dcim/b.jpg", "/locked/c.jpg")
        assertEquals(2, DescriptionLogic.coverage(indexed, setOf("/dcim/a.jpg", "/dcim/b.jpg", "/dcim/new.jpg")))
    }

    @Test
    fun similarPhotosAreSortedWithoutSelfAndAfterFilter() {
        val query = floatArrayOf(1f, 0f) // vektor otvorenej a.jpg
        val similar = DescriptionLogic.similarTo("a.jpg", query, vectors, { it != "d.jpg" }, 60)
        // bez fotky samotnej, d.jpg je skrytá, zvyšok od najpodobnejšej (aj pod prahom hľadania textom)
        assertEquals(listOf("b.jpg", "c.jpg"), similar.map { it.path })
        assertEquals(listOf("d.jpg"), DescriptionLogic.similarTo("a.jpg", query, vectors, { true }, 1).map { it.path })
    }

    private fun status(
        state: DescriptionStatus.State,
        indexed: Int = 0,
        total: Int = 0,
        unknown: List<String> = emptyList(),
        multilingual: Boolean = false,
    ) = DescriptionStatus(state, indexed, total, unknown, multilingual)

    @Test
    fun noticeForMissingModel() {
        assertEquals(
            DescriptionNotice.ModelMissing,
            DescriptionLogic.notice(status(DescriptionStatus.State.MODEL_MISSING), false),
        )
    }

    @Test
    fun noticeForUnknownWordsOffersSlovakModelOnlyWhenMissing() {
        val st = status(DescriptionStatus.State.OK, 50, 100, listOf("mikroskop"))
        assertEquals(DescriptionNotice.UnknownWords(listOf("mikroskop"), true), DescriptionLogic.notice(st, false))
        assertEquals(DescriptionNotice.UnknownWords(listOf("mikroskop"), false), DescriptionLogic.notice(st, true))
        // viacjazyčný model slovo spracoval -> o slove netreba hovoriť, ostáva neúplný index
        assertEquals(
            DescriptionNotice.Incomplete(50, 100),
            DescriptionLogic.notice(st.copy(multilingual = true), true),
        )
    }

    @Test
    fun noticeForIncompleteIndex() {
        assertEquals(
            DescriptionNotice.Incomplete(0, 120),
            DescriptionLogic.notice(status(DescriptionStatus.State.INDEX_EMPTY, total = 120), false),
        )
        assertNull(DescriptionLogic.notice(status(DescriptionStatus.State.OK, 120, 120), false))
        // celok neznámy (bez povolenia) -> nič
        assertNull(DescriptionLogic.notice(status(DescriptionStatus.State.INDEX_EMPTY), false))
    }

    // pár fotiek, ktoré sa nedajú prečítať, sa nespracuje nikdy — riadok „X z N" nesmie ostať natrvalo
    @Test
    fun incompleteIndexOnlyWithMeaningfulGap() {
        fun ok(indexed: Int, total: Int) =
            DescriptionLogic.notice(status(DescriptionStatus.State.OK, indexed, total), false)
        assertNull(ok(19_999, 20_000))
        assertNull(ok(19_800, 20_000)) // chýba presne 1 %
        assertEquals(DescriptionNotice.Incomplete(19_799, 20_000), ok(19_799, 20_000))
        assertNull(ok(80, 100)) // chýba 20 (najmenej 20 fotiek)
        assertEquals(DescriptionNotice.Incomplete(79, 100), ok(79, 100))
        // prázdny index sa hlási vždy, aj pri malej knižnici
        assertEquals(
            DescriptionNotice.Incomplete(0, 5),
            DescriptionLogic.notice(status(DescriptionStatus.State.INDEX_EMPTY, total = 5), false),
        )
    }

    @Test
    fun totalCountsOnlyOpenFolderWhenScoped() {
        val allowed = setOf("/dcim/a.jpg", "/dcim/b.jpg", "/pics/c.jpg")
        assertEquals(allowed, DescriptionLogic.inScope(allowed, null))
        assertEquals(setOf("/pics/c.jpg"), DescriptionLogic.inScope(allowed) { it.startsWith("/pics/") })
    }

    @Test
    fun noNoticeWhenNotRunOrFailed() {
        assertNull(DescriptionLogic.notice(status(DescriptionStatus.State.NOT_RUN), false))
        assertNull(DescriptionLogic.notice(status(DescriptionStatus.State.ERROR, unknown = listOf("x")), false))
    }
}
