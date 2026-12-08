package org.fossify.gallery.ui

import android.app.Activity
import android.app.Application
import android.app.Dialog
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.google.android.material.bottomnavigation.BottomNavigationView
import org.fossify.gallery.R
import org.fossify.gallery.activities.MainActivity
import org.fossify.gallery.activities.SettingsActivity
import org.fossify.gallery.activities.main.MainScreenState
import org.fossify.gallery.activities.main.MainTab
import org.fossify.gallery.activities.main.MoreRows
import org.fossify.gallery.helpers.Destinations
import org.fossify.gallery.helpers.isBatteryRestricted
import org.fossify.gallery.pccamera.PcCameraSupport
import org.fossify.gallery.safety.TestCopy
import org.fossify.gallery.services.IndexingService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog

// Karta Viac (E1a krok 3): spracovanie sa pred ručným spustením opýta (IndexStartFlow), počas behu ťuk ukáže
// rozpis a dá sa zastaviť, riadky sú v poradí tabuľky MoreRows a odkazy otvoria Nastavenia na svojom riadku.
// Vo výstupe sú riadky „DYM viac …“.
@RunWith(RobolectricTestRunner::class)
class MoreTabSmokeTest {

    private lateinit var app: Application

    private val live: Boolean get() = TestCopy.isLive(app.packageName)

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        SmokeEnv.setUp(app)
        IndexingService.liveProgress = ""
    }

    @After
    fun tearDown() {
        IndexingService.liveProgress = ""
        IndexingService.lastError = null // statický stav prežíva medzi testami
        SmokeEnv.tearDown()
    }

    @Test
    fun stav_vsetko_spustiAzPoPotvrdeni() {
        onMore { activity ->
            FunctionMap.setStateField(activity, "clipModelMissing", false)
            click(activity, R.id.more_processing)
            assertTrue(app.getString(R.string.e2a_index_start_title) in dialogTexts("stav, všetko"))
            assertEquals("služba sa spustila pred potvrdením", emptyList<String>(), indexingTasks(activity))
            pressButton(DialogInterface.BUTTON_NEGATIVE)
            assertEquals("Zrušiť spustilo službu", emptyList<String>(), indexingTasks(activity))

            click(activity, R.id.more_processing)
            pressButton(DialogInterface.BUTTON_POSITIVE)
            // Robolectric = mobilné dáta bez modelu → „Stiahnuť a spustiť“
            assertEquals(listOf("${IndexingService.TASK_ALL}/true"), indexingTasks(activity))
        }
    }

    @Test
    fun stav_chybaLenModel_spustiAzPoPotvrdeni() {
        onMore { activity ->
            FunctionMap.setStateField(activity, "clipModelMissing", true)
            click(activity, R.id.more_processing)
            assertTrue(app.getString(R.string.e2a_index_start_title) in dialogTexts("stav, chýba model"))
            assertEquals(emptyList<String>(), indexingTasks(activity))
            pressButton(DialogInterface.BUTTON_POSITIVE)
            assertEquals(listOf("${IndexingService.TASK_CLIP}/true"), indexingTasks(activity))
        }
    }

    @Test
    fun podobneBezIndexu_spustiAzPoPotvrdeni() {
        onMore { activity ->
            click(activity, R.id.more_similar)
            assertTrue(app.getString(R.string.e2a_index_start_title) in dialogTexts("Podobné bez indexu"))
            assertEquals(emptyList<String>(), indexingTasks(activity))
            pressButton(DialogInterface.BUTTON_POSITIVE)
            assertEquals(listOf(IndexingService.TASK_PHASH), indexingTasks(activity).map { it.substringBefore('/') })
        }
    }

    @Test
    fun pocasBehu_tukUkazeRozpis_aSpracovatVsetkoVedieNaDialogStartu() {
        IndexingService.liveProgress = RUNNING
        onMore { activity ->
            FunctionMap.setStateField(activity, "clipModelMissing", true)
            click(activity, R.id.more_processing)
            val texts = dialogTexts("počas behu")
            assertTrue("počas behu chýba rozpis: $texts", app.getString(R.string.index_detail_title) in texts)
            assertFalse("počas behu dialóg štartu", app.getString(R.string.e2a_index_start_title) in texts)
            assertEquals(emptyList<String>(), indexingTasks(activity))
            pressButton(DialogInterface.BUTTON_POSITIVE)
            assertTrue(app.getString(R.string.e2a_index_start_title) in dialogTexts("Spracovať všetko"))
            assertEquals(emptyList<String>(), indexingTasks(activity))
            pressButton(DialogInterface.BUTTON_POSITIVE)
            assertEquals(listOf(IndexingService.TASK_ALL), indexingTasks(activity).map { it.substringBefore('/') })
        }
    }

    @Test
    fun podrzanieStavu_aRiadokRozpisu_ukazuRozpis() {
        onMore { activity ->
            assertTrue(activity.findViewById<View>(R.id.more_processing).performLongClick())
            SmokeEnv.settle()
            assertTrue(app.getString(R.string.index_detail_title) in dialogTexts("podržanie"))
            SmokeEnv.dismissDialogs()
            click(activity, R.id.more_processing_detail)
            assertTrue(app.getString(R.string.index_detail_title) in dialogTexts("Rozpis podľa úloh"))
            assertEquals(emptyList<String>(), indexingTasks(activity))
        }
    }

    @Test
    fun zastavit_lenPocasBehu_aPoPotvrdeniTaskStop() {
        onMore { activity ->
            val stop = activity.findViewById<View>(R.id.more_processing_stop)
            assertFalse("Zastaviť je vidieť mimo behu", stop.isShown)
            assertFalse("bodka na Viac mimo behu", badgeVisible(activity))

            // beh sa začal: tik hlavnej obrazovky ukáže bodku aj riadok Zastaviť
            IndexingService.liveProgress = RUNNING
            homeStatusTick()
            assertTrue("Zastaviť nie je vidieť počas behu", stop.isShown)
            assertTrue("bodka na Viac počas behu", badgeVisible(activity))

            click(activity, R.id.more_processing_stop)
            val texts = dialogTexts("Zastaviť")
            assertTrue(app.getString(R.string.e1a_more_processing_stop_confirm) in texts)
            // pri vypnutom automatickom spracovaní (kópia ho má predvolene vypnuté) sa zvyšok sám nespracuje
            assertTrue(texts.any { "keď spracovanie spustíš znova" in it })
            assertEquals("zastavilo sa pred potvrdením", emptyList<String>(), indexingTasks(activity))
            pressButton(DialogInterface.BUTTON_NEGATIVE)
            assertEquals(emptyList<String>(), indexingTasks(activity))

            click(activity, R.id.more_processing_stop)
            pressButton(DialogInterface.BUTTON_POSITIVE)
            assertEquals(listOf(IndexingService.TASK_STOP), indexingTasks(activity).map { it.substringBefore('/') })

            // beh skončil: po ďalšom tiku riadok aj bodka zmiznú
            IndexingService.liveProgress = ""
            homeStatusTick()
            assertFalse("Zastaviť ostal po skončení behu", stop.isShown)
            assertFalse("bodka ostala po skončení behu", badgeVisible(activity))
        }
    }

    // brana069 krok 2 bod 3.1: po reštarte appky je chyba spracovania len v predvoľbách (pamäť procesu prázdna) –
    // riadok na Viac ju ukáže rovnako ako prehľad v Nastaveniach
    @Test
    fun chybaZMinulehoBehuPoRestarte_rovnakoAkoNastavenia() {
        IndexingService.lastError = null
        app.getSharedPreferences(SmokeEnv.FACES_PREFS, Context.MODE_PRIVATE).edit()
            .putString("index_last_error", ERROR).commit()
        val expected = app.getString(R.string.index_overview_error, ERROR)
        onMore { activity ->
            val summary = activity.findViewById<TextView>(R.id.more_processing_summary).text.toString()
            println("DYM viac chyba po reštarte: $summary")
            assertEquals("Viac neukáže uloženú chybu", expected, summary)
        }
        IndexingService.lastError = null
        ActivityScenario.launch<SettingsActivity>(Intent(app, SettingsActivity::class.java)).use { scenario ->
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                val settings = activity.findViewById<TextView>(R.id.settings_index_overview_summary).text.toString()
                assertEquals("Nastavenia ukazujú inú chybu", expected, settings)
            }
        }
        SmokeEnv.assertNoBackgroundCrash("chyba spracovania po reštarte")
    }

    // beh skončil, kým bol dialóg otvorený: potvrdenie nespustí službu kvôli TASK_STOP
    @Test
    fun zastavit_poSkonceniBehuNicNeposle() {
        IndexingService.liveProgress = RUNNING
        onMore { activity ->
            click(activity, R.id.more_processing_stop)
            IndexingService.liveProgress = ""
            pressButton(DialogInterface.BUTTON_POSITIVE)
            assertEquals(emptyList<String>(), indexingTasks(activity))
        }
    }

    @Test
    fun riadkyVPoradiTabulky() {
        onMore { activity ->
            val container = activity.findViewById<ViewGroup>(R.id.more_container)
            val shown = (0 until container.childCount).map { container.getChildAt(it) }
                .filter { it.visibility == View.VISIBLE }
                .map { app.resources.getResourceEntryName(it.id) }
            val env = MoreRows.Env(
                running = false,
                canSelfUpdate = TestCopy.allowsSelfUpdate(app.packageName),
                batteryRestricted = app.isBatteryRestricted(),
                hasCamera = PcCameraSupport.hasCamera(app),
                googleRelations = !app.resources.getBoolean(org.fossify.commons.R.bool.hide_google_relations),
            )
            val expected = MoreRows.Section.entries.flatMap { section ->
                val label = if (MoreRows.isSectionVisible(section, env)) {
                    listOf("more_section_${section.name.lowercase()}")
                } else {
                    emptyList()
                }
                label + MoreRows.visibleItems(env).filter { it.section == section }
                    .map { "more_${it.name.lowercase()}" }
            }
            println("DYM viac riadky: $shown")
            assertEquals(expected, shown)
            assertEquals("more_settings", shown.first())
            // riadky z tabuľky majú text z tabuľky (riadok aktualizácií v kópii verziu)
            MoreRows.visibleItems(env).forEach { item ->
                val title = activity.findViewById<TextView>(idOf("more_${item.name.lowercase()}_title"))
                assertEquals("$item", app.getString(item.title), title.text.toString())
            }
        }
    }

    @Test
    fun aktualizacie_skusobnaKopiaNedaSaTuknut() {
        assumeFalse("len skúšobná kópia", live)
        onMore { activity ->
            val row = activity.findViewById<View>(R.id.more_updates)
            assertTrue(row.isShown)
            assertFalse("riadok aktualizácií sa v kópii dá ťuknúť", row.isClickable || row.hasOnClickListeners())
            val summary = activity.findViewById<TextView>(R.id.more_updates_summary).text.toString()
            assertTrue("chýba verzia: $summary", summary.contains(org.fossify.gallery.BuildConfig.VERSION_NAME))
        }
    }

    @Test
    fun aktualizacie_ostraAppkaOtvoriNastaveniaNaRiadku() {
        assumeTrue("len ostrá appka", live)
        onMore { activity ->
            started(activity)
            click(activity, R.id.more_updates)
            val intent = started(activity).single()
            assertEquals(SettingsActivity::class.java.name, intent.component?.className)
            assertEquals("settings_check_updates_holder", intent.getStringExtra(Destinations.EXTRA_FOCUS_ROW))
        }
    }

    // každý odkaz z tabuľky (aj aktualizácie, aj skryté riadky Pokročilých nástrojov) a neznáme id: bez pádu
    @Test
    fun nastaveniaNaRiadku_bezPaduAjPreNeznameId() {
        val rows = MoreRows.settingsRows().values.toList()
        for (row in rows + listOf("neexistujuci_riadok", "settings_holder", "more_settings")) {
            ActivityScenario.launch<SettingsActivity>(Destinations.App.settingsAt(app, row)).use { scenario ->
                SmokeEnv.settle()
                scenario.onActivity { activity ->
                    val id = app.resources.getIdentifier(row, "id", app.packageName)
                    val view = if (id == 0) null else activity.findViewById<View>(id)
                    val scroll = activity.findViewById<View>(R.id.settings_nested_scrollview)
                    println("DYM viac Nastavenia na riadku $row: vidno=${view?.isShown} posun=${scroll.scrollY}")
                    if (row in rows) {
                        assertTrue("$row nie je vidieť", view!!.isShown)
                        assertTrue("$row nie je na obrazovke", view.getGlobalVisibleRect(Rect()))
                    }
                }
            }
            SmokeEnv.assertNoBackgroundCrash("Nastavenia na riadku $row")
        }
    }

    // OD-7: po posune na Exportovať nastavenia je hneď pod ním vidno aj Importovať nastavenia
    @Test
    fun nastaveniaNaExporte_importJeVidno() {
        val intent = Destinations.App.settingsAt(app, "settings_export_holder")
        ActivityScenario.launch<SettingsActivity>(intent).use { scenario ->
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                assertTrue(activity.findViewById<View>(R.id.settings_nested_scrollview).scrollY > 0)
                assertTrue(activity.findViewById<View>(R.id.settings_import_holder).getGlobalVisibleRect(Rect()))
            }
        }
    }

    // Import z Picasy je v zbalených Pokročilých nástrojoch: Nastavenia ich rozbalia
    @Test
    fun nastaveniaNaPicase_rozbaliaPokrocileNastroje() {
        app.getSharedPreferences(SmokeEnv.FACES_PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("adv_tools_open", false).commit()
        val intent = Destinations.App.settingsAt(app, "settings_picasa_import_holder")
        ActivityScenario.launch<SettingsActivity>(intent).use { scenario ->
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                assertTrue(activity.findViewById<View>(R.id.settings_picasa_import_holder).isShown)
                assertTrue(activity.findViewById<View>(R.id.settings_face_indexing_holder).isShown)
            }
        }
    }

    // otočenie obrazovky posun nezopakuje (EXTRA_FOCUS_ROW sa použije raz)
    @Test
    fun nastaveniaNaRiadku_otocenieNeposuvaZnova() {
        val intent = Destinations.App.settingsAt(app, "settings_export_holder")
        ActivityScenario.launch<SettingsActivity>(intent).use { scenario ->
            SmokeEnv.settle()
            scenario.recreate()
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                val field = SettingsActivity::class.java.getDeclaredField("pendingFocusRow")
                    .apply { isAccessible = true }
                assertEquals(null, field.get(activity))
            }
        }
        SmokeEnv.assertNoBackgroundCrash("Nastavenia na riadku po otočení")
    }

    private fun onMore(block: (MainActivity) -> Unit) {
        MainTab.writeStartTab(app.getSharedPreferences(MainTab.PREFS, Context.MODE_PRIVATE), MainTab.MORE)
        ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java)).use { scenario ->
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                SmokeEnv.dismissDialogs()
                indexingTasks(activity)
                block(activity)
                SmokeEnv.dismissDialogs()
            }
        }
        SmokeEnv.assertNoBackgroundCrash("karta Viac")
    }

    // tik hlavnej obrazovky (bodka na Viac, stav karty) beží každé HOME_STATUS_TICK – posuň hodiny za dva tiky
    private fun homeStatusTick() {
        SmokeEnv.settle(minFakeMs = 2 * MainScreenState.HOME_STATUS_TICK)
    }

    private fun click(activity: Activity, id: Int) {
        val view = activity.findViewById<View>(id)
        assertTrue("${app.resources.getResourceEntryName(id)} nie je vidieť", view.isShown)
        view.performClick()
        SmokeEnv.settle()
    }

    private fun pressButton(which: Int) {
        val dialog = shownDialogs().last() as AlertDialog
        dialog.getButton(which).performClick()
        SmokeEnv.settle()
    }

    private fun badgeVisible(activity: Activity): Boolean =
        activity.findViewById<BottomNavigationView>(R.id.main_bottom_nav).getBadge(R.id.nav_more)?.isVisible == true

    private fun started(activity: Activity): List<Intent> =
        generateSequence { shadowOf(activity).nextStartedActivity }.toList() +
            generateSequence { shadowOf(app).nextStartedActivity }.toList()

    /** Spustené úlohy služby spracovania od posledného volania ako „úloha/allowMetered“. */
    private fun indexingTasks(activity: Activity): List<String> {
        val shadowApp = shadowOf(activity.application)
        return generateSequence { shadowApp.nextStartedService }
            .filter { it.component?.className == IndexingService::class.java.name }
            .map {
                it.getStringExtra(IndexingService.EXTRA_TASK) + "/" +
                    it.getBooleanExtra(IndexingService.EXTRA_ALLOW_METERED, false)
            }
            .toList()
    }

    /** Texty práve jedného otvoreného dialógu. */
    private fun dialogTexts(case: String): List<String> {
        val dialogs = shownDialogs()
        val all = dialogs.map { texts(it.window?.decorView) }
        assertEquals("$case: čakal som jeden dialóg: $all", 1, dialogs.size)
        return all.single().also { println("DYM viac $case: $it") }
    }

    private fun shownDialogs(): List<Dialog> = ShadowDialog.getShownDialogs().filter { it.isShowing }

    private fun texts(view: View?): List<String> = when (view) {
        is TextView -> listOf(view.text.toString()).filter { it.isNotBlank() && view.isShown }
        is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }

    private fun idOf(name: String): Int = R.id::class.java.getField(name).getInt(null)

    private companion object {
        const val RUNNING = "Tváre 10 %"
        const val ERROR = "clip: model sa na mobilných dátach nesťahuje"
    }
}
