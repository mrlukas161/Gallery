package org.fossify.gallery.clip

// Koľko zhôd podľa popisu ukázať a kde oddeliť „Menej isté" (čistá logika, DescribedPlanTest).
// Vstup: skóre zhôd od najvyššieho, už po filtri viditeľnosti a priečinka (všetky ≥ CLIP_MIN_COS 0,23).
//
// Anglický model (dopyt preložený slovníkom alebo napísaný po anglicky) — pravidlo z merania slovníka
// 7. 12. 2026 (diag/benchmark/slovnik068/sprava.md, 3 000 fotiek Caltech/COCO, 147 dopytov):
//  - isté = skóre ≥ SURE_COS; ak ich je menej než FILL_TO, doplnia sa do FILL_TO ďalšími so skóre
//    ≥ FILL_COS pod oddeľovač „Menej isté"; prvá dávka najviac BATCH fotiek,
//  - zmerané: úplnosť 0,43, presnosť 0,73; pri hľadaní veci, ktorú knižnica nemá, sa ukáže v priemere
//    9 fotiek namiesto 38 (dnešné ≥ 0,23 a prvých 40 pri dobrom preklade nefiltrovalo nič).
// Viacjazyčný model má inú mierku skóre a prahy pre neho zmerané nie sú: prvá dávka = prvých BATCH zhôd
// ako doteraz, bez oddeľovača.
// Ostatné zhody (≥ 0,23) ponúkne riadok „Zobraziť ďalšie (N)"; každé ťuknutie pridá BATCH ďalších
// v poradí podobnosti (isté najprv, potom pod „Menej isté").
data class DescribedPlan(
    val sure: Int,      // isté v prvej dávke
    val fill: Int,      // doplnené pod „Menej isté" v prvej dávke
    val more: Int,      // koľko zhôd ostáva po prvej dávke
    val sureTotal: Int, // všetkých istých (oddeľovač „Menej isté" je za nimi)
) {
    val firstBatch: Int get() = sure + fill
    val total: Int get() = firstBatch + more

    // Čo ukázať po `extra` ťuknutiach na „Zobraziť ďalšie": počet zhôd, z toho istých (pred oddeľovačom)
    // a koľko ešte ostáva.
    fun page(extra: Int): DescribedPage {
        val added = extra.coerceIn(0, total / BATCH + 1) * BATCH
        val shown = minOf(total, firstBatch + added)
        return DescribedPage(shown, minOf(shown, sureTotal), total - shown)
    }

    companion object {
        const val SURE_COS = 0.28f
        const val FILL_TO = 12
        const val FILL_COS = 0.25f
        const val BATCH = 40

        val EMPTY = DescribedPlan(0, 0, 0, 0)

        fun of(scores: List<Float>, english: Boolean): DescribedPlan {
            val total = scores.size
            if (!english) {
                val first = minOf(BATCH, total)
                return DescribedPlan(first, 0, total - first, total)
            }
            val sureAll = scores.count { it >= SURE_COS }
            val sure = minOf(BATCH, sureAll)
            val fill = if (sure < FILL_TO) maxOf(0, minOf(FILL_TO, scores.count { it >= FILL_COS }) - sure) else 0
            return DescribedPlan(sure, fill, total - sure - fill, sureAll)
        }
    }
}

// shown zhôd v poradí podobnosti; prvých sureShown je istých, za nimi (ak shown > sureShown) „Menej isté"
data class DescribedPage(val shown: Int, val sureShown: Int, val remaining: Int) {
    // prvá dávka je prázdna, ale slabšie zhody existujú — „Nič isté som nenašiel. Zobraziť ďalšie (N)"
    val nothingSure: Boolean get() = shown == 0 && remaining > 0

    // veta pred „Zobraziť ďalšie": pri presných zhodách (názov, osoba, text, QR) nad oddielom nesmie tvrdiť,
    // že sa nenašlo nič — vtedy „Podľa popisu som nič isté nenašiel."
    fun lead(hasExact: Boolean): MoreLead = when {
        !nothingSure -> MoreLead.NONE
        hasExact -> MoreLead.NOTHING_DESCRIBED
        else -> MoreLead.NOTHING
    }
}

enum class MoreLead { NONE, NOTHING, NOTHING_DESCRIBED }
