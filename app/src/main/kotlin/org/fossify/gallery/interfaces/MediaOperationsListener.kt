package org.fossify.gallery.interfaces

import org.fossify.commons.models.FileDirItem
import org.fossify.gallery.models.ThumbnailItem

interface MediaOperationsListener {
    fun refreshItems()

    fun tryDeleteFiles(fileDirItems: ArrayList<FileDirItem>, skipRecycleBin: Boolean)

    fun selectedPaths(paths: ArrayList<String>)

    fun updateMediaGridDecoration(media: ArrayList<ThumbnailItem>)

    /**
     * Zmazaním [paths] v albume nič neostane (vybrané sú všetky položky albumu skutočného priečinka) – vtedy
     * potvrdenie povie, že sa prázdny priečinok potom vymaže (A23). Hľadanie to nevie, preto predvolene false.
     */
    fun deletesWholeFolder(paths: Collection<String>): Boolean = false
}
