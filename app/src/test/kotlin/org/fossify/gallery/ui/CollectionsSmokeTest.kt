package org.fossify.gallery.ui

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Environment
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager.widget.ViewPager
import org.fossify.commons.helpers.FAVORITES
import org.fossify.commons.helpers.VIEW_TYPE_GRID
import org.fossify.commons.helpers.VIEW_TYPE_LIST
import org.fossify.commons.views.MySearchMenu
import org.fossify.gallery.R
import org.fossify.gallery.activities.MainActivity
import org.fossify.gallery.activities.main.CollectionsRow
import org.fossify.gallery.activities.main.MainTab
import org.fossify.gallery.adapters.DirectoryAdapter
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.DIRECTORY
import org.fossify.gallery.helpers.RECYCLE_BIN
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.File

// Riadok Zbierky na karte Priečinky (E1a krok 2): ktorý čip kam vedie, kedy je riadok skrytý (výber pre inú appku,
// filter, podpriečinok), čip Kôš počas načítania nebliká, mriežka je pod riadkom a potiahnutie na riadku
// kartu neprepne. Vo výstupe sú riadky „DYM zbierky …“.
@RunWith(RobolectricTestRunner::class)
class CollectionsSmokeTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var app: Application
    private lateinit var fixtures: SmokeFixtures

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        SmokeEnv.setUp(app)
        fixtures = SmokeFixtures(tmp.root)
    }

    @After
    fun tearDown() = SmokeEnv.tearDown()

    // 0 obľúbených, prázdny zapnutý Kôš a priečinok Sféry: vidno všetkých päť čipov a každý vedie tam, kam má
    @Test
    fun kazdyViditelnyCipSpustiOcakavanuAktivitu() {
        CollectionsFixtures.sphereFolder(app, fixtures.sphere)
        val expected = linkedMapOf(
            R.id.collections_favorites to { i: Intent -> isMedia(i) && i.getStringExtra(DIRECTORY) == FAVORITES },
            R.id.collections_docs to { i: Intent -> i.component?.className?.endsWith(".DocsActivity") == true },
            R.id.collections_special to { i: Intent -> i.component?.className?.endsWith(".SpecialActivity") == true },
            R.id.collections_spheres to { i: Intent ->
                isMedia(i) && i.getStringExtra(DIRECTORY) == CollectionsRow.spherePath()
            },
            R.id.collections_recycle_bin to { i: Intent -> isMedia(i) && i.getStringExtra(DIRECTORY) == RECYCLE_BIN },
        )
        launch().use { scenario ->
            scenario.onActivity { activity ->
                assertTrue("riadok Zbierky nie je vidno", row(activity).isShown)
                assertEquals("poradie a počet čipov", expected.keys.toList(), visibleChips(activity))
                val sphere = activity.findViewById<TextView>(R.id.collections_spheres)
                assertTrue("čip Sféry bez počtu: ${sphere.text}", sphere.text.endsWith(" · 1"))
                assertTrue("čip Sféry bez popisu", sphere.contentDescription.contains("1 položka"))
                for ((id, ok) in expected) {
                    started(activity)
                    activity.findViewById<View>(id).performClick()
                    SmokeEnv.settle()
                    val seen = started(activity)
                    println("DYM zbierky ${activity.resources.getResourceEntryName(id)}: ${seen.map { describe(it) }}")
                    assertTrue("${activity.resources.getResourceEntryName(id)}: $seen", seen.any(ok))
                }
            }
        }
        SmokeEnv.assertNoBackgroundCrash("čipy Zbierok")
    }

    @Test
    fun bezSferyAVypnutomKosiLenTriCipy() {
        app.config.useRecycleBin = false
        launch().use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(
                    listOf(R.id.collections_favorites, R.id.collections_docs, R.id.collections_special),
                    visibleChips(activity),
                )
            }
        }
    }

    @Test
    fun priVyberePreInuAppkuRiadokNieJeVidno() {
        for (intent in listOf(
            Intent(Intent.ACTION_PICK).setType("image/*"),
            Intent(Intent.ACTION_GET_CONTENT).setType("image/*"),
        )) {
            launch(intent.setClass(app, MainActivity::class.java)).use { scenario ->
                scenario.onActivity { activity ->
                    assertFalse("${intent.action}: riadok Zbierky je vidno", row(activity).isShown)
                    assertEquals(View.GONE, row(activity).visibility)
                }
            }
        }
    }

    @Test
    fun otvorenyFilterSkryjeRiadokAZatvorenieHoVrati() {
        app.config.searchAllFilesByDefault = false
        launch().use { scenario ->
            scenario.onActivity { activity ->
                assertTrue(row(activity).isShown)
                val menu = menu(activity)
                menu.focusView()
                SmokeEnv.settle()
                assertTrue("pole sa neotvorilo ako filter", menu.isSearchOpen)
                assertFalse("riadok Zbierky ostal pri otvorenom filtri", row(activity).isShown)
                menu.binding.topToolbarSearch.setText("pes")
                SmokeEnv.settle()
                assertFalse("riadok Zbierky sa ukázal pri písaní do filtra", row(activity).isShown)
                menu.closeSearch()
                SmokeEnv.settle()
                assertTrue("riadok Zbierky sa po zatvorení filtra nevrátil", row(activity).isShown)
            }
        }
    }

    // setupAdapter beží počas skenu aj na vlákne na pozadí: keď medzi jeho behom a vykonaním na hlavnom vlákne
    // používateľ otvorí filter, riadok Zbierky sa nesmie znova ukázať (viditeľnosť sa počíta až na hlavnom vlákne)
    @Test
    fun setupAdapterNaPozadiNeprepiseOtvorenyFilter() {
        app.config.searchAllFilesByDefault = false
        launch().use { scenario ->
            scenario.onActivity { activity ->
                assertTrue(row(activity).isShown)
                val dirs = MainActivity::class.java.getDeclaredField("mDirs").apply { isAccessible = true }
                    .get(activity)
                val setupAdapter = MainActivity::class.java.getDeclaredMethod(
                    "setupAdapter", ArrayList::class.java, String::class.java, Boolean::class.javaPrimitiveType,
                ).apply { isAccessible = true }
                // beh na pozadí pri zatvorenom poli; jeho úlohy pre hlavné vlákno ešte nebežali
                val scan = Thread { setupAdapter.invoke(activity, dirs, "", false) }
                scan.start()
                scan.join()
                val menu = menu(activity)
                menu.focusView()
                assertTrue("pole sa neotvorilo ako filter", menu.isSearchOpen)
                assertFalse("predpoklad: otvorený filter riadok hneď skryje", row(activity).isShown)
                SmokeEnv.settle()
                assertFalse("riadok Zbierky sa po behu setupAdapter z pozadia ukázal pri filtri", row(activity).isShown)
                menu.closeSearch()
                SmokeEnv.settle()
                assertTrue("riadok Zbierky sa po zatvorení filtra nevrátil", row(activity).isShown)
            }
        }
        SmokeEnv.assertNoBackgroundCrash("setupAdapter na pozadí")
    }

    @Test
    fun priHladaniVoVsetkychSuboroechTukNaPoleRiadokNeskryje() {
        assertTrue(app.config.searchAllFilesByDefault)
        launch().use { scenario ->
            scenario.onActivity { activity ->
                menu(activity).focusView()
                assertTrue("riadok Zbierky blikol pri otváraní Hľadania", row(activity).isShown)
                SmokeEnv.settle()
                assertTrue("Hľadanie sa nespustilo", started(activity).any { isSearch(it) })
                assertTrue(row(activity).isShown)
            }
        }
    }

    // Pictures má podpriečinky Leto, Zima a Sfera: pri zoskupení je Sfera vnorená, čip Sféry aj tak je
    @Test
    fun podpriecinokSkryjeRiadokASpatHoVratiSoVsetkymiCipmi() {
        val pictures = picturesDir()
        CollectionsFixtures.folder(app, File(pictures, "Leto"), fixtures.photos[0])
        CollectionsFixtures.folder(app, File(pictures, "Zima"), fixtures.photos[1])
        CollectionsFixtures.sphereFolder(app, fixtures.sphere)
        app.config.groupDirectSubfolders = true
        launch().use { scenario ->
            scenario.onActivity { activity ->
                assertTrue("riadok Zbierky na najvyššej úrovni nie je vidno", row(activity).isShown)
                val chips = visibleChips(activity)
                assertTrue("čip Sféry pri vnorenej Sfere chýba: $chips", R.id.collections_spheres in chips)
                val adapter = adapter(activity)
                val group = adapter.dirs.firstOrNull { it.subfoldersCount > 1 }
                assertNotNull("v mriežke nie je skupina podpriečinkov: ${adapter.dirs.map { it.path }}", group)
                adapter.itemClick(group!!)
                SmokeEnv.settle()
                assertFalse("riadok Zbierky je vidno v podpriečinku", row(activity).isShown)
                activity.onBackPressedDispatcher.onBackPressed()
                SmokeEnv.settle()
                assertFalse(activity.isFinishing)
                assertTrue("riadok Zbierky sa po Späť nevrátil", row(activity).isShown)
                assertEquals("po Späť iné čipy", chips, visibleChips(activity))
            }
        }
        SmokeEnv.assertNoBackgroundCrash("podpriečinky")
    }

    // Kôš s položkou je v mriežke (zobrazenie Koša v Priečinkoch je predvolene zapnuté) – čip sa počas načítania
    // nesmie ani na chvíľu ukázať
    @Test
    fun cipKosSaPocasNacitaniaNeukaze() {
        assertTrue(app.config.showRecycleBinAtFolders)
        CollectionsFixtures.recycleBinItem(app, fixtures.photo)
        launch().use { scenario ->
            scenario.onActivity { activity ->
                val bin = activity.findViewById<View>(R.id.collections_recycle_bin)
                val grid = adapter(activity).dirs.map { it.path }
                assertTrue("predpoklad: Kôš s položkou je v mriežke: $grid", RECYCLE_BIN in grid)
                assertFalse("čip Kôš je vidno, hoci je Kôš v mriežke", bin.isShown)
                val states = reloadWatching(activity, bin)
                assertTrue("čip Kôš sa počas načítania ukázal: $states", View.VISIBLE !in states)
            }
        }
        SmokeEnv.assertNoBackgroundCrash("Kôš počas načítania")
    }

    // prázdny Kôš nie je v mriežke – čip je vidno a počas načítania nezmizne
    @Test
    fun cipKosPocasNacitaniaNezmizne() {
        launch().use { scenario ->
            scenario.onActivity { activity ->
                val bin = activity.findViewById<View>(R.id.collections_recycle_bin)
                assertTrue("čip prázdneho Koša nie je vidno", bin.isShown)
                val states = reloadWatching(activity, bin)
                assertTrue("čip Kôš počas načítania zmizol: $states", states.all { it == View.VISIBLE })
            }
        }
        SmokeEnv.assertNoBackgroundCrash("prázdny Kôš počas načítania")
    }

    @Test
    fun mriezkaJePodRiadkomPriMriezkeAjZozname() {
        CollectionsFixtures.sphereFolder(app, fixtures.sphere)
        for (viewType in listOf(VIEW_TYPE_GRID, VIEW_TYPE_LIST)) {
            app.config.viewTypeFolders = viewType
            launch().use { scenario ->
                scenario.onActivity { activity ->
                    val row = row(activity)
                    val grid = activity.findViewById<View>(R.id.directories_refresh_layout)
                    assertTrue("$viewType: riadok nie je vidno", row.isShown && row.height > 0)
                    assertTrue(
                        "$viewType: mriežka (top ${grid.top}) zasahuje pod riadok (bottom ${row.bottom})",
                        grid.top >= row.bottom,
                    )
                    println("DYM zbierky rozloženie $viewType: riadok ${row.top}–${row.bottom}, mriežka od ${grid.top}")
                }
            }
        }
    }

    // A2: vodorovné potiahnutie, ktoré začne na riadku Zbierky, kartu neprepne; mimo riadku áno
    @Test
    fun potiahnutieNaRiadkuKartuNeprepneMimoRiadkuAno() {
        launch().use { scenario ->
            scenario.onActivity { activity ->
                val pager = activity.findViewById<ViewPager>(R.id.main_pager)
                val row = row(activity)
                assertEquals(MainTab.FOLDERS.ordinal, pager.currentItem)
                val at = IntArray(2).also { row.getLocationInWindow(it) }
                swipe(activity, pager, at[1] + row.height / 2f)
                assertEquals("potiahnutie na riadku Zbierky prepol kartu", MainTab.FOLDERS.ordinal, pager.currentItem)
                // mimo riadku (pod ním v oblasti mriežky) prepne na ďalšiu kartu
                swipe(activity, pager, at[1] + row.height + pager.height / 3f)
                assertEquals("potiahnutie mimo riadku kartu neprepol", MainTab.SEARCH.ordinal, pager.currentItem)
                // prepnutie bez gesta ďalej funguje
                pager.setCurrentItem(MainTab.FOLDERS.ordinal, false)
                SmokeEnv.settle()
                assertEquals(MainTab.FOLDERS.ordinal, pager.currentItem)
                assertTrue(row.isShown)
            }
        }
    }

    // ťah sprava doľava cez 70 % šírky pagera vo výške [y] (súradnice okna)
    private fun swipe(activity: Activity, pager: ViewPager, y: Float) {
        val left = IntArray(2).also { pager.getLocationInWindow(it) }[0]
        val from = left + pager.width * SWIPE_FROM
        val to = left + pager.width * SWIPE_TO
        val root = activity.window.decorView
        val start = SystemClock.uptimeMillis()
        root.dispatchTouchEvent(MotionEvent.obtain(start, start, MotionEvent.ACTION_DOWN, from, y, 0))
        for (step in 1..SWIPE_STEPS) {
            val x = from + (to - from) * step / SWIPE_STEPS
            val time = start + step * SWIPE_STEP_MS
            root.dispatchTouchEvent(MotionEvent.obtain(start, time, MotionEvent.ACTION_MOVE, x, y, 0))
        }
        val end = start + (SWIPE_STEPS + 1) * SWIPE_STEP_MS
        root.dispatchTouchEvent(MotionEvent.obtain(start, end, MotionEvent.ACTION_UP, to, y, 0))
        SmokeEnv.settle()
    }

    // nové načítanie priečinkov (ako potiahnutie nadol) a viditeľnosť [view] po každej úlohe hlavného vlákna
    private fun reloadWatching(activity: MainActivity, view: View): List<Int> {
        val states = mutableListOf(view.visibility)
        MainActivity::class.java.getDeclaredMethod("getDirectories").apply { isAccessible = true }.invoke(activity)
        val looper = shadowOf(Looper.getMainLooper())
        val deadline = System.currentTimeMillis() + RELOAD_WATCH_MS
        var tasks = 0
        while (System.currentTimeMillis() < deadline) {
            if (looper.isIdle) {
                Thread.sleep(1)
            } else {
                looper.runOneTask()
                tasks++
            }
            states += view.visibility
        }
        assertTrue("počas nového načítania nebežala na hlavnom vlákne žiadna úloha", tasks > 0)
        SmokeEnv.settle()
        states += view.visibility
        return states.distinct()
    }

    private fun picturesDir(): File =
        @Suppress("DEPRECATION") Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)

    private fun visibleChips(activity: Activity): List<Int> = CHIPS.filter { activity.findViewById<View>(it).isShown }

    private fun launch(intent: Intent = Intent(app, MainActivity::class.java)): ActivityScenario<MainActivity> =
        ActivityScenario.launch<MainActivity>(intent).also { SmokeEnv.settle() }

    private fun started(activity: Activity): List<Intent> =
        generateSequence { shadowOf(activity).nextStartedActivityForResult }.map { it.intent }.toList() +
            generateSequence { shadowOf(activity).nextStartedActivity }.toList() +
            generateSequence { shadowOf(app).nextStartedActivity }.toList()

    private fun describe(intent: Intent) =
        (intent.component?.className?.substringAfterLast('.') ?: intent.action) + " " + intent.getStringExtra(DIRECTORY)

    private fun isMedia(intent: Intent) = intent.component?.className?.endsWith(".MediaActivity") == true
    private fun isSearch(intent: Intent) = intent.component?.className?.endsWith(".SearchActivity") == true
    private fun adapter(activity: Activity) =
        activity.findViewById<RecyclerView>(R.id.directories_grid).adapter as DirectoryAdapter

    private fun row(activity: Activity) =activity.findViewById<View>(R.id.collections_row)
    private fun menu(activity: Activity) = activity.findViewById<MySearchMenu>(R.id.main_menu)

    private companion object {
        val CHIPS = listOf(
            R.id.collections_favorites, R.id.collections_docs, R.id.collections_special, R.id.collections_spheres,
            R.id.collections_recycle_bin,
        )
        const val SWIPE_FROM = 0.8f
        const val SWIPE_TO = 0.1f
        const val SWIPE_STEPS = 10
        const val SWIPE_STEP_MS = 10L
        const val RELOAD_WATCH_MS = 1500L
    }
}
