package org.fossify.gallery.ui

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Environment
import android.os.Looper
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import org.robolectric.Robolectric
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import java.util.Calendar
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO

/**
 * Naplnená knižnica pre snímky a pre kontrolu A39 (E1a krok 3, dodatok S3). V Robolectricu je MediaStore prázdny,
 * preto test zaregistruje vlastného poskytovateľa `media` ([FakeMediaStore]) s riadkami skutočných súborov na disku:
 * Fotky (PhotosGrid), Spomienky (Memories) aj Priečinky (MediaFetcher) tak čítajú tie isté dáta ako na telefóne.
 * Produkčný kód o tom nevie – mení sa len to, čo vráti `contentResolver.query`.
 *
 * [withMemory] = päť fotiek z toho istého dňa pred rokom (karta Spomienka „Pred rokom"); bez nej nemá žiadny deň
 * dosť fotiek na spomienku (najviac dve za deň, všetko za posledných menej ako 300 dní, bez polohy).
 */
class LibraryFixtures(private val withMemory: Boolean = true) {

    val folders: List<File> = listOf(
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), "Camera"),
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Screenshots"),
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "WhatsApp Images"),
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Výlet"),
    )

    /** Všetky položky knižnice (fotky aj video), od najnovšej. */
    val items: List<FakeMediaStore.Item> = build()

    val photoCount: Int get() = items.count { !it.video }

    /** Zaregistruje poskytovateľa `media` s položkami tejto knižnice (platí do konca testu). */
    fun install(): LibraryFixtures {
        FakeMediaStore.items = items
        Robolectric.setupContentProvider(FakeMediaStore::class.java, MediaStore.AUTHORITY)
        return this
    }

    private fun build(): List<FakeMediaStore.Item> {
        System.setProperty("java.awt.headless", "true")
        folders.forEach { it.mkdirs() }
        val now = System.currentTimeMillis()
        val out = ArrayList<FakeMediaStore.Item>()
        // dve fotky za deň, každých 11 dní dozadu: viac dní aj mesiacov, žiadny deň s 12 fotkami (Vydarený deň)
        for (i in 0 until PHOTOS) {
            val time = now - (i / 2) * DAYS_STEP * DAY_MS - (i % 2) * HOUR_MS
            val folder = folders[FOLDER_OF[i % FOLDER_OF.size]]
            out += photo(File(folder, "IMG_%03d.jpg".format(i + 1)), time, hue = i.toFloat() / PHOTOS)
        }
        if (withMemory) {
            // „Pred rokom": päť fotiek z dnešného dňa pred rokom (Memories: aspoň 4 v okne ±2 dni)
            val yearAgo = Calendar.getInstance().apply { add(Calendar.YEAR, -1) }.timeInMillis
            for (i in 0 until MEMORY_PHOTOS) {
                val file = File(folders.last(), "Vylet_rok_%d.jpg".format(i + 1))
                out += photo(file, yearAgo - i * HOUR_MS, hue = MEMORY_HUE + i * MEMORY_HUE_STEP)
            }
        }
        out += video(File(folders.first(), "VID_001.mp4"), now - VIDEO_DAYS * DAY_MS)
        return out.sortedByDescending { it.time }
    }

    private fun photo(file: File, time: Long, hue: Float): FakeMediaStore.Item {
        val img = BufferedImage(SIZE, SIZE * 3 / 4, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.color = Color.getHSBColor(hue, SATURATION, BRIGHTNESS)
        g.fillRect(0, 0, img.width, img.height)
        // tmavší pás, nech náhľady nie sú len jednofarebné plochy
        g.color = Color.getHSBColor(hue, SATURATION, BRIGHTNESS / 2)
        g.fillOval(img.width / 4, img.height / 4, img.width / 2, img.height / 2)
        g.dispose()
        check(ImageIO.write(img, "jpg", file)) { "ImageIO nevie zapísať JPEG" }
        file.setLastModified(time)
        return FakeMediaStore.Item(file.path, time, file.length(), video = false)
    }

    // obsah nie je skutočné MP4 – náhľad sa nevykreslí, ale položka je v knižnici ako video
    private fun video(file: File, time: Long): FakeMediaStore.Item {
        file.writeBytes(ByteArray(VIDEO_BYTES) { it.toByte() })
        file.setLastModified(time)
        return FakeMediaStore.Item(file.path, time, file.length(), video = true)
    }

    private companion object {
        const val PHOTOS = 48
        const val MEMORY_PHOTOS = 5
        const val DAYS_STEP = 11L
        const val VIDEO_DAYS = 3L
        const val DAY_MS = 24L * 3600 * 1000
        const val HOUR_MS = 3600L * 1000
        const val SIZE = 160
        const val SATURATION = 0.55f
        const val BRIGHTNESS = 0.9f
        const val MEMORY_HUE = 0.08f
        const val MEMORY_HUE_STEP = 0.02f
        const val VIDEO_BYTES = 2048

        // rozdelenie fotiek do priečinkov: najviac Camera, potom WhatsApp, Výlet a Screenshots
        val FOLDER_OF = listOf(0, 0, 2, 0, 3, 1, 0, 2)
    }
}

/**
 * Náhrada MediaStore v Robolectricu: na každý dopyt `content://media/…` vráti riadky [items] so stĺpcami, ktoré si
 * dopyt vypýtal (neznámy stĺpec = null). Výber (`selection`) ani zoradenie nerieši – appka si zoradí a odfiltruje
 * sama (PhotosGrid, Memories, MediaFetcher). `…/images/…` vráti len fotky, `…/video/…` len videá.
 * Kým je zatvorená [gate], dopyty z vlákien na pozadí čakajú – test tak vidí obrazovku PRED dobehnutím výpočtu.
 */
class FakeMediaStore : ContentProvider() {

    data class Item(val path: String, val time: Long, val size: Long, val video: Boolean)

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor {
        gate?.let { if (Looper.myLooper() != Looper.getMainLooper()) it.await(GATE_TIMEOUT_S, TimeUnit.SECONDS) }
        val columns = projection ?: ALL_COLUMNS
        val cursor = MatrixCursor(columns)
        val segments = uri.pathSegments
        val rows = items.withIndex().filter { (_, item) ->
            when {
                "images" in segments -> !item.video
                "video" in segments -> item.video
                else -> true
            }
        }
        rows.forEach { (index, item) -> cursor.addRow(columns.map { value(it, index, item) }.toTypedArray()) }
        return cursor
    }

    private fun value(column: String, index: Int, item: Item): Any? = COLUMNS[column]?.invoke(index, item)

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        0

    companion object {
        @Volatile
        var items: List<Item> = emptyList()

        /** Zatvorená brána (CountDownLatch(1)) podrží dopyty z pozadia; test ju vždy otvorí (countDown) a zruší. */
        @Volatile
        var gate: CountDownLatch? = null

        private const val GATE_TIMEOUT_S = 30L

        private const val MILLIS_PER_SECOND = 1000L
        private const val VIDEO_DURATION_MS = 4000L
        // stĺpec → hodnota pre položku (index v knižnici = _ID - 1); neznámy stĺpec = null
        private val COLUMNS: Map<String, (Int, Item) -> Any?> = mapOf(
            MediaStore.MediaColumns._ID to { index, _ -> index + 1L },
            MediaStore.MediaColumns.DATA to { _, item -> item.path },
            MediaStore.MediaColumns.DISPLAY_NAME to { _, item -> File(item.path).name },
            MediaStore.MediaColumns.SIZE to { _, item -> item.size },
            MediaStore.MediaColumns.DATE_TAKEN to { _, item -> item.time },
            MediaStore.MediaColumns.DATE_MODIFIED to { _, item -> item.time / MILLIS_PER_SECOND },
            MediaStore.MediaColumns.DATE_ADDED to { _, item -> item.time / MILLIS_PER_SECOND },
            MediaStore.MediaColumns.MIME_TYPE to { _, item -> if (item.video) "video/mp4" else "image/jpeg" },
            FileColumns.MEDIA_TYPE to { _, item ->
                if (item.video) FileColumns.MEDIA_TYPE_VIDEO else FileColumns.MEDIA_TYPE_IMAGE
            },
            MediaStore.MediaColumns.DURATION to { _, item -> if (item.video) VIDEO_DURATION_MS else null },
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME to { _, item -> File(item.path).parentFile?.name },
        )
        private val ALL_COLUMNS = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_TAKEN,
            MediaStore.MediaColumns.DATE_MODIFIED,
            FileColumns.MEDIA_TYPE,
        )
    }
}
