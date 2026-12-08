package org.fossify.gallery.ui

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.fossify.gallery.activities.CompareListActivity
import org.fossify.gallery.activities.PersonActivity
import org.fossify.gallery.helpers.CompareGroups
import org.fossify.gallery.helpers.Destinations
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// Destinations: každý cieľ je tá istá aktivita s tými istými extras, aké dnes posiela miesto, odkiaľ sa otvára.
@RunWith(RobolectricTestRunner::class)
class DestinationsTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        SmokeEnv.setUp(app)
    }

    @After
    fun tearDown() = SmokeEnv.tearDown()

    @Test
    fun cieleBezExtras() {
        val plain = mapOf(
            "activities.PeopleActivity" to Destinations.people(app),
            "activities.DocsActivity" to Destinations.docs(app),
            "activities.MapActivity" to Destinations.places(app),
            "activities.MemoriesActivity" to Destinations.memories(app),
            "activities.SpecialActivity" to Destinations.special(app),
            "activities.SearchActivity" to Destinations.search(app),
            "activities.CompareListActivity" to Destinations.similar(app),
            "sphere.SphereCaptureActivity" to Destinations.Tools.sphereCapture(app),
            "pccamera.PcCameraActivity" to Destinations.Tools.pcCamera(app),
            "family.PairingActivity" to Destinations.Tools.pairing(app),
            "activities.SettingsActivity" to Destinations.App.settings(app),
            "activities.ChangelogActivity" to Destinations.App.changelog(app),
        )
        plain.forEach { (cls, intent) ->
            assertEquals(cls, "org.fossify.gallery.$cls", intent.component?.className)
            assertTrue("$cls: bez extras", intent.extras?.isEmpty ?: true)
            assertEquals("$cls: bez príznakov", 0, intent.flags)
            assertEquals("$cls: bez akcie", null, intent.action)
        }
    }

    @Test
    fun podobneBezZalozkyOtvoriaUlozenu() {
        assertFalse(Destinations.similar(app).hasExtra(CompareListActivity.EXTRA_TAB))
        assertFalse(Destinations.similar(app, null).hasExtra(CompareListActivity.EXTRA_TAB))
    }

    @Test
    fun podobneSoZalozkouAkoZDomova() {
        val intent = Destinations.similar(app, CompareGroups.TAB_SIMILAR)
        val reference = CompareListActivity.intent(app, CompareGroups.TAB_SIMILAR)
        assertTrue(intent.filterEquals(reference))
        assertEquals(CompareGroups.TAB_SIMILAR, intent.getIntExtra(CompareListActivity.EXTRA_TAB, -1))
        assertEquals(setOf(CompareListActivity.EXTRA_TAB), intent.extras?.keySet())
    }

    @Test
    fun osobaAkoZLudi() {
        val intent = Destinations.person(app, 7L, "Lukáš", longArrayOf(1L, 2L), longArrayOf(3L))
        assertEquals(PersonActivity::class.java.name, intent.component?.className)
        assertEquals(7L, intent.getLongExtra(PersonActivity.PERSON_ID, -1L))
        assertEquals("Lukáš", intent.getStringExtra(PersonActivity.PERSON_NAME))
        assertArrayEquals(longArrayOf(1L, 2L), intent.getLongArrayExtra(PersonActivity.FACE_IDS))
        assertArrayEquals(longArrayOf(3L), intent.getLongArrayExtra(PersonActivity.MANUAL_IDS))
        assertEquals(4, intent.extras?.size())
    }

    @Test
    fun nastaveniaCezKontextAppky() {
        val intent: Intent = Destinations.App.settings(app)
        assertEquals(app.packageName, intent.component?.packageName)
    }

    @Test
    fun extraNastaveniNieJeExtraPodobnychAniKarty() {
        assertNotEquals(CompareListActivity.EXTRA_TAB, Destinations.EXTRA_FOCUS_ROW)
        assertNotEquals("main_tab", Destinations.EXTRA_FOCUS_ROW)
    }
}
