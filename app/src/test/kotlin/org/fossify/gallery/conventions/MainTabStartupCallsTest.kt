package org.fossify.gallery.conventions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

// e1a-1 bod 11 (A19): štartové a návratové volania (dialógy, automatické akcie) patria do MainActivity, nikdy do
// kariet – v onShown karty by bežali len na tej karte a pri každom prepnutí. Že v MainActivity sú (v onCreate,
// onResume, onDestroy), strážia statické riadky ui/FunctionMap (r. 54–62, b. 11); tu sa stráži, že ich žiadny
// súbor kariet (activities/main/) nevolá.
class MainTabStartupCallsTest {

    @Test
    fun startoveVolaniaNieSuVKartach() {
        val tabFiles = File(SourceTree.kotlinDir, "org/fossify/gallery/activities/main").listFiles().orEmpty()
            .filter { it.name.endsWith(".kt") }
        assertTrue("activities/main/ nemá súbory kariet", tabFiles.any { it.name.endsWith("Tab.kt") })
        val violations = tabFiles.flatMap { file ->
            forbiddenIn(file.readText()).map { "${SourceTree.rel(file)}: $it" }
        }
        SourceTree.failIfAny("štartové volanie MainActivity v súbore karty (e1a-1 bod 11)", violations)
    }

    @Test
    fun startoveVolaniaSuVMainActivity() {
        val code = MapSources.text("activities/MainActivity.kt")
        val missing = STARTUP_CALLS.filter { "$it(" !in code }
        assertEquals("MainActivity nevolá: $missing", emptyList<String>(), missing)
    }

    // poistka poistky: volanie v karte sa nájde aj s menom triedy pred ním
    @Test
    fun volanieVKarteSaNajde() {
        val code = "override fun onShown(first: Boolean) {\n    IndexingService.startAutoOnce(activity)\n}\n"
        assertEquals(listOf("startAutoOnce"), forbiddenIn(code))
        assertEquals(emptyList<String>(), forbiddenIn("fun bind() { startAutoOnceLater() }"))
    }

    // aj DataSafetyUi.onResume a pod. – samotné „onResume" má každá karta, preto podľa triedy
    private fun forbiddenIn(code: String): List<String> =
        STARTUP_CALLS.filter { Regex("""\b$it\s*\(""").containsMatchIn(code) } + STARTUP_OWNERS.filter { it in code }

    private companion object {
        val STARTUP_CALLS = listOf(
            "blockIfNewerData", "checkRecycleBinItems", "removeTempFolder", "onAppStarted", "onAppResumed",
            "checkWhatsNewDialog", "checkForAppUpdate", "startAutoOnce", "runIfNeeded", "maybeShowIntro",
            "checkPcMarkedDeletions", "autoScanIfStale",
        )
        val STARTUP_OWNERS = listOf("DataSafetyUi.", "FamilyAutoSync.", "OcrCleanup.")
    }
}
