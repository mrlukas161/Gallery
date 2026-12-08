package org.fossify.gallery.conventions

import org.fossify.gallery.helpers.UNDO_BAR_MS
import org.junit.Assert.assertEquals
import org.junit.Test

// A8: lišta „Späť“ po akcii je všade rovnako dlho (10 s) – jedna konštanta UNDO_BAR_MS v helpers/Constants.kt.
// Druhá definícia dĺžky (napr. vlastné UNDO_MS v aktivite) by lišty znova rozdelila.
class UndoBarPatternTest {

    @Test
    fun jednaDlzkaListySpat() {
        assertEquals(10_000L, UNDO_BAR_MS)
        val definitions = SourceTree.kotlinFiles.flatMap { file ->
            val text = file.readText()
            DEFINITION.findAll(text).map { SourceTree.where(file, SourceTree.lineOf(text, it.range.first)) }.toList()
        }
        assertEquals(
            "dĺžka lišty „Späť“ má byť definovaná raz (helpers/Constants.kt): $definitions",
            listOf("app/src/main/kotlin/org/fossify/gallery/helpers/Constants.kt"),
            definitions.map { it.substringBeforeLast(':') }
        )
    }

    @Test
    fun listySpatPouzivajuSpolocnuKonstantu() {
        val violations = mutableListOf<String>()
        var timers = 0
        for (file in SourceTree.kotlinFiles) {
            val text = file.readText()
            TIMER.findAll(text).forEach { m ->
                timers++
                if (m.groupValues[1].trim() != "UNDO_BAR_MS") {
                    violations += "${SourceTree.where(file, SourceTree.lineOf(text, m.range.first))}: " +
                        "lišta „Späť“ s dĺžkou ${m.groupValues[1].trim()} → použi UNDO_BAR_MS"
                }
            }
        }
        // porovnávač a zoznam Podobné a duplikáty
        assertEquals(2, timers)
        SourceTree.failIfAny("Lišta „Späť“ mimo spoločnej dĺžky", violations)
    }

    private companion object {
        val DEFINITION = Regex("""\bva[lr]\s+\w*UNDO\w*(?:_MS|_MILLIS|_DURATION|_TIMEOUT)\w*\s*[:=]""")
        val TIMER = Regex("""postDelayed\(\s*undoTimeout\s*,([^)]*)\)""")
    }
}
