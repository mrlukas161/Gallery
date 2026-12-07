package org.fossify.gallery.conventions

import org.junit.Test

// Železné pravidlo 5: RecyclerView vo fast-scrolleri musí mať app:layoutManager priamo v XML.
// Bez neho RecyclerViewFastScroller pri nafúknutí layoutu padne (skutočný pád z minulosti).
class FastScrollerLayoutTest {

    @Test
    fun recyclerViewVoFastScrolleriMaLayoutManagerVXml() {
        val violations = mutableListOf<String>()
        var checked = 0
        for (file in SourceTree.resFiles("layout")) {
            for (el in XmlScan.elements(file)) {
                if (!isRecycler(el.tag) || el.ancestors.none { it.endsWith(FAST_SCROLLER) }) continue
                checked++
                val hasManager = el.attrs.keys.any { it.endsWith(":layoutManager") && !it.startsWith("tools:") }
                if (!hasManager && "${SourceTree.rel(file)}:${el.tag}" !in DEBT) {
                    violations += "${SourceTree.where(file, el.line)}: ${el.tag.substringAfterLast('.')} vnútri " +
                        "$FAST_SCROLLER nemá app:layoutManager → doplň app:layoutManager=" +
                        "\"org.fossify.commons.views.MyGridLayoutManager\" (alebo LinearLayoutManager)"
                }
            }
        }
        SourceTree.failIfAny("RecyclerView vo fast-scrolleri bez app:layoutManager", violations)
        check(checked > 0) { "Nenašiel som žiadny RecyclerView vo $FAST_SCROLLER – zmenil sa názov triedy?" }
    }

    private fun isRecycler(tag: String) = tag.endsWith("RecyclerView") && !tag.endsWith(FAST_SCROLLER)

    private companion object {
        const val FAST_SCROLLER = "RecyclerViewFastScroller"

        // dlh, rieši sa v 0.69 (formát „app/src/main/res/layout/x.xml:Tag"); dnes prázdne
        val DEBT = emptySet<String>()
    }
}
