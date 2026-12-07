package org.fossify.gallery.ui

import android.app.Application
import android.content.Intent
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.viewpager.widget.ViewPager
import com.google.android.material.bottomnavigation.BottomNavigationView
import org.fossify.gallery.R
import org.fossify.gallery.activities.MainActivity
import org.fossify.gallery.adapters.MainPagesAdapter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// Hlavná obrazovka: ťuk na každú položku spodnej lišty nič nezhodí a prepne stránku.
// Režim výberu pre inú appku (PICK / GET_CONTENT): lišta skrytá, ostanú len Priečinky.
// Položky hlavného menu skúša MainMenuSmokeTest (každú v čerstvých dátach).
@RunWith(RobolectricTestRunner::class)
class MainScreenSmokeTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        SmokeEnv.setUp(app)
    }

    @After
    fun tearDown() = SmokeEnv.tearDown()

    @Test
    fun tukNaKazduPolozkuSpodnejListy() {
        launch(Intent(app, MainActivity::class.java)).use { scenario ->
            scenario.onActivity { activity ->
                val nav = activity.findViewById<BottomNavigationView>(R.id.main_bottom_nav)
                assertEquals("spodná lišta nie je vidieť – zlyhalo nastavenie stránok?", View.VISIBLE, nav.visibility)
                val ids = (0 until nav.menu.size()).map { nav.menu.getItem(it).itemId }
                assertEquals(4, ids.size)
                for (id in ids) {
                    activity.findViewById<View>(id).performClick()
                    SmokeEnv.settle()
                    assertEquals(activity.resources.getResourceEntryName(id), id, nav.selectedItemId)
                    println("DYM lišta ${activity.resources.getResourceEntryName(id)}: " +
                        "stránka ${activity.findViewById<ViewPager>(R.id.main_pager).currentItem}")
                }
            }
        }
        SmokeEnv.assertNoBackgroundCrash("MainActivity lišta")
    }

    @Test
    fun vyberPreInuAppkuUkazeLenPriecinky() {
        val intents = listOf(
            Intent(Intent.ACTION_PICK).setType("image/*"),
            Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),
        )
        for (intent in intents) {
            launch(intent.setClass(app, MainActivity::class.java)).use { scenario ->
                scenario.onActivity { activity ->
                    val nav = activity.findViewById<BottomNavigationView>(R.id.main_bottom_nav)
                    val pager = activity.findViewById<ViewPager>(R.id.main_pager)
                    assertEquals("${intent.action}: lišta má byť skrytá", View.GONE, nav.visibility)
                    val folders = MainPagesAdapter.PAGE_FOLDERS
                    assertEquals("${intent.action}: má ostať Priečinky", folders, pager.currentItem)
                }
            }
            SmokeEnv.assertNoBackgroundCrash("MainActivity ${intent.action}")
        }
    }

    private fun launch(intent: Intent): ActivityScenario<MainActivity> =
        ActivityScenario.launch<MainActivity>(intent).also { SmokeEnv.settle() }
}
