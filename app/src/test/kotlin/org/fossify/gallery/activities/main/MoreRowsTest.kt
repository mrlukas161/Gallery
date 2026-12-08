package org.fossify.gallery.activities.main

import org.fossify.gallery.R
import org.fossify.gallery.activities.main.MoreRows.Action
import org.fossify.gallery.activities.main.MoreRows.Env
import org.fossify.gallery.activities.main.MoreRows.Item
import org.fossify.gallery.activities.main.MoreRows.Section
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// karta Viac (e1a-3 bod 1): sekcie, poradie, viditeľnosť a popisy riadkov z jednej tabuľky
class MoreRowsTest {

    private val base = Env(
        running = false,
        canSelfUpdate = true,
        batteryRestricted = false,
        hasCamera = true,
        googleRelations = false,
    )

    @Test
    fun prvyRiadokSuNastaveniaBezNadpisuSekcie() {
        assertEquals(Item.SETTINGS, MoreRows.visibleItems(base).first())
        assertEquals(Action.Settings, Item.SETTINGS.action)
        assertEquals(null, Item.SETTINGS.section.title)
        assertFalse(MoreRows.isSectionVisible(Section.TOP, base))
        // Nastavenia sú nad sekciou Spracovanie knižnice (A40)
        assertEquals(Section.PROCESSING, MoreRows.visibleItems(base)[1].section)
    }

    @Test
    fun poradieSekcii() {
        val order = Item.entries.map { it.section }.distinct()
        assertEquals(Section.entries.toList(), order)
        // riadky jednej sekcie sú spolu (žiadna sekcia sa nevracia)
        val runs = Item.entries.zipWithNext().count { (a, b) -> a.section != b.section }
        assertEquals(Section.entries.size - 1, runs)
        assertEquals(
            listOf(Item.UPDATES, Item.WHATS_NEW, Item.ABOUT, Item.FOSSIFY_APPS),
            Item.entries.filter { it.section == Section.APP },
        )
    }

    @Test
    fun zastavitLenPocasBehu() {
        assertFalse(Item.PROCESSING_STOP in MoreRows.visibleItems(base))
        assertTrue(Item.PROCESSING_STOP in MoreRows.visibleItems(base.copy(running = true)))
        // stav a rozpis sú vidno vždy
        listOf(false, true).forEach { running ->
            val items = MoreRows.visibleItems(base.copy(running = running))
            assertTrue(Item.PROCESSING in items && Item.PROCESSING_DETAIL in items)
        }
    }

    @Test
    fun aktualizacie_skusobnaKopiaUkazeVerziuANedaSaTuknut() {
        val copy = base.copy(canSelfUpdate = false)
        assertTrue(Item.UPDATES in MoreRows.visibleItems(copy))
        assertFalse(MoreRows.isClickable(Item.UPDATES, copy))
        assertEquals(R.string.skuska_version_no_update, MoreRows.summary(Item.UPDATES, copy))
        assertTrue(MoreRows.isClickable(Item.UPDATES, base))
        assertEquals(MoreRows.OPENS_IN_SETTINGS, MoreRows.summary(Item.UPDATES, base))
        // ostatné riadky sa ťuknúť dajú v oboch režimoch
        Item.entries.filter { it != Item.UPDATES }.forEach {
            assertTrue("$it", MoreRows.isClickable(it, copy) && MoreRows.isClickable(it, base))
        }
    }

    @Test
    fun bateria_lenPriObmedzenomBehu() {
        assertFalse(Item.BATTERY in MoreRows.visibleItems(base))
        assertTrue(Item.BATTERY in MoreRows.visibleItems(base.copy(batteryRestricted = true)))
        assertEquals(Action.BatterySettings, Item.BATTERY.action)
    }

    @Test
    fun fotoaparatPrePc_lenSKamerou() {
        assertTrue(Item.PC_CAMERA in MoreRows.visibleItems(base))
        assertFalse(Item.PC_CAMERA in MoreRows.visibleItems(base.copy(hasCamera = false)))
        // sekcia Prepojenia ostáva (Server pre PC, Prepojený telefón)
        assertTrue(MoreRows.isSectionVisible(Section.CONNECTIONS, base.copy(hasCamera = false)))
    }

    @Test
    fun dalsieAplikacie_lenBezHideGoogleRelations() {
        assertFalse(Item.FOSSIFY_APPS in MoreRows.visibleItems(base))
        assertTrue(Item.FOSSIFY_APPS in MoreRows.visibleItems(base.copy(googleRelations = true)))
    }

    @Test
    fun odkazyDoNastaveniMajuSpolocnyPopis() {
        val links = Item.entries.filter { it.action is Action.SettingsRow }
        assertEquals(
            listOf(
                Item.PC_SERVER, Item.PEOPLE_BACKUP, Item.PEOPLE_RESTORE, Item.AUTO_BACKUP, Item.AUTO_RESTORE,
                Item.PICASA_IMPORT, Item.EXPORT_SETTINGS, Item.UPDATES,
            ),
            links,
        )
        links.forEach { assertEquals("$it", MoreRows.OPENS_IN_SETTINGS, it.summary) }
        Item.entries.filter { it.section == Section.BACKUPS }.forEach { assertTrue("$it", it in links) }
        // riadky, ktoré konajú priamo, majú vlastný popis (stav a Podobné ho počítajú)
        Item.entries.filter { it !in links && it !in listOf(Item.PROCESSING, Item.SIMILAR) }.forEach {
            assertTrue("$it bez popisu", it.summary != null && it.summary != MoreRows.OPENS_IN_SETTINGS)
        }
    }

    @Test
    fun odkazyMieriaNaRiadkyZoZadania() {
        assertEquals(
            mapOf(
                Item.PC_SERVER to "settings_pc_server_holder",
                Item.PEOPLE_BACKUP to "settings_people_backup_holder",
                Item.PEOPLE_RESTORE to "settings_people_restore_holder",
                Item.AUTO_BACKUP to "settings_auto_backup_holder",
                Item.AUTO_RESTORE to "settings_auto_restore_holder",
                Item.PICASA_IMPORT to "settings_picasa_import_holder",
                Item.EXPORT_SETTINGS to "settings_export_holder",
                Item.UPDATES to "settings_check_updates_holder",
            ),
            MoreRows.settingsRows(),
        )
    }

    // popisy riadkov Nastavení, ktoré opisujú účinok ťuknutia, vo Viac nie sú (A40)
    @Test
    fun ziadnyZakazanyPopis() {
        val forbidden = setOf(
            R.string.pc_server_tap_to_start, R.string.pc_server_running_at, R.string.fb_backup_summary,
            R.string.fb_restore_summary, R.string.srv_battery_hint_action, R.string.sfera_c_menu_capture,
            R.string.kamera_settings_summary, R.string.family_settings_none, R.string.ta1_restore_auto_summary,
        )
        Env(running = true, canSelfUpdate = false, batteryRestricted = true, hasCamera = true, googleRelations = true)
            .let { env ->
                Item.entries.forEach { assertFalse("$it", MoreRows.summary(it, env) in forbidden) }
            }
        Item.entries.forEach { assertFalse("$it", it.summary in forbidden) }
    }

    @Test
    fun nadpisSekcieLenSViditelnymRiadkom() {
        Section.entries.filter { it.title != null }.forEach { assertTrue("$it", MoreRows.isSectionVisible(it, base)) }
    }
}
