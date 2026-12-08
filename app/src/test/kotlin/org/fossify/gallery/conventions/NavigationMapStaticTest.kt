package org.fossify.gallery.conventions

import org.fossify.gallery.ui.NavigationMap
import org.fossify.gallery.ui.NavigationMap.Trigger
import org.junit.Assert.assertEquals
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

    // každý súbor s obsluhou z tabuľky existuje (premenovaný súbor karty by inak vyzeral ako chýbajúca obsluha)
    @Test
    fun suborObsluhyExistuje() {
        val missing = NavigationMap.Screen.entries.filter { !MapSources.source(it.handlerFile).exists() }
        assertTrue("NavigationMap: chýba súbor obsluhy $missing", missing.isEmpty())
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
        val counts = NavigationMap.rows.groupingBy { it.audit }.eachCount()
        val missing = expectedRows.filter { (audit, count) -> (counts[audit] ?: 0) < count }
            .map { (audit, count) -> if (count > 1) "$audit (${count}×)" else audit }
        assertTrue("v NavigationMap chýbajú riadky auditu: $missing", missing.isEmpty())
    }

    // poistka poistky: kontrola miesta volania zhodí riadok, keď poslucháč prestane volať obsluhu
    @Test
    fun dynamickyVstupBezVolaniaObsluhyZhodiTest() {
        val trigger = Trigger.Handler(
            "openRecentPhoto",
            listOf(Trigger.CallSite("loadRecentPage", listOf("onClick = { path -> openRecentPhoto(path) }"))),
        ) { "" }
        val declared = "private fun openRecentPhoto(path: String) {\n    start(path)\n}\n"
        val wired = "private fun loadRecentPage() {\n    grid(onClick = { path -> openRecentPhoto(path) })\n}\n"
        val unwired = "private fun loadRecentPage() {\n    grid(onClick = { path -> openViewer(path) })\n}\n" +
            "fun other() { openRecentPhoto(\"x\") }\n"
        assertEquals(emptyList<String>(), handlerProblems(trigger, wired + declared))
        assertEquals(1, handlerProblems(trigger, unwired + declared).size)
        assertEquals(1, handlerProblems(trigger, wired).size)
        val noCall = trigger.copy(callSites = listOf(Trigger.CallSite("loadRecentPage", listOf("grid("))))
        assertEquals(1, handlerProblems(noCall, wired + declared).size)
    }

    // riadok auditu → koľko riadkov tabuľky ho musí mať: r. 1 = pole na každej karte (Priečinky pri zapnutom
    // nastavení), r. 10/17/18 = riadok Viac aj ⋮ núdzového režimu, r. 25 = s indexom aj pred výpočtom, r. 38 =
    // Obľúbené aj Kôš v mriežke. Podľa dodatku e1a-1 zanikli r. 24, 31, 35, 52 a 53 (nahrádza ich iný vstup).
    // Od E1a kroku 2 vedú r. 16, 28, 32, 50 a 51 z čipov Zbierok; A25 = čip Sféry.
    private val expectedRows: List<Pair<String, Int>> =
        listOf(2, 3, 4, 16, 19, 26, 27, 28, 29, 30, 32, 37, 43, 47, 48, 49, 50, 51).map { "r. $it" to 1 } +
            listOf("r. 1" to 4, "r. 10" to 2, "r. 17" to 2, "r. 18" to 2, "r. 25" to 2, "r. 38" to 2, "X23" to 1) +
            listOf("A25" to 1)

    // po E1a kroku 2 nesmie byť žiadny vstup „dočasne“ bez miesta a Kôš, Dokumenty, Obľúbené a Špeciálne fotky
    // vedú z riadku Zbierky (dodatok e1a-1, stĺpec „Po kroku 2 / 3“)
    @Test
    fun zbierkyVeduZCipov() {
        val temporary = NavigationMap.rows.filter { "dočasne" in it.note || "dočasne" in it.label }
            .map { "${it.audit} ${it.label}" }
        assertTrue("dočasné vstupy: $temporary", temporary.isEmpty())
        val fromChips = listOf("r. 16", "r. 28", "r. 32", "r. 50", "r. 51", "A25").filter { audit ->
            NavigationMap.rows.none { it.audit == audit && it.trigger.screen == NavigationMap.Screen.COLLECTIONS_ROW }
        }
        assertTrue("nevedú z čipov Zbierok: $fromChips", fromChips.isEmpty())
    }

    private fun problems(trigger: Trigger): List<String> {
        val code = MapSources.text(trigger.screen.handlerFile)
        return when (trigger) {
            is Trigger.Menu -> viewProblems(trigger.id, MapSources.menuIds("menu_main.xml"), code, "menu_main.xml")
            is Trigger.MediaMenu ->
                viewProblems(trigger.id, MapSources.menuIds("menu_media.xml"), code, "menu_media.xml")
            is Trigger.Click -> viewProblems(trigger.id, MapSources.declaredIds("layout"), code, "res/layout")
            is Trigger.Handler -> handlerProblems(trigger, code)
            is Trigger.Static -> MapSources.missingNeedles(trigger.file, trigger.needles)
            is Trigger.SearchField -> searchFieldProblems(trigger, code)
        }
    }

    // pole v lište: poslucháč otvorenia poľa sa riadi kartou (searchMode) a vedie do Hľadania; odkaz pod filtrom
    // musí mať id v rozložení a obsluhu
    private fun searchFieldProblems(trigger: Trigger.SearchField, code: String): List<String> {
        val open = listOf("binding.mainMenu.onSearchOpenListener", "searchMode(", "launchSearchActivity()")
        val link = if (trigger.typedText == null) {
            emptyList()
        } else {
            viewProblems(SWITCH_LINK, MapSources.declaredIds("layout"), code, "res/layout") +
                MapSources.missingIn(code, trigger.screen.handlerFile, listOf("showSwitchToSearch("))
        }
        return MapSources.missingIn(code, trigger.screen.handlerFile, open, "setupOptionsMenu") + link
    }

    // obsluha je deklarovaná, každé miesto volania má svoje texty a aspoň jedno z nich volá obsluhu
    private fun handlerProblems(trigger: Trigger.Handler, code: String): List<String> {
        val file = trigger.screen.handlerFile
        val call = "${trigger.method}("
        val declared = Regex("""fun\s+${trigger.method}\s*\(""").containsMatchIn(code)
        val calls = trigger.callSites.any { site -> site.needles.any { call in it } }
        return listOfNotNull(
            "obsluha $call…) nie je v $file".takeIf { !declared },
            "žiadne miesto volania neobsahuje $call…) – ťuk by nemusel viesť do obsluhy".takeIf { !calls },
        ) + trigger.callSites.flatMap { MapSources.missingIn(code, file, it.needles, it.inFunction) }
    }

    private fun viewProblems(id: String, declared: Set<String>, code: String, where: String): List<String> =
        listOfNotNull(
            "id $id nie je v $where".takeIf { id !in declared },
            "id $id nemá v kóde obsluhu".takeIf { !MapSources.referencesView(code, id) },
        )

    private companion object {
        const val SWITCH_LINK = "directories_switch_searching"
    }
}
