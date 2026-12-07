package org.fossify.gallery.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Looper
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
import org.fossify.gallery.dialogs.DeleteWithRememberDialog
import org.fossify.gallery.family.PairingActivity
import org.fossify.gallery.helpers.DIRECTORY
import org.fossify.gallery.helpers.PATH
import org.fossify.gallery.pccamera.PcCameraActivity
import org.fossify.gallery.sphere.SphereCaptureActivity
import org.fossify.gallery.sphere.SphereViewerActivity
import org.junit.After
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

// Snímky kľúčových obrazoviek pre vedúceho (NIE brána – pixely sa medzi strojmi líšia, PNG sa necommitujú).
// Beží len s -Pui -Psnimky; výstup app/build/snimky/<nn>-<obrazovka>-<svetla|tmava>.png.
// Displej približne Xiaomi 15 (411 × 915 dp, xxhdpi), slovenčina ako na Lukášovom telefóne (texty z commons sú
// inak anglické), svetlá aj tmavá téma systému (appka má dynamické farby).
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
        fixtures = SmokeFixtures(tmp.root)
    }

    @After
    fun tearDown() = SmokeEnv.tearDown()

    @Test
    fun hlavnaObrazovka() = shoot(Intent(app, MainActivity::class.java)) { activity ->
        val pages = listOf(
            R.id.nav_home to "01-hlavna-domov",
            R.id.nav_folders to "02-hlavna-priecinky",
            R.id.nav_recent to "03-hlavna-posledne",
            R.id.nav_explore to "04-hlavna-preskumat",
        )
        for ((id, name) in pages) {
            activity.findViewById<View>(id).performClick()
            settle()
            save(activity, name)
        }
        activity.findViewById<View>(R.id.nav_folders).performClick()
        settle()
        activity.findViewById<MySearchMenu>(R.id.main_menu).requireToolbar().showOverflowMenu()
        settle()
        save(activity, "05-hlavna-menu")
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
        shoot(folder) { save(it, "18-priecinok") }
        val viewer = Intent(app, ViewPagerActivity::class.java).putExtra(PATH, fixtures.photo.absolutePath)
        shoot(viewer) { activity ->
            save(activity, "19-prehliadac")
            // rovnaký dialóg a text ako ViewPagerActivity.askConfirmDelete (presun do Koša)
            val what = "\"${fixtures.photo.name}\" (${fixtures.photo.length() / BYTES_PER_KB} KB)"
            val message = activity.getString(org.fossify.commons.R.string.move_to_recycle_bin_confirmation, what)
            DeleteWithRememberDialog(activity, message, showSkipRecycleBinOption = true) { _, _ -> }
            settle()
            save(activity, "20-potvrdenie-mazania")
        }
    }

    private fun save(activity: Activity, name: String) = ScreenCapture.save(activity, "$name-$theme")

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
        repeat(SETTLE_ROUNDS) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(SETTLE_STEP_MS))
            Thread.sleep(SETTLE_STEP_MS)
        }
        SmokeEnv.idle()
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
        private const val SETTLE_ROUNDS = 6
        private const val SETTLE_STEP_MS = 150L
        private const val SETTINGS_SECTION_SHOTS = 3
        private const val PAGE_PERCENT = 90
        private const val PERCENT = 100
        private const val BYTES_PER_KB = 1024

        @JvmStatic
        @Parameters(name = "{0}")
        fun themes(): List<String> = listOf(LIGHT, DARK)
    }
}
