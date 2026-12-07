package org.fossify.gallery.clip

import org.junit.Assert.assertEquals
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
}
