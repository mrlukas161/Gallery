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

    /**
     * Pamäť jedného výpočtu: kedy vznikol, s akým zobrazením skrytých a či ho udalosť zneplatnila.
     *
     * Každá udalosť ([invalidate], [syncShowHidden]) zvýši generáciu. Výpočet si pri [start] zapamätá generáciu
     * a výsledok v [stamp] patrí jej – keď udalosť prišla počas behu (napr. zamknutie priečinka, kým sa načítavajú
     * Fotky), výsledok je zo starého stavu a cache ostane neplatná.
     */
    class Cache(private val maxAgeMs: Long) {
        var computedAt = 0L
            private set
        var createdShowHidden = false
            private set

        // výpočet práve beží na pozadí (druhý sa nespúšťa)
        var running = false
            private set

        private var generation = 0
        private var computedGeneration = 0

        /** Po výpočte prišla udalosť, ktorá ho zneplatnila (aj keď prišla ešte počas behu). */
        val invalidated: Boolean
            get() = computedGeneration != generation

        /** Začiatok výpočtu (hlavné vlákno): vráti generáciu, ktorú výpočet odovzdá do [stamp]. */
        fun start(): Int {
            running = true
            return generation
        }

        /**
         * Výpočet, ktorý začal v generácii [startGen], dobehol (hlavné vlákno). Vráti true, keď ho medzitým
         * nezneplatnila žiadna udalosť. Bez [startGen] = výsledok zodpovedá aktuálnemu stavu.
         */
        fun stamp(now: Long, showHidden: Boolean, startGen: Int = generation): Boolean {
            running = false
            computedAt = now
            createdShowHidden = showHidden
            computedGeneration = startGen
            return !invalidated
        }

        fun invalidate() {
            generation++
        }

        fun isValid(now: Long, nowShowHidden: Boolean): Boolean =
            MainScreenRules.isCacheValid(computedAt, createdShowHidden, invalidated, now, nowShowHidden, maxAgeMs)

        /** Prepočítať? Pri neplatnej cache vždy (aj pred uplynutím brzdy), inak až po brzde. */
        fun needsRefresh(now: Long, nowShowHidden: Boolean): Boolean = !isValid(now, nowShowHidden)

        /**
         * Zneplatní cache, ktorá vznikla s iným zobrazením skrytých. Už neplatnú nechá tak – výpočet spustený po
         * zneplatnení sa tým nezahodí (zmenu skrytých počas jeho behu zachytí `MainScreenState.finish`
         * porovnaním s aktuálnou hodnotou).
         */
        fun syncShowHidden(nowShowHidden: Boolean) {
            if (computedAt > 0 && createdShowHidden != nowShowHidden && !invalidated) {
                invalidate()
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

    /**
     * Zmenilo sa, čo sa smie ukázať: MainActivity rozdá všetkým kartám ([MainTabPage.onVisibilityLost]), nech
     * starý obsah (fotky práve zamknutého, vylúčeného alebo skrytého priečinka) zmizne hneď, nie až s novým
     * výsledkom – aj na karte, ktorá práve nie je na obrazovke.
     */
    var onVisibilityLost: (() -> Unit)? = null

    // posledný podpis viditeľnosti ([syncVisibility]); kým nie je známy, nič sa neporovnáva
    private var visibilitySignature: String? = null
    private var signatureKnown = false

    // zobrazenie skrytých pri poslednom [syncShowHidden] (null = ešte nebolo)
    private var lastShowHidden: Boolean? = null

    /** Knižnica sa zmenila (nové alebo zmazané médiá): Fotky sa prenačítajú, ostatné počty s pôvodnou brzdou. */
    fun libraryChanged() {
        photos.invalidate()
        onInvalidated?.invoke()
    }

    /**
     * Zmenilo sa, čo sa smie ukázať (dočasne zobrazené skryté, skrytie, vylúčenie alebo zamknutie priečinka):
     * všetky cache sa prepočítajú pri najbližšom zobrazení karty bez ohľadu na brzdu a starý obsah kariet zmizne
     * hneď ([onVisibilityLost]). Zmena knižnice ([libraryChanged]) starý obsah nechá do nového výsledku.
     */
    fun visibilityChanged() {
        allCaches().forEach { it.invalidate() }
        onVisibilityLost?.invoke()
        onInvalidated?.invoke()
    }

    /**
     * Akcia v mriežke Priečinkov (`DirectoryAdapter` → `refreshItems`): premenovanie, zmazanie, kopírovanie,
     * presun, obal, Kôš, Obľúbené, ale aj vylúčenie, zamknutie, odomknutie či odkrytie priečinka. Všetky cache sa
     * prepočítajú pri najbližšom zobrazení karty. Starý obsah zmizne hneď len vtedy, keď sa zmenil podpis
     * viditeľnosti [signature] ([syncVisibility]); inak ostane do nového výsledku (žiadne bliknutie, Fotky si
     * držia miesto v mriežke).
     */
    fun contentChanged(signature: String?) {
        if (!syncVisibility(signature)) {
            allCaches().forEach { it.invalidate() }
            onInvalidated?.invoke()
        }
    }

    /**
     * Podpis viditeľnosti (`Visibility.signature`: zamknuté, vylúčené, zahrnuté priečinky a zmeny `.nomedia`) pri
     * návrate na hlavnú obrazovku a pri prepnutí karty. Prvé volanie ho len uloží; každé ďalšie pri inom podpise
     * alebo pri `null` (podpis sa nedal zistiť) urobí to isté ako [visibilityChanged] – zmenu mimo hlavnej
     * obrazovky (Nastavenia, album) nikto iný neohlási; skrytie na Priečinkoch ohlási `updateDirectories`.
     * Vráti true, keď to bola zmena.
     */
    fun syncVisibility(signature: String?): Boolean {
        val changed = signatureKnown && (signature == null || signature != visibilitySignature)
        visibilitySignature = signature
        signatureKnown = true
        if (changed) {
            visibilityChanged()
        }
        return changed
    }

    /**
     * Porovná zobrazenie skrytých, s ktorým cache vznikli, s aktuálnym (aj samočinné vypnutie dočasne skrytých).
     * Keď sa zobrazenie skrytých od posledného volania VYPLO, starý obsah zmizne hneď ([onVisibilityLost]);
     * zapnutie nič neskrýva.
     */
    fun syncShowHidden(nowShowHidden: Boolean) {
        allCaches().forEach { it.syncShowHidden(nowShowHidden) }
        val turnedOff = lastShowHidden == true && !nowShowHidden
        lastShowHidden = nowShowHidden
        if (turnedOff) {
            onVisibilityLost?.invoke()
        }
    }

    /**
     * Výpočet [cache], ktorý začal v generácii [startGen] so zobrazením skrytých [showHidden], dobehol (hlavné
     * vlákno; [nowShowHidden] = aktuálne `config.shouldShowHidden`). Vráti true, keď výsledok smie na obrazovku.
     * Keď ho počas behu zneplatnila udalosť alebo sa medzitým zmenilo zobrazenie skrytých, výsledok je zo starého
     * stavu (mohol by ukázať skryté fotky alebo fotky práve zamknutého priečinka): neukáže sa, cache ostane
     * neplatná a karta na obrazovke výpočet hneď spustí znova; ostatné karty pri najbližšom zobrazení.
     */
    fun finish(cache: Cache, startGen: Int, showHidden: Boolean, nowShowHidden: Boolean, now: Long): Boolean {
        cache.stamp(now, showHidden, startGen)
        val current = cache.isValid(now, nowShowHidden)
        if (!current) {
            onInvalidated?.invoke()
        }
        return current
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
