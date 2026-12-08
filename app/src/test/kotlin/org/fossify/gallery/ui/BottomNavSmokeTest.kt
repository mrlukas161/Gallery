package org.fossify.gallery.ui

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.navigation.NavigationBarView
import org.fossify.gallery.R
import org.fossify.gallery.activities.MainActivity
import org.fossify.gallery.activities.main.MainScreenState
import org.fossify.gallery.services.IndexingService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Spodná lišta (A42, dodatok S1): popis je vidno pri všetkých štyroch kartách, nielen pri vybranej, a celý – aj pri
// mierke písma 1,3 na šírke 411 dp; bodka na „Viac" počas spracovania je vidno a neprekrýva popis.
// Skutočné meranie textu (NATIVE), slovenčina a displej ako ScreenshotsTest. Vo výstupe sú riadky „DYM lišta …“.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "sk-rSK-w411dp-h915dp-xxhdpi")
class BottomNavSmokeTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        SmokeEnv.setUp(app)
        IndexingService.liveProgress = ""
    }

    @After
    fun tearDown() {
        IndexingService.liveProgress = ""
        SmokeEnv.tearDown()
    }

    @Test
    fun popisyVidnoVzdyPriKazdejKarte() = onMain { activity ->
        val nav = nav(activity)
        assertEquals(NavigationBarView.LABEL_VISIBILITY_LABELED, nav.labelVisibilityMode)
        assertEquals(TABS, nav.menu.size())
        for (i in 0 until nav.menu.size()) {
            val item = nav.menu.getItem(i)
            assertTrue("položka $i nemá názov", item.title?.isNotBlank() == true)
            val label = label(activity, item.itemId)
            println("DYM lišta popis ${item.title}: „${label.text}“ vybraná=${item.isChecked}")
            assertEquals(item.title.toString(), label.text.toString())
        }
    }

    @Test
    fun popisySaZmestiaAjPriPisme13() {
        RuntimeEnvironment.setFontScale(FONT_SCALE_LARGE)
        onMain { activity ->
            assertEquals(FONT_SCALE_LARGE, activity.resources.configuration.fontScale, FONT_SCALE_DELTA)
            for (id in NAV_IDS) assertWhole(label(activity, id))
        }
    }

    @Test
    fun bodkaNaViacJeVidnoANeprekryvaPopis() {
        RuntimeEnvironment.setFontScale(FONT_SCALE_LARGE)
        IndexingService.liveProgress = RUNNING
        onMain { activity ->
            SmokeEnv.settle(minFakeMs = 2 * MainScreenState.HOME_STATUS_TICK)
            val badge = nav(activity).getBadge(R.id.nav_more)
            assertTrue("bodka na Viac nie je vidno", badge?.isVisible == true)
            val item = nav(activity).findViewById<ViewGroup>(R.id.nav_more)
            val icon = descendants(item).filterIsInstance<ImageView>().first { it.isShown }
            val badgeRect = Rect(badge!!.bounds).apply { offset(left(icon), top(icon)) }
            val label = label(activity, R.id.nav_more)
            val labelRect = textRect(label)
            println("DYM lišta bodka $badgeRect popis $labelRect ikona ${left(icon)},${top(icon)}")
            assertFalse("bodka je prázdna", badgeRect.isEmpty)
            assertFalse("bodka prekrýva popis „${label.text}“", Rect.intersects(badgeRect, labelRect))
            assertWhole(label)
        }
    }

    private fun onMain(block: (Activity) -> Unit) {
        ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java)).use { scenario ->
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                SmokeEnv.dismissDialogs()
                block(activity)
            }
        }
        SmokeEnv.assertNoBackgroundCrash("spodná lišta")
    }

    // popis je celý: bez „…“ a text sa zmestí do šírky svojho poľa
    private fun assertWhole(label: TextView) {
        val text = label.text.toString()
        val needed = label.paint.measureText(text)
        val room = label.width - label.totalPaddingLeft - label.totalPaddingRight
        val ellipsized = label.layout?.getEllipsisCount(0) ?: 0
        println("DYM lišta „$text“: treba ${needed.toInt()} px, miesto $room px, orezané znaky $ellipsized")
        assertEquals("popis „$text“ je orezaný", 0, ellipsized)
        assertTrue("popis „$text“ sa nezmestí ($needed > $room)", needed <= room)
    }

    private fun nav(activity: Activity): BottomNavigationView = activity.findViewById(R.id.main_bottom_nav)

    // viditeľný popis položky lišty (Material má malý a veľký popis, ukazuje sa jeden z nich)
    private fun label(activity: Activity, id: Int): TextView {
        val item = nav(activity).findViewById<ViewGroup>(id)
        return descendants(item).filterIsInstance<TextView>().first { it.isShown && it.text.isNotEmpty() }
    }

    private fun descendants(view: View): List<View> = listOf(view) +
        if (view is ViewGroup) (0 until view.childCount).flatMap { descendants(view.getChildAt(it)) } else emptyList()

    // plocha skutočne nakresleného textu popisu v súradniciach okna
    private fun textRect(label: TextView): Rect {
        val width = label.paint.measureText(label.text.toString()).toInt()
        val x = left(label) + label.totalPaddingLeft + (label.width - label.totalPaddingLeft -
            label.totalPaddingRight - width) / 2
        val y = top(label) + label.totalPaddingTop
        return Rect(x, y, x + width, y + label.height - label.totalPaddingTop - label.totalPaddingBottom)
    }

    private fun left(view: View): Int = IntArray(2).also { view.getLocationInWindow(it) }[0]

    private fun top(view: View): Int = IntArray(2).also { view.getLocationInWindow(it) }[1]

    private companion object {
        const val TABS = 4
        const val FONT_SCALE_LARGE = 1.3f
        const val FONT_SCALE_DELTA = 0.001f
        const val RUNNING = "Tváre 12 / 48"
        val NAV_IDS = listOf(R.id.nav_photos, R.id.nav_folders, R.id.nav_search, R.id.nav_more)
    }
}
