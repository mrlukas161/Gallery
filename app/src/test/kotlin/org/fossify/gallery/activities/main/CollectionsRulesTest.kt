package org.fossify.gallery.activities.main

import org.fossify.commons.helpers.FAVORITES
import org.fossify.gallery.activities.main.CollectionsRules.Chip
import org.fossify.gallery.activities.main.CollectionsRules.Folder
import org.fossify.gallery.helpers.RECYCLE_BIN
import org.fossify.gallery.helpers.VisibilityRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// riadok Zbierky (e1a-2 bod 1, D2, D3, A25): ktoré čipy ukázať a kedy je riadok vidno – všetky kombinácie
class CollectionsRulesTest {

    private val root = "/storage/emulated/0"
    private val pictures = "$root/Pictures"
    private val sphere = "$pictures/Sfera"
    private val camera = Folder("$root/DCIM/Camera", 120)

    private fun rules(vararg locked: String) = VisibilityRules(
        lockedFolders = locked.toList(),
        excludedFolders = emptyList(),
        includedFolders = emptyList(),
        showHidden = false,
    )

    private fun loaded(vararg folders: Folder, locked: VisibilityRules = rules()) =
        CollectionsRules.loaded(folders.toList(), sphere, locked::isLocked)

    @Test
    fun predPrvymNacitanimLenDokumentyASpecialneFotky() {
        listOf(true, false).forEach { bin ->
            assertEquals(listOf(Chip.DOCS, Chip.SPECIAL), CollectionsRules.chips(null, bin))
        }
    }

    @Test
    fun oblubeneAKosVMriezkeNemajuCip() {
        val state = loaded(Folder(FAVORITES, 3), Folder(RECYCLE_BIN, 2), camera)
        assertEquals(listOf(Chip.DOCS, Chip.SPECIAL), CollectionsRules.chips(state, useRecycleBin = true))
    }

    @Test
    fun oblubeneAKosMimoMriezkyMajuCipAjPrazdne() {
        // 0 obľúbených a prázdny Kôš: virtuálne priečinky v zozname nie sú → čip
        val state = loaded(camera)
        assertEquals(
            listOf(Chip.FAVORITES, Chip.DOCS, Chip.SPECIAL, Chip.RECYCLE_BIN),
            CollectionsRules.chips(state, useRecycleBin = true),
        )
    }

    @Test
    fun kombinacieOblubenychAKosa() {
        for (favorites in listOf(true, false)) {
            for (bin in listOf(true, false)) {
                for (useBin in listOf(true, false)) {
                    val folders = listOfNotNull(
                        camera, Folder(FAVORITES, 1).takeIf { favorites }, Folder(RECYCLE_BIN, 1).takeIf { bin },
                    )
                    val chips = CollectionsRules.chips(loaded(*folders.toTypedArray()), useBin)
                    val case = "obľúbené v mriežke=$favorites, kôš v mriežke=$bin, kôš zapnutý=$useBin"
                    assertEquals(case, !favorites, Chip.FAVORITES in chips)
                    assertEquals(case, useBin && !bin, Chip.RECYCLE_BIN in chips)
                    assertTrue(case, chips.containsAll(listOf(Chip.DOCS, Chip.SPECIAL)))
                    assertEquals(case, chips.sortedBy { it.ordinal }, chips)
                }
            }
        }
    }

    @Test
    fun vypnutyKosNemaCip() {
        assertFalse(Chip.RECYCLE_BIN in CollectionsRules.chips(loaded(camera), useRecycleBin = false))
    }

    @Test
    fun sferaVZozname() {
        val state = loaded(camera, Folder(sphere, 4))
        assertEquals(Folder(sphere, 4), state.sphere)
        assertEquals(
            listOf(Chip.FAVORITES, Chip.DOCS, Chip.SPECIAL, Chip.SPHERES, Chip.RECYCLE_BIN),
            CollectionsRules.chips(state, useRecycleBin = true),
        )
    }

    @Test
    fun sferaChyba() {
        val state = loaded(camera, Folder("$pictures/Sfera2", 1), Folder(pictures, 1))
        assertNull(state.sphere)
        assertFalse(Chip.SPHERES in CollectionsRules.chips(state, useRecycleBin = true))
    }

    @Test
    fun sferaInakymiPismenamiAJeVZozname() {
        assertEquals(2, loaded(Folder("$pictures/sfera/", 2)).sphere?.mediaCount)
    }

    @Test
    fun zamknutaSferaNemaCip() {
        val state = loaded(camera, Folder(sphere, 4), locked = rules(sphere))
        assertNull(state.sphere)
        assertFalse(Chip.SPHERES in CollectionsRules.chips(state, useRecycleBin = true))
    }

    @Test
    fun zamknutyPredokPicturesSkryjeSferu() {
        assertNull(loaded(camera, Folder(sphere, 4), locked = rules(pictures)).sphere)
    }

    @Test
    fun zamknutyInyPriecinokSferuNeskryje() {
        assertEquals(4, loaded(camera, Folder(sphere, 4), locked = rules(camera.path)).sphere?.mediaCount)
    }

    // Visibility.isLocked berie cestu súboru: s cestou priečinka by zámok samotného priečinka neodhalil
    @Test
    fun zamokPriecinkaSaPytaNaSuborVnutri() {
        val locked = rules(sphere)
        assertFalse("predpoklad: cesta priečinka preverí len rodiča", locked.isLocked(sphere))
        assertTrue(CollectionsRules.isFolderLocked(locked::isLocked, sphere))
        assertTrue(CollectionsRules.isFolderLocked(rules(pictures)::isLocked, sphere))
        assertFalse(CollectionsRules.isFolderLocked(rules()::isLocked, sphere))
    }

    // pri zapnutom „Zoskupiť priame podpriečinky" je Sfera vnorená pod Pictures; plochý zoznam ju má aj tak
    @Test
    fun zoskupovanieAVnorenaSferaMaCip() {
        val state = loaded(Folder(pictures, 10), Folder(sphere, 2), Folder("$pictures/Screenshots", 5))
        assertTrue(Chip.SPHERES in CollectionsRules.chips(state, useRecycleBin = false))
        assertTrue(CollectionsRules.rowVisible(false, false, groupDirectSubfolders = true, currentPathPrefix = ""))
    }

    @Test
    fun riadokJeVidnoLenMimoVyberuFiltraAPodpriecinka() {
        val flags = listOf(true, false)
        val cases = flags.flatMap { pick -> flags.map { filter -> pick to filter } }
            .flatMap { (pick, filter) -> flags.map { group -> Triple(pick, filter, group) } }
        for ((pick, filter, group) in cases) {
            for (prefix in listOf("", pictures)) {
                val nested = group && prefix.isNotEmpty()
                assertEquals(
                    "výber=$pick filter=$filter zoskupenie=$group prefix=$prefix",
                    !pick && !filter && !nested,
                    CollectionsRules.rowVisible(pick, filter, group, prefix),
                )
            }
        }
    }

    @Test
    fun vyberPreInuAppkuSkryjeRiadok() {
        assertFalse(CollectionsRules.rowVisible(pickMode = true, false, false, ""))
    }

    @Test
    fun otvorenyFilterSkryjeRiadok() {
        assertFalse(CollectionsRules.rowVisible(false, filterOpen = true, false, ""))
    }

    @Test
    fun podpriecinokSkryjeRiadokAleNajvyssiaUrovenNie() {
        assertFalse(CollectionsRules.rowVisible(false, false, groupDirectSubfolders = true, pictures))
        assertTrue(CollectionsRules.rowVisible(false, false, groupDirectSubfolders = true, ""))
        // prefix bez zoskupovania nič neznamená (rovnaká podmienka ako pri Späť)
        assertTrue(CollectionsRules.rowVisible(false, false, groupDirectSubfolders = false, pictures))
    }
}
