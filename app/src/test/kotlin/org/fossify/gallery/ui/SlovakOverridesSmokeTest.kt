package org.fossify.gallery.ui

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.fossify.gallery.R
import org.fossify.gallery.safety.TestCopy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// E2a: prepis textu knižnice commons musí na slovenskom telefóne naozaj vyhrať. Text vo values/ appky nad
// values-sk knižnice nevyhrá (tak sa „Vybrať všetko“ ukazovalo ako „Označiť všetko“), preto sú prepisy vo
// values-sk/strings_commons_sk.xml. Test číta zlúčené zdroje (-Pui) v slovenčine.
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "sk")
class SlovakOverridesSmokeTest {

    private lateinit var context: Application

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        SmokeEnv.setUp(context)
    }

    @After
    fun tearDown() = SmokeEnv.tearDown()

    @Test
    fun prepisyKniznicePlatiaVSlovencine() {
        val res = context.resources
        val shown = mapOf(
            "select_all" to res.getString(org.fossify.commons.R.string.select_all),
            "loading" to res.getString(org.fossify.commons.R.string.loading),
            "search_folders" to res.getString(org.fossify.commons.R.string.search_folders),
            "search" to res.getString(org.fossify.commons.R.string.search),
            "deleting_folder" to res.getString(org.fossify.commons.R.string.deleting_folder),
            "app_launcher_name" to res.getString(R.string.app_launcher_name),
            "switch_to_file_search" to res.getString(R.string.switch_to_file_search),
        )
        println("DYM texty sk: $shown")
        assertEquals("Vybrať všetko", shown["select_all"])
        assertEquals("Načítavam…", shown["loading"])
        assertEquals("Hľadať priečinky", shown["search_folders"])
        assertEquals("Hľadať", shown["search"])
        assertEquals("Vymazáva sa priečinok „%s“", shown["deleting_folder"])
        // ostrá appka „Galéria+“ (values-sk); skúšobná kópia má vlastné prekrytie v app/src/debug/res/values-sk
        val launcher = if (TestCopy.isLive(context.packageName)) "Galéria+" else "Galéria+ skúška"
        assertEquals(launcher, shown["app_launcher_name"])
        assertEquals("Hľadať v celej knižnici", shown["switch_to_file_search"])
    }

    @Test
    fun priebehMazaniaHovoriVymazat() {
        val res = context.resources
        val plural = org.fossify.commons.R.plurals.deleting_items
        val shown = listOf(1, 3, 5).map { res.getQuantityString(plural, it, it) }
        println("DYM texty sk deleting_items: $shown")
        assertEquals(
            listOf("Vymazáva sa 1 položka", "Vymazávajú sa 3 položky", "Vymazáva sa 5 položiek"),
            shown,
        )
    }
}
