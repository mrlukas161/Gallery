package org.fossify.gallery.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.fossify.gallery.BuildConfig
import org.fossify.gallery.R
import org.fossify.gallery.activities.MainActivity
import org.fossify.gallery.activities.SettingsActivity
import org.fossify.gallery.family.FamilyNet
import org.fossify.gallery.family.PairingActivity
import org.fossify.gallery.safety.TestCopy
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
import org.robolectric.shadows.ShadowDialog

// Režim appky v dymových testoch. Robolectric berie balík zo zlúčeného manifestu: variant fossDebug beží ako
// skúšobná kópia (sk.havrila.galeria.debug), fossRelease ako ostrá appka (sk.havrila.galeria). Každý test si
// cez Assume vyberie svoj režim, takže beh oboch variantov prejde cesty kópie aj ostrej appky (párovanie,
// uvítanie, kontrola aktualizácií). Riadok „REŽIM: …" vo výstupe ukazuje, čo bežalo.
@RunWith(RobolectricTestRunner::class)
class ModeSmokeTest {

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
    fun vypiseRezim() {
        val mode = if (live) "ostrá appka" else "skúšobná kópia"
        println("REŽIM: $mode (${app.packageName})")
        assertEquals(live, FamilyNet.allowed(app))
    }

    @Test
    fun ostraAppkaUkazeParovanie() {
        assumeTrue("len ostrá appka (fossRelease)", live)
        ActivityScenario.launch(PairingActivity::class.java).use { scenario ->
            SmokeEnv.settle()
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
            assertFalse("ostrá appka nesmie ukázať vysvetlenie kópie", dialogShows(R.string.skuska_family_message))
            scenario.onActivity { activity ->
                assertTrue("obsah párovania", activity.findViewById<View>(R.id.pairing_this_phone_label).isShown)
                val scan = activity.findViewById<View>(R.id.pairing_scan_holder)
                assertTrue("skenovanie QR je na obrazovke a dá sa ťuknúť", scan.isShown && scan.hasOnClickListeners())
            }
        }
        SmokeEnv.idle()
        SmokeEnv.assertNoBackgroundCrash("PairingActivity (ostrá appka)")
    }

    @Test
    fun kopiaUkazeLenVysvetlenieParovania() {
        assumeFalse("len skúšobná kópia (fossDebug)", live)
        assertFalse(FamilyNet.allowed(app))
        val before = serverThreads()
        ActivityScenario.launch(PairingActivity::class.java).use { scenario ->
            SmokeEnv.settle()
            assertTrue("kópia má ukázať vysvetlenie", dialogShows(R.string.skuska_family_message))
            scenario.onActivity { activity ->
                val scan = activity.findViewById<View>(R.id.pairing_scan_holder)
                assertFalse("v kópii sa párovanie nenastavuje", scan.hasOnClickListeners())
            }
            assertEquals("v kópii sa rodinný server nespúšťa", before, serverThreads())
        }
        SmokeEnv.idle()
        SmokeEnv.assertNoBackgroundCrash("PairingActivity (skúšobná kópia)")
    }

    @Test
    fun ostraAppkaPriPrvomSpusteniUkazeUvitanie() {
        assumeTrue("len ostrá appka (fossRelease)", live)
        firstStart { _ ->
            assertTrue("uvítanie", dialogShows(R.string.intro_message))
            assertFalse("upozornenie kópie", dialogShows(R.string.skuska_notice_message))
        }
    }

    @Test
    fun kopiaPriPrvomSpusteniUkazeUpozornenie() {
        assumeFalse("len skúšobná kópia (fossDebug)", live)
        firstStart { _ ->
            assertTrue("upozornenie „Skúšobná kópia\"", dialogShows(R.string.skuska_notice_message))
            assertFalse("uvítanie sa v kópii vynechá", dialogShows(R.string.intro_message))
        }
    }

    @Test
    fun ostraAppkaPonukaKontroluAktualizacii() {
        assumeTrue("len ostrá appka (fossRelease)", live)
        settings { activity ->
            val check = activity.findViewById<View>(R.id.settings_check_updates_holder)
            assertTrue("Skontrolovať aktualizácie", check.isShown && check.hasOnClickListeners())
            val auto = activity.findViewById<View>(R.id.settings_auto_update_check_holder)
            assertTrue("automatická kontrola", auto.isShown)
            assertEquals(
                app.getString(R.string.nt_installed_version, BuildConfig.VERSION_NAME),
                activity.findViewById<TextView>(R.id.settings_check_updates_summary).text.toString(),
            )
        }
    }

    @Test
    fun kopiaAktualizacieNeponuka() {
        assumeFalse("len skúšobná kópia (fossDebug)", live)
        settings { activity ->
            // riadok ostáva len kvôli verzii (inde v Nastaveniach nie je), kontrola sa z neho spustiť nedá
            val check = activity.findViewById<View>(R.id.settings_check_updates_holder)
            assertFalse("kontrola aktualizácií sa nedá ťuknúť", check.hasOnClickListeners() || check.isClickable)
            assertEquals(
                app.getString(R.string.skuska_version_no_update, BuildConfig.VERSION_NAME),
                activity.findViewById<TextView>(R.id.settings_check_updates_summary).text.toString(),
            )
            val auto = activity.findViewById<View>(R.id.settings_auto_update_check_holder)
            assertFalse("automatická kontrola", auto.isShown)
            // hľadanie a jeho zmazanie skrytý prepínač nevráti
            val search = activity.findViewById<TextView>(R.id.settings_search)
            search.text = "aktualiz"
            SmokeEnv.idle()
            assertFalse("automatická kontrola pri hľadaní", auto.isShown)
            search.text = ""
            SmokeEnv.idle()
            assertFalse("automatická kontrola po zmazaní hľadania", auto.isShown)
        }
    }

    // prvé spustenie: uvítanie ešte nevidené (SmokeEnv ho inak označí ako videné)
    private fun firstStart(check: (MainActivity) -> Unit) {
        app.getSharedPreferences(SmokeEnv.FACES_PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("intro_shown", false).commit()
        ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java)).use { scenario ->
            SmokeEnv.settle()
            scenario.onActivity(check)
        }
        SmokeEnv.idle()
        SmokeEnv.assertNoBackgroundCrash("MainActivity prvé spustenie")
    }

    private fun settings(check: (SettingsActivity) -> Unit) {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            SmokeEnv.settle()
            scenario.onActivity(check)
        }
        SmokeEnv.idle()
        SmokeEnv.assertNoBackgroundCrash("Nastavenia")
    }

    /** Je otvorený dialóg s týmto textom? */
    private fun dialogShows(textId: Int): Boolean {
        val text = app.getString(textId)
        return ShadowDialog.getShownDialogs().filter { it.isShowing }
            .any { dialog -> dialog.window?.decorView?.let { texts(it) }.orEmpty().any { it == text } }
    }

    private fun texts(view: View): List<String> = when (view) {
        is TextView -> listOf(view.text.toString())
        is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }

    // vlákno, na ktorom NanoHTTPD čaká na spojenia (rodinný server je NanoHTTPD)
    private fun serverThreads(): Set<Thread> =
        Thread.getAllStackTraces().keys.filter { it.isAlive && it.name.startsWith("NanoHttpd") }.toSet()
}
