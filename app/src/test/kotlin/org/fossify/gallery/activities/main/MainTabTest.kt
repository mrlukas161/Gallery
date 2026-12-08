package org.fossify.gallery.activities.main

import org.fossify.gallery.adapters.MainPagesAdapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
        assertEquals(MainPagesAdapter.PAGE_HOME, MainTab.OLD_PAGE_HOME)
        assertEquals(MainPagesAdapter.PAGE_FOLDERS, MainTab.OLD_PAGE_FOLDERS)
        assertEquals(MainPagesAdapter.PAGE_RECENT, MainTab.OLD_PAGE_RECENT)
        assertEquals(MainPagesAdapter.PAGE_EXPLORE, MainTab.OLD_PAGE_EXPLORE)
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
}
