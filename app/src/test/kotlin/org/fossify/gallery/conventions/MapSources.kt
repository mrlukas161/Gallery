package org.fossify.gallery.conventions

import java.io.File

/**
 * Spoločné pomôcky statických testov NavigationMapStaticTest a FunctionMapStaticTest: hľadanie id v XML,
 * obsluhy v kóde a textu v tele funkcie. Cesty kódu sú relatívne k `src/main/kotlin/org/fossify/gallery/`.
 */
object MapSources {

    private val idRegex = Regex("""android:id="@\+id/(\w+)"""")

    fun source(file: String): File = File(SourceTree.kotlinDir, "org/fossify/gallery/$file")

    fun text(file: String): String = source(file).let { if (it.exists()) it.readText() else "" }

    /** Id deklarované v `res/layout*` (dirPrefix = "layout") alebo `res/menu*` ("menu"). */
    fun declaredIds(dirPrefix: String): Set<String> =
        SourceTree.resFiles(dirPrefix).flatMap { file -> idRegex.findAll(file.readText()).map { it.groupValues[1] } }
            .toSet()

    /** Id z menu súboru [menuFile] (napr. menu_main.xml). */
    fun menuIds(menuFile: String): Set<String> = SourceTree.resFiles("menu").filter { it.name == menuFile }
        .flatMap { file -> idRegex.findAll(file.readText()).map { it.groupValues[1] } }.toSet()

    /** Meno vlastnosti ViewBinding pre id: settings_pc_server_holder → settingsPcServerHolder. */
    fun bindingName(id: String): String =
        id.split('_').mapIndexed { i, part -> if (i == 0) part else part.replaceFirstChar { it.uppercase() } }
            .joinToString("")

    /** Kód pohľad obsluhuje: `R.id.<id>` alebo vlastnosť ViewBinding `.<bindingName>`. */
    fun referencesView(code: String, id: String): Boolean =
        "R.id.$id" in code || Regex("""\.${bindingName(id)}\b""").containsMatchIn(code)

    /** Telo funkcie `fun <name>(` (prvý výskyt) podľa párovania zátvoriek; prázdne, ak funkcia nie je. */
    fun functionBody(code: String, name: String): String {
        val start = Regex("""fun\s+$name\s*\(""").find(code)?.range?.last ?: return ""
        val open = code.indexOf('{', start)
        if (open < 0) return ""
        var depth = 0
        for (i in open until code.length) {
            when (code[i]) {
                '{' -> depth++
                '}' -> if (--depth == 0) return code.substring(open, i + 1)
            }
        }
        return code.substring(open)
    }

    /** Chýbajúce texty: [needles] v súbore [file], prípadne len v tele funkcie [inFunction]. */
    fun missingNeedles(file: String, needles: List<String>, inFunction: String? = null): List<String> =
        missingIn(text(file), file, needles, inFunction)

    /** To isté ako [missingNeedles] nad hotovým textom [code] ([file] je len pre výpis). */
    fun missingIn(code: String, file: String, needles: List<String>, inFunction: String? = null): List<String> {
        val scope = if (inFunction == null) code else functionBody(code, inFunction)
        val where = if (inFunction == null) file else "$file › $inFunction()"
        return needles.filter { it !in scope }.map { "„$it“ nie je v $where" }
    }
}
