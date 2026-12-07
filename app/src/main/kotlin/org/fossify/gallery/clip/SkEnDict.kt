package org.fossify.gallery.clip

import android.content.Context
import org.fossify.gallery.helpers.SearchTerms
import org.fossify.gallery.helpers.TextNormalizer
import java.io.BufferedReader
import java.io.InputStreamReader

// SK -> EN preklad dopytu pre anglický CLIP. Slovník (vyše 3 000 hesiel) je v assets/clip/sk_en.tsv,
// načíta sa lenivo pri prvom hľadaní podľa popisu a ostane v pamäti (~0,3 MB).
object SkEnDict {
    private const val ASSET = "clip/sk_en.tsv"

    @Volatile
    private var dict: SkEnDictionary? = null

    fun get(context: Context): SkEnDictionary {
        dict?.let { return it }
        return synchronized(this) {
            dict ?: load(context).also { dict = it }
        }
    }

    private fun load(context: Context): SkEnDictionary = try {
        context.applicationContext.assets.open(ASSET).use { ins ->
            BufferedReader(InputStreamReader(ins, Charsets.UTF_8)).useLines { SkEnDictionary(SkEnDictionary.parse(it)) }
        }
    } catch (ignored: java.io.IOException) {
        SkEnDictionary(emptyMap()) // bez slovníka: všetko ako nepreložené (rozhodne viacjazyčný model)
    }
}

// Čistá logika prekladu (SkEnDictTest). Greedy najdlhšia zhoda: frázy 3 a 2 slová, potom jedno slovo; každé
// slovo sa skúša presne a potom cez SkStemmer („s mikroskopom" -> with microscope). Predložky a spojky sú
// v slovníku (na -> on, pri -> near …). Neznáme slovo ostane v texte a vráti sa v `unknown` — podľa toho sa
// volí textový model (ClipSearch). Slovo, ktoré je celé v anglickom slovníku CLIP (isEnglish), neznáme nie je.
class SkEnDictionary(private val map: Map<String, String>) {
    data class Translation(val text: String, val unknown: List<String>)

    // slová, z ktorých sa skladajú frázy — kandidáti stemmera sa pre frázy skúšajú len medzi nimi
    private val phraseWords: Set<String> =
        map.keys.filter { it.contains(' ') }.flatMap { it.split(' ') }.toHashSet()

    val size: Int get() = map.size

    // preklad jedného (normalizovaného) slova cez stemmer, alebo null
    fun lookup(key: String): String? = SkStemmer.candidates(key).firstNotNullOfOrNull { map[it] }

    fun translate(query: String, isEnglish: (String) -> Boolean = { false }): Translation {
        val words = SPLIT.split(query).filter { it.isNotEmpty() }
        val keys = words.map { TextNormalizer.normalize(it, true) }
        val out = ArrayList<String>()
        val unknown = ArrayList<String>()
        var i = 0
        while (i < words.size) {
            val phrase = longestPhrase(keys, i)
            if (phrase != null) {
                out.add(phrase.second)
                i += phrase.first
                continue
            }
            val tr = lookup(keys[i])
            if (tr != null) {
                out.add(tr)
            } else {
                out.add(words[i])
                if (isUnknown(words[i], keys[i], isEnglish)) unknown.add(words[i].lowercase())
            }
            i++
        }
        return Translation(out.joinToString(" "), unknown.distinct())
    }

    // (počet slov, preklad) najdlhšej frázy od pozície i
    private fun longestPhrase(keys: List<String>, i: Int): Pair<Int, String>? {
        var span = minOf(MAX_PHRASE, keys.size - i)
        while (span >= 2) {
            val options = (i until i + span).map { idx ->
                SkStemmer.candidates(keys[idx]).filter { it in phraseWords }.take(PHRASE_OPTIONS)
            }
            if (options.none { it.isEmpty() }) {
                combine(options).firstNotNullOfOrNull { map[it] }?.let { return span to it }
            }
            span--
        }
        return null
    }

    private fun combine(options: List<List<String>>): Sequence<String> =
        options.fold(sequenceOf("")) { acc, list ->
            acc.flatMap { prefix -> list.asSequence().map { if (prefix.isEmpty()) it else "$prefix $it" } }
        }

    // významové slovo, ktoré slovník nepozná: nie spojka/predložka, nie číslo, nie anglické slovo
    private fun isUnknown(word: String, key: String, isEnglish: (String) -> Boolean): Boolean {
        if (SearchTerms.isStopWord(key) || key.all { it.isDigit() }) return false
        val ascii = word.all { it.code < ASCII_LIMIT }
        return !(ascii && isEnglish(key))
    }

    companion object {
        private val SPLIT = Regex("[^\\p{L}\\p{N}]+")
        private const val MAX_PHRASE = 3
        private const val PHRASE_OPTIONS = 3
        private const val ASCII_LIMIT = 128

        // riadky „kľúč TAB preklad"; # = komentár. Kľúč sa pre istotu normalizuje, pri duplicite platí prvý.
        fun parse(lines: Sequence<String>): Map<String, String> {
            val map = HashMap<String, String>()
            for (line in lines) {
                if (line.isBlank() || line.startsWith("#")) continue
                val tab = line.indexOf('\t')
                if (tab <= 0) continue
                val key = TextNormalizer.normalize(line.substring(0, tab), true).split(' ')
                    .filter { it.isNotEmpty() }.joinToString(" ")
                val value = line.substring(tab + 1).trim()
                if (key.isNotEmpty() && value.isNotEmpty()) map.putIfAbsent(key, value)
            }
            return map
        }
    }
}
