package org.fossify.gallery.ui

import android.app.Activity
import android.app.Application
import android.app.Dialog
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.fossify.commons.views.MySearchMenu
import org.fossify.gallery.R
import org.fossify.gallery.activities.MainActivity
import org.fossify.gallery.activities.SettingsActivity
import org.fossify.gallery.safety.TestCopy
import org.fossify.gallery.services.IndexingService
import org.fossify.gallery.ui.FunctionMap.Effect
import org.fossify.gallery.ui.FunctionMap.Row
import org.fossify.gallery.ui.FunctionMap.Trigger
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowToast

// Vstupy bez novej obrazovky appky (FunctionMap): každý riadok sa vyvolá v novej obrazovke (hlavná obrazovka
// alebo Nastavenia) a overí sa účinok – spustená služba s úlohou, dialóg, prepínač, systémový výber súboru…
// Očakávanie sa berie podľa režimu (ostrá appka / skúšobná kópia). Vo výstupe sú riadky „DYM funkcia …“.
@RunWith(RobolectricTestRunner::class)
class FunctionMapTest {

    private lateinit var app: Application

    private val live: Boolean get() = TestCopy.isLive(app.packageName)

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        SmokeEnv.setUp(app)
    }

    @After
    fun tearDown() = SmokeEnv.tearDown()

    @Test
    fun everyFunction_hasExpectedEffect() {
        val failures = mutableListOf<String>()
        for (row in FunctionMap.rows) {
            val problem = try {
                check(row)
            } catch (e: Throwable) {
                "výnimka ${e.javaClass.simpleName}: ${e.message}\n${e.stackTraceToString().take(STACK_CHARS)}"
            }
            println("DYM funkcia ${row.audit} ${row.screen.title} – ${row.label}: ${problem ?: "OK"}")
            if (problem != null) failures += "${row.audit} ${row.label}: $problem"
            // riadok „Zastaviť spracovanie“ si nastaví beh spracovania – ďalšie riadky bežia mimo behu
            IndexingService.liveProgress = ""
        }
        if (failures.isNotEmpty()) fail("FunctionMap (${failures.size}):\n" + failures.joinToString("\n"))
    }

    @Test
    fun kazdyRiadokMaOcakavanieVObochRezimoch() {
        FunctionMap.rows.filter { it.trigger !is Trigger.Static }.forEach {
            assertTrue("${it.audit}: chýba účinok", it.expected.isNotEmpty() && it.expectedInCopy.isNotEmpty())
        }
    }

    /** Čo sa stalo po vyvolaní riadku. */
    private class Observed(
        val intents: List<Intent> = emptyList(),
        val services: List<Intent> = emptyList(),
        val dialogTexts: List<List<String>> = emptyList(),
        val toast: String? = null,
        /** Výsledky účinkov, ktoré treba overiť ešte na otvorenej obrazovke (stav, viditeľnosť). */
        val immediate: Map<Effect, String?> = emptyMap(),
    )

    private fun check(row: Row): String? {
        val trigger = row.trigger
        if (trigger is Trigger.Static) {
            println("DYM funkcia ${row.audit}: len statická kontrola (FunctionMapStaticTest) – ${trigger.why}")
            return null
        }
        row.prepare(app)
        val observed = when (row.screen) {
            FunctionMap.Screen.MAIN -> runOnMain(row)
            FunctionMap.Screen.SETTINGS -> runOnSettings(row)
        } ?: return null
        SmokeEnv.assertNoBackgroundCrash("FunctionMap ${row.audit}")
        // úvodná stránka, ktorú si riadok nastavil, nesmie ovplyvniť ďalšie riadky
        app.getSharedPreferences(SmokeEnv.FACES_PREFS, Context.MODE_PRIVATE).edit()
            .remove("start_page").remove("start_tab").commit()
        val missing = expectedFor(row).mapNotNull { effect -> problem(effect, observed) }
        return missing.takeIf { it.isNotEmpty() }?.joinToString("; ")
    }

    private fun runOnMain(row: Row): Observed? {
        if (row.trigger == Trigger.FirstStart) {
            app.getSharedPreferences(SmokeEnv.FACES_PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean("intro_shown", false).commit()
        }
        var observed: Observed? = null
        ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java)).use { scenario ->
            SmokeEnv.settle()
            scenario.onActivity { activity -> observed = act(activity, row) }
        }
        return observed
    }

    private fun runOnSettings(row: Row): Observed? {
        var observed: Observed? = null
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                if (row.advanced) openAdvanced(activity)
                observed = act(activity, row)
            }
            if (scenario.state != Lifecycle.State.DESTROYED) SmokeEnv.idle()
        }
        return observed
    }

    private fun openAdvanced(activity: Activity) {
        val face = activity.findViewById<View>(R.id.settings_face_indexing_holder)
        if (!face.isShown) activity.findViewById<View>(R.id.settings_adv_toggle_holder).performClick()
    }

    /** Vyvolá riadok na otvorenej obrazovke; null = riadok nie je vidieť a stráži ho statický test. */
    private fun act(activity: Activity, row: Row): Observed? {
        drain(activity)
        // pri prvom spustení je účinkom práve dialóg, ktorý ukázal štart obrazovky – ten nezatvárať
        if (row.trigger != Trigger.FirstStart) SmokeEnv.dismissDialogs()
        ShadowToast.reset()
        val view = targetView(activity, row.trigger)
        if (view != null && !view.isShown && row.hiddenInTest != null) {
            println("DYM funkcia ${row.audit}: skrytý – ${row.hiddenInTest}; stráži FunctionMapStaticTest")
            return null
        }
        row.prepareActivity(activity)
        fire(activity, row.trigger, view)
        SmokeEnv.settle()
        val texts = shownDialogs().map { texts(it.window?.decorView) }
        if (row.confirm) confirmDialog()
        val toast = ShadowToast.getTextOfLatestToast()?.toString()
        // stav a viditeľnosť hneď – po zavretí obrazovky (onDestroy vynuluje dočasné prepínače) by neplatili
        val immediate = expectedFor(row).filter { it is Effect.State || it is Effect.Visible || it is Effect.Clickable }
            .associateWith { immediateProblem(it, activity, view) }
        val (intents, services) = drain(activity)
        SmokeEnv.dismissDialogs()
        return Observed(intents, services, texts, toast, immediate)
    }

    private fun targetView(activity: Activity, trigger: Trigger): View? = when (trigger) {
        is Trigger.Click -> activity.findViewById(idOf(trigger.id))
        is Trigger.LongClick -> activity.findViewById(idOf(trigger.id))
        is Trigger.Inspect -> activity.findViewById(idOf(trigger.id))
        else -> null
    }

    private fun fire(activity: Activity, trigger: Trigger, view: View?) {
        when (trigger) {
            is Trigger.Menu -> {
                val menu = activity.findViewById<MySearchMenu>(R.id.main_menu).requireToolbar().menu
                assertTrue("${trigger.id} nemá obsluhu", menu.performIdentifierAction(idOf(trigger.id), 0))
            }
            is Trigger.Click -> {
                // riadok Nastavení, ktorý nie je vidieť, používateľ ťuknúť nemôže (stránky hlavnej obrazovky
                // mimo aktuálnej sú v pageri, tie sa kontrolujú len na poslucháča)
                if (activity is SettingsActivity) assertTrue("${trigger.id} nie je vidieť", view!!.isShown)
                assertTrue("${trigger.id} nemá poslucháča ťuku", view!!.hasOnClickListeners())
                view.performClick()
            }
            is Trigger.LongClick -> assertTrue("${trigger.id}: podržanie nemá obsluhu", view!!.performLongClick())
            else -> Unit // Inspect: len stav pohľadu, FirstStart: dialóg ukázal už štart obrazovky
        }
    }

    private fun shownDialogs(): List<Dialog> = ShadowDialog.getShownDialogs().filter { it.isShowing }

    // kladné tlačidlo naposledy otvoreného dialógu (otázka na mobilné dáta, potvrdenie, uvítanie)
    private fun confirmDialog() {
        val dialog = shownDialogs().lastOrNull() ?: return
        val button = (dialog as? androidx.appcompat.app.AlertDialog)?.getButton(DialogInterface.BUTTON_POSITIVE)
            ?: (dialog as? android.app.AlertDialog)?.getButton(DialogInterface.BUTTON_POSITIVE)
        button?.performClick()
        SmokeEnv.settle()
    }

    private fun drain(activity: Activity): Pair<List<Intent>, List<Intent>> {
        val shadowApp = shadowOf(activity.application)
        val intents = generateSequence { shadowOf(activity).nextStartedActivity }.toList() +
            generateSequence { shadowApp.nextStartedActivity }.toList()
        val services = generateSequence { shadowApp.nextStartedService }.toList()
        return intents to services
    }

    private fun problem(effect: Effect, seen: Observed): String? = when (effect) {
        is Effect.Indexing -> indexingProblem(effect, seen.services)
        Effect.NoIndexing -> noIndexingProblem(seen.services)
        is Effect.Service -> serviceProblem(effect, seen.services)
        is Effect.Screen -> screenProblem(effect, seen.intents)
        is Effect.Dialog -> dialogProblem(effect, seen.dialogTexts)
        is Effect.Toast -> toastProblem(effect, seen.toast)
        is Effect.Visible, is Effect.Clickable, is Effect.State -> seen.immediate[effect]
        is Effect.Quiet -> quietProblem(seen)
    }

    private fun noIndexingProblem(services: List<Intent>): String? = services.filter { isIndexing(it) }
        .takeIf { it.isNotEmpty() }
        ?.let { "spustilo sa spracovanie ${it.map { i -> i.getStringExtra(IndexingService.EXTRA_TASK) }}" }

    private fun serviceProblem(effect: Effect.Service, services: List<Intent>): String? =
        if (services.any { simple(it) == effect.simpleName }) null
        else "nespustila sa služba ${effect.simpleName} (${services.map { simple(it) }})"

    private fun screenProblem(effect: Effect.Screen, intents: List<Intent>): String? =
        if (intents.any { simple(it) == effect.target || it.action == effect.target }) null
        else "neotvorilo sa ${effect.target} (${intents.map { simple(it) }})"

    private fun toastProblem(effect: Effect.Toast, toast: String?): String? = textOf(effect.text).let {
        if (toast == it) null else "hláška „$toast“, čakal som „$it“"
    }

    private fun quietProblem(seen: Observed): String? =
        if (seen.intents.isEmpty() && seen.dialogTexts.isEmpty()) null
        else "čakal som len prácu na pozadí, otvorilo sa ${seen.intents.map { simple(it) }} / dialóg"

    private fun expectedFor(row: Row): List<Effect> = if (live) row.expected else row.expectedInCopy

    private fun immediateProblem(effect: Effect, activity: Activity, view: View?): String? = when (effect) {
        is Effect.Visible -> if (activity.findViewById<View>(idOf(effect.id))?.isShown == true) null
            else "${effect.id} nie je vidieť"
        is Effect.Clickable -> clickableProblem(effect, view)
        is Effect.State -> if (effect.check(app)) null else "neplatí ${effect.what}"
        else -> null
    }

    private fun indexingProblem(effect: Effect.Indexing, services: List<Intent>): String? {
        val tasks = services.filter { isIndexing(it) }
        val ok = tasks.any {
            it.getStringExtra(IndexingService.EXTRA_TASK) == effect.task && (effect.allowMetered == null ||
                it.getBooleanExtra(IndexingService.EXTRA_ALLOW_METERED, !effect.allowMetered) == effect.allowMetered)
        }
        val seen = tasks.map {
            "${it.getStringExtra(IndexingService.EXTRA_TASK)}/metered=" +
                it.getBooleanExtra(IndexingService.EXTRA_ALLOW_METERED, false)
        }
        return if (ok) null else "nespustilo sa spracovanie ${effect.task}/metered=${effect.allowMetered} ($seen)"
    }

    private fun dialogProblem(effect: Effect.Dialog, dialogs: List<List<String>>): String? = when {
        dialogs.isEmpty() -> "neotvoril sa dialóg"
        effect.text == null -> null
        dialogs.any { texts -> textOf(effect.text) in texts } -> null
        else -> "dialóg bez textu ${effect.text} (${dialogs.map { it.take(2) }})"
    }

    private fun clickableProblem(effect: Effect.Clickable, view: View?): String? {
        val clickable = view != null && view.isShown && view.isClickable && view.hasOnClickListeners()
        return if (clickable == effect.clickable) null else "dá sa ťuknúť = $clickable, čakal som ${effect.clickable}"
    }

    private fun isIndexing(intent: Intent) = intent.component?.className == IndexingService::class.java.name

    private fun simple(intent: Intent): String? = intent.component?.className?.substringAfterLast('.')

    private fun texts(view: View?): List<String> = when (view) {
        is TextView -> listOf(view.text.toString())
        is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }

    // text podľa mena: najprv z appky, potom z commons (nonTransitiveRClass – každý modul má vlastné R)
    private fun textOf(name: String): String {
        val id = runCatching { R.string::class.java.getField(name).getInt(null) }
            .getOrElse { org.fossify.commons.R.string::class.java.getField(name).getInt(null) }
        return app.getString(id)
    }

    private fun idOf(name: String): Int = R.id::class.java.getField(name).getInt(null)

    private companion object {
        const val STACK_CHARS = 1500
    }
}
