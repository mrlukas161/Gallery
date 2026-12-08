package org.fossify.gallery.conventions

import org.fossify.gallery.ui.NavigationMap
import org.fossify.gallery.ui.NavigationMap.Trigger
import org.junit.Assert.assertTrue
import org.junit.Test

// Statická časť poistky NavigationMap (beží vždy, aj bez -Pui): každý vstup z tabuľky má id v XML a obsluhu
// v kóde, vstupy, ktoré sa v Robolectricu vyvolať nedajú, majú v kóde svoje kľúčové miesto, a cieľ je trieda,
// ktorá existuje. Dymový test (ťuk → aktivita) je ui/NavigationMapTest.
class NavigationMapStaticTest {

    @Test
    fun kazdyVstupMaIdAObsluhu() {
        val violations = NavigationMap.rows.flatMap { row ->
            problems(row.trigger).map { "${row.audit} ${row.label}: $it" }
        }
        SourceTree.failIfAny("NavigationMap: vstup bez id alebo obsluhy", violations)
    }

    @Test
    fun cielovaObrazovkaExistuje() {
        val missing = NavigationMap.rows.mapNotNull { row ->
            val activity = row.target.activity
            when {
                activity == null && row.target.action == null -> "${row.audit}: riadok nemá cieľ (trieda ani akcia)"
                activity != null && KotlinIndex.loadClass(activity) == null ->
                    "${row.audit}: trieda $activity neexistuje"
                else -> null
            }
        }
        SourceTree.failIfAny("NavigationMap: cieľ neexistuje", missing)
    }

    @Test
    fun tabulkaPokryvaAuditovaneRiadky() {
        val audits = NavigationMap.rows.map { it.audit }.toSet()
        val expected = listOf(3, 4, 10, 16, 17, 18, 19, 24, 25, 26, 27, 28, 29, 30, 31, 32, 35, 37, 38, 43) +
            (47..53).toList()
        val missing = expected.map { "r. $it" }.filter { it !in audits } + listOf("X23").filter { it !in audits }
        assertTrue("v NavigationMap chýbajú riadky auditu: $missing", missing.isEmpty())
    }

    private fun problems(trigger: Trigger): List<String> {
        val code = MapSources.text(trigger.screen.handlerFile)
        return when (trigger) {
            is Trigger.Menu -> viewProblems(trigger.id, MapSources.menuIds("menu_main.xml"), code, "menu_main.xml")
            is Trigger.MediaMenu ->
                viewProblems(trigger.id, MapSources.menuIds("menu_media.xml"), code, "menu_media.xml")
            is Trigger.Click -> viewProblems(trigger.id, MapSources.declaredIds("layout"), code, "res/layout")
            is Trigger.Handler -> listOfNotNull(
                "obsluha ${trigger.method}(…) nie je v ${trigger.screen.handlerFile}"
                    .takeIf { !Regex("""fun\s+${trigger.method}\s*\(""").containsMatchIn(code) },
            )
            is Trigger.Static -> MapSources.missingNeedles(trigger.file, trigger.needles)
        }
    }

    private fun viewProblems(id: String, declared: Set<String>, code: String, where: String): List<String> =
        listOfNotNull(
            "id $id nie je v $where".takeIf { id !in declared },
            "id $id nemá v kóde obsluhu".takeIf { !MapSources.referencesView(code, id) },
        )
}
