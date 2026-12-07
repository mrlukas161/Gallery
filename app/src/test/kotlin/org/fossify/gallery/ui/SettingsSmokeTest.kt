package org.fossify.gallery.ui

import android.app.Activity
import android.app.Application
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.fossify.gallery.activities.SettingsActivity
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// Nastavenia: obrazovka sa otvorí a ťuk (performClick) na každý viditeľný riadok (…_holder s obsluhou)
// nehodí výnimku. Skryté riadky sa len vypíšu (používateľ ich ťuknúť nemôže).
// Beží v izolovaných dátach Robolectricu, takže aj „deštruktívne" riadky sú neškodné; otvorené dialógy sa
// zavrú bez potvrdenia, systémový výber súboru a iné obrazovky sa len zaznamenajú (Robolectric ich nespúšťa).
@RunWith(RobolectricTestRunner::class)
class SettingsSmokeTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        SmokeEnv.setUp(app)
    }

    @After
    fun tearDown() = SmokeEnv.tearDown()

    @Test
    fun kazdyRiadokNastaveniSaDaTuknut() {
        var scenario = launch()
        val holders = withActivity(scenario) { clickableHolders(it) }
        assertTrue("v Nastaveniach som nenašiel žiadny riadok s obsluhou", holders.isNotEmpty())
        try {
            for (id in holders) {
                if (scenario.state == Lifecycle.State.DESTROYED) {
                    scenario.close()
                    scenario = launch()
                }
                try {
                    clickHolder(scenario, id)
                } catch (e: Throwable) {
                    // aj „preskočenie" (AssumptionViolatedException) z obrazovky musí byť chyba s menom riadku
                    throw AssertionError("Nastavenia ${app.resources.getResourceEntryName(id)}: ${e.message}", e)
                }
                SmokeEnv.assertNoBackgroundCrash("Nastavenia ${app.resources.getResourceEntryName(id)}")
            }
        } finally {
            // chyba pri zatváraní nesmie prekryť pôvodnú chybu z ťuku
            runCatching { scenario.close() }.onFailure { println("DYM Nastavenia: zatvorenie zlyhalo: $it") }
        }
        println("DYM Nastavenia: ťuknutých riadkov ${holders.size}")
    }

    private fun clickHolder(scenario: ActivityScenario<SettingsActivity>, id: Int) {
        val name = app.resources.getResourceEntryName(id)
        withActivity(scenario) { activity ->
            val view = activity.findViewById<View>(id)
            if (view == null) {
                println("DYM nastavenie $name: po predchádzajúcom ťuku chýba (obrazovka sa prestavala)")
                return@withActivity
            }
            if (!view.isShown) {
                // skrytý riadok používateľ ťuknúť nemôže (napr. „Použiť angličtinu" od Androidu 13, ktorý
                // ukončí proces cez exitProcess) – ťukáme len to, čo je na obrazovke vidieť
                println("DYM nastavenie $name: skrytý, neťukám")
                return@withActivity
            }
            view.performClick()
            SmokeEnv.settle()
            val effects = SmokeEnv.drainStarted(activity) + SmokeEnv.dismissDialogs().map { "dialóg $it" }
            println("DYM nastavenie $name: " +
                effects.ifEmpty { listOf("bez novej obrazovky/dialógu") }.joinToString(", "))
        }
        if (scenario.state != Lifecycle.State.DESTROYED) SmokeEnv.idle()
    }

    private fun clickableHolders(root: Activity): List<Int> {
        val out = mutableListOf<Int>()
        fun walk(view: View) {
            if (view.id != View.NO_ID && view.hasOnClickListeners() && isHolder(root, view.id)) out += view.id
            if (view is ViewGroup) (0 until view.childCount).forEach { walk(view.getChildAt(it)) }
        }
        walk(root.window.decorView)
        return out.distinct()
    }

    private fun isHolder(activity: Activity, id: Int): Boolean =
        runCatching { activity.resources.getResourceEntryName(id).endsWith("_holder") }.getOrDefault(false)

    private fun <T> withActivity(scenario: ActivityScenario<SettingsActivity>, block: (SettingsActivity) -> T): T {
        var result: T? = null
        scenario.onActivity { result = block(it) }
        @Suppress("UNCHECKED_CAST")
        return result as T
    }

    private fun launch(): ActivityScenario<SettingsActivity> =
        ActivityScenario.launch(SettingsActivity::class.java).also { SmokeEnv.settle() }
}
