package org.fossify.gallery.activities.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainScreenStateTest {

    private fun stamped(showHidden: Boolean = false): MainScreenState = MainScreenState().apply {
        listOf(photos, memories, stats, searchCounts).forEach { it.stamp(NOW, showHidden) }
    }

    private fun MainScreenState.caches() = listOf(photos, memories, stats, searchCounts)

    @Test
    fun cacheBezVypoctuJeNeplatna() {
        MainScreenState().caches().forEach { assertTrue(it.needsRefresh(NOW, false)) }
    }

    @Test
    fun cachePoVypocteJePlatnaDoBrzdy() {
        val state = stamped()
        assertFalse(state.memories.needsRefresh(NOW + 1_000, false))
        assertTrue(state.memories.needsRefresh(NOW + MainScreenState.HOME_MEMORIES_MIN_INTERVAL, false))
        assertFalse(state.stats.needsRefresh(NOW + 1_000, false))
        assertTrue(state.stats.needsRefresh(NOW + MainScreenState.HOME_CLEANUP_MIN_INTERVAL, false))
        // Fotky nemajú brzdu času – prenačítajú sa po udalosti
        assertFalse(state.photos.needsRefresh(NOW + 24 * 3_600_000L, false))
    }

    @Test
    fun vznikloSoSkrytymiTerazVypnuteNeplatnaHned() {
        val state = stamped(showHidden = true)
        state.caches().forEach { assertTrue(it.needsRefresh(NOW + 1_000, false)) }
        // syncShowHidden zneplatní natrvalo – aj keby sa skryté znova zapli
        state.syncShowHidden(false)
        state.caches().forEach { assertTrue(it.invalidated) }
        state.caches().forEach { assertTrue(it.needsRefresh(NOW + 1_000, true)) }
    }

    @Test
    fun zmenaViditelnostiZneplatniVsetko() {
        var refreshed = 0
        val state = stamped().apply { onInvalidated = { refreshed++ } }
        state.visibilityChanged()
        state.caches().forEach { assertTrue(it.needsRefresh(NOW + 1, false)) }
        assertEquals(1, refreshed)
    }

    @Test
    fun zmenaKniznicePrenacitaLenFotky() {
        var refreshed = 0
        val state = stamped().apply { onInvalidated = { refreshed++ } }
        state.libraryChanged()
        assertTrue(state.photos.needsRefresh(NOW + 1, false))
        listOf(state.memories, state.stats, state.searchCounts).forEach { assertFalse(it.needsRefresh(NOW + 1, false)) }
        assertEquals(1, refreshed)
    }

    @Test
    fun novyVypocetZrusiZneplatnenie() {
        val state = stamped()
        state.visibilityChanged()
        state.photos.stamp(NOW + 10, false)
        assertFalse(state.photos.needsRefresh(NOW + 20, false))
    }

    private companion object {
        const val NOW = 1_700_000_000_000L
    }
}
