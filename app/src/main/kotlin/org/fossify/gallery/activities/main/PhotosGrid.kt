package org.fossify.gallery.activities.main

import android.content.Context
import android.database.Cursor
import android.provider.MediaStore
import android.provider.MediaStore.Images
import androidx.recyclerview.widget.GridLayoutManager
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.gallery.activities.SimpleActivity
import org.fossify.gallery.databinding.PageRecentBinding
import org.fossify.gallery.helpers.GridZoom
import org.fossify.gallery.helpers.RecentPaths
import org.fossify.gallery.helpers.Visibility

/**
 * Mriežka karty Fotky (presunuté z MainActivity, stránka Posledné): stĺpce z prefs so štipnutím a dopyt na
 * najnovšie fotky a videá celej knižnice cez spoločný filter viditeľnosti.
 */
object PhotosGrid {
    const val COLUMNS_PREF = "recent_columns"

    // app:spanCount=3 v page_recent.xml ostáva ako poistka proti pádu fast-scrollera pri štarte
    private const val DEFAULT_COLUMNS = 3

    private const val MILLIS_PER_SECOND = 1000L

    // mriežka Fotiek: počet stĺpcov z prefs + pinch-zoom (rovnaký vzor ako mriežky osôb)
    fun setup(activity: SimpleActivity, page: PageRecentBinding) {
        val prefs = activity.getSharedPreferences(MainTab.PREFS, Context.MODE_PRIVATE)
        val columns = prefs.getInt(COLUMNS_PREF, DEFAULT_COLUMNS).coerceIn(GridZoom.MIN, GridZoom.MAX)
        val grid = page.recentGrid
        val lm = grid.layoutManager as? GridLayoutManager
            ?: GridLayoutManager(activity, columns).also { grid.layoutManager = it }
        lm.spanCount = columns
        GridZoom.setup(grid, lm, prefs, COLUMNS_PREF)
        page.recentFastscroller.updateColors(activity.getProperPrimaryColor())
    }

    /**
     * Najnovšie fotky A VIDEÁ naprieč celou knižnicou, zoradené podľa dátumu nasnímania (inak dátumu zmeny).
     * Zamknuté (aj podpriečinky), vylúčené a skryté sa nesmú objaviť (spoločný filter viditeľnosti).
     * Beží na pozadí.
     */
    fun query(context: Context): ArrayList<String> {
        val rows = readRows(context)
        rows.sortByDescending { it.second }
        val visibility = Visibility(context)
        return RecentPaths.visible(rows.map { it.first }, visibility::isVisible)
    }

    // MediaStore dopyt — fotky aj videá; zoradenie rátame v Kotline
    // (COALESCE v sort order MediaStore nemusí zvládnuť)
    private fun readRows(context: Context): ArrayList<Pair<String, Long>> {
        val rows = ArrayList<Pair<String, Long>>()
        try {
            context.contentResolver.query(
                MediaStore.Files.getContentUri("external"),
                arrayOf(
                    MediaStore.Files.FileColumns.DATA,
                    MediaStore.Files.FileColumns.MEDIA_TYPE,
                    Images.Media.DATE_TAKEN,
                    MediaStore.Files.FileColumns.DATE_MODIFIED,
                ),
                "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (?, ?)",
                arrayOf(
                    MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
                    MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString(),
                ),
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC",
            )?.use { readCursor(it, rows) }
        } catch (ignored: Throwable) {
        }
        return rows
    }

    private fun readCursor(c: Cursor, rows: ArrayList<Pair<String, Long>>) {
        val dataCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA)
        val takenCol = c.getColumnIndexOrThrow(Images.Media.DATE_TAKEN)
        val modifiedCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
        while (c.moveToNext()) {
            val path = c.getString(dataCol) ?: continue
            val taken = c.getLong(takenCol)
            val modified = c.getLong(modifiedCol) * MILLIS_PER_SECOND
            rows.add(path to if (taken > 0) taken else modified)
        }
    }
}
