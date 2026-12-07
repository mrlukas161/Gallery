package org.fossify.gallery.clip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Pravidlo zobrazenia zhôd podľa popisu: isté ≥ 0,28, doplnenie do 12 zo ≥ 0,25 pod „Menej isté",
// prvá dávka najviac 40, „Zobraziť ďalšie" po 40 (meranie slovníka 7. 12. 2026).
class DescribedPlanTest {
    // zostupne zoradené skóre: `sure` istých (0,30…), `fill` medzi 0,25 a 0,28, `weak` medzi 0,23 a 0,25
    private fun scores(sure: Int, fill: Int = 0, weak: Int = 0): List<Float> =
        List(sure) { 0.30f } + List(fill) { 0.26f } + List(weak) { 0.235f }

    private fun english(sure: Int, fill: Int = 0, weak: Int = 0) = DescribedPlan.of(scores(sure, fill, weak), true)

    @Test
    fun noMatches() {
        val plan = english(0)
        assertEquals(DescribedPlan(0, 0, 0, 0), plan)
        assertEquals(DescribedPage(0, 0, 0), plan.page(0))
        assertFalse(plan.page(0).nothingSure)
    }

    @Test
    fun fewSureAreFilledUpToTwelveBelowLessSure() {
        // 5 istých + 20 nad 0,25: 5 istých, 7 doplnených, 13 ostáva
        val plan = english(5, 20)
        assertEquals(DescribedPlan(5, 7, 13, 5), plan)
        assertEquals(DescribedPage(12, 5, 13), plan.page(0))
        // ťuk: ďalších 40 (zvyšok 13) — stále pod „Menej isté"
        assertEquals(DescribedPage(25, 5, 0), plan.page(1))
    }

    @Test
    fun manySureAreCappedAtFortyAndPagedByForty() {
        val plan = english(100)
        assertEquals(DescribedPlan(40, 0, 60, 100), plan)
        assertEquals(DescribedPage(40, 40, 60), plan.page(0))
        assertEquals(DescribedPage(80, 80, 20), plan.page(1))
        assertEquals(DescribedPage(100, 100, 0), plan.page(2))
        // viac ťuknutí nič nepokazí
        assertEquals(DescribedPage(100, 100, 0), plan.page(9))
    }

    @Test
    fun nothingSureOffersTheRest() {
        // nič nad 0,25, ale 30 nad 0,23: prvá dávka prázdna, „Nič isté som nenašiel. Zobraziť ďalšie (30)"
        val plan = english(0, 0, 30)
        assertEquals(DescribedPlan(0, 0, 30, 0), plan)
        val first = plan.page(0)
        assertEquals(DescribedPage(0, 0, 30), first)
        assertTrue(first.nothingSure)
        // po ťuku všetkých 30 hneď pod „Menej isté"
        assertEquals(DescribedPage(30, 0, 0), plan.page(1))
        assertFalse(plan.page(1).nothingSure)
    }

    // „Nič isté som nenašiel." nesmie stáť nad presnými zhodami (napr. 5 fotiek podľa textu na fotke)
    @Test
    fun nothingSureLeadRespectsExactMatches() {
        val first = english(0, 0, 30).page(0)
        assertEquals(MoreLead.NOTHING, first.lead(hasExact = false))
        assertEquals(MoreLead.NOTHING_DESCRIBED, first.lead(hasExact = true))
        // isté zhody alebo nič ďalšie: žiadna veta
        assertEquals(MoreLead.NONE, english(5, 20).page(0).lead(hasExact = false))
        assertEquals(MoreLead.NONE, english(0).page(0).lead(hasExact = true))
        assertEquals(MoreLead.NONE, english(0, 0, 30).page(1).lead(hasExact = false))
    }

    @Test
    fun boundariesAreInclusive() {
        val plan = DescribedPlan.of(listOf(0.28f, 0.2799f, 0.25f, 0.2499f, 0.23f), true)
        assertEquals(DescribedPlan(1, 2, 2, 1), plan)
    }

    @Test
    fun enoughSureMeansNoFill() {
        // 12 a viac istých: nič sa nedopĺňa, slabšie zhody len cez „Zobraziť ďalšie" pod „Menej isté"
        val plan = english(12, 10, 5)
        assertEquals(DescribedPlan(12, 0, 15, 12), plan)
        assertEquals(DescribedPage(27, 12, 0), plan.page(1))
    }

    @Test
    fun fillIsLimitedByWhatIsAboveFillThreshold() {
        // 3 isté + 2 nad 0,25 + 10 slabých: doplnia sa len 2
        assertEquals(DescribedPlan(3, 2, 10, 3), english(3, 2, 10))
    }

    @Test
    fun multilingualKeepsFirstFortyWithoutSeparator() {
        // iná mierka skóre: ako doteraz prvých 40, žiadne „Menej isté", zvyšok cez „Zobraziť ďalšie"
        val plan = DescribedPlan.of(List(55) { 0.24f }, english = false)
        assertEquals(DescribedPlan(40, 0, 15, 55), plan)
        assertEquals(DescribedPage(40, 40, 15), plan.page(0))
        assertEquals(DescribedPage(55, 55, 0), plan.page(1))
        assertEquals(DescribedPlan(0, 0, 0, 0), DescribedPlan.of(emptyList(), english = false))
    }
}
