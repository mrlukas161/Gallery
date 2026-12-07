package org.fossify.gallery.helpers

import android.content.Context
import org.fossify.gallery.clip.ClipSearch
import org.fossify.gallery.clip.DescriptionLogic
import org.fossify.gallery.clip.DescriptionNotice
import org.fossify.gallery.clip.DescriptionOutcome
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

    // scope = zúženie volajúceho (otvorený priečinok); null = celá knižnica
    fun search(context: Context, query: String, scope: ((String) -> Boolean)? = null): SmartSearchResult {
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
        val allowed: (String) -> Boolean = { visibility.isVisible(it) && (scope == null || scope(it)) }
        val exact = LinkedHashMap<String, MutableSet<ExactKind>>()
        fun add(paths: Collection<String>, kind: ExactKind) =
            paths.forEach { if (allowed(it)) exact.getOrPut(it) { LinkedHashSet() }.add(kind) }

        val personPaths = personMatches(context, nameWords)
        personPaths?.let { add(it, ExactKind.PERSON) }
        add(textMatches(context, whole), ExactKind.TEXT)
        add(qrMatches(context, whole), ExactKind.QR)

        // Dopyt sedí na meno osoby: hľadá sa človek, nie scéna — zhody podľa popisu by obrazovka aj tak
        // zahodila („peter -> mačky"), takže CLIP sa vôbec nespúšťa (ani viacjazyčný model ~500 MB do pamäte)
        // a riadok stavu nehlási „nepoznané" meno s diakritikou („Lukáš").
        val described = if (personPaths != null) {
            DescriptionOutcome.empty(DescriptionStatus.State.NOT_RUN)
        } else {
            ClipSearch.search(context, query, CLIP_MIN_COS, scope)
        }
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

// časti mriežky hľadania: presné zhody a pod nimi oddiel „Podobné podľa popisu"
data class GridParts<T>(val exact: List<T>, val described: List<T>) {
    // Výsledný zoznam: presné (už zoskupené obrazovkou), nadpis oddielu (null = bez nadpisu, napr. pri
    // vodorovnom posúvaní) a zhody podľa popisu v poradí podobnosti, bez delenia podľa dátumu.
    fun <R> compose(exactGrouped: List<R>, header: R?, map: (T) -> R): List<R> {
        val out = ArrayList<R>(exactGrouped.size + described.size + 1)
        out.addAll(exactGrouped)
        if (described.isNotEmpty()) {
            header?.let { out.add(it) }
            described.mapTo(out, map)
        }
        return out
    }
}

// Výsledok SmartSearch: presné zhody (cesta -> druhy) v poradí osoba, text, QR; zhody podľa popisu
// od najpodobnejšej (už po filtri viditeľnosti a priečinka, najviac CLIP_TOP_N) a stav hľadania podľa popisu.
data class SmartSearchResult(
    val exact: Map<String, Set<ExactKind>>,
    val described: List<ScoredPath>,
    val description: DescriptionStatus,
    val namedPerson: Boolean,
) {
    // Rozdelenie položiek mriežky (cesta, názov súboru; null = nie fotka) na dve časti obrazovky:
    //  - presné: zhoda v názve súboru alebo presná zhoda (osoba, text na fotke, QR) v poradí mriežky, názov
    //    začínajúci dopytom navrchu (ako doteraz; obrazovka ich ďalej zoskupí podľa dátumu),
    //  - podľa popisu: od najpodobnejšej, bez fotiek, ktoré už sú medzi presnými (nič sa neukáže dvakrát).
    // Keď dopyt sedí na meno osoby, podľa popisu sa nepridáva nič (hľadá sa človek, nie scéna — „peter -> mačky").
    fun <T> splitForGrid(items: List<T>, text: String, info: (T) -> Pair<String, String>?): GridParts<T> {
        val byPath = LinkedHashMap<String, Pair<T, String>>()
        items.forEach { item -> info(item)?.let { (path, name) -> byPath.putIfAbsent(path, item to name) } }
        val exactHits = byPath.entries
            .filter { (path, v) -> v.second.contains(text, true) || exact.containsKey(path) }
            .sortedBy { !it.value.second.startsWith(text, true) }
        val exactPaths = exactHits.mapTo(HashSet()) { it.key }
        val describedItems = if (namedPerson) {
            emptyList()
        } else {
            described.map { it.path }.distinct().filter { it !in exactPaths }.mapNotNull { byPath[it]?.first }
        }
        return GridParts(exactHits.map { it.value.first }, describedItems)
    }

    // Riadok stavu nad výsledkami (null = nie je čo povedať). Pri hľadaní osoby nikdy — zhody podľa popisu
    // sa vtedy neukazujú, takže hlásenie o modeli, nepoznanom slove či neúplnom indexe by len mýlilo.
    fun notice(multilingualPresent: Boolean): DescriptionNotice? =
        if (namedPerson) null else DescriptionLogic.notice(description, multilingualPresent)

    companion object {
        val EMPTY = SmartSearchResult(
            emptyMap(), emptyList(), DescriptionStatus(DescriptionStatus.State.NOT_RUN), false,
        )
    }
}
