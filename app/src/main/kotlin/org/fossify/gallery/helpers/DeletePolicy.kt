package org.fossify.gallery.helpers

/**
 * Jedno rozhodovanie mazania pre celú appku (OD-12, A6, A23, nález N1) – čistá logika bez Androidu.
 *
 * Pravidlá:
 * - pri zapnutom Koši ide všetko do Koša; natrvalo sa maže len v Koši a pri vypnutom Koši;
 * - potvrdenie je VŽDY (aj po hesle na mazanie a aj pri starom nastavení „Stále preskočiť potvrdenie");
 * - „Vysypať Kôš" a „Zrušiť Obľúbené" vznikajú len pri mazaní JEDNÉHO vybraného virtuálneho priečinka
 *   na Priečinkoch; pri výbere viacerých priečinkov sa Kôš aj Obľúbené vynechajú, takže vysypanie Koša
 *   a presun fotiek do Koša sa v jednej akcii nikdy nestretnú (N1);
 * - automatický album (Videá, GIFy, RAW) nie je priečinok: nikdy sa nemaže a nikdy sa preň neukáže
 *   potvrdenie, ani keď je vybraný sám (vynechá sa ako Kôš a Obľúbené, ale bez zmienky vo vetách pre ne).
 *
 * Výsledok ([Decision]) nesie akciu a opis textu potvrdenia: zoznam viet ([Sentence]) – kľúč textu a čo
 * doň dosadiť. Texty k kľúčom priraďuje `dialogs/DeleteConfirmation`.
 */
object DeletePolicy {

    enum class Action { TO_BIN, PERMANENT, EMPTY_BIN, CLEAR_FAVORITES, NOTHING }

    /** Odkiaľ sa mažú súbory: album priečinka (aj Obľúbené a Kôš), prehliadač, Hľadanie, mriežka fotiek. */
    enum class FileScreen { ALBUM, VIEWER, SEARCH, PHOTO_GRID }

    /** Virtuálne dlaždice Priečinkov: Kôš, Obľúbené a automatický album (`Directory.isSmartAlbum()`). */
    enum class Virtual { RECYCLE_BIN, FAVORITES, SMART_ALBUM }

    /** Kľúče viet potvrdenia a krátkej hlášky pri [Action.NOTHING]. */
    enum class Text {
        FILES_TO_BIN, FILES_PERMANENT_IN_BIN, FILES_PERMANENT_BIN_OFF,
        FOLDER_TO_BIN, FOLDERS_TO_BIN, FOLDER_PERMANENT, FOLDERS_PERMANENT,
        LOCKED_SKIPPED, SUBFOLDERS_STAY, EMPTY_FOLDER, EMPTY_FOLDERS, VIRTUAL_SKIPPED,
        EMPTY_BIN, CLEAR_FAVORITES,
        NOTHING_VIRTUAL, NOTHING_LOCKED, NOTHING_VIRTUAL_AND_LOCKED, NOTHING_SMART_ALBUMS,
    }

    /**
     * Čo sa do vety dosadí: nič; opis vybraných súborov („meno" (veľkosť) alebo „N položiek (veľkosť)" – skladá
     * ho obrazovka ako doteraz); meno jediného mazaného priečinka ([Decision.folderPaths]); počet ([Sentence.count]).
     */
    enum class Fill { NONE, ITEMS, FOLDER_NAME, COUNT }

    data class Sentence(val text: Text, val fill: Fill = Fill.NONE, val count: Int = 0)

    /**
     * [folderPaths] = skutočné priečinky, ktoré sa naozaj zmažú (po vynechaní virtuálnych a pri viacerých aj
     * zamknutých). [skippedLocked] = počet vynechaných zamknutých priečinkov.
     */
    data class Decision(
        val action: Action,
        val sentences: List<Sentence>,
        val skippedVirtual: List<Virtual> = emptyList(),
        val folderPaths: List<String> = emptyList(),
        val skippedLocked: Int = 0,
    ) {
        /** Hodnota parametra `skipRecycleBin` pre staré cesty mazania (`tryDeleteFiles`, `deleteConfirmed`). */
        val skipRecycleBin: Boolean get() = action == Action.PERMANENT
    }

    /**
     * Jeden vybraný priečinok na Priečinkoch. [virtual] = virtuálny Kôš, Obľúbené alebo automatický album
     * (null = skutočný priečinok),
     * [locked] = `config.isFolderProtected(path)` (presná zhoda cesty), [hasSubfolders] = [hasSubfolders].
     */
    data class Folder(
        val path: String,
        val virtual: Virtual? = null,
        val locked: Boolean = false,
        val hasSubfolders: Boolean = false,
    )

    /** Ktoré cesty sa zmažú a čo sa vynechá. [single] = akcia jediného vybraného virtuálneho priečinka. */
    data class FolderPlan(
        val single: Action?,
        val paths: List<String>,
        val skippedVirtual: List<Virtual>,
        val skippedLocked: Int,
    )

    /**
     * Mazanie súborov. [inRecycleBin] = mazané položky sú už v Koši (album Kôš, prehliadač z Koša).
     * [emptiesFolder] = obrazovka lacno vie, že v priečinku po mazaní nič neostane (album: vybrané sú všetky
     * položky albumu skutočného priečinka; prehliadač: posledná fotka priečinka). Veta o prázdnom priečinku
     * sa ukáže len v albume a v prehliadači – Hľadanie ani mriežka fotiek prázdny priečinok nemažú.
     */
    fun forFiles(
        screen: FileScreen,
        count: Int,
        useRecycleBin: Boolean,
        inRecycleBin: Boolean,
        deleteEmptyFolders: Boolean = false,
        emptiesFolder: Boolean = false,
    ): Decision {
        if (count <= 0) return Decision(Action.NOTHING, emptyList())
        val toBin = useRecycleBin && !inRecycleBin
        val main = when {
            toBin -> Text.FILES_TO_BIN
            inRecycleBin -> Text.FILES_PERMANENT_IN_BIN
            else -> Text.FILES_PERMANENT_BIN_OFF
        }
        val deletesFolder = screen == FileScreen.ALBUM || screen == FileScreen.VIEWER
        val sentences = listOf(Sentence(main, Fill.ITEMS)) +
            listOfNotNull(Sentence(Text.EMPTY_FOLDER).takeIf {
                deleteEmptyFolders && emptiesFolder && deletesFolder && !inRecycleBin
            })
        return Decision(if (toBin) Action.TO_BIN else Action.PERMANENT, sentences)
    }

    /**
     * Kôš alebo natrvalo pri skutočných priečinkoch. Volá sa aj tam, kde sú k dispozícii len cesty skutočných
     * priečinkov po filtri v DirectoryAdapter (napr. `MainActivity.deleteFolders`: Kôš a Obľúbené sú už preč,
     * pri viacerých priečinkoch aj zamknuté), preto stačí počet skutočne mazaných priečinkov a `useRecycleBin`,
     * bez objektov `Directory`. 0 priečinkov = [Action.NOTHING].
     */
    fun folderAction(realFolderCount: Int, useRecycleBin: Boolean): Action = when {
        realFolderCount <= 0 -> Action.NOTHING
        useRecycleBin -> Action.TO_BIN
        else -> Action.PERMANENT
    }

    /**
     * Má priečinok podpriečinky podľa údajov mriežky? `subfoldersCount` sa plní len pri zoskupovaní
     * podpriečinkov ([grouping] = `config.groupDirectSubfolders`) a počíta aj samotný priečinok, ak má fotky
     * priamo. Hodnota 1 s vlastnými fotkami = bez podpriečinkov. Mimo zoskupovania vždy false.
     */
    fun hasSubfolders(grouping: Boolean, subfoldersCount: Int, containsMediaFilesDirectly: Boolean): Boolean =
        grouping && (subfoldersCount > 1 || (subfoldersCount == 1 && !containsMediaFilesDirectly))

    /**
     * Ktoré priečinky sa zmažú: jeden vybraný virtuálny priečinok má vlastnú akciu; pri viacerých sa virtuálne
     * vynechajú; keď ostane viac skutočných, vynechajú sa zamknuté (ako `handleLockedFolderOpeningForFolders`),
     * jediný skutočný sa nevynecháva (appka si po potvrdení vypýta PIN).
     */
    fun planFolders(selection: List<Folder>): FolderPlan {
        when (selection.singleOrNull()?.virtual) {
            Virtual.RECYCLE_BIN -> return FolderPlan(Action.EMPTY_BIN, emptyList(), emptyList(), 0)
            Virtual.FAVORITES -> return FolderPlan(Action.CLEAR_FAVORITES, emptyList(), emptyList(), 0)
            else -> Unit // automatický album nemá vlastnú akciu: vynechá sa ako pri hromadnom mazaní
        }
        val real = selection.filter { it.virtual == null }
        val kept = if (real.size > 1) real.filter { !it.locked } else real
        val virtual = selection.mapNotNull { it.virtual }.distinct()
        return FolderPlan(null, kept.map { it.path }, virtual, real.size - kept.size)
    }

    /** Mazanie priečinkov na Priečinkoch (CAB „Zmazať"). */
    fun forFolders(selection: List<Folder>, useRecycleBin: Boolean, deleteEmptyFolders: Boolean): Decision {
        if (selection.isEmpty()) return Decision(Action.NOTHING, emptyList())
        val plan = planFolders(selection)
        when (plan.single) {
            Action.EMPTY_BIN -> return Decision(Action.EMPTY_BIN, listOf(Sentence(Text.EMPTY_BIN)))
            Action.CLEAR_FAVORITES -> return Decision(Action.CLEAR_FAVORITES, listOf(Sentence(Text.CLEAR_FAVORITES)))
            else -> Unit
        }
        val action = folderAction(plan.paths.size, useRecycleBin)
        val sentences = if (action == Action.NOTHING) {
            listOf(Sentence(nothingText(plan)))
        } else {
            val deleted = selection.filter { it.virtual == null && it.path in plan.paths }
            folderSentences(action, plan, deleted.any { it.hasSubfolders }, deleteEmptyFolders)
        }
        return Decision(action, sentences, plan.skippedVirtual, plan.paths, plan.skippedLocked)
    }

    private fun folderSentences(
        action: Action,
        plan: FolderPlan,
        hasSubfolders: Boolean,
        deleteEmptyFolders: Boolean,
    ): List<Sentence> {
        val count = plan.paths.size
        val main = when {
            count == 1 && action == Action.TO_BIN -> Sentence(Text.FOLDER_TO_BIN, Fill.FOLDER_NAME)
            count == 1 -> Sentence(Text.FOLDER_PERMANENT, Fill.FOLDER_NAME)
            action == Action.TO_BIN -> Sentence(Text.FOLDERS_TO_BIN, Fill.COUNT, count)
            else -> Sentence(Text.FOLDERS_PERMANENT, Fill.COUNT, count)
        }
        return listOfNotNull(
            main,
            Sentence(Text.LOCKED_SKIPPED).takeIf { plan.skippedLocked > 0 },
            Sentence(Text.SUBFOLDERS_STAY).takeIf { hasSubfolders },
            Sentence(if (count == 1) Text.EMPTY_FOLDER else Text.EMPTY_FOLDERS).takeIf { deleteEmptyFolders },
            Sentence(Text.VIRTUAL_SKIPPED).takeIf { binOrFavoritesSkipped(plan) },
        )
    }

    // veta a hlášky o vynechaných virtuálnych priečinkoch hovoria len o Koši a Obľúbených
    private fun binOrFavoritesSkipped(plan: FolderPlan): Boolean = plan.skippedVirtual.any { it != Virtual.SMART_ALBUM }

    // po vynechaní nič neostalo: tri podoby hlášky pre Kôš, Obľúbené a zamknuté; vlastná, keď sa vynechali
    // len automatické albumy
    private fun nothingText(plan: FolderPlan): Text = when {
        binOrFavoritesSkipped(plan) && plan.skippedLocked > 0 -> Text.NOTHING_VIRTUAL_AND_LOCKED
        binOrFavoritesSkipped(plan) -> Text.NOTHING_VIRTUAL
        plan.skippedLocked > 0 -> Text.NOTHING_LOCKED
        else -> Text.NOTHING_SMART_ALBUMS
    }
}
