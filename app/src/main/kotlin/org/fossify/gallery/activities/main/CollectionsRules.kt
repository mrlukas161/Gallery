package org.fossify.gallery.activities.main

import org.fossify.commons.helpers.FAVORITES
import org.fossify.gallery.helpers.RECYCLE_BIN
import java.io.File

/**
 * Riadok Zbierky na karte Priečinky (E1a krok 2, D2, D3, A25) – čistá logika bez Androidu (unit testy):
 * ktoré čipy ukázať a kedy je riadok vidno. Poradie čipov: Obľúbené · Dokumenty · Špeciálne fotky · Sféry · Kôš.
 *
 * Obľúbené a Kôš majú vždy práve jedno miesto: priečinok v mriežke ALEBO čip, nikdy oboje. Sféry sú výnimka –
 * skratka na priečinok `Pictures/Sfera`, ktorý v mriežke ostáva. Dokumenty a Špeciálne fotky sú vždy (bez čísla,
 * A16, A31).
 */
object CollectionsRules {

    enum class Chip { FAVORITES, DOCS, SPECIAL, SPHERES, RECYCLE_BIN }

    /** Priečinok z plochého zoznamu Priečinkov (pred zoskupením podpriečinkov). */
    data class Folder(val path: String, val mediaCount: Int)

    /**
     * Čo o zbierkach povedal jeden DOKONČENÝ beh načítania priečinkov. [sphere] = priečinok Sféry, keď je
     * v zozname a nie je zamknutý on ani jeho predok; inak null (čip Sféry sa neukáže).
     */
    data class Loaded(
        val favoritesInGrid: Boolean,
        val recycleBinInGrid: Boolean,
        val sphere: Folder?,
    )

    /**
     * Stav zbierok z plochého zoznamu [folders] na konci behu (aj s virtuálnymi Obľúbenými a Košom – tie mriežka
     * ukazuje vždy na najvyššej úrovni). Zámok sa zisťuje len pre priečinok Sféry, keď v zozname je.
     */
    fun loaded(folders: List<Folder>, spherePath: String, isFileLocked: (String) -> Boolean): Loaded {
        val sphere = folders.firstOrNull { samePath(it.path, spherePath) }
            ?.takeIf { !isFolderLocked(isFileLocked, it.path) }
        return Loaded(
            favoritesInGrid = folders.any { it.path == FAVORITES },
            recycleBinInGrid = folders.any { it.path == RECYCLE_BIN },
            sphere = sphere,
        )
    }

    /**
     * Zámok priečinka cez spoločný filter viditeľnosti. `Visibility.isLocked` (a `VisibilityRules.isLocked`) berie
     * cestu SÚBORU a preverí jeho rodiča a predkov – s cestou priečinka by preveril len rodiča, nie priečinok samotný
     * (a `config.isFolderProtected` vidí len presnú zhodu, nie zamknutého predka). Preto sa pýta na súbor vnútri
     * priečinka; na disk sa nesiaha. Android strana ju volá mimo hlavného vlákna (Visibility číta nastavenia).
     */
    fun isFolderLocked(isFileLocked: (String) -> Boolean, folder: String): Boolean =
        isFileLocked(File(folder, "x").path)

    /**
     * Čipy v poradí riadku. [loaded] = null: zoznam ešte nedobehol – vidno len Dokumenty a Špeciálne fotky
     * (čipy závislé od zoznamu by inak pri každom načítaní blikli). Kôš len pri zapnutom Koši.
     */
    fun chips(loaded: Loaded?, useRecycleBin: Boolean): List<Chip> = buildList {
        if (loaded != null && !loaded.favoritesInGrid) add(Chip.FAVORITES)
        add(Chip.DOCS)
        add(Chip.SPECIAL)
        if (loaded?.sphere != null) add(Chip.SPHERES)
        if (loaded != null && useRecycleBin && !loaded.recycleBinInGrid) add(Chip.RECYCLE_BIN)
    }

    /**
     * Celý riadok je skrytý pri výbere pre inú appku, pri otvorenom poli, ktoré naozaj filtruje priečinky
     * ([filterOpen]; keď ťuk na pole len otvára Hľadanie, riadok ostáva), a vo vnútri podpriečinka – rovnaká
     * podmienka ako pri Späť (zoznam otvorených podpriečinkov obsahuje vždy aspoň koreň, vnorenie neznamená).
     */
    fun rowVisible(
        pickMode: Boolean,
        filterOpen: Boolean,
        groupDirectSubfolders: Boolean,
        currentPathPrefix: String,
    ): Boolean = !pickMode && !filterOpen && !(groupDirectSubfolders && currentPathPrefix.isNotEmpty())

    // úložisko v Androide veľkosť písmen nerozlišuje
    private fun samePath(a: String, b: String) = a.trimEnd('/').equals(b.trimEnd('/'), ignoreCase = true)
}
