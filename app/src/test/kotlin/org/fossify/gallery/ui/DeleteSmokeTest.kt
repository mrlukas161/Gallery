package org.fossify.gallery.ui

import android.app.Application
import android.app.Dialog
import android.content.DialogInterface
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.fossify.commons.extensions.recycleBinPath
import org.fossify.gallery.R
import org.fossify.gallery.activities.MainActivity
import org.fossify.gallery.activities.MediaActivity
import org.fossify.gallery.activities.ViewPagerActivity
import org.fossify.gallery.adapters.DirectoryAdapter
import org.fossify.gallery.adapters.MediaAdapter
import org.fossify.gallery.extensions.config
import org.fossify.gallery.extensions.mediaDB
import org.fossify.gallery.helpers.DIRECTORY
import org.fossify.gallery.helpers.PATH
import org.fossify.gallery.helpers.RECYCLE_BIN
import org.fossify.gallery.helpers.SMART_ALBUM_VIDEOS
import org.fossify.gallery.helpers.TYPE_IMAGES
import org.fossify.gallery.helpers.TYPE_VIDEOS
import org.fossify.gallery.models.Directory
import org.fossify.gallery.models.Medium
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowToast
import java.io.File

// Mazanie (OD-12): „Zmazať" v albume, v prehliadači a pri priečinku vždy ukáže jedno potvrdenie a pred potvrdením
// sa nič nezmaže – aj so starým nastavením „Stále preskočiť potvrdenie vymazania súborov". N1: Kôš vybraný spolu
// s bežným priečinkom sa po potvrdení nevysype. Automatický album sa nikdy nemaže a nepýta sa ani potvrdenie, ani
// heslo. Vo výstupe sú riadky „DYM mazanie …".
@RunWith(RobolectricTestRunner::class)
class DeleteSmokeTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var app: Application
    private lateinit var fixtures: SmokeFixtures

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        SmokeEnv.setUp(app)
        fixtures = SmokeFixtures(tmp.root)
        app.config.useRecycleBin = true
    }

    @After
    fun tearDown() {
        app.config.skipDeleteConfirmation = false
        app.config.isDeletePasswordProtectionOn = false
        SmokeEnv.tearDown()
    }

    @Test
    fun album_zmazatVzdyUkazePotvrdenie() {
        for (skip in listOf(false, true)) {
            app.config.skipDeleteConfirmation = skip
            val intent = Intent(app, MediaActivity::class.java).putExtra(DIRECTORY, fixtures.dir.absolutePath)
            ActivityScenario.launch<MediaActivity>(intent).use { scenario ->
                SmokeEnv.settle()
                scenario.onActivity { activity ->
                    SmokeEnv.dismissDialogs()
                    val grid = activity.findViewById<RecyclerView>(R.id.media_grid)
                    val adapter = grid.adapter as MediaAdapter
                    val position = adapter.media.indexOfFirst { it is Medium }
                    assertTrue("album nemá fotky", position >= 0)
                    longPress(grid, position)
                    adapter.actionItemPressed(R.id.cab_delete)
                    SmokeEnv.settle()
                    assertConfirmation("album, Stále preskočiť = $skip", "Koša")
                }
            }
            assertNothingDeleted("album, Stále preskočiť = $skip")
        }
        SmokeEnv.assertNoBackgroundCrash("mazanie v albume")
    }

    @Test
    fun prehliadac_zmazatVzdyUkazePotvrdenie() {
        for (skip in listOf(false, true)) {
            app.config.skipDeleteConfirmation = skip
            val intent = Intent(app, ViewPagerActivity::class.java).putExtra(PATH, fixtures.photo.absolutePath)
            ActivityScenario.launch<ViewPagerActivity>(intent).use { scenario ->
                SmokeEnv.settle()
                scenario.onActivity { activity ->
                    SmokeEnv.dismissDialogs()
                    activity.findViewById<View>(R.id.bottom_delete).performClick()
                    SmokeEnv.settle()
                    assertConfirmation("prehliadač, Stále preskočiť = $skip", fixtures.photo.name)
                }
            }
            assertNothingDeleted("prehliadač, Stále preskočiť = $skip")
        }
        SmokeEnv.assertNoBackgroundCrash("mazanie v prehliadači")
    }

    @Test
    fun priecinok_zmazatVzdyUkazePotvrdenie() {
        app.config.addIncludedFolder(fixtures.dir.absolutePath)
        for (skip in listOf(false, true)) {
            app.config.skipDeleteConfirmation = skip
            onFolders { _, grid, adapter ->
                longPress(grid, positionOf(adapter, fixtures.dir.absolutePath))
                adapter.actionItemPressed(R.id.cab_delete)
                SmokeEnv.settle()
                assertConfirmation("priečinok, Stále preskočiť = $skip", "priamo v priečinku „${fixtures.dir.name}“")
            }
            assertNothingDeleted("priečinok, Stále preskočiť = $skip")
        }
        SmokeEnv.assertNoBackgroundCrash("mazanie priečinka")
    }

    // N1: Kôš s položkou a bežný priečinok vybrané spolu → „Zmazať" → potvrdiť → Kôš sa nevysypal
    @Test
    fun kosABeznyPriecinokSpolu_kosSaNevysype() {
        app.config.addIncludedFolder(fixtures.dir.absolutePath)
        val inBin = addRecycleBinItem()
        onFolders { _, grid, adapter ->
            longPress(grid, positionOf(adapter, fixtures.dir.absolutePath))
            click(grid, positionOf(adapter, RECYCLE_BIN))
            adapter.actionItemPressed(R.id.cab_delete)
            SmokeEnv.settle()
            val texts = assertConfirmation("Kôš + priečinok", "Kôš a Obľúbené sa pri hromadnom mazaní vynechajú.")
            assertTrue("potvrdenie nesmie sľubovať vysypanie: $texts", texts.none { it.contains("vysypať") })
            confirm()
            // kontrola ešte pri otvorenej aktivite: onDestroy zatvára databázu (GalleryDatabase.destroyInstance)
            val deleted = offMainThread { app.mediaDB.getDeletedMedia().map { it.path } }
            println("DYM mazanie N1: v Koši po mazaní ${deleted.size} položiek: $deleted")
            assertTrue("Kôš sa vysypal (položka $inBin zmizla): $deleted", inBin in deleted)
            assertTrue("kópia v Koši zmizla", File(app.recycleBinPath + inBin.removePrefix(RECYCLE_BIN)).exists())
            val photoInBin = deleted.any { it.endsWith("/${fixtures.photo.name}") }
            assertTrue("fotky priečinka nešli do Koša: $deleted", photoInBin)
        }
        SmokeEnv.assertNoBackgroundCrash("Kôš + priečinok")
    }

    // automatický album (dlaždica Videá; v mriežke sa ukáže, len keď ho appka pridá) nie je priečinok:
    // „Zmazať" nad ním samotným → žiadne potvrdenie ani heslo, len krátka hláška; nič sa nezmaže
    @Test
    fun automatickyAlbum_zmazatBezPotvrdeniaAjBezHesla() {
        app.config.addIncludedFolder(fixtures.dir.absolutePath)
        app.config.isDeletePasswordProtectionOn = true
        onFolders { _, grid, adapter ->
            val smart = Directory(
                null, SMART_ALBUM_VIDEOS, fixtures.photo.absolutePath, "Videá", 1, 0L, 0L, 0L, 0, TYPE_VIDEOS, "",
            )
            adapter.updateDirs(ArrayList(adapter.dirs + smart))
            SmokeEnv.settle()
            ShadowToast.reset()
            longPress(grid, positionOf(adapter, SMART_ALBUM_VIDEOS))
            adapter.actionItemPressed(R.id.cab_delete)
            SmokeEnv.settle()
            val shown = shownDialogs().map { texts(it) }
            val toast = ShadowToast.getTextOfLatestToast()?.toString()
            println("DYM mazanie automatický album: dialógy $shown, hláška „$toast“")
            assertEquals("automatický album nesmie ukázať potvrdenie ani heslo", emptyList<List<String>>(), shown)
            assertEquals(app.getString(R.string.e2a_delete_nothing_smart_albums), toast)
        }
        assertNothingDeleted("automatický album")
        SmokeEnv.assertNoBackgroundCrash("mazanie automatického albumu")
    }

    private fun onFolders(block: (MainActivity, RecyclerView, DirectoryAdapter) -> Unit) {
        // predvolená úvodná stránka sú Priečinky
        ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java)).use { scenario ->
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                SmokeEnv.dismissDialogs()
                val grid = activity.findViewById<RecyclerView>(R.id.directories_grid)
                val adapter = grid.adapter as? DirectoryAdapter ?: error("mriežka priečinkov nemá adaptér")
                println("DYM mazanie priečinky: " + adapter.dirs.joinToString { it.path })
                block(activity, grid, adapter)
            }
        }
    }

    private fun positionOf(adapter: DirectoryAdapter, path: String): Int =
        adapter.dirs.indexOfFirst { it.path == path }.also { assertTrue("$path nie je v mriežke", it >= 0) }

    private fun longPress(grid: RecyclerView, position: Int) {
        itemView(grid, position).performLongClick()
        SmokeEnv.settle()
    }

    private fun click(grid: RecyclerView, position: Int) {
        itemView(grid, position).performClick()
        SmokeEnv.settle()
    }

    private fun itemView(grid: RecyclerView, position: Int): View {
        grid.scrollToPosition(position)
        SmokeEnv.settle()
        return grid.findViewHolderForAdapterPosition(position)?.itemView
            ?: error("položka $position nie je vykreslená")
    }

    /** Práve jeden otvorený dialóg potvrdenia s očakávaným textom; vráti jeho texty. */
    private fun assertConfirmation(case: String, expected: String): List<String> {
        val dialogs = shownDialogs()
        assertEquals("$case: čakal som jedno potvrdenie, otvorené: ${dialogs.map { texts(it) }}", 1, dialogs.size)
        val texts = texts(dialogs.single())
        println("DYM mazanie $case: $texts")
        assertTrue("$case: potvrdenie bez „$expected“: $texts", texts.any { it.contains(expected) })
        return texts
    }

    private fun assertNothingDeleted(case: String) {
        SmokeEnv.dismissDialogs()
        SmokeEnv.settle()
        (fixtures.photos + fixtures.sphere).forEach {
            assertTrue("$case: ${it.name} sa zmazal bez potvrdenia", it.exists())
        }
    }

    private fun confirm() {
        val dialog = shownDialogs().last() as AlertDialog
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        SmokeEnv.settle()
    }

    private fun shownDialogs(): List<Dialog> = ShadowDialog.getShownDialogs().filter { it.isShowing }

    private fun texts(dialog: Dialog): List<String> = texts(dialog.window!!.decorView)

    private fun texts(view: View?): List<String> = when (view) {
        is TextView -> listOf(view.text.toString()).filter { it.isNotBlank() && view.isShown }
        is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }

    // položka v Koši: kópia súboru v priečinku Koša a riadok v databáze s časom zmazania
    // (v databáze cesta s predponou RECYCLE_BIN, na disku v recycleBinPath – ako movePathsInRecycleBin)
    private fun addRecycleBinItem(): String {
        val original = File(tmp.root, "Stare/stara.jpg").absolutePath
        val copy = File(app.recycleBinPath + original).apply { parentFile?.mkdirs() }
        fixtures.photo.copyTo(copy, overwrite = true)
        val dbPath = RECYCLE_BIN + original
        val medium = Medium(
            null, "stara.jpg", dbPath, dbPath.substringBeforeLast('/'), 0L, 0L, copy.length(), TYPE_IMAGES, 0,
            false, System.currentTimeMillis(), 0L,
        )
        offMainThread { app.mediaDB.insert(medium) }
        return dbPath
    }

    // Room nepustí databázu na hlavnom vlákne (test beží na ňom)
    private fun <T> offMainThread(block: () -> T): T {
        var result: Result<T>? = null
        Thread { result = runCatching(block) }.apply { start() }.join()
        return result!!.getOrThrow()
    }
}
