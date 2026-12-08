package org.fossify.gallery.conventions

import org.junit.Assert.assertTrue
import org.junit.Test

// Železné pravidlo 4: dialógy len cez getAlertDialogBuilder + setupDialogStuff (téma, farby, tlačidlá appky).
// Priamy AlertDialog.Builder(, MaterialAlertDialogBuilder(, DatePickerDialog( alebo TimePickerDialog( obchádza
// tému a vzhľad appky. Spodné panely (Info prehliadača, rýchlosť videa) a PopupMenu sú mimo tohto pravidla.
class DialogPatternTest {

    @Test
    fun dialogyLenCezGetAlertDialogBuilder() {
        val violations = mutableListOf<String>()
        for (file in SourceTree.kotlinFiles) {
            val text = file.readText()
            val hits = FORBIDDEN.findAll(text)
                .map { SourceTree.lineOf(text, it.range.first) to it.value.trimEnd('(') }
                .filterNot { (line, _) -> isComment(text.lines()[line - 1]) }
                .toList()
            val key = file.relativeTo(SourceTree.kotlinDir).path
            val allowed = DEBT[key] ?: 0
            if (hits.size > allowed) {
                hits.forEach { (line, what) ->
                    violations += "${SourceTree.where(file, line)}: $what( → použi activity.getAlertDialogBuilder()" +
                        " + setupDialogStuff (súbor má povolených $allowed výskytov, našiel som ${hits.size})"
                }
            }
        }
        SourceTree.failIfAny("Dialóg mimo getAlertDialogBuilder/setupDialogStuff", violations)
    }

    // getAlertDialogBuilder() bez setupDialogStuff by ukázal dialóg bez farieb a tlačidiel appky (alebo vôbec nie)
    @Test
    fun getAlertDialogBuilderVzdySoSetupDialogStuff() {
        val violations = mutableListOf<String>()
        for (file in SourceTree.kotlinFiles) {
            val lines = file.readLines()
            lines.forEachIndexed { i, line ->
                if (BUILDER in line && !isComment(line)) {
                    val window = lines.subList(i, minOf(lines.size, i + SETUP_WINDOW + 1))
                    if (window.none { "setupDialogStuff" in it }) {
                        violations += "${SourceTree.where(file, i + 1)}: getAlertDialogBuilder() bez setupDialogStuff" +
                            " do $SETUP_WINDOW riadkov"
                    }
                }
            }
        }
        val anyBuilder = SourceTree.kotlinFiles.any { BUILDER in it.readText() }
        assertTrue("v app/src/main/kotlin nie je ani jedno getAlertDialogBuilder()", anyBuilder)
        SourceTree.failIfAny("getAlertDialogBuilder() bez setupDialogStuff", violations)
    }

    private fun isComment(line: String): Boolean = line.trimStart().let { it.startsWith("//") || it.startsWith("*") }

    private companion object {
        val FORBIDDEN =
            Regex("""\b(?:AlertDialog\.Builder|MaterialAlertDialogBuilder|DatePickerDialog|TimePickerDialog)\(""")

        const val BUILDER = "getAlertDialogBuilder()"
        const val SETUP_WINDOW = 30

        // dlh, rieši sa v 0.69 (E2/E4 plánu UI): súbor → najvyšší povolený počet výskytov
        val DEBT = mapOf(
            // výber dátumu v hľadaní osôb (systémový DatePickerDialog)
            "org/fossify/gallery/activities/PeopleSearchActivity.kt" to 1,
        )
    }
}
