package org.fossify.gallery.activities.main

import org.fossify.gallery.helpers.HomeStats
import org.fossify.gallery.helpers.Memories

/**
 * Zdieľaný stav hlavnej obrazovky (audit-2 kap. 3.2). Vlastní ho MainActivity, karty ho dostanú. Drží hotové
 * výsledky ťažkých výpočtov (Fotky, Spomienka, počty Podobné a duplikáty, počty na Hľadať) s ich brzdami.
 *
 * Udalosti [libraryChanged] a [visibilityChanged] cache len OZNAČIA za neplatnú; ťažký výpočet spustí až
 * `onShown` karty, ktorá je na obrazovke. Ku každej cache si držiak pamätá `config.shouldShowHidden`, s ktorou
 * vznikla ([syncShowHidden] ju porovná s aktuálnou hodnotou – objekt Config sa tu nedrží, číta sa vždy čerstvo).
 */
class MainScreenState {

    /** Pamäť jedného výpočtu: kedy vznikol, s akým zobrazením skrytých a či ho udalosť zneplatnila. */
    class Cache(private val maxAgeMs: Long) {
        var computedAt = 0L
            private set
        var createdShowHidden = false
            private set
        var invalidated = false
            private set

        // výpočet práve beží na pozadí (druhý sa nespúšťa)
        var running = false

        fun stamp(now: Long, showHidden: Boolean) {
            computedAt = now
            createdShowHidden = showHidden
            invalidated = false
        }

        fun invalidate() {
            invalidated = true
        }

        fun isValid(now: Long, nowShowHidden: Boolean): Boolean =
            MainScreenRules.isCacheValid(computedAt, createdShowHidden, invalidated, now, nowShowHidden, maxAgeMs)

        /** Prepočítať? Pri neplatnej cache vždy (aj pred uplynutím brzdy), inak až po brzde. */
        fun needsRefresh(now: Long, nowShowHidden: Boolean): Boolean = !isValid(now, nowShowHidden)

        /** Zneplatní cache, ktorá vznikla s iným zobrazením skrytých. */
        fun syncShowHidden(nowShowHidden: Boolean) {
            if (computedAt > 0 && createdShowHidden != nowShowHidden) {
                invalidated = true
            }
        }
    }

    /** výber pre inú appku (PICK, GET_CONTENT, tapeta): na obrazovke len Priečinky */
    var isPickMode = false

    /** núdzový režim (A35): nastavenie kariet zlyhalo, ostali len Priečinky */
    var emergency = false

    /** Viac ukazuje „spracované, chýba model" – ťuk vtedy stiahne model, nie celé spracovanie */
    @Volatile
    var clipModelMissing = false

    // Fotky: zoznam ciest je ten istý objekt, ktorý drží adaptér mriežky (mení sa cez updateItems).
    // Fotky nemajú brzdu pri prepnutí karty – prenačítajú sa po udalosti alebo po RECENT_CACHE_MAX_AGE mimo appky.
    val photos = Cache(Long.MAX_VALUE)
    var recentPaths: MutableList<String> = ArrayList()
    var photosCapReached = false

    // karta Spomienka na Fotkách (Memories.build číta celý MediaStore)
    val memories = Cache(HOME_MEMORIES_MIN_INTERVAL)
    var memoryList: List<Memories.Memory>? = null

    // Podobné a duplikáty vo Viac (HomeStats.compute prechádza celý pHash index)
    val stats = Cache(HOME_CLEANUP_MIN_INTERVAL)
    var homeStats: HomeStats.Result? = null

    // počty na karte Hľadať (rovnaká brzda ako dnešné Preskúmať)
    val searchCounts = Cache(HOME_CLEANUP_MIN_INTERVAL)

    /** MainActivity obnoví kartu, ktorá je práve na obrazovke (len keď je aktivita na popredí). */
    var onInvalidated: (() -> Unit)? = null

    /** Knižnica sa zmenila (nové alebo zmazané médiá): Fotky sa prenačítajú, ostatné počty s pôvodnou brzdou. */
    fun libraryChanged() {
        photos.invalidate()
        onInvalidated?.invoke()
    }

    /**
     * Zmenilo sa, čo sa smie ukázať (dočasne zobrazené skryté, skrytie, vylúčenie alebo zamknutie priečinka):
     * všetky cache sa prepočítajú pri najbližšom zobrazení karty bez ohľadu na brzdu.
     */
    fun visibilityChanged() {
        allCaches().forEach { it.invalidate() }
        onInvalidated?.invoke()
    }

    /** Porovná zobrazenie skrytých, s ktorým cache vznikli, s aktuálnym (aj samočinné vypnutie dočasne skrytých). */
    fun syncShowHidden(nowShowHidden: Boolean) {
        allCaches().forEach { it.syncShowHidden(nowShowHidden) }
    }

    private fun allCaches() = listOf(photos, memories, stats, searchCounts)

    companion object {
        // „Podobné a duplikáty" prechádza celý pHash index — neprepočítavame ho častejšie ako raz za pol minúty
        const val HOME_CLEANUP_MIN_INTERVAL = 30_000L

        // Spomienky prechádzajú celý MediaStore — výsledok držíme 30 minút
        const val HOME_MEMORIES_MIN_INTERVAL = 30 * 60_000L

        // cache Fotiek: po tomto čase mimo appky sa pri návrate prenačíta
        const val RECENT_CACHE_MAX_AGE = 2 * 60_000L

        // interval obnovy riadku Spracovanie knižnice a bodky na „Viac" počas behu spracovania
        const val HOME_STATUS_TICK = 2_000L
    }
}
