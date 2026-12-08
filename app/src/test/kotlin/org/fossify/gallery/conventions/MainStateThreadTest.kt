package org.fossify.gallery.conventions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// brana069 bod 1: DirectoryAdapter volá MainActivity.refreshItems() aj z vlákna na pozadí (premenovanie priečinka,
// vysypanie Koša, zrušenie Obľúbených). Stav hlavnej obrazovky (MainScreenState) a obnova karty na obrazovke sa
// smú meniť len na hlavnom vlákne: v tele refreshItems nie je `mState.` mimo `runOnUiThread { … }` a obsluha
// `onInvalidated` nevolá `refreshShownTab()` priamo (len cez runOnUiThread).
class MainStateThreadTest {

    @Test
    fun refreshItemsMeniStavLenNaHlavnomVlakne() {
        val body = refreshBody(MapSources.text("activities/MainActivity.kt"))
        assertTrue("MainActivity nemá refreshItems", body.isNotEmpty())
        assertEquals("refreshItems: stav mimo runOnUiThread", emptyList<String>(), stateOutsideUiThread(body))
        // zneplatní všetky cache; starý obsah odstráni len pri zmene podpisu viditeľnosti (brana069, kontrola línie)
        assertTrue("refreshItems nezneplatní stav", "mState.contentChanged(Visibility.signature(this))" in body)
    }

    @Test
    fun onInvalidatedObnovujeKartuLenNaHlavnomVlakne() {
        val handlers = onInvalidatedHandlers(MapSources.text("activities/MainActivity.kt"))
        assertTrue("MainActivity nenastavuje mState.onInvalidated", handlers.isNotEmpty())
        val direct = handlers.filter { "refreshShownTab" in withoutUiThreadBlocks(it) }
        assertEquals("onInvalidated volá refreshShownTab() priamo", emptyList<String>(), direct)
        assertTrue("onInvalidated neobnovuje kartu", handlers.all { "refreshShownTab()" in it })
    }

    // skrytie priečinka pri vypnutom zobrazení skrytých ohlási DirectoryAdapter len cez updateDirectories:
    // podpis viditeľnosti sa porovná aj tam, a len na hlavnom vlákne (volá sa aj z vlákna na pozadí)
    @Test
    fun updateDirectoriesPorovnaPodpisNaHlavnomVlakne() {
        val body = MapSources.functionBody(MapSources.text("activities/MainActivity.kt"), "updateDirectories")
        assertTrue("MainActivity nemá updateDirectories", body.isNotEmpty())
        assertTrue("updateDirectories neporovná podpis viditeľnosti", "runOnUiThread { syncVisibility() }" in body)
        assertEquals("updateDirectories: stav mimo runOnUiThread", emptyList<String>(), stateOutsideUiThread(body))
    }

    // poistka poistky: stav z 0.69.0 (r. 442 a 2296) stráž nájde, opravený nie
    @Test
    fun strazNajdePovodnyKod() {
        val old = "override fun refreshItems() {\n    getDirectories()\n    mState.visibilityChanged()\n}\n"
        assertEquals(listOf("mState.visibilityChanged()"), stateOutsideUiThread(refreshBody(old)))
        val fixed = "override fun refreshItems() {\n    getDirectories()\n" +
            "    runOnUiThread { mState.visibilityChanged() }\n}\n"
        assertEquals(emptyList<String>(), stateOutsideUiThread(refreshBody(fixed)))
        val oldHandler = onInvalidatedHandlers("mState.onInvalidated = { refreshShownTab() }\n")
        assertTrue("refreshShownTab" in withoutUiThreadBlocks(oldHandler.single()))
        val fixedHandler = onInvalidatedHandlers("mState.onInvalidated = { runOnUiThread { refreshShownTab() } }\n")
        assertTrue("refreshShownTab" !in withoutUiThreadBlocks(fixedHandler.single()))
    }

    private fun refreshBody(code: String) = MapSources.functionBody(code, "refreshItems")

    // volania `mState.<meno>(` mimo blokov runOnUiThread
    private fun stateOutsideUiThread(body: String): List<String> =
        Regex("""mState\.\w+(\(\))?""").findAll(withoutUiThreadBlocks(body)).map { it.value }.toList()

    // telá lambd priradených do `mState.onInvalidated`
    private fun onInvalidatedHandlers(code: String): List<String> =
        Regex("""mState\.onInvalidated\s*=\s*\{""").findAll(code).map { block(code, it.range.last) }.toList()

    private fun withoutUiThreadBlocks(code: String): String {
        var rest = code
        while (true) {
            val at = Regex("""runOnUiThread\s*\{""").find(rest) ?: return rest
            val open = at.range.last
            rest = rest.substring(0, at.range.first) + rest.substring(open + block(rest, open).length)
        }
    }

    // blok od zátvorky `{` na pozícii [open] po jej pár (vrátane)
    private fun block(code: String, open: Int): String {
        var depth = 0
        for (i in open until code.length) {
            when (code[i]) {
                '{' -> depth++
                '}' -> if (--depth == 0) return code.substring(open, i + 1)
            }
        }
        return code.substring(open)
    }
}
