package org.fossify.gallery.ui

import android.content.Context
import org.fossify.commons.extensions.recycleBinPath
import org.fossify.gallery.activities.main.CollectionsRow
import org.fossify.gallery.extensions.directoryDB
import org.fossify.gallery.extensions.mediaDB
import org.fossify.gallery.helpers.LOCATION_INTERNAL
import org.fossify.gallery.helpers.RECYCLE_BIN
import org.fossify.gallery.helpers.TYPE_IMAGES
import org.fossify.gallery.models.Directory
import org.fossify.gallery.models.Medium
import java.io.File

/**
 * Dáta pre riadok Zbierky (E1a krok 2): priečinky, ktoré načítanie Priečinkov v Robolectricu naozaj nájde. MediaStore
 * je v teste prázdny, preto sa priečinok zapíše do zoznamu priečinkov (directoryDB) a fotka leží na disku – beh
 * `gotDirectories` priečinok overí na disku a ponechá. Room nepovolí dopyt na hlavnom vlákne (testovacie vlákno je
 * v Robolectricu hlavné), preto sa zapisuje z vlákna na pozadí.
 */
object CollectionsFixtures {

    /** Priečinok Sféry (`Pictures/Sfera`) s jednou guľovou fotkou. */
    fun sphereFolder(context: Context, photo: File): File = folder(context, File(CollectionsRow.spherePath()), photo)

    /** Priečinok [dir] s kópiou fotky [photo], zapísaný v zozname priečinkov. */
    fun folder(context: Context, dir: File, photo: File): File {
        dir.mkdirs()
        val file = photo.copyTo(File(dir, photo.name), overwrite = true)
        val directory = Directory(
            null, dir.path, file.path, dir.name, 1, file.lastModified(), file.lastModified(), file.length(),
            LOCATION_INTERNAL, TYPE_IMAGES, "",
        )
        onBackground { context.directoryDB.insert(directory) }
        return dir
    }

    /** Jedna fotka v Koši (zmazaná práve teraz, súbor v priečinku Koša). */
    fun recycleBinItem(context: Context, photo: File) {
        val original = photo.absolutePath
        val inBin = File(context.recycleBinPath, original.removePrefix("/"))
        inBin.parentFile?.mkdirs()
        photo.copyTo(inBin, overwrite = true)
        val now = System.currentTimeMillis()
        val medium = Medium(
            null, photo.name, "$RECYCLE_BIN$original", photo.parent.orEmpty(), now, now, photo.length(),
            TYPE_IMAGES, 0, false, now, 0L,
        )
        onBackground { context.mediaDB.insert(medium) }
    }

    private fun onBackground(block: () -> Unit) {
        var error: Throwable? = null
        val thread = Thread { error = runCatching(block).exceptionOrNull() }
        thread.start()
        thread.join()
        error?.let { throw it }
    }
}
