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

    // Zmena viditeľnosti (zamknutie priečinka, vypnutie skrytých) počas bežiaceho výpočtu: výsledok zo starého
    // stavu sa nesmie ukázať a cache nesmie po dobehnutí vyzerať platne – na všetkých štyroch miestach
    // (Fotky, Spomienka, Podobné a duplikáty vo Viac, počty na Hľadať).
    @Test
    fun zneplatneniePocasVypoctuSaPoDobehnutiNestrati() {
        stamped().caches().indices.forEach { i ->
            var refreshed = 0
            val state = stamped().apply { onInvalidated = { refreshed++ } }
            val cache = state.caches()[i]
            state.visibilityChanged()
            val generation = cache.start()
            state.visibilityChanged() // napr. zamknutie priečinka, kým výpočet beží
            assertFalse("cache $i: výsledok zo starého stavu", state.finish(cache, generation, false, false, NOW + 5))
            assertTrue("cache $i: zneplatnenie sa stratilo", cache.invalidated)
            assertTrue(cache.needsRefresh(NOW + 6, false))
            assertFalse(cache.running)
            assertEquals("cache $i: karta na obrazovke sa nespustila znova", 3, refreshed)
            // nový výpočet po udalosti už platí
            val again = cache.start()
            assertTrue(state.finish(cache, again, false, false, NOW + 7))
            assertFalse(cache.needsRefresh(NOW + 8, false))
            assertEquals(3, refreshed)
        }
    }

    @Test
    fun zmenaKnizniceFotiekPocasVypoctuSaNestrati() {
        val state = stamped()
        val generation = state.photos.start()
        state.libraryChanged()
        assertFalse(state.finish(state.photos, generation, false, false, NOW + 5))
        assertTrue(state.photos.needsRefresh(NOW + 6, false))
    }

    // výpočet začal so zobrazenými skrytými, medzitým sa dočasné zobrazenie samo vyplo (onStop, prehliadač)
    @Test
    fun vypnutieSkrytychPocasVypoctuVysledokZahodi() {
        var refreshed = 0
        val state = MainScreenState().apply { onInvalidated = { refreshed++ } }
        state.caches().forEach { cache ->
            val generation = cache.start()
            assertFalse(state.finish(cache, generation, true, false, NOW))
            assertTrue(cache.needsRefresh(NOW + 1, false))
        }
        assertEquals(4, refreshed)
    }

    @Test
    fun vypocetBezUdalostiPlatiABezObnovy() {
        var refreshed = 0
        val state = MainScreenState().apply { onInvalidated = { refreshed++ } }
        state.caches().forEach { cache ->
            val generation = cache.start()
            assertTrue(cache.running)
            assertTrue(state.finish(cache, generation, false, false, NOW))
            assertFalse(cache.running)
            assertFalse(cache.needsRefresh(NOW + 1, false))
        }
        assertEquals(0, refreshed)
    }

    // výpočet spustený po zneplatnení (so starou hodnotou skrytých v cache) opakované onShown nezahodí
    @Test
    fun syncShowHiddenNezahodiVypocetSpustenyPoZneplatneni() {
        val state = stamped(showHidden = true)
        state.syncShowHidden(false)
        val generation = state.photos.start()
        state.syncShowHidden(false) // ďalšie onShown / onResume počas behu
        assertTrue(state.finish(state.photos, generation, false, false, NOW + 5))
        assertFalse(state.photos.needsRefresh(NOW + 6, false))
    }

    private companion object {
        const val NOW = 1_700_000_000_000L
    }
}
