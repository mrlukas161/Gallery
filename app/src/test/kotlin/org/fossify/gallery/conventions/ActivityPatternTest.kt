package org.fossify.gallery.conventions

import org.fossify.gallery.activities.SimpleActivity
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Modifier

// Železné pravidlo 4 (plán 3.3): každá obrazovka appky (trieda *Activity odvodená od SimpleActivity) kreslí pod
// systémové lišty cez setupEdgeToEdge( a farby textov a hornej lišty berie z témy cez updateTextColors( alebo
// setupTopAppBar(. Volanie môže byť aj v predkovi medzi triedou a SimpleActivity (napr. BaseViewerActivity).
class ActivityPatternTest {

    @Test
    fun obrazovkyVolajuEdgeToEdgeAFarby() {
        val activities = activityFiles()
        assertTrue("nenašiel som obrazovky odvodené od SimpleActivity", activities.size > 20)
        val violations = mutableListOf<String>()
        for ((cls, files) in activities) {
            val text = files.joinToString("\n") { it.readText() }
            val colors = "updateTextColors(" in text || "setupTopAppBar(" in text
            val missing = listOfNotNull(
                "setupEdgeToEdge(".takeIf { it !in text },
                "updateTextColors( / setupTopAppBar(".takeIf { !colors },
            )
            if (missing.isNotEmpty() && cls.simpleName !in EXCEPTIONS) {
                val what = missing.joinToString(" ani ")
                violations += "${SourceTree.rel(files.first())}: ${cls.simpleName} nevolá $what"
            }
        }
        SourceTree.failIfAny("Obrazovka bez setupEdgeToEdge alebo farieb témy", violations)
    }

    // zoznam výnimiek sa smie len skracovať: výnimka, ktorá už vzor spĺňa alebo neexistuje, je chyba
    @Test
    fun vynimkySuAktualne() {
        val activities = activityFiles().mapKeys { it.key.simpleName }
        val stale = EXCEPTIONS.keys.filter { name ->
            val files = activities[name] ?: return@filter true
            val text = files.joinToString("\n") { it.readText() }
            "setupEdgeToEdge(" in text && ("updateTextColors(" in text || "setupTopAppBar(" in text)
        }
        SourceTree.failIfAny("Výnimku z ActivityPatternTest treba zmazať", stale)
    }

    /** Konkrétne triedy *Activity odvodené od SimpleActivity → súbor triedy a súbory predkov po SimpleActivity. */
    private fun activityFiles(): Map<Class<*>, List<File>> {
        val fileOf = SourceTree.kotlinFiles.flatMap { file -> KotlinIndex.classesIn(file).map { it to file } }.toMap()
        return fileOf.keys.filter { it.endsWith("Activity") }
            .mapNotNull { KotlinIndex.loadClass(it) }
            .filter { SimpleActivity::class.java.isAssignableFrom(it) && it != SimpleActivity::class.java }
            .filterNot { Modifier.isAbstract(it.modifiers) }
            .associateWith { cls ->
                generateSequence<Class<*>>(cls) { it.superclass }
                    .takeWhile { it != SimpleActivity::class.java }
                    .mapNotNull { fileOf[it.name] }
                    .toList()
            }
            .filterValues { it.isNotEmpty() }
    }

    private companion object {
        // dnešné výnimky (stav 0.69.0) s dôvodom; kód kvôli testu neprerábame
        val EXCEPTIONS = mapOf(
            // horná lišta je hľadacie pole MySearchMenu, farby mu dáva binding.mediaMenu.updateColors()
            "MediaActivity" to "MySearchMenu.updateColors",
            // hľadacie pole MySearchMenu (searchMenu.updateColors) a vlastné farby zoznamu
            "SearchActivity" to "MySearchMenu.updateColors",
            // porovnávač je tmavá celoobrazovková obrazovka s vlastnými bielymi ovládacími prvkami
            "ComparatorActivity" to "tmavá celoobrazovková",
            // prehliadač fotky/videa z inej appky: čierne pozadie, biele ikony (BaseViewerActivity)
            "PhotoVideoActivity" to "prehliadač",
            "PhotoActivity" to "prehliadač",
            "VideoActivity" to "prehliadač",
            // Sféra – snímanie: obraz fotoaparátu, biele ovládanie na tmavom pásiku
            "SphereCaptureActivity" to "fotoaparát",
            // Sféra – prehliadač: celá obrazovka je guľa, okno nastavuje setupWindow (bez lišty appky)
            "SphereViewerActivity" to "celoobrazovkový prehliadač",
            // prázdna obrazovka len pod dialógom o dátach z novšej verzie (po zatvorení sa appka zavrie)
            "NewerDataActivity" to "len dialóg",
        )
    }
}
