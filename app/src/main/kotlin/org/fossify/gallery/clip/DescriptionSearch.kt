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

// Čo povedať v riadku stavu nad výsledkami hľadania (DescriptionLogic.notice; null = nie je čo povedať).
sealed class DescriptionNotice {
    // nie je stiahnutý žiadny textový model — ťuk ho stiahne
    object ModelMissing : DescriptionNotice()

    // slová mimo slovníka, ktoré nespracoval ani viacjazyčný model; offerMultilingual = ponúknuť jeho stiahnutie
    data class UnknownWords(val words: List<String>, val offerMultilingual: Boolean) : DescriptionNotice()

    // spracovaných len indexed z total povolených fotiek
    data class Incomplete(val indexed: Int, val total: Int) : DescriptionNotice()
}

data class DescriptionOutcome(val matches: List<ScoredPath>, val status: DescriptionStatus) {
    companion object {
        fun empty(state: DescriptionStatus.State) = DescriptionOutcome(emptyList(), DescriptionStatus(state))
    }
}

object DescriptionLogic {
    private const val INCOMPLETE_MIN_MISSING = 20
    private const val INCOMPLETE_PERCENT_DIVISOR = 100 // 1 %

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

    // celok N pre „spracovaných X z N": povolené fotky, pri hľadaní v priečinku len tie z neho (scope)
    fun inScope(allowed: Set<String>, scope: ((String) -> Boolean)?): Set<String> =
        if (scope == null) allowed else allowed.filterTo(HashSet(), scope)

    // „Nájsť podobné fotky": fotky najpodobnejšie vektoru otvorenej fotky, od najpodobnejšej, bez nej samotnej;
    // prvých topN až po filtri (viditeľnosť). Bez prahu — vždy sa ukážu najbližšie fotky.
    fun similarTo(
        self: String,
        query: FloatArray,
        vectors: List<Pair<String, FloatArray>>,
        accept: (String) -> Boolean,
        topN: Int,
    ): List<ScoredPath> = select(rank(vectors, query, Float.NEGATIVE_INFINITY), { it != self && accept(it) }, topN)

    // Riadok stavu: najprv chýbajúci model, potom nepreložené slová (ak ich nespracoval viacjazyčný model),
    // nakoniec neúplný index. Chyby a nespustené hľadanie sa tu nehlásia (nie je čo ponúknuť).
    fun notice(status: DescriptionStatus, multilingualPresent: Boolean): DescriptionNotice? = when (status.state) {
        DescriptionStatus.State.MODEL_MISSING -> DescriptionNotice.ModelMissing
        DescriptionStatus.State.INDEX_EMPTY ->
            if (status.total > 0) DescriptionNotice.Incomplete(0, status.total) else null

        DescriptionStatus.State.OK ->
            if (status.unknownWords.isNotEmpty() && !status.multilingual) {
                DescriptionNotice.UnknownWords(status.unknownWords, !multilingualPresent)
            } else {
                incomplete(status)
            }

        else -> null
    }

    // Neúplný index sa hlási len pri zmysluplnom rozdiele: pár fotiek, ktoré sa nedajú prečítať (poškodený
    // súbor, nepodporovaný formát), sa nespracuje nikdy a riadok by inak ostal pri každom hľadaní natrvalo.
    private fun incompleteWorthTelling(indexed: Int, total: Int): Boolean =
        total > 0 && total - indexed > maxOf(INCOMPLETE_MIN_MISSING, total / INCOMPLETE_PERCENT_DIVISOR)

    private fun incomplete(status: DescriptionStatus): DescriptionNotice? =
        if (incompleteWorthTelling(status.indexed, status.total)) {
            DescriptionNotice.Incomplete(status.indexed, status.total)
        } else {
            null
        }

    private fun dot(a: FloatArray, b: FloatArray): Float {
        var s = 0f
        for (i in 0 until minOf(a.size, b.size)) s += a[i] * b[i]
        return s
    }
}
