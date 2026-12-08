package org.fossify.gallery.conventions

import org.fossify.gallery.ui.FunctionMap
import org.fossify.gallery.ui.FunctionMap.Effect
import org.fossify.gallery.ui.FunctionMap.Row
import org.fossify.gallery.ui.FunctionMap.Trigger
import org.junit.Assert.assertTrue
import org.junit.Test

// Statická časť poistky FunctionMap (beží vždy, aj bez -Pui): každý vstup má id v XML a obsluhu v kóde; čo sa
// v Robolectricu vyvolať nedá (statické riadky, skryté riadky, práca na pozadí), má v kóde svoje kľúčové miesto.
// Dymový test (ťuk → účinok) je ui/FunctionMapTest.
class FunctionMapStaticTest {

    @Test
    fun kazdyVstupMaIdAObsluhu() {
        val violations = FunctionMap.rows.flatMap { row -> problems(row).map { "${row.audit} ${row.label}: $it" } }
        SourceTree.failIfAny("FunctionMap: vstup bez id, obsluhy alebo kľúčového miesta v kóde", violations)
    }

    @Test
    fun pokryvaNastaveniaS1azS30() {
        val audits = FunctionMap.rows.map { it.audit.trimEnd('a', 'b') }.toSet()
        val missing = (1..30).map { "S$it" }.filter { it !in audits }
        assertTrue("vo FunctionMap chýbajú spúšťače Nastavení: $missing", missing.isEmpty())
    }

    @Test
    fun spustenieSpracovaniaZHlavnejObrazovkyMaVsetkyVstupy() {
        val audits = FunctionMap.rows.map { it.audit }.toSet()
        val missing = listOf("r. 33a", "r. 33b", "r. 25", "r. 54", "r. 62", "X12").filter { it !in audits }
        assertTrue("vo FunctionMap chýbajú vstupy spracovania: $missing", missing.isEmpty())
    }

    // hlavná obrazovka: spracovanie (r. 33a/b, 25, 54, 62, X12), zastavenie („–“) a ⋮ položky bez novej obrazovky
    @Test
    fun pokryvaHlavnuObrazovku() {
        val audits = FunctionMap.rows.map { it.audit }.toSet()
        val expected = listOf("r. 33a", "r. 33b", "r. 25", "r. 54", "–", "r. 62", "X12") +
            listOf(5, 6, 7, 8, 9, 11, 12, 13, 14, 15).map { "r. $it" }
        val missing = expected.filter { it !in audits }
        assertTrue("vo FunctionMap chýbajú riadky hlavnej obrazovky: $missing", missing.isEmpty())
    }

    private fun problems(row: Row): List<String> {
        val code = MapSources.text(row.handlerFile)
        val trigger = row.trigger
        val triggerProblems = when (trigger) {
            is Trigger.Menu -> viewProblems(trigger.id, MapSources.menuIds("menu_main.xml"), code)
            is Trigger.Click -> viewProblems(trigger.id, layoutIds, code)
            is Trigger.Inspect -> viewProblems(trigger.id, layoutIds, code)
            is Trigger.LongClick -> viewProblems(trigger.id, layoutIds, code) + listOfNotNull(
                "podržanie ${trigger.id} nemá obsluhu".takeIf {
                    "${MapSources.bindingName(trigger.id)}.setOnLongClickListener" !in code
                },
            )
            Trigger.FirstStart -> MapSources.missingNeedles(row.handlerFile, listOf("maybeShowIntro()"))
            is Trigger.Static -> MapSources.missingNeedles(trigger.file, trigger.needles, trigger.inFunction)
        }
        val quiet = row.expected.filterIsInstance<Effect.Quiet>().flatMap { it.needles }
        return triggerProblems + MapSources.missingNeedles(row.handlerFile, row.hiddenNeedles + quiet)
    }

    private val layoutIds by lazy { MapSources.declaredIds("layout") }

    private fun viewProblems(id: String, declared: Set<String>, code: String): List<String> = listOfNotNull(
        "id $id nie je v res/layout ani res/menu".takeIf { id !in declared },
        "id $id nemá v kóde obsluhu".takeIf { !MapSources.referencesView(code, id) },
    )
}
