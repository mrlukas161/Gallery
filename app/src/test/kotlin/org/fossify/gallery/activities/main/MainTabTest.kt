package org.fossify.gallery.activities.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MainTabTest {

    @Test
    fun kluceSuJedinecneAKartySuStyri() {
        assertEquals(listOf("photos", "folders", "search", "more"), MainTab.entries.map { it.key })
        assertEquals(4, MainTab.entries.map { it.key }.toSet().size)
    }

    @Test
    fun fromKeyNajdeKazduKartu() {
        MainTab.entries.forEach { assertEquals(it, MainTab.fromKey(it.key)) }
    }

    @Test
    fun fromKeyNullANeznamyKluc() {
        assertNull(MainTab.fromKey(null))
        assertNull(MainTab.fromKey(""))
        assertNull(MainTab.fromKey("home"))
        assertNull(MainTab.fromKey("PHOTOS")) // kľúč nie je meno enumu
        assertNull(MainTab.fromKey("main_tab"))
    }

    @Test
    fun staraStrankaSediSPagerom() {
        // čísla stránok pagera do 0.68 (Domov · Priečinky · Posledné · Preskúmať) – takto sú uložené v start_page
        assertEquals(0, MainTab.OLD_PAGE_HOME)
        assertEquals(1, MainTab.OLD_PAGE_FOLDERS)
        assertEquals(2, MainTab.OLD_PAGE_RECENT)
        assertEquals(3, MainTab.OLD_PAGE_EXPLORE)
    }

    @Test
    fun migraciaVsetkychStarychStranok() {
        assertEquals(MainTab.SEARCH, MainTab.migrateStartPage(0)) // Domov
        assertEquals(MainTab.FOLDERS, MainTab.migrateStartPage(1)) // Priečinky
        assertEquals(MainTab.PHOTOS, MainTab.migrateStartPage(2)) // Posledné
        assertEquals(MainTab.SEARCH, MainTab.migrateStartPage(3)) // Preskúmať
    }

    @Test
    fun migraciaMimoRozsahuDaPriecinky() {
        listOf(-1, 4, 5, 99, Int.MIN_VALUE, Int.MAX_VALUE).forEach {
            assertEquals("start_page=$it", MainTab.FOLDERS, MainTab.migrateStartPage(it))
        }
    }

    @Test
    fun spatnyZapisStarejStranky() {
        assertEquals(2, MainTab.toStartPage(MainTab.PHOTOS))
        assertEquals(1, MainTab.toStartPage(MainTab.FOLDERS))
        assertEquals(3, MainTab.toStartPage(MainTab.SEARCH))
        assertEquals(0, MainTab.toStartPage(MainTab.MORE))
    }

    @Test
    fun tamASpat() {
        // karta → stará stránka → karta: každá karta okrem Viac sa vráti sama na seba
        MainTab.entries.filter { it != MainTab.MORE }.forEach {
            assertEquals(it, MainTab.migrateStartPage(MainTab.toStartPage(it)))
        }
        // Viac sa zapíše ako Domov a Domov sa migruje na Hľadať (Viac nemá starú stránku)
        assertEquals(MainTab.SEARCH, MainTab.migrateStartPage(MainTab.toStartPage(MainTab.MORE)))
        // stará stránka → karta → stará stránka: Priečinky a Posledné presne, Domov a Preskúmať zlúčené do Hľadať
        assertEquals(1, MainTab.toStartPage(MainTab.migrateStartPage(1)))
        assertEquals(2, MainTab.toStartPage(MainTab.migrateStartPage(2)))
        assertEquals(3, MainTab.toStartPage(MainTab.migrateStartPage(0)))
        assertEquals(3, MainTab.toStartPage(MainTab.migrateStartPage(3)))
    }

    @Test
    fun startTabMaPrednostPredStartPage() {
        assertEquals(MainTab.MORE, MainTab.resolveStartTab("more", 2))
        assertEquals(MainTab.PHOTOS, MainTab.resolveStartTab(null, 2))
        assertEquals(MainTab.SEARCH, MainTab.resolveStartTab("nezname", 0))
        assertEquals(MainTab.FOLDERS, MainTab.resolveStartTab(null, null))
        assertEquals(MainTab.FOLDERS, MainTab.resolveStartTab("nezname", null))
    }

    @Test
    fun citanieBezStartTabMigrujeAZapise() {
        val prefs = FakePrefs(mapOf(MainTab.KEY_START_PAGE to MainTab.OLD_PAGE_EXPLORE))
        assertEquals(MainTab.SEARCH, MainTab.readStartTab(prefs))
        assertEquals("search", prefs.values[MainTab.KEY_START_TAB])
        // stará hodnota ostáva (návrat na staršiu verziu)
        assertEquals(MainTab.OLD_PAGE_EXPLORE, prefs.values[MainTab.KEY_START_PAGE])
    }

    @Test
    fun citanieBezObochDaPriecinkyANicNezapise() {
        val prefs = FakePrefs()
        assertEquals(MainTab.FOLDERS, MainTab.readStartTab(prefs))
        assertTrue(prefs.values.isEmpty())
    }

    @Test
    fun citanieUlozenejKarty() {
        MainTab.entries.forEach { tab ->
            val prefs = FakePrefs(mapOf(MainTab.KEY_START_TAB to tab.key, MainTab.KEY_START_PAGE to 1))
            assertEquals(tab, MainTab.readStartTab(prefs))
        }
    }

    @Test
    fun zapisUlozStartTabAjStartPage() {
        MainTab.entries.forEach { tab ->
            val prefs = FakePrefs(mapOf(MainTab.KEY_START_PAGE to 1))
            MainTab.writeStartTab(prefs, tab)
            assertEquals(tab.key, prefs.values[MainTab.KEY_START_TAB])
            assertEquals(MainTab.toStartPage(tab), prefs.values[MainTab.KEY_START_PAGE])
            assertEquals(tab, MainTab.readStartTab(prefs))
        }
    }

    @Test
    fun prefsSuTieIsteAkoDoteraz() {
        assertEquals("galeria_faces", MainTab.PREFS)
        assertEquals("start_tab", MainTab.KEY_START_TAB)
        assertEquals("start_page", MainTab.KEY_START_PAGE)
    }
}
