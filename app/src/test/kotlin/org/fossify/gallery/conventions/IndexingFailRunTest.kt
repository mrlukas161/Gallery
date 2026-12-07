package org.fossify.gallery.conventions

import org.junit.Test
import java.io.File

// brana2: chyba ohlásená behom, ktorý používateľ zastavil (Zastaviť), nie je chyba — fail() to rozozná len
// podľa spustenia (Launch), ktoré chybu hlási. Každá funkcia IndexingService s parametrom `run: Launch`
// ho preto musí odovzdať do každého volania fail(…, run); inak by sa po Zastaviť znova zapisovala
// „Chyba: …: zastavené".
class IndexingFailRunTest {

    @Test
    fun failCallsPassRun() {
        val file = File(SourceTree.kotlinDir, "org/fossify/gallery/services/IndexingService.kt")
        // komentáre nahradené medzerami (posuny a čísla riadkov ostanú), aby „fail()" v texte komentára nerušilo
        val text = COMMENT.replace(file.readText()) { " ".repeat(it.value.length) }
        val violations = mutableListOf<String>()
        val checked = mutableSetOf<String>()
        for (fn in FUN.findAll(text)) {
            val body = bodyWithRun(text, fn) ?: continue
            for (call in FAIL_CALL.findAll(text, body.first).takeWhile { it.range.first <= body.last }) {
                val argsEnd = closing(text, call.range.last, '(', ')')
                val lastArg = topLevelArgs(text.substring(call.range.last + 1, argsEnd)).lastOrNull()
                checked += fn.groupValues[1]
                if (lastArg != "run" && lastArg != "run = run") {
                    violations += "${SourceTree.where(file, SourceTree.lineOf(text, call.range.first))}: " +
                        "${fn.groupValues[1]} volá fail bez run → pridaj run ako posledný argument"
                }
            }
        }
        SourceTree.failIfAny("Volania fail() bez spustenia (run)", violations)
        check(checked.containsAll(listOf("runClip", "runClipMl", "skipMetered"))) {
            "Nenašiel som volania fail v runClip, runClipMl a skipMetered (našiel som $checked) – zmenil sa kód?"
        }
    }

    // brana4: pravidlá batérie platia len pre automaticky spustené behy — reťaz sa ich pri ručnom spustení
    // nepýta (allowedNow len pri run.auto) a onBatteryChanged zastaví len úlohu z autoRunning
    @Test
    fun batteryRulesOnlyForAutoRuns() {
        val file = File(SourceTree.kotlinDir, "org/fossify/gallery/services/IndexingService.kt")
        val text = COMMENT.replace(file.readText()) { " ".repeat(it.value.length) }
        check("allowed = ::allowedNow" !in text) {
            "IndexingService: reťaz sa pýta pravidiel batérie aj pri ručnom spustení → allowed = { !run.auto || … }"
        }
        check("!run.auto || allowedNow(" in text) { "IndexingService.chain: nenašiel som !run.auto || allowedNow(…)" }
        check("batteryRuleApplies(" in text) { "IndexingService.onBatteryChanged: nenašiel som batteryRuleApplies" }
    }

    // telo (blok { … }) funkcie s parametrom `run: Launch`; null = iný parameter alebo telo vo výraze (= …),
    // kde by nájdená zložená zátvorka patrila až ďalšej funkcii
    private fun bodyWithRun(text: String, fn: MatchResult): IntRange? {
        val paramsEnd = closing(text, fn.range.last, '(', ')')
        val bodyStart = text.indexOf('{', paramsEnd)
        val hasRun = RUN_PARAM.containsMatchIn(text.substring(fn.range.last + 1, paramsEnd))
        if (!hasRun || bodyStart < 0 || '=' in text.substring(paramsEnd, bodyStart)) return null
        return bodyStart..closing(text, bodyStart, '{', '}')
    }

    // index uzatváracej zátvorky k otváracej na pozícii open
    private fun closing(text: String, open: Int, left: Char, right: Char): Int {
        var depth = 0
        for (i in open until text.length) {
            when (text[i]) {
                left -> depth++
                right -> if (--depth == 0) return i
            }
        }
        error("Neuzavretá zátvorka od ${SourceTree.lineOf(text, open)}")
    }

    // argumenty oddelené čiarkou na najvyššej úrovni (bez vnorených volaní)
    private fun topLevelArgs(args: String): List<String> {
        val out = mutableListOf<String>()
        var depth = 0
        var start = 0
        args.forEachIndexed { i, c ->
            when (c) {
                '(', '{', '[' -> depth++
                ')', '}', ']' -> depth--
                ',' -> if (depth == 0) {
                    out += args.substring(start, i).trim()
                    start = i + 1
                }
            }
        }
        out += args.substring(start).trim()
        return out.filter { it.isNotEmpty() }
    }

    private companion object {
        val COMMENT = Regex("""(?<!:)//[^\n]*""")
        val FUN = Regex("""\bfun\s+(\w+)\s*\(""")
        val RUN_PARAM = Regex("""\brun\s*:\s*Launch\b""")
        val FAIL_CALL = Regex("""(?<!fun\s)\bfail\(""")
    }
}
