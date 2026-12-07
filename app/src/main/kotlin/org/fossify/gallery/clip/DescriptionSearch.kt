package org.fossify.gallery.clip

// Hľadanie podľa popisu (CLIP) — typy výsledku a čistá logika bez Androidu (DescriptionSearchTest).

// zhoda podľa popisu: cesta fotky + kosínusová podobnosť s dopytom
data class ScoredPath(val path: String, val score: Float)

// textový model, ktorým sa dopyt previedol na vektor
enum class TextModel { ENGLISH, MULTILINGUAL }

// Stav hľadania podľa popisu — obrazovka podľa neho povie, prečo nič nenašlo alebo čo chýba.
// indexed / total = spracované z povolených fotiek (IndexScope: bez zamknutých a vylúčených priečinkov).
data class DescriptionStatus(
    val state: State,
    val indexed: Int = 0,
    val total: Int = 0,
    val unknownWords: List<String> = emptyList(),
    val multilingual: Boolean = false,
) {
    enum class State {
        OK,            // hľadalo sa (aj keď nič nenašlo)
        NOT_RUN,       // dopyt bez významového slova alebo príliš krátky
        MODEL_MISSING, // nie je stiahnutý žiadny textový model
        MODEL_FAILED,  // model je na disku, ale nenačítal sa alebo dopyt nespracoval
        INDEX_EMPTY,   // žiadna fotka ešte nie je spracovaná
        ERROR,         // neočakávaná chyba (databáza…)
    }
}

data class DescriptionOutcome(val matches: List<ScoredPath>, val status: DescriptionStatus) {
    companion object {
        fun empty(state: DescriptionStatus.State) = DescriptionOutcome(emptyList(), DescriptionStatus(state))
    }
}

object DescriptionLogic {
    // Poradie textových modelov (prvý, ktorý dopyt spracuje, vyhrá):
    //  - všetky významové slová sú v slovníku -> anglický preklad do pôvodného modelu (najpresnejšie),
    //  - inak viacjazyčný model, ak je stiahnutý (rozumie aj slovám mimo slovníka),
    //  - inak to, čo je (nepreložené slová oznámi stav).
    fun modelOrder(allKnown: Boolean, englishPresent: Boolean, multilingualPresent: Boolean): List<TextModel> {
        val order = ArrayList<TextModel>(2)
        if (allKnown && englishPresent) order.add(TextModel.ENGLISH)
        if (multilingualPresent) order.add(TextModel.MULTILINGUAL)
        if (englishPresent && TextModel.ENGLISH !in order) order.add(TextModel.ENGLISH)
        return order
    }

    // všetky fotky nad prahom, od najpodobnejšej (vektory sú L2-normalizované -> skalárny súčin = kosínus)
    fun rank(vectors: List<Pair<String, FloatArray>>, query: FloatArray, minCos: Float): List<ScoredPath> =
        vectors.asSequence()
            .map { (path, v) -> ScoredPath(path, dot(query, v)) }
            .filter { it.score >= minCos }
            .sortedByDescending { it.score }
            .toList()

    // prvých topN až PO filtri (viditeľnosť, otvorený priečinok) — inak by skryté fotky ubrali miesto
    // viditeľným a v priečinku by ostali len tie, ktoré sa náhodou dostali do top-N celej knižnice
    fun select(ranked: List<ScoredPath>, accept: (String) -> Boolean, topN: Int): List<ScoredPath> =
        ranked.asSequence().filter { accept(it.path) }.take(topN).toList()

    // koľko spracovaných fotiek je v povolenom rozsahu (index môže mať riadky práve zamknutého priečinka)
    fun coverage(indexedPaths: Iterable<String>, allowed: Set<String>): Int = indexedPaths.count { it in allowed }

    private fun dot(a: FloatArray, b: FloatArray): Float {
        var s = 0f
        for (i in 0 until minOf(a.size, b.size)) s += a[i] * b[i]
        return s
    }
}
