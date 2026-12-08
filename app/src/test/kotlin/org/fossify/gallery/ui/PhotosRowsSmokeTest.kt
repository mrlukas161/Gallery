package org.fossify.gallery.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.fossify.gallery.R
import org.fossify.gallery.activities.MainActivity
import org.fossify.gallery.activities.main.MainTab
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// A39 (dodatok S3): na displeji 411 × 915 dp ukáže karta Fotky bez posúvania aspoň štyri CELÉ riadky náhľadov pri
// predvolenom počte stĺpcov – s kartou Spomienka aj bez nej (len úzky odkaz „Všetky spomienky ›“). Knižnica je
// naplnená cez LibraryFixtures (MediaStore v teste). Robolectric nekreslí stavový riadok ani navigačnú lištu
// systému, preto sa riadky počítajú aj s ich výškou na telefóne ([PHONE_STATUS_DP], [PHONE_NAV_DP]).
// Vo výstupe sú riadky „DYM fotky …“.
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "sk-rSK-w411dp-h915dp-xxhdpi")
class PhotosRowsSmokeTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        SmokeEnv.setUp(app)
        MainTab.writeStartTab(app.getSharedPreferences(MainTab.PREFS, Context.MODE_PRIVATE), MainTab.PHOTOS)
    }

    @After
    fun tearDown() = SmokeEnv.tearDown()

    @Test
    fun styriCeleRiadkySoSpomienkou() = check(withMemory = true)

    @Test
    fun styriCeleRiadkyBezSpomienky() = check(withMemory = false)

    private fun check(withMemory: Boolean) {
        val library = LibraryFixtures(withMemory).install()
        ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java)).use { scenario ->
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                SmokeEnv.dismissDialogs()
                val grid = activity.findViewById<RecyclerView>(R.id.recent_grid)
                assertEquals("všetky položky knižnice v mriežke", library.items.size, grid.adapter?.itemCount)
                assertEquals("karta Spomienka", withMemory, activity.findViewById<View>(R.id.photos_memory_row).isShown)
                assertEquals("odkaz bez spomienky", !withMemory,
                    activity.findViewById<View>(R.id.photos_memories_link).isShown)
                val columns = (grid.layoutManager as GridLayoutManager).spanCount
                val rows = fullRows(activity, grid, cutPx = 0)
                val phoneRows = fullRows(activity, grid, cutPx = phoneBarsPx(activity))
                println("DYM fotky spomienka=$withMemory stĺpce=$columns celé riadky: Robolectric $rows, " +
                    "s lištami telefónu $phoneRows")
                assertEquals("predvolený počet stĺpcov", DEFAULT_COLUMNS, columns)
                assertTrue("len $phoneRows celé riadky (spomienka=$withMemory)", phoneRows >= MIN_ROWS)
                assertTrue(rows >= phoneRows)
            }
        }
        SmokeEnv.assertNoBackgroundCrash("Fotky s naplnenou knižnicou")
    }

    // riadky, ktorých bunky sú celé medzi vrchom mriežky a spodnou lištou (bez posúvania)
    private fun fullRows(activity: Activity, grid: RecyclerView, cutPx: Int): Int {
        val bar = activity.findViewById<View>(R.id.main_bottom_bar)
        val visibleTop = top(grid) + grid.paddingTop
        val visibleBottom = minOf(top(bar), top(grid) + grid.height - grid.paddingBottom) - cutPx
        return (0 until grid.childCount).map { grid.getChildAt(it) }
            .filter { top(it) >= visibleTop && top(it) + it.height <= visibleBottom }
            .map { top(it) }
            .toSet().size
    }

    // čo by na telefóne zabrali systémové lišty navyše oproti Robolectricu
    private fun phoneBarsPx(activity: Activity): Int {
        val density = activity.resources.displayMetrics.density
        val insets = ViewCompat.getRootWindowInsets(activity.window.decorView)
            ?.getInsets(WindowInsetsCompat.Type.systemBars())
        val top = insets?.top ?: 0
        val bottom = insets?.bottom ?: 0
        val cut = maxOf(0, (PHONE_STATUS_DP * density).toInt() - top) +
            maxOf(0, (PHONE_NAV_DP * density).toInt() - bottom)
        println("DYM fotky lišty systému v Robolectricu: hore $top px, dole $bottom px; pridané $cut px")
        return cut
    }

    private fun top(view: View): Int = IntArray(2).also { view.getLocationInWindow(it) }[1]

    private companion object {
        const val MIN_ROWS = 4
        const val DEFAULT_COLUMNS = 3

        // Xiaomi 15 (HyperOS, ovládanie gestami): stavový riadok a pruh gest, zaokrúhlené nahor
        const val PHONE_STATUS_DP = 40
        const val PHONE_NAV_DP = 24
    }
}
