package org.fossify.gallery.helpers

import org.junit.Assert.assertEquals
import org.junit.Test

class IndexStatusSummaryTest {
    private fun item(key: String, done: Int, total: Int = 100, modelMissing: Boolean = false) =
        IndexStatus.Item(key, 0, done, total, running = false, modelMissing = modelMissing)

    private val others = listOf(item("faces", 100), item("ocr", 100), item("geo", 100))

    @Test
    fun doneOnlyWithClipModelAndIndex() {
        assertEquals(IndexStatus.Summary.DONE, IndexStatus.summary(others + item("clip", 100)))
        // bez modelu sa CLIP do percenta nepočíta (100 %), ale „Hotovo" sa povedať nesmie
        val noModel = others + item("clip", 0, modelMissing = true)
        assertEquals(100, IndexStatus.overallPercent(noModel))
        assertEquals(IndexStatus.Summary.DONE_WITHOUT_CLIP_MODEL, IndexStatus.summary(noModel))
        // model je, index prázdny -> nie je hotovo
        assertEquals(IndexStatus.Summary.PARTIAL, IndexStatus.summary(others + item("clip", 0)))
    }

    @Test
    fun clipRowNeverReportsCountWithoutModel() {
        assertEquals(IndexStatus.ClipRow.MODEL_MISSING, IndexStatus.clipRow(false, false, 1200))
        assertEquals(IndexStatus.ClipRow.INDEXED, IndexStatus.clipRow(false, true, 1200))
        assertEquals(IndexStatus.ClipRow.NOT_INDEXED, IndexStatus.clipRow(false, true, 0))
        assertEquals(IndexStatus.ClipRow.RUNNING, IndexStatus.clipRow(true, false, 0))
    }
}
