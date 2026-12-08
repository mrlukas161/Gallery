package org.fossify.gallery.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.Lifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.viewpager.widget.ViewPager
import org.fossify.commons.helpers.NOMEDIA
import org.fossify.commons.helpers.PROTECTION_PIN
import org.fossify.gallery.R
import org.fossify.gallery.activities.MainActivity
import org.fossify.gallery.activities.main.MainScreenState
import org.fossify.gallery.activities.main.MainTab
import org.fossify.gallery.activities.main.navId
import org.fossify.gallery.adapters.DirectoryAdapter
import org.fossify.gallery.adapters.PhotoPathsAdapter
import org.fossify.gallery.extensions.config
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.util.concurrent.CountDownLatch

// brana069 krok 2: zmena viditeľnosti mimo hlavnej obrazovky (vylúčenie v Nastaveniach, zamknutie, skrytie
// priečinka na Priečinkoch) Fotky a Spomienku zneplatní (podpis viditeľnosti) a starý zoznam zmizne HNEĎ –
// nie až s novým výsledkom. Kým výpočet nedobehne, drží FakeMediaStore.gate dopyty z pozadia (stav „pred
// dobehnutím“). Zmena knižnice starý zoznam nechá (žiadne bliknutie). Vo výstupe sú riadky „DYM viditeľnosť …“.
@RunWith(RobolectricTestRunner::class)
class VisibilityChangeSmokeTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        SmokeEnv.setUp(app)
        MainTab.writeStartTab(app.getSharedPreferences(MainTab.PREFS, Context.MODE_PRIVATE), MainTab.PHOTOS)
    }

    @After
    fun tearDown() {
        openGate()
        SmokeEnv.tearDown()
    }

    // (a) Viac → Nastavenia → Spravovať vylúčené priečinky → pridať priečinok → Späť
    @Test
    fun vylucenieVNastaveniachFotkyHnedBezPriecinka() {
        val library = LibraryFixtures(withMemory = false).install()
        val folder = library.folders[2] // WhatsApp Images
        onPhotos(library) { scenario ->
            app.config.addExcludedFolder(folder.absolutePath)
            pauseResumeHeld(scenario) { activity -> assertGone(activity, folder, "vylúčenie, hneď po návrate") }
            SmokeEnv.settle()
            scenario.onActivity { activity -> assertBack(activity, library, folder, "vylúčenie, po výpočte") }
        }
        SmokeEnv.assertNoBackgroundCrash("vylúčenie v Nastaveniach")
    }

    // (b) zamknutie priečinka mimo mriežky (config ako dialóg zámku) – Fotky aj pás Spomienky („Pred rokom“ je
    // celá z priečinka Výlet)
    @Test
    fun zamknutieMimoMriezkyFotkyASpomienkaHned() {
        val library = LibraryFixtures(withMemory = true).install()
        val folder = library.folders.last() // Výlet
        onPhotos(library) { scenario ->
            scenario.onActivity { activity ->
                assertTrue("predpoklad: Spomienka je vidno", memoryRow(activity).isShown)
                assertTrue("predpoklad: spomienka je v stave", state(activity).memoryList?.isNotEmpty() == true)
            }
            app.config.addFolderProtection(folder.absolutePath, "hash", PROTECTION_PIN)
            pauseResumeHeld(scenario) { activity ->
                assertGone(activity, folder, "zamknutie, hneď po návrate")
                assertFalse("Spomienka zo zamknutého priečinka ostala", memoryRow(activity).isShown)
                assertNull("stará spomienka ostala v stave", state(activity).memoryList)
            }
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                assertBack(activity, library, folder, "zamknutie, po výpočte")
                assertFalse("Spomienka zo zamknutého priečinka po výpočte", memoryRow(activity).isShown)
                assertTrue("odkaz Všetky spomienky", activity.findViewById<View>(R.id.photos_memories_link).isShown)
            }
        }
        SmokeEnv.assertNoBackgroundCrash("zamknutie mimo mriežky")
    }

    // (c) Priečinky: podržať priečinok → Skryť (DirectoryAdapter.hideFolder → .nomedia) → prepnúť na Fotky
    @Test
    fun skrytieNaPriecinkochFotkyBezPriecinka() {
        val library = LibraryFixtures(withMemory = false).install()
        val folder = library.folders[1] // Screenshots
        onPhotos(library) { scenario ->
            scenario.onActivity { activity ->
                tab(activity, MainTab.FOLDERS)
                hideOnFolders(activity, folder)
                assertTrue("priečinok sa neskryl", File(folder, NOMEDIA).exists())
                FakeMediaStore.gate = CountDownLatch(1)
                tab(activity, MainTab.PHOTOS)
                assertGone(activity, folder, "skrytie, hneď po prepnutí")
                openGate()
            }
            SmokeEnv.settle()
            scenario.onActivity { activity -> assertBack(activity, library, folder, "skrytie, po výpočte") }
        }
        SmokeEnv.assertNoBackgroundCrash("skrytie na Priečinkoch")
    }

    // (c2) to isté skrytie BEZ prepnutia karty: susednú kartu Fotky vidno pri potiahnutí skôr, než sa vyberie,
    // preto starý zoznam zmizne hneď po skrytí (DirectoryAdapter.hideFolder ohlási len updateDirectories)
    @Test
    fun skrytieNaPriecinkochSusedneFotkyHnedBezPrepnutia() {
        val library = LibraryFixtures(withMemory = false).install()
        val folder = library.folders[1] // Screenshots
        onPhotos(library) { scenario ->
            scenario.onActivity { activity ->
                tab(activity, MainTab.FOLDERS)
                hideOnFolders(activity, folder)
                assertTrue("priečinok sa neskryl", File(folder, NOMEDIA).exists())
                assertGone(activity, folder, "skrytie, susedná karta bez prepnutia")
                assertTrue("skrytie: Fotky sa nezneplatnili", state(activity).photos.invalidated)
                tab(activity, MainTab.PHOTOS)
            }
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                assertBack(activity, library, folder, "skrytie bez prepnutia, po výpočte")
            }
        }
        SmokeEnv.assertNoBackgroundCrash("skrytie na Priečinkoch bez prepnutia karty")
    }

    // (d) zmena knižnice (nová fotka, zmazanie) starý zoznam do výsledku nechá – žiadne bliknutie
    @Test
    fun zmenaKnizniceStaryZoznamNecha() {
        val library = LibraryFixtures(withMemory = true).install()
        onPhotos(library) { scenario ->
            scenario.onActivity { activity ->
                val before = ArrayList(paths(activity))
                state(activity).libraryChanged()
                assertTrue("Fotky sa nezačali načítavať", state(activity).photos.running)
                println("DYM viditeľnosť zmena knižnice: ${paths(activity).size} z ${before.size} ostalo")
                assertEquals("zmena knižnice odstránila starý zoznam", before, paths(activity))
                assertTrue("zmena knižnice skryla Spomienku", memoryRow(activity).isShown)
            }
            SmokeEnv.settle()
            scenario.onActivity { activity -> assertEquals(library.items.size, paths(activity).size) }
        }
        SmokeEnv.assertNoBackgroundCrash("zmena knižnice")
    }

    // Kontrola línie brana069: akcia na Priečinkoch, ktorá viditeľnosť nemení (tu zmena obalu cez DirectoryAdapter
    // → storeCovers → refreshItems; rovnako premenovanie, zmazanie, kopírovanie, Kôš, Obľúbené), Fotky
    // NEvyprázdni: starý zoznam, Spomienka aj miesto v mriežke ostanú do nového výsledku (žiadne bliknutie)
    @Test
    fun zmenaObaluNaPriecinkochFotkyDrziaZoznamAMiesto() {
        val library = LibraryFixtures(withMemory = true).install()
        onPhotos(library) { scenario ->
            var before: List<String> = emptyList()
            scenario.onActivity { activity ->
                before = ArrayList(paths(activity))
                assertTrue("predpoklad: Spomienka je vidno", memoryRow(activity).isShown)
                recentGrid(activity).scrollToPosition(before.size - 1)
                SmokeEnv.settle()
                assertTrue("predpoklad: mriežka posunutá", firstVisible(activity) > 0)
                tab(activity, MainTab.FOLDERS)
                selectOnFolders(activity, listOf(library.folders[1])).actionItemPressed(R.id.cab_use_default)
                SmokeEnv.settle()
                assertTrue("obal: Fotky sa nezneplatnili", state(activity).photos.invalidated)
                assertEquals("obal: Fotky vyprázdnené mimo obrazovky", before.size, paths(activity).size)
                assertEquals("obal: Fotky vyprázdnené mimo obrazovky", before, paths(activity))
                assertEquals("obal: recentPaths vyprázdnené", before, state(activity).recentPaths)
                assertTrue("obal: Spomienka zahodená", state(activity).memoryList?.isNotEmpty() == true)
                FakeMediaStore.gate = CountDownLatch(1)
                tab(activity, MainTab.PHOTOS)
                assertTrue("obal: Fotky sa po návrate nezačali načítavať", state(activity).photos.running)
                println("DYM viditeľnosť zmena obalu: ${paths(activity).size} z ${before.size} ostalo")
                assertEquals("obal: po návrate na Fotky prázdna mriežka", before.size, paths(activity).size)
                assertEquals("obal: po návrate na Fotky prázdna mriežka", before, paths(activity))
                assertTrue("obal: Spomienka zmizla", memoryRow(activity).isShown)
                openGate()
            }
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                assertEquals(before.toSet(), paths(activity).toSet())
                println("DYM viditeľnosť zmena obalu: prvá viditeľná ${firstVisible(activity)}")
                assertTrue("obal: mriežka Fotiek začína znova navrchu", firstVisible(activity) > 0)
                assertTrue("obal: Spomienka po výpočte", memoryRow(activity).isShown)
            }
        }
        SmokeEnv.assertNoBackgroundCrash("zmena obalu na Priečinkoch")
    }

    // Vylúčenie dvoch priečinkov na Priečinkoch (DirectoryAdapter.tryExcludeFolder → refreshItems) mení podpis
    // viditeľnosti: fotky vylúčených priečinkov zmiznú z Fotiek HNEĎ – ešte na karte Priečinky a pred výsledkom
    @Test
    fun vylucenieNaPriecinkochFotkyHnedBezPriecinkov() {
        val library = LibraryFixtures(withMemory = true).install()
        val excluded = library.folders.subList(1, 3) // Screenshots, WhatsApp Images
        onPhotos(library) { scenario ->
            scenario.onActivity { activity ->
                tab(activity, MainTab.FOLDERS)
                val adapter = selectOnFolders(activity, excluded)
                FakeMediaStore.gate = CountDownLatch(1)
                adapter.actionItemPressed(R.id.cab_exclude)
                assertEquals(excluded.map { it.absolutePath }.toSet(), app.config.excludedFolders)
                excluded.forEach { assertGone(activity, it, "vylúčenie na Priečinkoch, hneď") }
                assertNull("vylúčenie na Priečinkoch: stará Spomienka", state(activity).memoryList)
                tab(activity, MainTab.PHOTOS)
                excluded.forEach { assertGone(activity, it, "vylúčenie na Priečinkoch, po prepnutí") }
                openGate()
            }
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                val expected = library.items.map { it.path }
                    .filter { path -> excluded.none { inFolder(listOf(path), it).isNotEmpty() } }
                assertEquals("vylúčenie na Priečinkoch: po výpočte", expected.toSet(), paths(activity).toSet())
            }
        }
        SmokeEnv.assertNoBackgroundCrash("vylúčenie na Priečinkoch")
    }

    private fun onPhotos(library: LibraryFixtures, block: (ActivityScenario<MainActivity>) -> Unit) {
        ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java)).use { scenario ->
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                SmokeEnv.dismissDialogs()
                assertEquals("predpoklad: Fotky načítané", library.items.size, paths(activity).size)
            }
            block(scenario)
        }
    }

    // pauza a návrat (napr. z Nastavení); [check] beží hneď po návrate, kým dopyty Fotiek a Spomienky čakajú
    private fun pauseResumeHeld(scenario: ActivityScenario<MainActivity>, check: (MainActivity) -> Unit) {
        scenario.moveToState(Lifecycle.State.STARTED)
        FakeMediaStore.gate = CountDownLatch(1)
        try {
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.onActivity { activity ->
                check(activity)
                assertTrue("Fotky sa po návrate nezačali načítavať", state(activity).photos.running)
            }
        } finally {
            openGate()
        }
    }

    // starý zoznam je preč z mriežky aj zo zoznamu pre prehliadač; prázdny stav sa počas načítania neukáže
    private fun assertGone(activity: MainActivity, folder: File, case: String) {
        val adapterPaths = paths(activity)
        val recent = state(activity).recentPaths
        println("DYM viditeľnosť $case: mriežka ${adapterPaths.size}, recentPaths ${recent.size}")
        val shown = inFolder(adapterPaths, folder)
        assertEquals("$case: mriežka ukazuje fotky z ${folder.name}", emptyList<String>(), shown)
        assertEquals("$case: recentPaths drží ${folder.name}", emptyList<String>(), inFolder(recent, folder))
        val placeholder = activity.findViewById<View>(R.id.recent_placeholder)
        assertFalse("$case: počas načítania prázdny stav", placeholder.isShown)
        assertFalse("$case: veta o strope", activity.findViewById<View>(R.id.recent_cap).isShown)
    }

    private fun assertBack(activity: MainActivity, library: LibraryFixtures, folder: File, case: String) {
        val adapterPaths = paths(activity)
        val expected = library.items.map { it.path }.filter { inFolder(listOf(it), folder).isEmpty() }
        println("DYM viditeľnosť $case: mriežka ${adapterPaths.size} z ${library.items.size}")
        assertEquals("$case: fotky z ${folder.name}", emptyList<String>(), inFolder(adapterPaths, folder))
        assertEquals("$case: ostatné fotky nie sú späť", expected.toSet(), adapterPaths.toSet())
        assertTrue("$case: recentPaths je iný zoznam ako mriežka", state(activity).recentPaths === adapterPaths)
    }

    private fun hideOnFolders(activity: MainActivity, folder: File) {
        val adapter = selectOnFolders(activity, listOf(folder))
        adapter.actionItemPressed(R.id.cab_hide)
        SmokeEnv.settle()
        // prvé skrytie sa pýta s vysvetlením (.nomedia)
        ShadowDialog.getShownDialogs().filter { it.isShowing }.lastOrNull()?.let {
            (it as AlertDialog).getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        }
        SmokeEnv.settle()
    }

    // Priečinky: dlhé podržanie prvého priečinka, ďalšie ťukom (výber viacerých); vráti adaptér mriežky
    private fun selectOnFolders(activity: MainActivity, folders: List<File>): DirectoryAdapter {
        val grid = activity.findViewById<RecyclerView>(R.id.directories_grid)
        val adapter = grid.adapter as? DirectoryAdapter ?: error("mriežka priečinkov nemá adaptér")
        folders.forEachIndexed { index, folder ->
            val position = adapter.dirs.indexOfFirst { it.path == folder.absolutePath }
            assertTrue("${folder.name} nie je v Priečinkoch: ${adapter.dirs.map { it.path }}", position >= 0)
            grid.scrollToPosition(position)
            SmokeEnv.settle()
            val item = grid.findViewHolderForAdapterPosition(position)?.itemView ?: error("priečinok nie je vykreslený")
            if (index == 0) item.performLongClick() else item.performClick()
            SmokeEnv.settle()
        }
        return adapter
    }

    private fun tab(activity: Activity, tab: MainTab) {
        activity.findViewById<View>(tab.navId).performClick()
        assertEquals(tab.ordinal, activity.findViewById<ViewPager>(R.id.main_pager).currentItem)
    }

    private fun inFolder(paths: List<String>, folder: File): List<String> =
        paths.filter { it.startsWith(folder.absolutePath + "/") }

    private fun paths(activity: Activity): MutableList<String> =
        (activity.findViewById<RecyclerView>(R.id.recent_grid).adapter as? PhotoPathsAdapter)?.paths
            ?: error("mriežka Fotiek nemá adaptér")

    private fun memoryRow(activity: Activity): View = activity.findViewById(R.id.photos_memory_row)

    private fun recentGrid(activity: Activity): RecyclerView = activity.findViewById(R.id.recent_grid)

    private fun firstVisible(activity: Activity): Int =
        (recentGrid(activity).layoutManager as LinearLayoutManager).findFirstVisibleItemPosition()

    private fun openGate() {
        FakeMediaStore.gate?.countDown()
        FakeMediaStore.gate = null
    }

    private fun state(activity: MainActivity): MainScreenState =
        MainActivity::class.java.getDeclaredField("mState").apply { isAccessible = true }
            .get(activity) as MainScreenState
}
