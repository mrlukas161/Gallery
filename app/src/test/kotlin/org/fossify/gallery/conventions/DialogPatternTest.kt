package org.fossify.gallery.conventions

import org.junit.Test

// Železné pravidlo 4: dialógy len cez getAlertDialogBuilder + setupDialogStuff (téma, farby, tlačidlá appky).
// Priamy AlertDialog.Builder( alebo DatePickerDialog( obchádza tému a vzhľad appky.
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

    private fun isComment(line: String): Boolean = line.trimStart().let { it.startsWith("//") || it.startsWith("*") }

    private companion object {
        val FORBIDDEN = Regex("""\b(?:AlertDialog\.Builder|DatePickerDialog)\(""")

        // dlh, rieši sa v 0.69 (E2/E4 plánu UI): súbor → najvyšší povolený počet výskytov
        val DEBT = mapOf(
            // Sféra: snímanie má vlastnú tmavú tému zariadenia (Theme_DeviceDefault_Dialog_Alert)
            "org/fossify/gallery/sphere/SphereCaptureActivity.kt" to 6,
            // výber dátumu v hľadaní osôb (systémový DatePickerDialog)
            "org/fossify/gallery/activities/PeopleSearchActivity.kt" to 1,
        )
    }
}
