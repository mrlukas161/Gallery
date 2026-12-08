package org.fossify.gallery.conventions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// brana069 krok 2 bod 1.2: skrytie priečinka súborom .nomedia sa z nastavení vyčítať nedá – hlavná obrazovka ho
// zistí len z počítadla NoMediaChanges v podpise viditeľnosti. Každá funkcia v app/src/main, ktorá .nomedia
// vytvára alebo maže, preto zvyšuje počítadlo (`NoMediaChanges.bump()`); ostatné miesta idú cez addNoMedia
// a removeNoMedia, ktoré ho zvyšujú. Čítanie .nomedia (Visibility, MediaFetcher, prehliadač) počítadlo nemení.
class NoMediaCounterTest {

    @Test
    fun kazdyZapisNomediaZvysiPocitadlo() {
        val writers = SourceTree.kotlinFiles.flatMap { file ->
            writers(file.readText()).map { "${SourceTree.rel(file)} › ${it.name}()" to it }
        }
        val names = writers.map { it.second.name }
        assertTrue("stráž nenašla addNoMedia ani removeNoMedia: $names", names.containsAll(FUNNELS))
        val missing = writers.filter { (_, fn) -> BUMP !in fn.body }.map { it.first }
        SourceTree.failIfAny("Vytvára alebo maže .nomedia bez $BUMP", missing)
    }

    @Test
    fun addNoMediaARemoveNoMediaZvysujuPocitadlo() {
        val code = MapSources.text("extensions/Activity.kt")
        for (name in FUNNELS) {
            val body = functions(code).firstOrNull { it.name == name }?.body
            assertTrue("$name nie je v extensions/Activity.kt", body != null)
            assertTrue("$name nezvyšuje počítadlo .nomedia", BUMP in body.orEmpty())
        }
    }

    // poistka poistky: pôvodné addNoMedia z 0.69.0 stráž nájde, opravené nie; čítanie .nomedia nie je zápis
    @Test
    fun strazNajdePovodnyKod() {
        val old = "fun BaseSimpleActivity.addNoMedia(path: String, callback: () -> Unit) {\n" +
            "    val file = File(path, NOMEDIA)\n    if (file.createNewFile()) {\n        callback()\n    }\n}\n"
        assertEquals(listOf("addNoMedia"), writers(old).filter { BUMP !in it.body }.map { it.name })
        val fixed = old.replace("callback()", "NoMediaChanges.bump()\n        callback()")
        assertEquals(emptyList<String>(), writers(fixed).filter { BUMP !in it.body }.map { it.name })
        val read = "fun hidden(folder: String) = File(folder, NOMEDIA).exists()\n" +
            "fun scan(dir: File) {\n    val n = dir.list()?.any { it == \".nomedia\" }\n}\n"
        assertEquals(emptyList<String>(), writers(read).map { it.name })
        val lambda = "fun x() {\n    ensureBackgroundThread { File(p, NOMEDIA).delete() }\n}\n"
        assertEquals(listOf("x"), writers(lambda).map { it.name })
    }

    private class Fn(val name: String, val body: String)

    // funkcie, ktorých telo spomína .nomedia a zapisuje do súborov
    private fun writers(code: String): List<Fn> = functions(code).filter { fn ->
        NOMEDIA.containsMatchIn(fn.body) && WRITE.containsMatchIn(fn.body)
    }

    // funkcie s telom; pri vnorených funkciách stačí vonkajšia (obsahuje aj vnútornú)
    private fun functions(code: String): List<Fn> = FUN.findAll(code).mapNotNull { match ->
        body(code, match.range.last)?.let { Fn(match.groupValues[1], it) }
    }.toList()

    // za zoznamom parametrov na tom istom riadku: `{` = telo v bloku, `=` = výraz (po koniec bloku za ním alebo
    // po koniec riadku); bez nich je to deklarácia bez tela
    private fun body(code: String, paramsOpen: Int): String? {
        val close = pairOf(code, paramsOpen, '(', ')')
        val lineEnd = code.indexOf('\n', close).takeIf { it >= 0 } ?: code.length
        val rest = code.substring(close + 1, lineEnd)
        val brace = rest.indexOf('{')
        val eq = rest.indexOf('=')
        return when {
            brace >= 0 && (eq < 0 || brace < eq) -> blockAt(code, close + 1 + brace, close + 1 + brace)
            eq < 0 -> null
            rest.indexOf('{', eq) >= 0 -> blockAt(code, close + 1 + eq, close + 1 + rest.indexOf('{', eq))
            else -> rest.substring(eq)
        }
    }

    private fun blockAt(code: String, from: Int, open: Int): String =
        code.substring(from, pairOf(code, open, '{', '}') + 1)

    private fun pairOf(code: String, open: Int, left: Char, right: Char): Int {
        var depth = 0
        for (i in open until code.length) {
            when (code[i]) {
                left -> depth++
                right -> if (--depth == 0) return i
            }
        }
        return code.length - 1
    }

    private companion object {
        const val BUMP = "NoMediaChanges.bump()"
        val FUNNELS = listOf("addNoMedia", "removeNoMedia")
        val FUN = Regex("""\bfun\s+(?:<[^>]*>\s*)?(?:[\w.<>?]+\.)?(\w+)\s*\(""")
        val NOMEDIA = Regex("""\bNOMEDIA\b|"\.nomedia"""")
        val WRITE = Regex(
            """\.createNewFile\(|\.createFile\(|\.delete\(\)|\.deleteRecursively\(|tryDeleteFileDirItem\(|""" +
                """\bdeleteFiles?\(|\.writeText\(|\.writeBytes\(|\.renameTo\(|FileOutputStream\(|\.outputStream\(""",
        )
    }
}
