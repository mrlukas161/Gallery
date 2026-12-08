package org.fossify.gallery.ui

import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.MediaStore
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.fossify.commons.helpers.PROTECTION_PIN
import org.fossify.commons.views.MySearchMenu
import org.fossify.gallery.R
import org.fossify.gallery.activities.MediaActivity
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.DIRECTORY
import org.fossify.gallery.models.Medium
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowDialog
import java.io.File

// Album ⋮ „Dočasne zobraziť vylúčené“ (U13): len v režime „Zobraziť obsah všetkých priečinkov“, zapnutie len cez heslo
// vylúčených priečinkov, po zatvorení albumu sa vynuluje, otočenie ho nechá; zamknutý priečinok sa ani tak
// neprehľadá. Vo výstupe sú riadky „DYM vylúčené …“.
@RunWith(RobolectricTestRunner::class)
class AlbumExcludedSmokeTest {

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
    fun tearDown() {
        app.config.showAll = false
        app.config.isExcludedPasswordProtectionOn = false
        FakeMediaStore.paths = emptyList()
        SmokeEnv.tearDown()
    }

    @Test
    fun bezneAlbum_polozkyNie() {
        app.config.showAll = false
        album(fixtures.dir.absolutePath) { activity ->
            assertFalse(item(activity, R.id.temporarily_show_excluded).isVisible)
            assertFalse(item(activity, R.id.stop_showing_excluded).isVisible)
        }
    }

    @Test
    fun zobrazitVsetko_hesloZastaviZapnutie() {
        app.config.showAll = true
        app.config.isExcludedPasswordProtectionOn = true
        album("") { activity ->
            val shown = item(activity, R.id.temporarily_show_excluded).isVisible
            assertTrue("položka chýba v režime Zobraziť všetko", shown)
            perform(activity, R.id.temporarily_show_excluded)
            assertTrue("bez dialógu hesla", ShadowDialog.getShownDialogs().any { it.isShowing })
            assertFalse("prepínač sa zapol bez hesla", app.config.temporarilyShowExcluded)
        }
    }

    @Test
    fun zobrazitVsetko_zapnutieVypnutieAOtocenie() {
        app.config.showAll = true
        val intent = android.content.Intent(app, MediaActivity::class.java).putExtra(DIRECTORY, "")
        ActivityScenario.launch<MediaActivity>(intent).use { scenario ->
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                SmokeEnv.dismissDialogs()
                perform(activity, R.id.temporarily_show_excluded)
                assertTrue("prepínač sa nezapol", app.config.temporarilyShowExcluded)
                assertTrue(item(activity, R.id.stop_showing_excluded).isVisible)
                assertFalse(item(activity, R.id.temporarily_show_excluded).isVisible)
            }
            // otočenie obrazovky príznak nevynuluje
            scenario.recreate()
            SmokeEnv.settle()
            assertTrue("otočenie vynulovalo prepínač", app.config.temporarilyShowExcluded)
            scenario.onActivity { activity ->
                perform(activity, R.id.stop_showing_excluded)
                assertFalse("vypnutie bez hesla nefunguje", app.config.temporarilyShowExcluded)
                perform(activity, R.id.temporarily_show_excluded)
                assertTrue(app.config.temporarilyShowExcluded)
                activity.finish()
            }
            SmokeEnv.settle()
        }
        // album v režime Zobraziť všetko je koreň úlohy – po zatvorení sa prepínač vynuluje
        assertFalse("po zatvorení albumu prepínač ostal zapnutý", app.config.temporarilyShowExcluded)
        SmokeEnv.assertNoBackgroundCrash("album, dočasne vylúčené")
    }

    @Test
    fun zamknutyAVylucenyPriecinok_saAniPoZapnutiNeprehlada() {
        val excluded = folderWithPhoto("Vylucene")
        val locked = folderWithPhoto("Tajne")
        app.config.addExcludedFolder(excluded.absolutePath)
        app.config.addExcludedFolder(locked.absolutePath)
        app.config.addFolderProtection(locked.absolutePath, "hash", PROTECTION_PIN)
        FakeMediaStore.paths = listOf(File(excluded, "a.jpg").absolutePath, File(locked, "a.jpg").absolutePath)
        Robolectric.setupContentProvider(FakeMediaStore::class.java, MediaStore.AUTHORITY)
        app.config.showAll = true
        album("") { activity ->
            val before = shownPaths()
            println("DYM vylúčené pred zapnutím: $before")
            assertTrue("vylúčený priečinok je vidieť bez prepínača", before.none { it.startsWith(excluded.path) })
            perform(activity, R.id.temporarily_show_excluded)
            assertTrue(app.config.temporarilyShowExcluded)
            val after = shownPaths()
            println("DYM vylúčené po zapnutí: $after")
            // kontrola, že prostredie funguje: vylúčený (nezamknutý) priečinok sa po zapnutí ukáže
            val excludedShown = after.any { it.startsWith(excluded.path) }
            assertTrue("vylúčený priečinok sa ani po zapnutí neukázal: $after", excludedShown)
            assertTrue("zamknutý priečinok sa prehľadal: $after", after.none { it.startsWith(locked.path) })
        }
    }

    private fun folderWithPhoto(name: String): File = File(tmp.root, name).apply {
        mkdirs()
        fixtures.photo.copyTo(File(this, "a.jpg"))
    }

    private fun shownPaths(): List<String> = MediaActivity.mMedia.filterIsInstance<Medium>().map { it.path }

    private fun album(path: String, block: (MediaActivity) -> Unit) {
        val intent = android.content.Intent(app, MediaActivity::class.java).putExtra(DIRECTORY, path)
        ActivityScenario.launch<MediaActivity>(intent).use { scenario ->
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                SmokeEnv.dismissDialogs()
                block(activity)
                SmokeEnv.dismissDialogs()
            }
        }
        SmokeEnv.assertNoBackgroundCrash("album, dočasne vylúčené")
    }

    private fun menu(activity: MediaActivity) =
        activity.findViewById<MySearchMenu>(R.id.media_menu).requireToolbar().menu

    private fun item(activity: MediaActivity, id: Int) = menu(activity).findItem(id)

    private fun perform(activity: MediaActivity, id: Int) {
        val handled = menu(activity).performIdentifierAction(id, 0)
        assertTrue("${app.resources.getResourceEntryName(id)} nemá obsluhu", handled)
        SmokeEnv.settle()
    }

    /** MediaStore pre Robolectric: na každý dopyt vráti zadané cesty (stĺpce podľa projekcie). */
    class FakeMediaStore : ContentProvider() {
        override fun onCreate(): Boolean = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor {
            val columns = projection?.toList()?.toTypedArray() ?: arrayOf(MediaStore.MediaColumns.DATA)
            return MatrixCursor(columns).apply {
                paths.forEach { path -> addRow(columns.map { column -> value(column, path) }) }
            }
        }

        private fun value(column: String, path: String): Any = when (column) {
            MediaStore.MediaColumns.DATA -> path
            MediaStore.MediaColumns.DISPLAY_NAME -> path.substringAfterLast('/')
            else -> 0L
        }

        override fun getType(uri: Uri): String? = null

        override fun insert(uri: Uri, values: ContentValues?): Uri? = null

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = 0

        companion object {
            @Volatile
            var paths: List<String> = emptyList()
        }
    }
}
