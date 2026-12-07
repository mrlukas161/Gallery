package org.fossify.gallery.conventions

import org.junit.Test

// Položka menu bez obsluhy je nefunkčná funkcia: ťuk na ňu nič neurobí. Každé android:id z res/menu
// musí mať v src/main/kotlin aspoň jedno použitie R.id.<id> (vetva v onMenuItemClick / actionItemPressed…).
class MenuHandlersTest {

    @Test
    fun kazdaPolozkaMenuMaObsluhuVKode() {
        val code = SourceTree.kotlinFiles.joinToString("\n") { it.readText() }
        val violations = mutableListOf<String>()
        for (file in SourceTree.resFiles("menu")) {
            for (el in XmlScan.elements(file)) {
                val id = el.attrs["android:id"]?.substringAfter("/") ?: continue
                if (id in DEBT) continue
                if (!Regex("""\bR\.id\.$id\b""").containsMatchIn(code)) {
                    violations += "${SourceTree.where(file, el.line)}: položka @id/$id nemá v kóde žiadne R.id.$id → " +
                        "doplň obsluhu (when vetvu v menu handleri) alebo položku z menu odstráň"
                }
            }
        }
        SourceTree.failIfAny("Položky menu bez obsluhy", violations)
    }

    private companion object {
        // dlh, rieši sa v 0.69: id → dôvod (napr. upstream menu, ktoré appka nenafukuje); dnes prázdne
        val DEBT: Map<String, String> = emptyMap()
    }
}
