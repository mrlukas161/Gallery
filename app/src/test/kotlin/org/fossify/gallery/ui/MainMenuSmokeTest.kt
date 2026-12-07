package org.fossify.gallery.ui

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.fossify.commons.views.MySearchMenu
import org.fossify.gallery.R
import org.fossify.gallery.activities.MainActivity
import org.fossify.gallery.conventions.SourceTree
import org.fossify.gallery.conventions.XmlScan
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters

// Hlavná obrazovka: každá položka hlavného menu (res/menu/menu_main.xml) cez performIdentifierAction.
// Nič nesmie hodiť výnimku a položka musí mať obsluhu (onMenuItemClick vráti true). Každá položka beží
// v čerstvých dátach appky, aby jedna akcia (napr. „Zobraziť všetko") neovplyvnila ďalšiu.
// Vo výstupe (riadky „DYM menu …") je, čo položka spustila.
@RunWith(ParameterizedRobolectricTestRunner::class)
class MainMenuSmokeTest(private val itemName: String) {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        SmokeEnv.setUp(app)
    }

    @After
    fun tearDown() = SmokeEnv.tearDown()

    @Test
    fun polozkaMenuMaObsluhuANespadne() {
        val id = R.id::class.java.getField(itemName).getInt(null)
        ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java)).use { scenario ->
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                val atStart = SmokeEnv.drainStarted(activity) + SmokeEnv.dismissDialogs().map { "dialóg $it" }
                if (atStart.isNotEmpty()) {
                    println("DYM menu $itemName: pri spustení obrazovky ${atStart.joinToString()}")
                }
                val menu = activity.findViewById<MySearchMenu>(R.id.main_menu).requireToolbar().menu
                assertTrue("položka $itemName nie je v menu hlavnej obrazovky", menu.findItem(id) != null)
                val handled = menu.performIdentifierAction(id, 0)
                SmokeEnv.settle()
                assertTrue("položka menu $itemName nemá obsluhu (onMenuItemClick vrátil false)", handled)
                val effects = SmokeEnv.drainStarted(activity) + SmokeEnv.dismissDialogs().map { "dialóg $it" }
                println("DYM menu $itemName: " +
                    effects.ifEmpty { listOf("bez novej obrazovky/dialógu") }.joinToString(", "))
            }
        }
        SmokeEnv.idle()
        SmokeEnv.assertNoBackgroundCrash("menu $itemName")
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun items(): List<String> = XmlScan.elements(SourceTree.resFiles("menu").single { it.name == "menu_main.xml" })
            .mapNotNull { it.attrs["android:id"]?.substringAfter("/") }
    }
}
