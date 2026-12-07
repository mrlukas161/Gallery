package org.fossify.gallery.helpers

import android.content.Context
import org.fossify.gallery.clip.ClipSearch
import org.fossify.gallery.clip.DescriptionLogic
import org.fossify.gallery.clip.DescriptionStatus
import org.fossify.gallery.clip.ScoredPath
import org.fossify.gallery.faces.OcrDatabase
import org.fossify.gallery.faces.PeopleDatabase
import org.fossify.gallery.faces.PeopleIndex
import org.fossify.gallery.faces.QrDatabase

// Rozšírenie ŠTANDARDNÉHO hľadania galérie (okrem názvu súboru, ten rieši obrazovka). Výsledok má dve časti:
//  - PRESNÉ zhody s druhom (meno osoby, text na fotke, QR kód),
//  - zhody PODĽA POPISU (CLIP) zvlášť, zoradené podľa podobnosti, so stavom (chýba model, prázdny index,
//    spracovaných X z N, nepreložené slová, použitý model).
// Podľa popisu sa hľadá vždy, keď to ide — aj keď existujú presné zhody (predtým ju jediná OCR/QR zhoda
// „mikroskop" na krabici úplne vypla). Obrazovka ich drží oddelene, takže „podobné" fotky nezaplavia presné
// (spätná väzba „napísal som peter a dostal som mačky").
// Všetko prejde spoločným filtrom viditeľnosti (Visibility) a voliteľným filtrom volajúceho (otvorený priečinok);
// prvých CLIP_TOP_N zhôd podľa popisu sa vyberá až PO týchto filtroch.
object SmartSearch {

    // posledný hľadaný výraz — TextSelectActivity ním predznačí nájdené slová priamo na fotke
    @Volatile
    var lastQuery: String = ""

    private const val CLIP_MIN_COS = 0.23f
    private const val CLIP_TOP_N = 40

    fun search(context: Context, query: String, accept: (String) -> Boolean = { true }): SmartSearchResult {
        // dopyt si zapamätaj TU — jedno miesto pre všetky vstupy hľadania (hlavná lupa,
        // mriežka, Dokumenty), aby predznačenie slov na fotke fungovalo odvšadiaľ;
        // prázdny dopyt zvýraznenie zruší (nezvýrazňuje sa staré slovo z minula)
        lastQuery = query.trim()
        val normalized = TextNormalizer.normalize(query, true)
        // spojky/predložky („pes a mačka“) sa neporovnávajú nikde — inak „a“ sedí takmer na všetko
        val nameWords = SearchTerms.meaningful(SearchTerms.split(normalized))
        if (nameWords.isEmpty()) return SmartSearchResult.EMPTY
        // OCR a QR celé slová („alza.sk", dátum, číslo faktúry) — nález 7
        val whole = SearchTerms.meaningful(SearchTerms.wholeTokens(normalized))

        val visibility = Visibility(context)
        val allowed: (String) -> Boolean = { visibility.isVisible(it) && accept(it) }
        val exact = LinkedHashMap<String, MutableSet<ExactKind>>()
        fun add(paths: Collection<String>, kind: ExactKind) =
            paths.forEach { if (allowed(it)) exact.getOrPut(it) { LinkedHashSet() }.add(kind) }

        val personPaths = personMatches(context, nameWords)
        personPaths?.let { add(it, ExactKind.PERSON) }
        add(textMatches(context, whole), ExactKind.TEXT)
        add(qrMatches(context, whole), ExactKind.QR)

        val described = ClipSearch.search(context, query, CLIP_MIN_COS)
        return SmartSearchResult(
            exact = exact,
            described = DescriptionLogic.select(described.matches, allowed, CLIP_TOP_N),
            description = described.status,
            namedPerson = personPaths != null,
        )
    }

    // 1) Osoby: celé slovo mena alebo jeho slovenský tvar (SearchTerms), nie podreťazec („les“ ≠ Aleš).
    // null = dopyt nesedí na meno žiadnej osoby.
    private fun personMatches(context: Context, words: List<String>): Set<String>? = try {
        val persons = PeopleDatabase.getInstance(context).PeopleDao().getPersons()
        val matchedIds = persons.filter { p ->
            val n = TextNormalizer.normalize(p.name ?: "", true)
            n.isNotEmpty() && words.any { t -> SearchTerms.nameMatches(n, t) }
        }.mapNotNull { it.id }.toHashSet()
        if (matchedIds.isEmpty()) {
            null
        } else {
            // C9: fotky osoby z jedného zdroja pravdy (ručne aj automaticky zaradené, rovnako ako v Ľuďoch)
            PeopleIndex.get(context).photoPersons
                .filter { (_, pids) -> pids.any { matchedIds.contains(it) } }
                .keys
        }
    } catch (ignored: Exception) {
        null
    }

    // 2) OCR: fotka pasuje, ak jej text obsahuje VŠETKY slová (prienik)
    private fun textMatches(context: Context, words: List<String>): Set<String> = try {
        val ocr = OcrDatabase.getInstance(context).OcrDao()
        words.map { ocr.search(it).toHashSet() }
            .reduceOrNull { a, b -> a.intersect(b).toHashSet() } ?: emptySet()
    } catch (ignored: Exception) {
        emptySet()
    }

    // 3) QR/čiarový kód: obsah kódu obsahuje niektoré slovo
    private fun qrMatches(context: Context, words: List<String>): Set<String> = try {
        val qr = QrDatabase.getInstance(context).QrDao()
        SearchTerms.forQr(words).flatMapTo(LinkedHashSet()) { qr.search(it) }
    } catch (ignored: Exception) {
        emptySet()
    }
}

// druh presnej zhody
enum class ExactKind { PERSON, TEXT, QR }

// Výsledok SmartSearch: presné zhody (cesta -> druhy) v poradí osoba, text, QR; zhody podľa popisu
// od najpodobnejšej (už po filtri viditeľnosti a priečinka, najviac CLIP_TOP_N) a stav hľadania podľa popisu.
data class SmartSearchResult(
    val exact: Map<String, Set<ExactKind>>,
    val described: List<ScoredPath>,
    val description: DescriptionStatus,
    val namedPerson: Boolean,
) {
    // Poradie fotiek pre jednu mriežku, kým obrazovka nemá sekcie: presné zhody, potom podľa popisu od
    // najpodobnejšej. Keď dopyt sedí na meno osoby, „podobné" fotky sa nepridávajú (hľadá sa človek, nie scéna).
    fun rankForGrid(): Map<String, Int> {
        val rank = LinkedHashMap<String, Int>()
        exact.keys.forEach { rank.putIfAbsent(it, rank.size) }
        if (!namedPerson) described.forEach { rank.putIfAbsent(it.path, rank.size) }
        return rank
    }

    // Položky mriežky (cesta, názov súboru; null = nie fotka) pre jednu mriežku: zhoda v názve súboru alebo
    // vo výsledku. Navrchu názov začínajúci dopytom, potom ostatné zhody názvu, presné zhody a podľa popisu
    // od najpodobnejšej; rovnaké poradie ostáva ako v mriežke (stabilné triedenie).
    fun <T> forGrid(items: List<T>, text: String, info: (T) -> Pair<String, String>?): ArrayList<T> {
        val rank = rankForGrid()
        val hits = items.mapNotNull { item ->
            info(item)?.let { (path, name) ->
                if (name.contains(text, true) || rank.containsKey(path)) Triple(item, path, name) else null
            }
        }
        val sorted = hits.sortedWith(
            compareBy<Triple<T, String, String>>({ !it.third.startsWith(text, true) }, { rank[it.second] ?: -1 })
        )
        return sorted.mapTo(ArrayList(sorted.size)) { it.first }
    }

    companion object {
        val EMPTY = SmartSearchResult(
            emptyMap(), emptyList(), DescriptionStatus(DescriptionStatus.State.NOT_RUN), false,
        )
    }
}
