package org.fossify.gallery.conventions

import org.junit.Test

// ViewBinding stráži id pri kompilácii, findViewById(R.id.x) nie: id môže existovať len v inom layoute
// alebo v menu a v čase behu vráti null → NullPointerException. Test overí aspoň to, že id je v niektorom layoute.
class LayoutBindingIdsTest {

    @Test
    fun findViewByIdMieriNaIdZLayoutu() {
        val layoutIds = SourceTree.resFiles("layout")
            .flatMap { file -> ID_DECL.findAll(file.readText()).map { it.groupValues[1] }.toList() }
            .toSet()
        val violations = mutableListOf<String>()
        for (file in SourceTree.kotlinFiles) {
            val text = file.readText()
            for (match in FIND_VIEW.findAll(text)) {
                val id = match.groupValues[1]
                if (id !in layoutIds) {
                    violations += "${SourceTree.where(file, SourceTree.lineOf(text, match.range.first))}: " +
                        "findViewById(R.id.$id) – id nie je v žiadnom res/layout*/*.xml → oprav id alebo použi " +
                        "ViewBinding"
                }
            }
        }
        SourceTree.failIfAny("findViewById na neexistujúce id", violations)
    }

    private companion object {
        val ID_DECL = Regex("""@\+id/(\w+)""")

        // len R appky (nie android.R, org.fossify.commons.R ani R iných knižníc)
        val FIND_VIEW = Regex("""findViewById(?:<[^>]*>)?\(\s*(?<![\w.])R\.id\.(\w+)""")
    }
}
