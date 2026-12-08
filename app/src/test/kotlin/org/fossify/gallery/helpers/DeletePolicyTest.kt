package org.fossify.gallery.helpers

import org.fossify.gallery.helpers.DeletePolicy.Action
import org.fossify.gallery.helpers.DeletePolicy.FileScreen
import org.fossify.gallery.helpers.DeletePolicy.Fill
import org.fossify.gallery.helpers.DeletePolicy.Folder
import org.fossify.gallery.helpers.DeletePolicy.Sentence
import org.fossify.gallery.helpers.DeletePolicy.Text
import org.fossify.gallery.helpers.DeletePolicy.Virtual
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeletePolicyTest {

    private val bin = Folder("recycle_bin", virtual = Virtual.RECYCLE_BIN)
    private val favorites = Folder("favorites", virtual = Virtual.FAVORITES)
    private val videos = Folder(SMART_ALBUM_VIDEOS, virtual = Virtual.SMART_ALBUM)
    private val gifs = Folder(SMART_ALBUM_GIFS, virtual = Virtual.SMART_ALBUM)
    private val leto = Folder("/s/Leto")
    private val zima = Folder("/s/Zima")
    private val locked = Folder("/s/Tajne", locked = true)
    private val locked2 = Folder("/s/Tajne2", locked = true)

    // ---------- súbory ----------

    @Test
    fun files_everyScreenAndBinState() {
        // (Kôš zapnutý, položky v Koši) → akcia a hlavná veta – rovnaké na všetkých obrazovkách so súbormi
        val table = listOf(
            Triple(true, false, Action.TO_BIN to Text.FILES_TO_BIN),
            Triple(false, false, Action.PERMANENT to Text.FILES_PERMANENT_BIN_OFF),
            Triple(true, true, Action.PERMANENT to Text.FILES_PERMANENT_IN_BIN),
            Triple(false, true, Action.PERMANENT to Text.FILES_PERMANENT_IN_BIN),
        )
        for (screen in FileScreen.entries) for (count in listOf(1, 5)) for ((useBin, inBin, expected) in table) {
            val d = DeletePolicy.forFiles(screen, count, useBin, inBin)
            val case = "$screen, $count, Kôš=$useBin, v Koši=$inBin"
            assertEquals(case, expected.first, d.action)
            assertEquals(case, listOf(Sentence(expected.second, Fill.ITEMS)), d.sentences)
            assertEquals(case, expected.first == Action.PERMANENT, d.skipRecycleBin)
            assertTrue(case, d.skippedVirtual.isEmpty() && d.folderPaths.isEmpty())
        }
    }

    @Test
    fun files_inFavoritesAlbum_areOrdinaryFiles() {
        // album Obľúbené (MediaActivity s cestou FAVORITES): skutočné súbory, nie zrušenie označení
        assertEquals(Action.TO_BIN, DeletePolicy.forFiles(FileScreen.ALBUM, 3, true, inRecycleBin = false).action)
        assertEquals(Action.PERMANENT, DeletePolicy.forFiles(FileScreen.ALBUM, 3, false, inRecycleBin = false).action)
    }

    @Test
    fun files_inRecycleBinAlbum_arePermanent() {
        for (useBin in listOf(true, false)) {
            val d = DeletePolicy.forFiles(FileScreen.ALBUM, 2, useBin, inRecycleBin = true)
            assertEquals(Action.PERMANENT, d.action)
            assertEquals(Text.FILES_PERMANENT_IN_BIN, d.sentences.first().text)
        }
    }

    @Test
    fun files_neverEmptyBinOrClearFavorites() {
        for (screen in FileScreen.entries) for (useBin in listOf(true, false)) for (inBin in listOf(true, false)) {
            val action = DeletePolicy.forFiles(screen, 1, useBin, inBin, true, true).action
            assertTrue("$screen $useBin $inBin", action == Action.TO_BIN || action == Action.PERMANENT)
        }
    }

    @Test
    fun files_emptyFolderSentence_onlyInAlbumAndViewer() {
        fun hasSentence(screen: FileScreen, deleteEmpty: Boolean, empties: Boolean, inBin: Boolean = false) =
            DeletePolicy.forFiles(screen, 2, true, inBin, deleteEmpty, empties).sentences
                .any { it.text == Text.EMPTY_FOLDER }

        assertTrue(hasSentence(FileScreen.ALBUM, deleteEmpty = true, empties = true))
        assertTrue(hasSentence(FileScreen.VIEWER, deleteEmpty = true, empties = true))
        // voľba vypnutá, alebo obrazovka nevie, že priečinok ostane prázdny
        assertFalse(hasSentence(FileScreen.ALBUM, deleteEmpty = false, empties = true))
        assertFalse(hasSentence(FileScreen.ALBUM, deleteEmpty = true, empties = false))
        assertFalse(hasSentence(FileScreen.VIEWER, deleteEmpty = true, empties = false))
        // Hľadanie a mriežka fotiek prázdny priečinok nemažú
        assertFalse(hasSentence(FileScreen.SEARCH, deleteEmpty = true, empties = true))
        assertFalse(hasSentence(FileScreen.PHOTO_GRID, deleteEmpty = true, empties = true))
        // v Koši nie je priečinok, ktorý by sa vymazal
        assertFalse(hasSentence(FileScreen.ALBUM, deleteEmpty = true, empties = true, inBin = true))
        // veta ide za hlavnou vetou
        val d = DeletePolicy.forFiles(FileScreen.VIEWER, 1, false, false, true, true)
        assertEquals(listOf(Text.FILES_PERMANENT_BIN_OFF, Text.EMPTY_FOLDER), d.sentences.map { it.text })
    }

    @Test
    fun files_nothingSelected() {
        assertEquals(Action.NOTHING, DeletePolicy.forFiles(FileScreen.ALBUM, 0, true, false).action)
    }

    // ---------- priečinky: Kôš / natrvalo len z počtu ----------

    @Test
    fun folderAction_fromCountOnly() {
        assertEquals(Action.TO_BIN, DeletePolicy.folderAction(1, useRecycleBin = true))
        assertEquals(Action.TO_BIN, DeletePolicy.folderAction(4, useRecycleBin = true))
        assertEquals(Action.PERMANENT, DeletePolicy.folderAction(1, useRecycleBin = false))
        assertEquals(Action.PERMANENT, DeletePolicy.folderAction(4, useRecycleBin = false))
        assertEquals(Action.NOTHING, DeletePolicy.folderAction(0, useRecycleBin = true))
        assertEquals(Action.NOTHING, DeletePolicy.folderAction(0, useRecycleBin = false))
    }

    @Test
    fun hasSubfolders_followsGridData() {
        // zoskupený priečinok s podpriečinkami, bez vlastných fotiek
        assertTrue(DeletePolicy.hasSubfolders(true, 1, containsMediaFilesDirectly = false))
        assertTrue(DeletePolicy.hasSubfolders(true, 3, containsMediaFilesDirectly = false))
        // vlastné fotky + podpriečinky
        assertTrue(DeletePolicy.hasSubfolders(true, 2, containsMediaFilesDirectly = true))
        // zoskupený priečinok s vlastnými fotkami bez podpriečinkov (počíta sa aj sám)
        assertFalse(DeletePolicy.hasSubfolders(true, 1, containsMediaFilesDirectly = true))
        assertFalse(DeletePolicy.hasSubfolders(true, 0, containsMediaFilesDirectly = true))
        // mimo zoskupovania sa veta nepíše
        assertFalse(DeletePolicy.hasSubfolders(false, 3, containsMediaFilesDirectly = false))
        assertFalse(DeletePolicy.hasSubfolders(false, 0, containsMediaFilesDirectly = true))
    }

    // ---------- priečinky: jeden vybraný ----------

    @Test
    fun singleVirtualFolders() {
        for (useBin in listOf(true, false)) for (deleteEmpty in listOf(true, false)) {
            val emptyBin = DeletePolicy.forFolders(listOf(bin), useBin, deleteEmpty)
            assertEquals(Action.EMPTY_BIN, emptyBin.action)
            assertEquals(listOf(Sentence(Text.EMPTY_BIN)), emptyBin.sentences)
            assertTrue(emptyBin.folderPaths.isEmpty())

            val clear = DeletePolicy.forFolders(listOf(favorites), useBin, deleteEmpty)
            assertEquals(Action.CLEAR_FAVORITES, clear.action)
            assertEquals(listOf(Sentence(Text.CLEAR_FAVORITES)), clear.sentences)
            assertTrue(clear.folderPaths.isEmpty())
        }
    }

    @Test
    fun singleRealFolder() {
        val toBin = DeletePolicy.forFolders(listOf(leto), useRecycleBin = true, deleteEmptyFolders = false)
        assertEquals(Action.TO_BIN, toBin.action)
        assertEquals(listOf("/s/Leto"), toBin.folderPaths)
        assertEquals(listOf(Sentence(Text.FOLDER_TO_BIN, Fill.FOLDER_NAME)), toBin.sentences)

        val permanent = DeletePolicy.forFolders(listOf(leto), useRecycleBin = false, deleteEmptyFolders = true)
        assertEquals(Action.PERMANENT, permanent.action)
        assertEquals(
            listOf(Sentence(Text.FOLDER_PERMANENT, Fill.FOLDER_NAME), Sentence(Text.EMPTY_FOLDER)),
            permanent.sentences,
        )
    }

    @Test
    fun singleLockedFolder_isDeletedAfterPin_withoutLockedSentence() {
        val d = DeletePolicy.forFolders(listOf(locked), useRecycleBin = true, deleteEmptyFolders = false)
        assertEquals(Action.TO_BIN, d.action)
        assertEquals(listOf("/s/Tajne"), d.folderPaths)
        assertEquals(0, d.skippedLocked)
        assertFalse(d.sentences.any { it.text == Text.LOCKED_SKIPPED })
    }

    @Test
    fun subfolderSentence_onlyWhenADeletedFolderHasSubfolders() {
        val grouped = Folder("/s/Cesty", hasSubfolders = true)
        assertTrue(texts(listOf(grouped)).contains(Text.SUBFOLDERS_STAY))
        assertTrue(texts(listOf(leto, grouped)).contains(Text.SUBFOLDERS_STAY))
        // zoskupený priečinok s vlastnými fotkami bez podpriečinkov
        val ownPhotos = Folder("/s/Vlastne", hasSubfolders = DeletePolicy.hasSubfolders(true, 1, true))
        assertFalse(texts(listOf(ownPhotos)).contains(Text.SUBFOLDERS_STAY))
        assertFalse(texts(listOf(leto, zima)).contains(Text.SUBFOLDERS_STAY))
        // zamknutý priečinok s podpriečinkami sa pri hromadnom mazaní vynechá – veta nepatrí
        val lockedGrouped = Folder("/s/TajneCesty", locked = true, hasSubfolders = true)
        assertFalse(texts(listOf(leto, zima, lockedGrouped)).contains(Text.SUBFOLDERS_STAY))
    }

    // ---------- priečinky: viac vybraných ----------

    @Test
    fun manyRealFolders_countAndSentences() {
        val d = DeletePolicy.forFolders(listOf(leto, zima), useRecycleBin = true, deleteEmptyFolders = true)
        assertEquals(Action.TO_BIN, d.action)
        assertEquals(listOf("/s/Leto", "/s/Zima"), d.folderPaths)
        assertEquals(listOf(Sentence(Text.FOLDERS_TO_BIN, Fill.COUNT, 2), Sentence(Text.EMPTY_FOLDERS)), d.sentences)

        val off = DeletePolicy.forFolders(listOf(leto, zima), useRecycleBin = false, deleteEmptyFolders = false)
        assertEquals(Action.PERMANENT, off.action)
        assertEquals(listOf(Sentence(Text.FOLDERS_PERMANENT, Fill.COUNT, 2)), off.sentences)
    }

    @Test
    fun lockedFolderAmongMany_isSkipped() {
        val d = DeletePolicy.forFolders(listOf(leto, locked, zima), useRecycleBin = true, deleteEmptyFolders = false)
        assertEquals(Action.TO_BIN, d.action)
        assertEquals(listOf("/s/Leto", "/s/Zima"), d.folderPaths)
        assertEquals(1, d.skippedLocked)
        assertEquals(
            listOf(Sentence(Text.FOLDERS_TO_BIN, Fill.COUNT, 2), Sentence(Text.LOCKED_SKIPPED)),
            d.sentences,
        )
        // N = počet SKUTOČNE mazaných: ostane jeden odomknutý → veta s menom priečinka
        val one = DeletePolicy.forFolders(listOf(leto, locked), useRecycleBin = true, deleteEmptyFolders = false)
        assertEquals(listOf("/s/Leto"), one.folderPaths)
        assertEquals(
            listOf(Sentence(Text.FOLDER_TO_BIN, Fill.FOLDER_NAME), Sentence(Text.LOCKED_SKIPPED)),
            one.sentences,
        )
    }

    @Test
    fun mixedSelection_neverEmptiesBinNorClearsFavorites() {
        val mixes = listOf(
            listOf(leto, bin), listOf(bin, leto), listOf(leto, favorites), listOf(bin, favorites),
            listOf(bin, favorites, leto, zima), listOf(bin, locked), listOf(favorites, locked, locked2),
            listOf(bin, leto, locked), listOf(bin, bin), listOf(favorites, leto, zima, locked),
        )
        for (mix in mixes) for (useBin in listOf(true, false)) for (deleteEmpty in listOf(true, false)) {
            val d = DeletePolicy.forFolders(mix, useBin, deleteEmpty)
            val case = mix.joinToString { it.path } + " Kôš=$useBin"
            assertNotEquals(case, Action.EMPTY_BIN, d.action)
            assertNotEquals(case, Action.CLEAR_FAVORITES, d.action)
            assertFalse(case, d.folderPaths.contains("recycle_bin") || d.folderPaths.contains("favorites"))
        }
    }

    @Test
    fun realPlusVirtual_deletesOnlyRealAndSaysSo() {
        val withBin = DeletePolicy.forFolders(listOf(bin, leto), useRecycleBin = true, deleteEmptyFolders = false)
        assertEquals(Action.TO_BIN, withBin.action)
        assertEquals(listOf("/s/Leto"), withBin.folderPaths)
        assertEquals(listOf(Virtual.RECYCLE_BIN), withBin.skippedVirtual)
        assertEquals(
            listOf(Sentence(Text.FOLDER_TO_BIN, Fill.FOLDER_NAME), Sentence(Text.VIRTUAL_SKIPPED)),
            withBin.sentences,
        )

        val withFavorites = DeletePolicy.forFolders(listOf(leto, favorites, zima), false, false)
        assertEquals(Action.PERMANENT, withFavorites.action)
        assertEquals(listOf(Virtual.FAVORITES), withFavorites.skippedVirtual)
        assertEquals(Text.VIRTUAL_SKIPPED, withFavorites.sentences.last().text)
    }

    @Test
    fun singleLockedRealWithVirtual_isNotSkipped() {
        // jediný skutočný priečinok (aj so Košom alebo Obľúbenými vo výbere): zmaže sa po PIN, veta o zamknutých nie je
        val d = DeletePolicy.forFolders(listOf(bin, locked), useRecycleBin = true, deleteEmptyFolders = false)
        assertEquals(Action.TO_BIN, d.action)
        assertEquals(listOf("/s/Tajne"), d.folderPaths)
        assertEquals(0, d.skippedLocked)
        assertEquals(
            listOf(Sentence(Text.FOLDER_TO_BIN, Fill.FOLDER_NAME), Sentence(Text.VIRTUAL_SKIPPED)),
            d.sentences,
        )
    }

    @Test
    fun nothingLeft_hasExactlyThreeMessages() {
        fun nothing(selection: List<Folder>): Text {
            val d = DeletePolicy.forFolders(selection, useRecycleBin = true, deleteEmptyFolders = true)
            assertEquals(Action.NOTHING, d.action)
            assertTrue(d.folderPaths.isEmpty())
            return d.sentences.single().text
        }
        // len Kôš a Obľúbené
        assertEquals(Text.NOTHING_VIRTUAL, nothing(listOf(bin, favorites)))
        // len zamknuté skutočné priečinky
        assertEquals(Text.NOTHING_LOCKED, nothing(listOf(locked, locked2)))
        // Kôš alebo Obľúbené + skutočné, všetky zamknuté (jedna veta pravidla aj pri len jednom virtuálnom)
        assertEquals(Text.NOTHING_VIRTUAL_AND_LOCKED, nothing(listOf(bin, favorites, locked, locked2)))
        assertEquals(Text.NOTHING_VIRTUAL_AND_LOCKED, nothing(listOf(bin, locked, locked2)))
        assertEquals(Text.NOTHING_VIRTUAL_AND_LOCKED, nothing(listOf(favorites, locked, locked2)))
        assertEquals(2, DeletePolicy.forFolders(listOf(locked, locked2), true, false).skippedLocked)
    }

    @Test
    fun planFolders_whatIsDeletedAndSkipped() {
        val plan = DeletePolicy.planFolders(listOf(bin, leto, locked, favorites, zima))
        assertEquals(null, plan.single)
        assertEquals(listOf("/s/Leto", "/s/Zima"), plan.paths)
        assertEquals(listOf(Virtual.RECYCLE_BIN, Virtual.FAVORITES), plan.skippedVirtual)
        assertEquals(1, plan.skippedLocked)

        assertEquals(Action.EMPTY_BIN, DeletePolicy.planFolders(listOf(bin)).single)
        assertEquals(Action.CLEAR_FAVORITES, DeletePolicy.planFolders(listOf(favorites)).single)
        assertEquals(listOf("/s/Tajne"), DeletePolicy.planFolders(listOf(locked)).paths)
    }

    // ---------- automatické albumy (Videá, GIFy, RAW): nie sú priečinky, nikdy sa nemažú ----------

    @Test
    fun smartAlbumAlone_isNothingWithOwnMessage() {
        for (selection in listOf(listOf(videos), listOf(videos, gifs))) {
            for (useBin in listOf(true, false)) {
                val d = DeletePolicy.forFolders(selection, useRecycleBin = useBin, deleteEmptyFolders = true)
                assertEquals("$selection", Action.NOTHING, d.action)
                assertTrue(d.folderPaths.isEmpty())
                assertEquals(listOf(Sentence(Text.NOTHING_SMART_ALBUMS)), d.sentences)
            }
        }
        // jediný automatický album nemá vlastnú akciu ako Kôš alebo Obľúbené
        val plan = DeletePolicy.planFolders(listOf(videos))
        assertEquals(null, plan.single)
        assertTrue(plan.paths.isEmpty())
    }

    @Test
    fun smartAlbumWithReal_deletesOnlyRealWithoutVirtualSentence() {
        val d = DeletePolicy.forFolders(listOf(videos, leto), useRecycleBin = true, deleteEmptyFolders = false)
        assertEquals(Action.TO_BIN, d.action)
        assertEquals(listOf("/s/Leto"), d.folderPaths)
        assertEquals(listOf(Sentence(Text.FOLDER_TO_BIN, Fill.FOLDER_NAME)), d.sentences)

        val many = DeletePolicy.forFolders(listOf(leto, gifs, zima), useRecycleBin = false, deleteEmptyFolders = false)
        assertEquals(Action.PERMANENT, many.action)
        assertEquals(listOf("/s/Leto", "/s/Zima"), many.folderPaths)
        assertFalse(many.sentences.any { it.text == Text.VIRTUAL_SKIPPED })
    }

    @Test
    fun smartAlbumWithBinOrFavorites_keepsTheirMessages() {
        assertEquals(listOf(Text.NOTHING_VIRTUAL), texts(listOf(videos, bin)))
        assertEquals(listOf(Text.NOTHING_VIRTUAL), texts(listOf(favorites, gifs)))
        assertEquals(listOf(Text.NOTHING_LOCKED), texts(listOf(videos, locked, locked2)))
        assertEquals(listOf(Text.NOTHING_VIRTUAL_AND_LOCKED), texts(listOf(videos, bin, locked, locked2)))
        // so skutočným priečinkom: veta o Koši a Obľúbených ostáva, automatický album sa nespomína
        assertEquals(listOf(Text.FOLDER_TO_BIN, Text.VIRTUAL_SKIPPED), texts(listOf(videos, bin, leto)))
    }

    @Test
    fun emptySelection_isNothingWithoutMessage() {
        val d = DeletePolicy.forFolders(emptyList(), useRecycleBin = true, deleteEmptyFolders = true)
        assertEquals(Action.NOTHING, d.action)
        assertTrue(d.sentences.isEmpty())
    }

    private fun texts(selection: List<Folder>) =
        DeletePolicy.forFolders(selection, useRecycleBin = true, deleteEmptyFolders = false).sentences.map { it.text }
}
