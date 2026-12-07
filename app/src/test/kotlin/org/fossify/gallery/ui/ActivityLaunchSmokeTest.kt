package org.fossify.gallery.ui

import android.app.Activity
import android.app.Application
import android.content.pm.PackageManager
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters

// Každá aktivita zo zlúčeného manifestu (appka + commons) sa spustí, dostane do RESUMED, prežije otočenie
// (recreate) a zavrie sa. Zlyhanie = akákoľvek výnimka. Nová aktivita sa otestuje sama (zoznam nie je ručný);
// ak potrebuje vstup, doplň ho do LaunchTable.
@RunWith(ParameterizedRobolectricTestRunner::class)
class ActivityLaunchSmokeTest(private val className: String) {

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
    fun spustiOtocAZavri() {
        val skip = LaunchTable.skipReason(className)
        assumeTrue("PRESKOČENÁ $className: $skip", skip == null)
        val intent = LaunchTable.intentFor(app, className, fixtures)
        val outcome = ActivityScenario.launch<Activity>(intent).use { scenario ->
            // počkať aj na načítanie na pozadí a jeho callback na hlavnom vlákne (napr. gotDirectories)
            SmokeEnv.settle()
            val state = scenario.state
            if (state == Lifecycle.State.RESUMED) {
                scenario.recreate()
                SmokeEnv.settle()
            }
            SmokeEnv.dismissDialogs()
            if (state == Lifecycle.State.RESUMED) "SPUSTENÁ" else "SAMA SA ZAVRELA ($state)"
        }
        SmokeEnv.idle()
        println("DYM ${className.substringAfterLast('.')}: $outcome")
        SmokeEnv.assertNoBackgroundCrash(className)
        if (LaunchTable.mustResume(className)) {
            assertEquals("$className so vstupom z LaunchTable sa má otvoriť, nie zavrieť", "SPUSTENÁ", outcome)
        }
    }

    @Test
    fun zoznamSediSPackageManagerom() {
        // stačí raz (pri prvej aktivite): zoznam z test_config.properties = to, čo vidí systém
        assumeTrue(className == activities().first())
        @Suppress("DEPRECATION")
        val info = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_ACTIVITIES)
        val fromSystem = info.activities.orEmpty().map { it.name }
            .filterNot { it in aliases() || MergedManifest.isTestOnly(it) }
            .sorted()
        assertEquals(activities().sorted(), fromSystem)
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun activities(): List<String> = MergedManifest.activities

        private fun aliases(): Set<String> = MergedManifest.aliases
    }
}
