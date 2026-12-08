package org.fossify.gallery.conventions

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

// Železné pravidlo 4 (mazanie): všetko cez Kôš + jedno potvrdenie, natrvalo len v Koši a pri vypnutom Koši (OD-12).
// Rozhoduje helpers/DeletePolicy, dialóg je ConfirmationDialog (dialogs/DeleteConfirmation). Staré dialógy
// s „Nepýtať sa" a „Vynechať Kôš" ani obchádzky potvrdenia sa nesmú vrátiť.
class DeletePatternTest {

    @Test
    fun stareDialogyMazaniaSaNevolaju() {
        val violations = hits(SourceTree.kotlinFiles, OLD_DIALOGS) { "${it.trimEnd('(')}( → DeleteConfirmation.show" }
        SourceTree.failIfAny("Starý dialóg mazania (A33)", violations)
    }

    @Test
    fun docasnePreskocenieSaNenastavuje() {
        val violations = hits(SourceTree.kotlinFiles, TEMP_SKIP_ASSIGN) { "$it (OD-12: potvrdenie je vždy)" }
        SourceTree.failIfAny("Zápis tempSkip* inej hodnoty než false", violations)
    }

    @Test
    fun cestyMazaniaSaPytajuDeletePolicy() {
        val missing = DELETE_PATHS.map { file(it) }.filter { !it.readText().contains("DeletePolicy.") }
        SourceTree.failIfAny("Mazanie bez DeletePolicy", missing.map { SourceTree.rel(it) })
    }

    @Test
    fun cestyMazaniaNecitajuPreskocenie() {
        val files = (DELETE_PATHS + SEARCH).map { file(it) }
        val violations = hits(files, SKIP_READ) { "$it (mazanie sa vždy potvrdí, Kôš podľa DeletePolicy)" }
        SourceTree.failIfAny("Cesta mazania číta preskočenie potvrdenia alebo Koša", violations)
    }

    // E1a krok 3: dočasné prepínače tempSkip* sa čítajú a nulujú len v Config (vracajú vždy false, OD-12)
    @Test
    fun docasnePreskocenieLenVConfigu() {
        val allowed = setOf("Config.kt", "Constants.kt")
        val pattern = Regex("""\btempSkip(?:DeleteConfirmation|RecycleBin)\b""")
        val files = SourceTree.kotlinFiles.filter {
            !(it.name in allowed && it.parentFile.name == "helpers")
        }
        val violations = hits(files, pattern) { "$it (len helpers/Config.kt a helpers/Constants.kt)" }
        SourceTree.failIfAny("tempSkip* mimo Config/Constants", violations)
    }

    // E1a krok 3: Kôš/natrvalo pri mazaní priečinkov z mriežky rozhoduje DeletePolicy.folderAction (tá istá
    // funkcia ako veta potvrdenia), nie vlastná podmienka nad useRecycleBin
    @Test
    fun mazaniePriecinkovRozhodujeFolderAction() {
        val body = MapSources.functionBody(file(MAIN_ACTIVITY).readText(), "deleteFolders")
        assertTrue("deleteFolders nie je v MainActivity", body.isNotEmpty())
        assertTrue("deleteFolders sa nepýta DeletePolicy.folderAction", "DeletePolicy.folderAction(" in body)
        assertFalse("deleteFolders má vlastnú podmienku Koša", "config.useRecycleBin &&" in body)
    }

    // N1: vysypanie Koša a zrušenie Obľúbených pri mazaní priečinkov len vo vetve svojej akcie, nikdy pri presune
    @Test
    fun vysypanieKosaLenVoVetveEmptyBin() {
        val adapter = file(DIRECTORY_ADAPTER)
        val lines = adapter.readLines()
        val violations = mutableListOf<String>()
        val guarded = mapOf(
            "tryEmptyRecycleBin(false)" to "Action.EMPTY_BIN ->",
            "mediaDB.clearFavorites()" to "Action.CLEAR_FAVORITES ->",
            "favoritesDB.clearFavorites()" to "Action.CLEAR_FAVORITES ->",
        )
        for ((call, branch) in guarded) {
            val at = lines.indices.filter { lines[it].contains(call) }
            assertTrue("$call v DirectoryAdapter chýba (zmenil sa tvar kódu? uprav aj tento test)", at.isNotEmpty())
            at.filter { i -> (maxOf(0, i - BRANCH_LOOKBACK) until i).none { lines[it].contains(branch) } }
                .forEach { violations += "${SourceTree.where(adapter, it + 1)}: $call mimo vetvy „$branch“" }
        }
        SourceTree.failIfAny("Vysypanie Koša / zrušenie Obľúbených mimo svojej vetvy (N1)", violations)
    }

    // vzory testu musia zachytiť porušenie (inak by stráž potichu nič nestrážila)
    @Test
    fun vzoryZachytiaPorusenie() {
        assertTrue(TEMP_SKIP_ASSIGN.containsMatchIn("config.tempSkipRecycleBin = true"))
        assertTrue(TEMP_SKIP_ASSIGN.containsMatchIn("config.tempSkipDeleteConfirmation = remember"))
        assertFalse(TEMP_SKIP_ASSIGN.containsMatchIn("config.tempSkipDeleteConfirmation = false"))
        assertFalse(TEMP_SKIP_ASSIGN.containsMatchIn("if (config.tempSkipRecycleBin == x)"))
        assertTrue(OLD_DIALOGS.containsMatchIn("DeleteWithRememberDialog(activity, q, true) { _, _ -> }"))
        assertTrue(OLD_DIALOGS.containsMatchIn("ConfirmDeleteFolderDialog(activity, q, w) {"))
        assertTrue(SKIP_READ.containsMatchIn("} else if (config.skipDeleteConfirmation) {"))
        assertFalse(SKIP_READ.containsMatchIn("deleteFiles(decision.skipRecycleBin)"))
    }

    private fun file(relative: String) = File(SourceTree.kotlinDir, relative)

    private fun hits(files: List<File>, pattern: Regex, describe: (String) -> String): List<String> =
        files.flatMap { file ->
            val text = file.readText()
            val lines = text.lines()
            pattern.findAll(text)
                .map { SourceTree.lineOf(text, it.range.first) to it.value }
                .filterNot { (line, _) -> isComment(lines[line - 1]) }
                .map { (line, value) -> "${SourceTree.where(file, line)}: ${describe(value)}" }
                .toList()
        }

    private fun isComment(line: String): Boolean = line.trimStart().let { it.startsWith("//") || it.startsWith("*") }

    private companion object {
        const val BRANCH_LOOKBACK = 4
        const val DIRECTORY_ADAPTER = "org/fossify/gallery/adapters/DirectoryAdapter.kt"
        const val SEARCH = "org/fossify/gallery/activities/SearchActivity.kt"
        const val MAIN_ACTIVITY = "org/fossify/gallery/activities/MainActivity.kt"

        // MainActivity = mazanie priečinkov z mriežky (deleteFolders, od E1a kroku 3)
        val DELETE_PATHS = listOf(
            MAIN_ACTIVITY,
            "org/fossify/gallery/adapters/MediaAdapter.kt",
            "org/fossify/gallery/activities/ViewPagerActivity.kt",
            "org/fossify/gallery/adapters/PhotoPathsAdapter.kt",
            DIRECTORY_ADAPTER,
        )

        val OLD_DIALOGS = Regex("""\b(?:DeleteWithRememberDialog|ConfirmDeleteFolderDialog)\(""")
        val TEMP_SKIP_ASSIGN = Regex("""\btempSkip(?:DeleteConfirmation|RecycleBin)\s*=(?!=)\s*(?!false\b)[^\s]+""")
        val SKIP_READ = Regex("""\b(?:skipDeleteConfirmation|tempSkipDeleteConfirmation|tempSkipRecycleBin)\b""")
    }
}
