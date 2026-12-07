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
// Kľúče sú bez diakritiky; kľúč s diakritikou (šteňa, laň, pás) rozlišuje slovo, ktoré by bez nej splynulo
// s iným heslom (stena, lano, pas) — skúša sa len pre slovo dopytu napísané s diakritikou, a to ako prvý.
// Preklad „-" (NOT_A_FORM) = slovo nie je tvarom iného hesla (meno: lukas, lucia) — ostane nepreložené ako
// neznáme slovo, stemmer ho nezvedie na luk/lukach (bow, meadow).
class SkEnDictionary(private val map: Map<String, String>) {
    data class Translation(val text: String, val unknown: List<String>)

    // slová, z ktorých sa skladajú frázy — kandidáti stemmera sa pre frázy skúšajú len medzi nimi
    private val phraseWords: Set<String> =
        map.keys.filter { it.contains(' ') }.flatMap { it.split(' ') }.toHashSet()

    // kľúče s diakritikou (len jednotlivé slová)
    private val accented: Map<String, String> = map.filterKeys { key -> !isAscii(key) }

    val size: Int get() = map.size

    // preklad jedného (normalizovaného) slova cez stemmer, alebo null
    fun lookup(key: String): String? =
        SkStemmer.candidates(key).firstNotNullOfOrNull { map[it] }?.takeIf { it != NOT_A_FORM }

    // slovo s diakritikou: najprv kľúč s diakritikou (aj cez stemmer), až potom bez nej
    private fun lookupWord(word: String, key: String): String? {
        val lower = word.lowercase()
        if (accented.isNotEmpty() && lower != key) {
            SkStemmer.candidates(lower).firstNotNullOfOrNull { accented[it] }?.let { return it }
        }
        return lookup(key)
    }

    fun translate(query: String, isEnglish: (String) -> Boolean = { false }): Translation {
        val words = SPLIT.split(query).filter { it.isNotEmpty() }
        val keys = words.map { TextNormalizer.normalize(it, true) }
        if (keepsEnglish(words, keys, isEnglish)) return Translation(words.joinToString(" "), emptyList())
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
            val tr = lookupWord(words[i], keys[i])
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
        return !(isAscii(word) && isEnglish(key))
    }

    // Dopyt z aspoň dvoch slov napísaný po anglicky („red box", „old plane", „wine list") sa neprekladá:
    // má aspoň jedno jasne anglické slovo a žiadne jasne slovenské. Jedno slovo sa nerozlíši („plane" je aj
    // tvar slova plán) — tam má slovenčina prednosť ako doteraz.
    internal fun keepsEnglish(words: List<String>, keys: List<String>, isEnglish: (String) -> Boolean): Boolean {
        if (words.size < 2) return false
        var english = false
        for (i in words.indices) {
            val known = lookupWord(words[i], keys[i]) != null
            if (known && clearlySlovak(words[i], keys[i], isEnglish)) return false
            if (!known && clearlyEnglish(words[i], keys[i], isEnglish)) english = true
        }
        return english
    }

    // slovo, ktoré slovník nevie preložiť a je celým tokenom CLIP (nie číslo)
    private fun clearlyEnglish(word: String, key: String, isEnglish: (String) -> Boolean): Boolean =
        isAscii(word) && key.any { it.isLetter() } && isEnglish(key)

    // slovo, ktoré slovník vie preložiť a anglické byť nemôže (diakritika, nie je celým tokenom CLIP,
    // slovenská predložka/spojka), alebo heslo slovníka s iným prekladom, ktoré nie je bežným anglickým
    // slovom („pes max", „auto tesla", „dom ikea" sú slovenské dopyty, hoci pes/auto/dom sú tokeny CLIP)
    private fun clearlySlovak(word: String, key: String, isEnglish: (String) -> Boolean): Boolean =
        !isAscii(word) || !isEnglish(key) || key in FUNCTION_WORDS || slovakHeadword(key)

    // presné heslo (nie tvar cez stemmer — „plane" ostáva nerozhodné) s prekladom iným než ono samo
    private fun slovakHeadword(key: String): Boolean {
        val tr = map[key] ?: return false
        return tr != key && tr != NOT_A_FORM && key !in ENGLISH_HOMOGRAPHS
    }

    companion object {
        private val SPLIT = Regex("[^\\p{L}\\p{N}]+")
        private const val MAX_PHRASE = 3
        private const val PHRASE_OPTIONS = 3
        private const val ASCII_LIMIT = 128

        // slovenské predložky a spojky, ktoré slovník prekladá — v dopyte znamenajú slovenčinu, aj keď sú
        // zároveň tokenom CLIP („a", „do", „so")
        private val FUNCTION_WORDS = setOf(
            "a", "i", "aj", "na", "pri", "v", "vo", "s", "so", "pod", "nad", "za", "pred", "do", "od", "z", "zo",
            "k", "ku", "po", "o", "u", "bez", "medzi", "cez", "ani", "alebo", "ale", "ci", "pre", "okolo", "vedla",
            "oproti", "ze", "ako",
        )

        // heslá slovníka, ktoré sú zároveň bežným anglickým slovom alebo menom — v dopyte nič neprezrádzajú
        // („red box", „wine list", „red pen", „most beautiful"); ostatné heslá, ktoré sú tokenom CLIP
        // (pes, psa, auto, dom, more, les, mama, strom, kino…), znamenajú slovenský dopyt
        internal val ENGLISH_HOMOGRAPHS = setOf(
            "album", "armada", "box", "cop", "copy", "cyprus", "daniel", "den", "drink", "formula", "had",
            "host", "index", "jar", "kurt", "lad", "lama", "list", "los", "luke", "mast", "meter", "metro",
            "mince", "mixer", "monitor", "most", "motor", "notebook", "opera", "pan", "paprika", "pen", "plot",
            "podium", "pole", "puzzle", "ram", "regal", "rifle", "rosa", "sad", "sam", "santa", "sane", "senior",
            "sip", "smoking", "sob", "stan", "start", "step", "sup", "surf", "tandem", "text", "tram",
            "transparent", "veteran", "wellness",
        )

        // preklad „-" v TSV: slovo nie je tvarom iného hesla, nepreloží sa
        private const val NOT_A_FORM = "-"

        private fun isAscii(s: String) = s.all { it.code < ASCII_LIMIT }

        // riadky „kľúč TAB preklad"; # = komentár. Kľúč sa pre istotu zmenší a zbaví nadbytočných medzier
        // (diakritika ostáva — kľúč s ňou je zámerný), pri duplicite platí prvý.
        fun parse(lines: Sequence<String>): Map<String, String> {
            val map = HashMap<String, String>()
            for (line in lines) {
                val tab = if (line.isBlank() || line.startsWith("#")) -1 else line.indexOf('\t')
                if (tab <= 0) continue
                val key = TextNormalizer.normalize(line.substring(0, tab), false).split(' ')
                    .filter { it.isNotEmpty() }.joinToString(" ")
                val value = line.substring(tab + 1).trim()
                if (key.isNotEmpty() && value.isNotEmpty()) map.putIfAbsent(key, value)
            }
            return map
        }
    }
}
