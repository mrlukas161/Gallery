package org.fossify.gallery.ui

import android.app.Application
import android.app.Dialog
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkInfo
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.fossify.gallery.R
import org.fossify.gallery.activities.SettingsActivity
import org.fossify.gallery.services.IndexingService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowNetworkInfo
import java.io.File

// Nastavenia (E2a krok 2): ručné spustenie spracovania sa najprv opýta jedným dialógom (IndexStartFlow) a služba
// sa spustí až po potvrdení; počas behu ťuk na riadok Spracovanie knižnice ukáže rozpis s „Spracovať všetko“;
// „Vymazať cache“ sa potvrdzuje; „Kopírovať adresu“ je len pri bežiacom serveri; „Stále preskočiť potvrdenie
// vymazania súborov“ už nie je vidieť. Vo výstupe sú riadky „DYM spracovanie …“.
@RunWith(RobolectricTestRunner::class)
class IndexStartSmokeTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        SmokeEnv.setUp(app)
    }

    @After
    fun tearDown() {
        IndexingService.liveProgress = ""
        SmokeEnv.tearDown()
    }

    @Test
    fun riadokSpracovania_spustiAzPoPotvrdeni() {
        onSettings { activity ->
            FunctionMap.setField(activity, "overviewClipModelOnly", false)
            click(activity, R.id.settings_index_overview_holder)
            val texts = dialogTexts("riadok Spracovanie knižnice")
            assertTrue("dialóg štartu bez nadpisu: $texts", app.getString(R.string.e2a_index_start_title) in texts)
            assertEquals("služba sa spustila pred potvrdením", emptyList<String>(), indexingTasks(activity))
            pressButton(DialogInterface.BUTTON_NEGATIVE)
            assertEquals("Zrušiť spustilo službu", emptyList<String>(), indexingTasks(activity))

            click(activity, R.id.settings_index_overview_holder)
            pressButton(DialogInterface.BUTTON_POSITIVE)
            // Robolectric = mobilné dáta bez modelu → hlavné tlačidlo „Stiahnuť a spustiť“
            assertEquals(listOf("${IndexingService.TASK_ALL}/true"), indexingTasks(activity))
        }
    }

    @Test
    fun jednaUloha_spustiAzPoPotvrdeni() {
        onSettings { activity ->
            openAdvanced(activity)
            click(activity, R.id.settings_ocr_holder)
            val texts = dialogTexts("Rozpoznávanie textu")
            assertTrue(texts.any { it.contains(app.getString(R.string.e2a_index_task_ocr)) })
            assertEquals(emptyList<String>(), indexingTasks(activity))
            pressButton(DialogInterface.BUTTON_POSITIVE)
            assertEquals(listOf(IndexingService.TASK_OCR), indexingTasks(activity).map { it.substringBefore('/') })
        }
    }

    @Test
    fun pocasBehu_tukUkazeRozpis_aSpracovatVsetkoVedieNaDialogStartu() {
        IndexingService.liveProgress = "Tváre 10 %"
        onSettings { activity ->
            FunctionMap.setField(activity, "overviewClipModelOnly", true)
            click(activity, R.id.settings_index_overview_holder)
            val texts = dialogTexts("počas behu")
            assertTrue("počas behu chýba rozpis: $texts", app.getString(R.string.index_detail_title) in texts)
            assertFalse("počas behu dialóg štartu", app.getString(R.string.e2a_index_start_title) in texts)
            assertEquals(emptyList<String>(), indexingTasks(activity))

            // „Spracovať všetko“ → IndexStartFlow druhu „všetko“ s vetou o bežiacom spracovaní
            pressButton(DialogInterface.BUTTON_POSITIVE)
            val start = dialogTexts("Spracovať všetko")
            assertTrue(app.getString(R.string.e2a_index_start_title) in start)
            val running = app.getString(R.string.e2a_index_already_running)
            assertTrue("chýba veta o bežiacom spracovaní: $start", start.any { it.contains(running) })
            assertEquals(emptyList<String>(), indexingTasks(activity))
            pressButton(DialogInterface.BUTTON_POSITIVE)
            assertEquals(listOf(IndexingService.TASK_ALL), indexingTasks(activity).map { it.substringBefore('/') })
        }
    }

    @Test
    fun mimoBehu_dialogBezVetyOBehu() {
        onSettings { activity ->
            click(activity, R.id.settings_index_overview_holder)
            val running = app.getString(R.string.e2a_index_already_running)
            assertTrue(dialogTexts("mimo behu").none { it.contains(running) })
        }
    }

    // mobilné dáta bez modelu: tri voľby; „Spustiť bez hľadania predmetov“ = allowMetered false
    @Test
    fun mobilneData_spustitBezHladaniaPredmetov() {
        onSettings { activity ->
            FunctionMap.setField(activity, "overviewClipModelOnly", false)
            click(activity, R.id.settings_index_overview_holder)
            val texts = dialogTexts("mobilné dáta")
            assertTrue(texts.any { it.contains(app.getString(R.string.a3_clip_size_main)) })
            pressButton(DialogInterface.BUTTON_NEUTRAL)
            assertEquals(listOf("${IndexingService.TASK_ALL}/false"), indexingTasks(activity))
        }
    }

    // E2a D1: „Spustiť bez hľadania predmetov“ pošle príznak a služba potom pre TASK_CLIP nezapíše chybu
    // (KEY_LAST_ERROR); „Stiahnuť a spustiť“ príznak nemá. Služba sa v Robolectricu po startForegroundService
    // nespustí – výber úloh (allTasks) sa preto zavolá priamo na službe s príznakmi zo spusteného intentu.
    @Test
    fun mobilneData_bezHladaniaPredmetov_ziadnaChybaHladaniaPredmetov() {
        val without = startAllWith(DialogInterface.BUTTON_NEUTRAL)
        assertTrue("„Spustiť bez hľadania predmetov“ bez príznaku", without.getBooleanExtra(WITHOUT, false))
        val (tasks, errorTask) = allTasksOf(without)
        println("DYM spracovanie bez hľadania predmetov: úlohy $tasks, chyba úlohy $errorTask")
        assertFalse("hľadanie predmetov sa spustilo", IndexingService.TASK_CLIP in tasks)
        assertTrue("ostatné úlohy sa nespustili: $tasks", IndexingService.TASK_FACES in tasks)
        assertEquals("zapísala sa chyba hľadania predmetov", null, errorTask)

        val download = startAllWith(DialogInterface.BUTTON_POSITIVE)
        assertFalse("„Stiahnuť a spustiť“ má príznak", download.getBooleanExtra(WITHOUT, false))
        // kontrola testu: ten istý beh bez príznaku (napr. starý intent) dôvod zapíše ako doteraz
        val old = Intent(without).apply { removeExtra(WITHOUT) }
        val (oldTasks, oldError) = allTasksOf(old)
        assertFalse(IndexingService.TASK_CLIP in oldTasks)
        assertEquals("bez príznaku sa dôvod nezapísal", IndexingService.TASK_CLIP, oldError)
    }

    // Wi-Fi bez modelu: Spustiť / Zrušiť, text povie veľkosť modelu, „Spustiť“ = allowMetered false
    @Test
    fun wifi_spustitPosielaFalse() {
        val cm = app.getSystemService(ConnectivityManager::class.java)
        shadowOf(cm).setActiveNetworkInfo(
            ShadowNetworkInfo.newInstance(
                NetworkInfo.DetailedState.CONNECTED, ConnectivityManager.TYPE_WIFI, 0, true,
                NetworkInfo.State.CONNECTED,
            ),
        )
        assertFalse("Wi-Fi sa tvári ako mobilné dáta", cm.isActiveNetworkMetered)
        onSettings { activity ->
            FunctionMap.setField(activity, "overviewClipModelOnly", false)
            click(activity, R.id.settings_index_overview_holder)
            val dialog = shownDialogs().single() as AlertDialog
            assertFalse("na Wi-Fi tri voľby", dialog.getButton(DialogInterface.BUTTON_NEUTRAL).isShown)
            assertTrue(dialogTexts("Wi-Fi").any { it.contains(app.getString(R.string.a3_clip_size_main)) })
            pressButton(DialogInterface.BUTTON_POSITIVE)
            assertEquals(listOf("${IndexingService.TASK_ALL}/false"), indexingTasks(activity))
        }
    }

    @Test
    fun vymazatCache_azPoPotvrdeni() {
        val probe = File(app.cacheDir, "e2a-probe.txt").apply { writeText("x") }
        onSettings { activity ->
            click(activity, R.id.settings_clear_cache_holder)
            val texts = dialogTexts("Vymazať cache")
            val title = app.getString(org.fossify.commons.R.string.clear_cache)
            assertTrue("nadpis potvrdenia nie je „$title“: $texts", title in texts)
            assertTrue("cache sa vymazala pred potvrdením", probe.exists())
            pressButton(DialogInterface.BUTTON_POSITIVE)
            assertFalse("cache sa po potvrdení nevymazala", probe.exists())
        }
    }

    @Test
    fun kopirovatAdresu_priVypnutomServeriNieJeVidiet() {
        onSettings { activity ->
            val row = activity.findViewById<View>(R.id.settings_pc_server_copy_holder)
            assertFalse("Kopírovať adresu je vidieť pri vypnutom serveri", row.isShown)
            val server = activity.findViewById<View>(R.id.settings_pc_server_holder)
            assertTrue("riadok Server pre PC chýba", server.isShown)
        }
    }

    @Test
    fun stalePreskocitPotvrdenie_skryteAjVHladani() {
        onSettings { activity ->
            val row = activity.findViewById<View>(R.id.settings_skip_delete_confirmation_holder)
            assertFalse("riadok Stále preskočiť je vidieť", row.isShown)
            val search = activity.findViewById<EditText>(R.id.settings_search)
            search.setText(app.getString(org.fossify.commons.R.string.skip_delete_confirmation))
            SmokeEnv.settle()
            assertFalse("hľadanie ukázalo riadok Stále preskočiť", row.isShown)
            // kontrola, že hľadanie naozaj filtruje: iný riadok sa nájde
            search.setText(app.getString(org.fossify.commons.R.string.clear_cache))
            SmokeEnv.settle()
            assertTrue(activity.findViewById<View>(R.id.settings_clear_cache_holder).isShown)
            assertFalse(row.isShown)
        }
    }

    private fun onSettings(block: (SettingsActivity) -> Unit) {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                SmokeEnv.dismissDialogs()
                indexingTasks(activity)
                block(activity)
                SmokeEnv.dismissDialogs()
            }
        }
        SmokeEnv.assertNoBackgroundCrash("Nastavenia, spracovanie")
    }

    /** Riadok Spracovanie knižnice → tlačidlo [which] → jediný spustený intent služby spracovania. */
    private fun startAllWith(which: Int): Intent {
        var started: Intent? = null
        onSettings { activity ->
            FunctionMap.setField(activity, "overviewClipModelOnly", false)
            click(activity, R.id.settings_index_overview_holder)
            pressButton(which)
            started = generateSequence { shadowOf(activity.application).nextStartedService }
                .single { it.component?.className == IndexingService::class.java.name }
        }
        return checkNotNull(started) { "služba sa nespustila" }
    }

    /** Úlohy, ktoré služba vyberie pre „Spracovať všetko“ s príznakmi [intent], a úloha zapísanej chyby. */
    @Suppress("UNCHECKED_CAST")
    private fun allTasksOf(intent: Intent): Pair<List<String>, String?> {
        val controller = Robolectric.buildService(IndexingService::class.java).create()
        val service = controller.get()
        val clear = IndexingService::class.java.getDeclaredMethod("clearLastError").apply { isAccessible = true }
        val allTasks = IndexingService::class.java
            .getDeclaredMethod("allTasks", Boolean::class.java, Boolean::class.java)
            .apply { isAccessible = true }
        return try {
            clear.invoke(service)
            val tasks = allTasks.invoke(
                service,
                intent.getBooleanExtra(IndexingService.EXTRA_ALLOW_METERED, false),
                intent.getBooleanExtra(WITHOUT, false),
            ) as List<String>
            tasks to app.getSharedPreferences(FACES_PREFS, Context.MODE_PRIVATE).getString(ERROR_TASK_KEY, null)
        } finally {
            clear.invoke(service)
            controller.destroy()
        }
    }

    private fun openAdvanced(activity: SettingsActivity) {
        if (!activity.findViewById<View>(R.id.settings_face_indexing_holder).isShown) {
            click(activity, R.id.settings_adv_toggle_holder)
        }
    }

    private fun click(activity: SettingsActivity, id: Int) {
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

    /** Spustené úlohy služby spracovania od posledného volania ako „úloha/allowMetered“. */
    private fun indexingTasks(activity: SettingsActivity): List<String> {
        val shadowApp = shadowOf(activity.application)
        return generateSequence { shadowApp.nextStartedService }
            .filter { it.component?.className == IndexingService::class.java.name }
            .map { describe(it) }
            .toList()
    }

    private fun describe(intent: Intent): String = intent.getStringExtra(IndexingService.EXTRA_TASK) + "/" +
        intent.getBooleanExtra(IndexingService.EXTRA_ALLOW_METERED, false)

    /** Texty práve jedného otvoreného dialógu. */
    private fun dialogTexts(case: String): List<String> {
        val dialogs = shownDialogs()
        val all = dialogs.map { texts(it.window?.decorView) }
        assertEquals("$case: čakal som jeden dialóg: $all", 1, dialogs.size)
        return texts(dialogs.single().window?.decorView).also { println("DYM spracovanie $case: $it") }
    }

    private fun shownDialogs(): List<Dialog> = ShadowDialog.getShownDialogs().filter { it.isShowing }

    private fun texts(view: View?): List<String> = when (view) {
        is TextView -> listOf(view.text.toString()).filter { it.isNotBlank() && view.isShown }
        is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }

    private companion object {
        const val WITHOUT = IndexingService.EXTRA_WITHOUT_OBJECTS

        // IndexingService.PREFS a KEY_LAST_ERROR_TASK (súkromné): úloha, ktorej chybu ukazujú Nastavenia a Viac
        const val FACES_PREFS = "galeria_faces"
        const val ERROR_TASK_KEY = "index_last_error_task"
    }
}
