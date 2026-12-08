package org.fossify.gallery.ui

import android.app.Application
import android.content.DialogInterface
import android.content.Intent
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.viewpager.widget.ViewPager
import org.fossify.commons.helpers.FAVORITES
import org.fossify.gallery.R
import org.fossify.gallery.activities.MainActivity
import org.fossify.gallery.activities.main.MainScreenState
import org.fossify.gallery.activities.main.MainTab
import org.fossify.gallery.activities.main.MainTabPage
import org.fossify.gallery.adapters.DirectoryAdapter
import org.fossify.gallery.extensions.config
import org.fossify.gallery.extensions.favoritesDB
import org.fossify.gallery.extensions.mediaDB
import org.fossify.gallery.helpers.RECYCLE_BIN
import org.fossify.gallery.helpers.TYPE_IMAGES
import org.fossify.gallery.models.Directory
import org.fossify.gallery.models.Favorite
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowToast
import java.util.Collections

// refreshItems() z vlákna na pozadí (brana069 bod 1): DirectoryAdapter ho volá z ensureBackgroundThread pri
// premenovaní priečinka, vysypaní Koša a zrušení Obľúbených. Stav hlavnej obrazovky (zneplatnenie) aj obnova karty
// na obrazovke (onShown → riadok Zbierky s čipom Sféry) musia bežať na hlavnom vlákne. Robolectric nemusí pri zmene
// pohľadu z cudzieho vlákna spadnúť, preto test zaznamená vlákno, na ktorom zneplatnenie a onShown naozaj bežali.
// Vo výstupe sú riadky „DYM vlákna …“.
@RunWith(RobolectricTestRunner::class)
class BackgroundRefreshSmokeTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var app: Application
    private lateinit var fixtures: SmokeFixtures

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        SmokeEnv.setUp(app)
        fixtures = SmokeFixtures(tmp.root)
        app.config.useRecycleBin = true
        // čip Sféry v riadku Zbierky je vidno (Lukáš má Pictures/Sfera) – jeho text sa mení pri každom onShown
        CollectionsFixtures.sphereFolder(app, fixtures.sphere)
    }

    @After
    fun tearDown() = SmokeEnv.tearDown()

    @Test
    fun refreshItemsZVlaknaNaPozadiZneplatniNaHlavnomVlakne() {
        onFolders { activity, _, _ ->
            val spy = ThreadSpy.install(activity)
            val state = state(activity)
            val worker = Thread { activity.refreshItems() }
            worker.start()
            worker.join()
            SmokeEnv.settle()
            spy.assertOnMain("refreshItems z vlákna na pozadí")
            for ((name, cache) in caches(state)) {
                assertTrue("$name: cache ostala po refreshItems platná", cache.invalidated)
            }
        }
        SmokeEnv.assertNoBackgroundCrash("refreshItems z vlákna na pozadí")
    }

    // Obľúbené → Zmazať → potvrdiť: DirectoryAdapter (CLEAR_FAVORITES) volá refreshItems na vlákne na pozadí bez try
    @Test
    fun zrusenieOblubenychBezPaduAOblubeneSuZrusene() {
        val favorite = Favorite(null, fixtures.photo.absolutePath, fixtures.photo.name, fixtures.dir.path)
        offMainThread { app.favoritesDB.insert(favorite) }
        onFolders { activity, grid, adapter ->
            val favorites = Directory(
                null, FAVORITES, fixtures.photo.absolutePath, "Obľúbené", 1, 0L, 0L, 0L, 0, TYPE_IMAGES, "",
            )
            adapter.updateDirs(ArrayList(adapter.dirs + favorites))
            SmokeEnv.settle()
            val spy = ThreadSpy.install(activity)
            longPress(grid, positionOf(adapter, FAVORITES))
            adapter.actionItemPressed(R.id.cab_delete)
            SmokeEnv.settle()
            confirm()
            SmokeEnv.settle()
            spy.assertOnMain("zrušenie Obľúbených")
            // kontrola ešte pri otvorenej aktivite: onDestroy zatvára databázu
            val left = offMainThread { app.favoritesDB.getAllFavoritePaths() }
            assertEquals("obľúbené ostali", emptyList<String>(), left)
        }
        SmokeEnv.assertNoBackgroundCrash("zrušenie Obľúbených")
    }

    // Kôš → Zmazať (vysypanie) → potvrdiť: spätné volanie emptyTheRecycleBin beží na pozadí vnútri try
    @Test
    fun vysypanieKosaBezChybovejHlasky() {
        CollectionsFixtures.recycleBinItem(app, fixtures.photos[1])
        onFolders { activity, grid, adapter ->
            val spy = ThreadSpy.install(activity)
            ShadowToast.reset()
            longPress(grid, positionOf(adapter, RECYCLE_BIN))
            adapter.actionItemPressed(R.id.cab_delete)
            SmokeEnv.settle()
            confirm()
            SmokeEnv.settle()
            val unknown = app.getString(org.fossify.commons.R.string.unknown_error_occurred)
            println("DYM vlákna Kôš: posledná hláška „${ShadowToast.getTextOfLatestToast()}“")
            assertTrue(
                "Kôš sa nevysypal (žiadna hláška o vysypaní)",
                ShadowToast.showedToast(app.getString(org.fossify.commons.R.string.recycle_bin_emptied)),
            )
            assertFalse("po vysypaní Koša sa ukázala hláška „$unknown“", ShadowToast.showedToast(unknown))
            spy.assertOnMain("vysypanie Koša")
            val inBin = offMainThread { app.mediaDB.getDeletedMediaCount() }
            assertEquals("Kôš nie je prázdny", 0L, inBin)
        }
        SmokeEnv.assertNoBackgroundCrash("vysypanie Koša")
    }

    // Premenovanie priečinka (DirectoryAdapter.renameDir → refreshItems na pozadí vnútri try) tu nie je: commons
    // renameFile volá spätné volanie až po MediaScannerConnection.scanFile a Robolectric ho nikdy nezavolá
    // (ShadowMediaScannerConnection len zaznamená cesty) – priečinok sa premenuje, ale refreshItems nedobehne.
    // Tú istú cestu (refreshItems z vlákna na pozadí) pokrýva refreshItemsZVlaknaNaPozadiZneplatniNaHlavnomVlakne.

    /** Zaznamená vlákno zneplatnenia (onInvalidated) a onShown karty na obrazovke. */
    private class ThreadSpy(private val main: Thread) {
        val invalidated: MutableList<Thread> = Collections.synchronizedList(mutableListOf())
        val shown: MutableList<Thread> = Collections.synchronizedList(mutableListOf())

        fun assertOnMain(where: String) {
            val inv = synchronized(invalidated) { invalidated.toList() }
            val sh = synchronized(shown) { shown.toList() }
            println("DYM vlákna $where: zneplatnenie ${inv.map { it.name }}, onShown ${sh.map { it.name }}")
            assertTrue("$where: zneplatnenie neprebehlo", inv.isNotEmpty())
            assertTrue("$where: karta na obrazovke sa neobnovila", sh.isNotEmpty())
            assertEquals("$where: zneplatnenie mimo hlavného vlákna", emptyList<String>(), offMain(inv))
            assertEquals("$where: onShown karty mimo hlavného vlákna", emptyList<String>(), offMain(sh))
        }

        private fun offMain(threads: List<Thread>) = threads.filter { it !== main }.map { it.name }

        private class Page(private val inner: MainTabPage, private val seen: MutableList<Thread>) :
            MainTabPage by inner {
            override fun onShown(first: Boolean) {
                seen += Thread.currentThread()
                inner.onShown(first)
            }
        }

        companion object {
            fun install(activity: MainActivity): ThreadSpy {
                val spy = ThreadSpy(Thread.currentThread())
                val state = state(activity)
                val inner = state.onInvalidated
                state.onInvalidated = {
                    spy.invalidated += Thread.currentThread()
                    inner?.invoke()
                }
                val field = MainActivity::class.java.getDeclaredField("mPages").apply { isAccessible = true }
                @Suppress("UNCHECKED_CAST")
                val pages = field.get(activity) as Map<MainTab, MainTabPage>
                field.set(activity, pages.mapValues { (_, page) -> Page(page, spy.shown) })
                return spy
            }
        }
    }

    private fun onFolders(block: (MainActivity, RecyclerView, DirectoryAdapter) -> Unit) {
        // predvolená úvodná karta sú Priečinky
        ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java)).use { scenario ->
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                SmokeEnv.dismissDialogs()
                val pager = activity.findViewById<ViewPager>(R.id.main_pager)
                assertEquals("predpoklad: karta Priečinky", MainTab.FOLDERS.ordinal, pager.currentItem)
                val sphere = activity.findViewById<TextView>(R.id.collections_spheres)
                assertTrue("predpoklad: čip Sféry je vidno: ${sphere.text}", sphere.isShown)
                val grid = activity.findViewById<RecyclerView>(R.id.directories_grid)
                val adapter = grid.adapter as? DirectoryAdapter ?: error("mriežka priečinkov nemá adaptér")
                println("DYM vlákna priečinky: " + adapter.dirs.joinToString { it.path })
                block(activity, grid, adapter)
            }
        }
    }

    private fun caches(state: MainScreenState) = listOf(
        "Fotky" to state.photos, "Spomienka" to state.memories, "Viac" to state.stats, "Hľadať" to state.searchCounts,
    )

    private fun positionOf(adapter: DirectoryAdapter, path: String): Int =
        adapter.dirs.indexOfFirst { it.path == path }.also { assertTrue("$path nie je v mriežke", it >= 0) }

    private fun longPress(grid: RecyclerView, position: Int) {
        grid.scrollToPosition(position)
        SmokeEnv.settle()
        val view: View = grid.findViewHolderForAdapterPosition(position)?.itemView
            ?: error("položka $position nie je vykreslená")
        view.performLongClick()
        SmokeEnv.settle()
    }

    private fun confirm() {
        val dialog = shownDialogs().last() as AlertDialog
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        SmokeEnv.settle()
    }

    private fun shownDialogs() = ShadowDialog.getShownDialogs().filter { it.isShowing }

    // Room nepustí databázu na hlavnom vlákne (test beží na ňom)
    private fun <T> offMainThread(block: () -> T): T {
        var result: Result<T>? = null
        Thread { result = runCatching(block) }.apply { start() }.join()
        return result!!.getOrThrow()
    }

    private companion object {
        fun state(activity: MainActivity): MainScreenState =
            MainActivity::class.java.getDeclaredField("mState").apply { isAccessible = true }
                .get(activity) as MainScreenState
    }
}
