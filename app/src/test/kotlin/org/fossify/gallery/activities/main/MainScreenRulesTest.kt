package org.fossify.gallery.activities.main

import org.fossify.gallery.activities.main.MainScreenRules.NoticeState
import org.fossify.gallery.activities.main.MainScreenRules.SearchHint
import org.fossify.gallery.activities.main.MainScreenRules.TopSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainScreenRulesTest {

    @Test
    fun poleNaFotkachHladatAViacVzdyOtvoriHladanie() {
        listOf(MainTab.PHOTOS, MainTab.SEARCH, MainTab.MORE).forEach { tab ->
            listOf(true, false).forEach { searchAll ->
                assertEquals("$tab/$searchAll", TopSearch.OPEN_SEARCH, MainScreenRules.topSearch(tab, searchAll, false))
            }
        }
    }

    @Test
    fun poleNaPriecinkochPodlaNastavenia() {
        assertEquals(TopSearch.OPEN_SEARCH, MainScreenRules.topSearch(MainTab.FOLDERS, true, false))
        assertEquals(TopSearch.FILTER, MainScreenRules.topSearch(MainTab.FOLDERS, false, false))
    }

    @Test
    fun priVyberePreInuAppkuPoleVzdyFiltruje() {
        MainTab.entries.forEach { tab ->
            listOf(true, false).forEach { searchAll ->
                assertEquals("$tab/$searchAll", TopSearch.FILTER, MainScreenRules.topSearch(tab, searchAll, true))
            }
        }
    }

    @Test
    fun napovedaPola() {
        assertEquals(SearchHint.LIBRARY, MainScreenRules.searchHint(MainTab.PHOTOS, false, false))
        assertEquals(SearchHint.LIBRARY, MainScreenRules.searchHint(MainTab.MORE, true, false))
        assertEquals(SearchHint.SEARCH_TAB, MainScreenRules.searchHint(MainTab.SEARCH, false, false))
        assertEquals(SearchHint.LIBRARY, MainScreenRules.searchHint(MainTab.FOLDERS, true, false))
        assertEquals(SearchHint.FOLDERS, MainScreenRules.searchHint(MainTab.FOLDERS, false, false))
        MainTab.entries.forEach { assertEquals(SearchHint.FOLDERS, MainScreenRules.searchHint(it, true, true)) }
    }

    @Test
    fun odkazPodPolomLenPriTexteAMimoVyberu() {
        assertTrue(MainScreenRules.showSwitchToSearch("pes", false))
        assertFalse(MainScreenRules.showSwitchToSearch("", false))
        assertFalse(MainScreenRules.showSwitchToSearch("pes", true))
        assertFalse(MainScreenRules.showSwitchToSearch("", true))
    }

    @Test
    fun vetaOStropeLenPriStropeANaKonci() {
        assertTrue(MainScreenRules.showCapSentence(capReached = true, atEnd = true))
        assertFalse(MainScreenRules.showCapSentence(capReached = true, atEnd = false))
        assertFalse(MainScreenRules.showCapSentence(capReached = false, atEnd = true))
        assertFalse(MainScreenRules.showCapSentence(capReached = false, atEnd = false))
    }

    @Test
    fun stropJeDosiahnutyOdLimitu() {
        assertFalse(MainScreenRules.isCapReached(0, 3000))
        assertFalse(MainScreenRules.isCapReached(2999, 3000))
        assertTrue(MainScreenRules.isCapReached(3000, 3000))
        assertTrue(MainScreenRules.isCapReached(3001, 3000))
    }

    @Test
    fun pasLenPoAktualizacii() {
        // čistá inštalácia: prvé spustenie (commons už započítal toto spustenie)
        assertEquals(NoticeState.DONE, MainScreenRules.noticeState(null, 1))
        assertEquals(NoticeState.DONE, MainScreenRules.noticeState(null, 0))
        // aktualizácia: appka bežala už pred touto verziou
        assertEquals(NoticeState.PENDING, MainScreenRules.noticeState(null, 2))
        assertEquals(NoticeState.PENDING, MainScreenRules.noticeState(null, 150))
        // uložený stav platí bez ohľadu na počet spustení
        assertEquals(NoticeState.DONE, MainScreenRules.noticeState("done", 150))
        assertEquals(NoticeState.PENDING, MainScreenRules.noticeState("pending", 1))
        assertEquals(NoticeState.DONE, MainScreenRules.noticeState("nezname", 1))
    }

    @Test
    fun pasSaUkazeRazANiePriVybere() {
        assertTrue(MainScreenRules.showNotice(NoticeState.PENDING, pickMode = false))
        assertFalse(MainScreenRules.showNotice(NoticeState.PENDING, pickMode = true))
        assertFalse(MainScreenRules.showNotice(NoticeState.DONE, pickMode = false))
        assertFalse(MainScreenRules.showNotice(NoticeState.DONE, pickMode = true))
    }

    @Test
    fun cacheSoSkrytymiJePoVypnutiNeplatnaHned() {
        // vznikla so zobrazenými skrytými, teraz sú vypnuté → neplatná aj 1 s po výpočte (bod 2)
        assertFalse(MainScreenRules.isCacheValid(1_000, true, false, 2_000, false, 30_000))
        assertFalse(MainScreenRules.isCacheValid(1_000, false, false, 2_000, true, 30_000))
        assertTrue(MainScreenRules.isCacheValid(1_000, true, false, 2_000, true, 30_000))
    }

    @Test
    fun cacheNeplatnaBezVypoctuPoUdalostiAPoBrzde() {
        assertFalse(MainScreenRules.isCacheValid(0, false, false, 2_000, false, 30_000))
        assertFalse(MainScreenRules.isCacheValid(1_000, false, true, 2_000, false, 30_000))
        assertTrue(MainScreenRules.isCacheValid(1_000, false, false, 30_999, false, 30_000))
        assertFalse(MainScreenRules.isCacheValid(1_000, false, false, 31_000, false, 30_000))
    }
}
