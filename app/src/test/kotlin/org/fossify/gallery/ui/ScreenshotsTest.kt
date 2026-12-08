package org.fossify.gallery.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.EditText
import androidx.core.widget.NestedScrollView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.fossify.commons.views.MySearchMenu
import org.fossify.gallery.R
import org.fossify.gallery.activities.CompareListActivity
import org.fossify.gallery.activities.DocsActivity
import org.fossify.gallery.activities.MainActivity
import org.fossify.gallery.activities.MediaActivity
import org.fossify.gallery.activities.MemoriesActivity
import org.fossify.gallery.activities.PeopleActivity
import org.fossify.gallery.activities.SearchActivity
import org.fossify.gallery.activities.SettingsActivity
import org.fossify.gallery.activities.ViewPagerActivity
import org.fossify.gallery.activities.main.MainScreenState
import org.fossify.gallery.dialogs.DeleteConfirmation
import org.fossify.gallery.family.PairingActivity
import org.fossify.gallery.helpers.DIRECTORY
import org.fossify.gallery.helpers.DeletePolicy
import org.fossify.gallery.helpers.Destinations
import org.fossify.gallery.helpers.PATH
import org.fossify.gallery.pccamera.PcCameraActivity
import org.fossify.gallery.safety.TestCopy
import org.fossify.gallery.services.IndexingService
import org.fossify.gallery.sphere.SphereCaptureActivity
import org.fossify.gallery.sphere.SphereViewerActivity
import org.junit.After
import org.junit.Assert.fail
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Snímky kľúčových obrazoviek pre vedúceho (NIE brána – pixely sa medzi strojmi líšia, PNG sa necommitujú).
// Beží len s -Pui -Psnimky; výstup app/build/snimky/<nn>-<obrazovka>-<svetla|tmava>.png.
// Displej približne Xiaomi 15 (411 × 915 dp, xxhdpi), slovenčina ako na Lukášovom telefóne (texty z commons sú
// inak anglické), svetlá aj tmavá téma systému (appka má dynamické farby).
// Okno „Skúšobná kópia" je označené ako videné (vlastná snímka 00-skusobna-kopia), hlavná obrazovka má naplnenú
// knižnicu (LibraryFixtures: fotky v štyroch priečinkoch, video a spomienka „Pred rokom").
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "sk-rSK-w411dp-h915dp-xxhdpi")
class ScreenshotsTest(private val theme: String) {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var app: Application
    private lateinit var fixtures: SmokeFixtures

    @Before
    fun setUp() {
        assumeTrue("snímky len s -Pui -Psnimky", ScreenCapture.dir != null)
        RuntimeEnvironment.setQualifiers(if (theme == DARK) "+night" else "+notnight")
        app = ApplicationProvider.getApplicationContext()
        SmokeEnv.setUp(app)
        app.getSharedPreferences(TEST_COPY_PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(TEST_COPY_NOTICE_SHOWN, true).commit()
        fixtures = SmokeFixtures(tmp.root)
    }

    @After
    fun tearDown() {
        IndexingService.liveProgress = ""
        SmokeEnv.tearDown()
    }

    // okno „Skúšobná kópia" pri prvom spustení (len v skúšobnej kópii; ostatné snímky ho majú za sebou)
    @Test
    fun skusobnaKopia() {
        assumeFalse("okno je len v skúšobnej kópii", TestCopy.isLive(app.packageName))
        app.getSharedPreferences(TEST_COPY_PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        shoot(Intent(app, MainActivity::class.java)) { save(it, "00-skusobna-kopia") }
    }

    @Test
    fun hlavnaObrazovka() {
        LibraryFixtures().install()
        shoot(Intent(app, MainActivity::class.java)) { activity ->
            settleLibrary()
            // Priečinky sa fotia až PO ponuke ⋮ (05): pri prvom zobrazení má dlaždica čierny náhľad, po ponuke nie
            page(activity, R.id.nav_photos, "01-hlavna-fotky")
            menu(activity, R.id.nav_folders, "05-hlavna-menu-priecinky")
            page(activity, R.id.nav_folders, "02-hlavna-priecinky")
            page(activity, R.id.nav_search, "03-hlavna-hladat")
            page(activity, R.id.nav_more, "04-hlavna-viac-1-vrch")
            val more = activity.findViewById<NestedScrollView>(R.id.page_more)
            more.fullScroll(View.FOCUS_DOWN)
            settle()
            save(activity, "04-hlavna-viac-2-koniec")
            menu(activity, R.id.nav_photos, "05-hlavna-menu-fotky")
        }
    }

    // A42: popisy lišty pri mierke písma 1,3 a bodka na „Viac" počas spracovania
    @Test
    fun listaPismo13() {
        RuntimeEnvironment.setFontScale(FONT_SCALE_LARGE)
        IndexingService.liveProgress = RUNNING
        shoot(Intent(app, MainActivity::class.java)) { activity ->
            activity.findViewById<View>(R.id.nav_more).performClick()
            SmokeEnv.settle(minFakeMs = 2 * MainScreenState.HOME_STATUS_TICK)
            save(activity, "22-lista-pismo-1-3")
        }
    }

    // bod 6 zadania e1a-3: Nastavenia otvorené z Viac posunuté na riadok (Server pre PC, Exportovať nastavenia)
    @Test
    fun nastaveniaNaRiadku() {
        for ((row, name) in FOCUS_ROWS) {
            shoot(Destinations.App.settingsAt(app, row)) { save(it, name) }
        }
    }

    @Test
    fun uvitanie() {
        app.getSharedPreferences(SmokeEnv.FACES_PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("intro_shown", false).commit()
        shoot(Intent(app, MainActivity::class.java)) { save(it, "06-uvitanie") }
    }

    @Test
    fun nastavenia() = shoot(Intent(app, SettingsActivity::class.java)) { activity ->
        save(activity, "07-nastavenia-1-vrch")
        val scroll = activity.findViewById<NestedScrollView>(R.id.settings_nested_scrollview)
        val section = offsetIn(scroll, activity.findViewById(R.id.settings_galeria_label))
        val page = scroll.height * PAGE_PERCENT / PERCENT
        for (i in 0 until SETTINGS_SECTION_SHOTS) {
            scroll.scrollTo(0, section + i * page)
            settle()
            save(activity, "07-nastavenia-${i + 2}-galeria")
        }
    }

    @Test
    fun hladanie() = shoot(Intent(app, SearchActivity::class.java)) { activity ->
        save(activity, "08-hladanie-prazdne")
        activity.findViewById<EditText>(org.fossify.commons.R.id.top_toolbar_search).setText("pes")
        settle()
        save(activity, "09-hladanie-pes")
    }

    // Obrazovky bez vstupu: zlyhanie jednej nezastaví ostatné, na konci sa vypíšu všetky.
    @Test
    fun obrazovkyBezVstupu() {
        val screens = listOf(
            "10-ludia" to PeopleActivity::class.java,
            "11-dokumenty" to DocsActivity::class.java,
            "12-spomienky" to MemoriesActivity::class.java,
            "13-podobne-a-duplikaty" to CompareListActivity::class.java,
            "14-sfera-snimanie" to SphereCaptureActivity::class.java,
            "16-server-pc-kamera" to PcCameraActivity::class.java,
            "17-parovanie" to PairingActivity::class.java,
        )
        val failures = screens.mapNotNull { (name, cls) ->
            runCatching { shoot(Intent(app, cls)) { save(it, name) } }.exceptionOrNull()?.let { "$name: $it" }
        }
        if (failures.isNotEmpty()) fail("nevykreslené: " + failures.joinToString("; "))
    }

    @Test
    fun sferaPrehliadac() {
        val intent = Intent(app, SphereViewerActivity::class.java)
            .putExtra(SphereViewerActivity.EXTRA_PATH, fixtures.sphere.absolutePath)
        shoot(intent) { save(it, "15-sfera-prehliadac") }
    }

    @Test
    fun priecinokAPrehliadac() {
        val folder = Intent(app, MediaActivity::class.java).putExtra(DIRECTORY, fixtures.dir.absolutePath)
        shoot(folder) {
            settleLibrary()
            save(it, "18-priecinok")
        }
        val viewer = Intent(app, ViewPagerActivity::class.java).putExtra(PATH, fixtures.photo.absolutePath)
        shoot(viewer) { activity ->
            save(activity, "19-prehliadac")
            // rovnaký dialóg a text ako ViewPagerActivity.askConfirmDelete (presun do Koša podľa DeletePolicy)
            val what = "„${fixtures.photo.name}“ (${fixtures.photo.length() / BYTES_PER_KB} KB)"
            val decision = DeletePolicy.forFiles(
                DeletePolicy.FileScreen.VIEWER, 1, useRecycleBin = true, inRecycleBin = false,
            )
            DeleteConfirmation.show(activity, decision, what) {}
            settle()
            save(activity, "20-potvrdenie-mazania")
        }
    }

    private fun save(activity: Activity, name: String) = ScreenCapture.save(activity, "$name-$theme")

    private fun page(activity: Activity, tab: Int, name: String) {
        activity.findViewById<View>(tab).performClick()
        settleLibrary()
        save(activity, name)
    }

    private fun menu(activity: Activity, tab: Int, name: String) {
        activity.findViewById<View>(tab).performClick()
        settle()
        val toolbar = activity.findViewById<MySearchMenu>(R.id.main_menu).requireToolbar()
        toolbar.showOverflowMenu()
        settle()
        save(activity, name)
        toolbar.hideOverflowMenu()
        settle()
    }

    private fun shoot(intent: Intent, block: (Activity) -> Unit) {
        ActivityScenario.launch<Activity>(intent).use { scenario ->
            settle()
            scenario.onActivity { block(it) }
            SmokeEnv.dismissDialogs()
        }
        SmokeEnv.idle()
    }

    // Nechá dobehnúť načítanie na pozadí (Glide, ensureBackgroundThread) a animácie (hodiny hlavného vlákna).
    private fun settle() {
        SmokeEnv.settle(minFakeMs = SETTLE_MIN_FAKE_MS)
    }

    // mriežky s miniatúrami z naplnenej knižnice: prvé načítanie priečinkov trvá dlhšie ako bežné čakanie
    private fun settleLibrary() {
        SmokeEnv.settle(minFakeMs = SETTLE_MIN_FAKE_MS, timeoutMs = LIBRARY_TIMEOUT_MS)
    }

    // poloha pohľadu v obsahu rolovacieho pohľadu (súčet top cez rodičov)
    private fun offsetIn(scroll: View, view: View): Int {
        var y = 0
        var current: View = view
        while (current !== scroll) {
            y += current.top
            current = current.parent as? View ?: break
        }
        return y
    }

    companion object {
        private const val LIGHT = "svetla"
        private const val DARK = "tmava"
        private const val SETTLE_MIN_FAKE_MS = 900L
        private const val LIBRARY_TIMEOUT_MS = 15_000L
        private const val SETTINGS_SECTION_SHOTS = 3
        private const val PAGE_PERCENT = 90
        private const val PERCENT = 100
        private const val BYTES_PER_KB = 1024
        private const val FONT_SCALE_LARGE = 1.3f
        private const val RUNNING = "Tváre 12 / 48"
        private const val TEST_COPY_PREFS = "galeria_test_copy"
        private const val TEST_COPY_NOTICE_SHOWN = "notice_shown"
        private val FOCUS_ROWS = listOf(
            "settings_pc_server_holder" to "21-nastavenia-na-riadku-server",
            "settings_export_holder" to "21-nastavenia-na-riadku-export",
        )

        @JvmStatic
        @Parameters(name = "{0}")
        fun themes(): List<String> = listOf(LIGHT, DARK)
    }
}
