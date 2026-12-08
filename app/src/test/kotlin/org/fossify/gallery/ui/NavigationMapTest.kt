package org.fossify.gallery.ui

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.viewpager.widget.ViewPager
import org.fossify.commons.views.MySearchMenu
import org.fossify.gallery.R
import org.fossify.gallery.activities.MainActivity
import org.fossify.gallery.activities.MediaActivity
import org.fossify.gallery.activities.main.CollectionsRow
import org.fossify.gallery.activities.main.MainTab
import org.fossify.gallery.activities.main.navId
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.DIRECTORY
import org.fossify.gallery.ui.NavigationMap.Row
import org.fossify.gallery.ui.NavigationMap.Target
import org.fossify.gallery.ui.NavigationMap.Trigger
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

// Hlavná obrazovka: každý vstup z NavigationMap (ťuk, položka menu, obsluha dynamického riadku) spustí očakávanú
// obrazovku s kľúčovými extras. Každý riadok beží v novej MainActivity. Vo výstupe sú riadky „DYM nav …“.
@RunWith(RobolectricTestRunner::class)
class NavigationMapTest {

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

    @Test
    fun everyEntry_startsExpectedActivity() {
        val failures = mutableListOf<String>()
        for (row in NavigationMap.rows) {
            val problem = try {
                check(row)
            } catch (e: Throwable) {
                "výnimka ${e.javaClass.simpleName}: ${e.message}\n${e.stackTraceToString().take(STACK_CHARS)}"
            }
            println("DYM nav ${row.audit} ${row.place.title} – ${row.label}: ${problem ?: "OK"}")
            if (problem != null) failures += "${row.audit} ${row.label}: $problem"
            app.config.showAll = false
            app.config.searchAllFilesByDefault = true
        }
        if (failures.isNotEmpty()) fail("NavigationMap (${failures.size}):\n" + failures.joinToString("\n"))
    }

    /** null = vstup spustil očakávanú obrazovku; inak popis, čo nesedí. */
    private fun check(row: Row): String? {
        val trigger = row.trigger
        if (trigger is Trigger.Static) {
            println("DYM nav ${row.audit}: len statická kontrola (NavigationMapStaticTest) – ${trigger.why}")
            return null
        }
        row.prepare(app, fixtures)
        val started = when (trigger) {
            is Trigger.MediaMenu -> fireInShowAll(trigger.id)
            else -> fireOnMain(trigger)
        }
        SmokeEnv.dismissDialogs()
        SmokeEnv.assertNoBackgroundCrash("NavigationMap ${row.audit}")
        val target = withFixtures(row.target)
        if (started.none { matches(target, it) == null }) {
            val seen = started.joinToString("; ") { describe(it) }.ifEmpty { "nič" }
            return "čakal som ${describeTarget(target)}, spustilo sa: $seen" +
                started.firstNotNullOfOrNull { matches(target, it) }?.let { " ($it)" }.orEmpty()
        }
        return target.state?.let { (what, ok) -> if (ok(app)) null else "neplatí $what" }
    }

    private fun fireOnMain(trigger: Trigger): List<Started> {
        if (trigger is Trigger.SearchField) app.config.searchAllFilesByDefault = trigger.searchAllFilesByDefault
        var started: List<Started> = emptyList()
        ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java)).use { scenario ->
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                drain(activity)
                SmokeEnv.dismissDialogs()
                fire(activity, trigger)
                SmokeEnv.settle()
                started = drain(activity)
            }
        }
        return started
    }

    private fun fire(activity: MainActivity, trigger: Trigger) {
        when (trigger) {
            is Trigger.Menu -> {
                val menu = activity.findViewById<MySearchMenu>(R.id.main_menu).requireToolbar().menu
                assertTrue("${trigger.id} nemá obsluhu", menu.performIdentifierAction(idOf(trigger.id), 0))
            }
            is Trigger.Click -> {
                val view = activity.findViewById<View>(idOf(trigger.id))
                assertTrue("${trigger.id} nemá poslucháča ťuku", view.hasOnClickListeners())
                view.performClick()
            }
            is Trigger.Handler -> {
                // obsluha v karte: objekt karty z MainActivity.mPages, inak priamo v aktivite
                val owner: Any = trigger.screen.tab?.let { pageOf(activity, it) } ?: activity
                owner.javaClass.getDeclaredMethod(trigger.method, String::class.java)
                    .apply { isAccessible = true }
                    .invoke(owner, trigger.arg(fixtures))
            }
            is Trigger.SearchField -> fireSearchField(activity, trigger)
            else -> error("nečakaný spúšťač $trigger")
        }
    }

    private fun pageOf(activity: MainActivity, tab: MainTab): Any {
        val pages = MainActivity::class.java.getDeclaredField("mPages").apply { isAccessible = true }.get(activity)
        return requireNotNull((pages as Map<*, *>)[tab]) { "karta $tab nie je nastavená" }
    }

    // karta ťukom na lištu, potom ťuk do poľa (fokus); pri napísanom texte ťuk na odkaz pod filtrom. Karta sa
    // pritom nesmie prepnúť (A38)
    private fun fireSearchField(activity: MainActivity, trigger: Trigger.SearchField) {
        activity.findViewById<View>(trigger.tab.navId).performClick()
        SmokeEnv.settle()
        val pager = activity.findViewById<ViewPager>(R.id.main_pager)
        assertEquals("karta pred ťukom do poľa", trigger.tab.ordinal, pager.currentItem)
        val menu = activity.findViewById<MySearchMenu>(R.id.main_menu)
        menu.focusView()
        SmokeEnv.settle()
        trigger.typedText?.let { text ->
            menu.binding.topToolbarSearch.setText(text)
            SmokeEnv.settle()
            val link = activity.findViewById<View>(R.id.directories_switch_searching)
            assertTrue("odkaz pod filtrom nie je vidieť", link.isShown)
            link.performClick()
            SmokeEnv.settle()
        }
        assertEquals("ťuk do poľa prepol kartu", trigger.tab.ordinal, pager.currentItem)
    }

    // režim „Zobraziť obsah všetkých priečinkov“: MediaActivity s prázdnym priečinkom a config.showAll
    private fun fireInShowAll(id: String): List<Started> {
        app.config.showAll = true
        var started: List<Started> = emptyList()
        val intent = Intent(app, MediaActivity::class.java).putExtra(DIRECTORY, "")
        ActivityScenario.launch<MediaActivity>(intent).use { scenario ->
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                drain(activity)
                SmokeEnv.dismissDialogs()
                val menu = activity.findViewById<MySearchMenu>(R.id.media_menu).requireToolbar().menu
                assertTrue("$id nemá obsluhu", menu.performIdentifierAction(idOf(id), 0))
                SmokeEnv.settle()
                started = drain(activity)
            }
        }
        return started
    }

    private class Started(val intent: Intent, val forResult: Boolean)

    // čo aktivita spustila: najprv štarty „pre výsledok“ (majú vlastný zoznam), potom všetky štarty
    private fun drain(activity: Activity): List<Started> {
        val shadow = shadowOf(activity)
        // Robolectric zapisuje do zoznamu „pre výsledok“ aj obyčajný startActivity (requestCode -1)
        val forResult = generateSequence { shadow.nextStartedActivityForResult }
            .filter { it.requestCode >= 0 }.map { it.intent }.toList()
        val all = generateSequence { shadow.nextStartedActivity }.toList() +
            generateSequence { shadowOf(activity.application).nextStartedActivity }.toList()
        val plain = all.filter { intent -> forResult.none { it === intent || it.filterEquals(intent) } }
        return forResult.map { Started(it, true) } + plain.map { Started(it, false) }
    }

    private fun matches(target: Target, started: Started): String? {
        val intent = started.intent
        val extras = intent.extras ?: Bundle.EMPTY
        return when {
            target.activity != null && intent.component?.className != target.activity -> "iná obrazovka"
            target.action != null && intent.action != target.action -> "iná akcia"
            target.forResult != started.forResult -> "forResult = ${started.forResult}"
            else -> extrasProblem(target, extras)
        }
    }

    private fun extrasProblem(target: Target, extras: Bundle): String? {
        val wrong = target.extras.filter { (key, value) -> extraValue(extras, key) != value }
        val present = target.absent.filter { extras.containsKey(it) }
        val unexpected = if (target.onlyListedExtras) extras.keySet() - target.extras.keys else emptySet()
        return when {
            wrong.isNotEmpty() ->
                "extras ${wrong.keys} = ${wrong.keys.map { extraValue(extras, it) }}, čakal som ${wrong.values}"
            present.isNotEmpty() -> "nemá mať extras $present"
            unexpected.isNotEmpty() -> "navyše extras $unexpected"
            else -> null
        }
    }

    @Suppress("DEPRECATION")
    private fun extraValue(extras: Bundle, key: String): Any? = extras.get(key)

    private fun withFixtures(target: Target): Target = target.copy(
        extras = target.extras.mapValues { (_, value) ->
            when (value) {
                NavigationMap.FIXTURE_DIR -> fixtures.dir.absolutePath
                NavigationMap.FIXTURE_PHOTO -> fixtures.photo.absolutePath
                NavigationMap.FIXTURE_SPHERE_DIR -> CollectionsRow.spherePath()
                else -> value
            }
        },
    )

    private fun describe(started: Started): String {
        val intent = started.intent
        val what = intent.component?.className?.substringAfterLast('.') ?: intent.action ?: intent.toString()
        val keys = intent.extras?.keySet()?.sorted().orEmpty()
        return what + (if (started.forResult) " (pre výsledok)" else "") + " extras=$keys"
    }

    private fun describeTarget(target: Target): String =
        (target.activity?.substringAfterLast('.') ?: target.action.orEmpty()) + " ${target.extras}"

    private fun idOf(name: String): Int = R.id::class.java.getField(name).getInt(null)

    private companion object {
        const val STACK_CHARS = 1500
    }
}
