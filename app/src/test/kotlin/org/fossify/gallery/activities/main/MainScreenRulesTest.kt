package org.fossify.gallery.activities.main

import org.fossify.gallery.activities.main.MainScreenRules.Back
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

    // brana069 bod 2: konkrétne prípady Späť (karta, úvodná karta, pole, skupina, výber pre inú appku, núdzový režim)
    @Test
    fun spatKonkretnePripady() {
        // chyba z 0.69.0: úvodné Fotky, skupina otvorená na skrytých Priečinkoch → appka skončí, skupina ostane
        assertEquals(Back.EXIT, back(MainTab.PHOTOS, MainTab.PHOTOS, group = true))
        assertEquals(Back.EXIT, back(MainTab.SEARCH, MainTab.SEARCH, group = true))
        assertEquals(Back.EXIT, back(MainTab.MORE, MainTab.MORE, group = true))
        // iná ako úvodná karta pri otvorenej skupine na Priečinkoch → úvodná karta
        assertEquals(Back.START_TAB, back(MainTab.MORE, MainTab.PHOTOS, group = true))
        // na Priečinkoch má skupina prednosť pred úvodnou kartou (doterajšie správanie)
        assertEquals(Back.SUBFOLDER_UP, back(MainTab.FOLDERS, MainTab.PHOTOS, group = true))
        assertEquals(Back.SUBFOLDER_UP, back(MainTab.FOLDERS, MainTab.FOLDERS, group = true))
        assertEquals(Back.START_TAB, back(MainTab.FOLDERS, MainTab.PHOTOS))
        assertEquals(Back.EXIT, back(MainTab.FOLDERS, MainTab.FOLDERS))
        // otvorené pole sa zavrie vždy ako prvé
        assertEquals(Back.CLOSE_SEARCH, back(MainTab.PHOTOS, MainTab.FOLDERS, search = true, group = true))
        // výber pre inú appku a núdzový režim: len Priečinky, žiadny návrat na úvodnú kartu
        assertEquals(Back.SUBFOLDER_UP, back(MainTab.FOLDERS, MainTab.PHOTOS, group = true, pick = true))
        assertEquals(Back.EXIT, back(MainTab.FOLDERS, MainTab.PHOTOS, pick = true))
        assertEquals(Back.SUBFOLDER_UP, back(null, MainTab.PHOTOS, group = true, emergency = true))
        assertEquals(Back.EXIT, back(null, MainTab.PHOTOS, emergency = true))
        // pred zobrazením prvej karty (tab = null) sa Späť vráti na úvodnú kartu ako doteraz
        assertEquals(Back.START_TAB, back(null, MainTab.PHOTOS))
    }

    // všetky kombinácie: skupina podpriečinkov sa zatvára len na Priečinkoch (alebo keď sú len Priečinky)
    @Test
    fun spatVsetkyKombinacie() {
        val cases = backCases()
        assertEquals(5 * 4 * 2 * 2 * 2 * 2, cases.size)
        for (c in cases) {
            val actual = MainScreenRules.back(c.tab, c.start, c.search, c.group, c.pick, c.emergency)
            assertEquals(c.toString(), expectedBack(c), actual)
            // skupina na skrytej karte sa nikdy potichu nezatvára
            if (actual == Back.SUBFOLDER_UP) assertTrue(c.toString(), c.tab == MainTab.FOLDERS || c.onlyFolders)
        }
    }

    private data class BackCase(
        val tab: MainTab?,
        val start: MainTab,
        val search: Boolean,
        val group: Boolean,
        val pick: Boolean,
        val emergency: Boolean,
    ) {
        val onlyFolders get() = pick || emergency
    }

    // každá karta (aj žiadna) × každá úvodná karta × 16 kombinácií štyroch príznakov (bity flags)
    private fun backCases(): List<BackCase> = (listOf<MainTab?>(null) + MainTab.entries).flatMap { tab ->
        MainTab.entries.flatMap { start ->
            (0 until 16).map { flags ->
                BackCase(tab, start, flags and 1 != 0, flags and 2 != 0, flags and 4 != 0, flags and 8 != 0)
            }
        }
    }

    // zadanie brana069 bod 2 slovami: pole → zavrieť; skupina len na Priečinkoch (alebo keď sú len Priečinky);
    // inak iná karta → úvodná, úvodná karta → koniec
    private fun expectedBack(c: BackCase): Back = when {
        c.search -> Back.CLOSE_SEARCH
        c.group && (c.tab == MainTab.FOLDERS || c.onlyFolders) -> Back.SUBFOLDER_UP
        !c.onlyFolders && c.tab != c.start -> Back.START_TAB
        else -> Back.EXIT
    }

    private fun back(
        tab: MainTab?,
        start: MainTab,
        search: Boolean = false,
        group: Boolean = false,
        pick: Boolean = false,
        emergency: Boolean = false,
    ) = MainScreenRules.back(tab, start, search, group, pick, emergency)
}
