package org.fossify.gallery.helpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTermsTest {
    private fun n(s: String) = TextNormalizer.normalize(s, true)

    private fun matches(name: String, query: String) =
        SearchTerms.meaningful(SearchTerms.split(n(query))).any { SearchTerms.nameMatches(n(name), it) }

    @Test
    fun conjunctionsDoNotMatchPeople() {
        val people = listOf("Aleš", "Mária", "Ján Novák", "Peter", "Lukáš", "Hana")
        assertEquals(listOf("pes", "macka"), SearchTerms.meaningful(SearchTerms.split(n("pes a mačka"))))
        people.forEach { assertFalse(it, matches(it, "pes a mačka")) }
        people.forEach { assertFalse(it, matches(it, "na pláži s loďou v lete")) }
    }

    @Test
    fun substringsAreNotNames() {
        assertFalse(matches("Aleš", "les"))
        assertFalse(matches("Hana", "han"))
        assertFalse(matches("Ida", "id"))
        assertFalse(matches("Peter", "pet"))
        assertFalse(matches("Martina", "tina"))
    }

    @Test
    fun wholeWordsAndSlovakFormsMatch() {
        assertTrue(matches("Aleš", "Aleš"))
        assertTrue(matches("Aleš", "ales"))
        assertTrue(matches("Aleš", "s Alešom"))
        assertTrue(matches("Peter", "Petra"))
        assertTrue(matches("Peter", "Petrovi"))
        assertTrue(matches("Peter", "s Petrom"))
        assertTrue(matches("Mária", "Márie"))
        assertTrue(matches("Mária", "s Máriou"))
        assertTrue(matches("Lukáš", "Lukášove fotky"))
        assertTrue(matches("Ján Novák", "novak"))
        assertTrue(matches("Eva", "Evu"))
        assertTrue(matches("Marek", "Marka"))
    }

    @Test
    fun monthsMatchOnlyExactName() {
        assertTrue(SearchTerms.isMonth(n("máj")))
        assertTrue(SearchTerms.isMonth(n("júna")))
        assertFalse(matches("Maja", "máj"))
        assertTrue(matches("Maja", "Maja"))
        assertFalse(matches("Júlia", "júl"))
    }

    @Test
    fun qrTokensSkipShortWordsAndMonths() {
        assertEquals(listOf("wifi"), SearchTerms.forQr(SearchTerms.split(n("a x wifi v máji"))))
    }

    // nález 7: OCR/QR dostanú celé slová, nie kúsky „sk", „12", „2025"
    @Test
    fun wholeTokensKeepInnerPunctuation() {
        assertEquals(listOf("alza.sk"), SearchTerms.wholeTokens(n("alza.sk")))
        assertEquals(listOf("24.12.2025"), SearchTerms.wholeTokens(n("24.12.2025")))
        assertEquals(listOf("fa-2025-0153"), SearchTerms.wholeTokens(n("FA-2025-0153")))
        assertEquals(listOf("jan.novak@gmail.com"), SearchTerms.wholeTokens(n("jan.novak@gmail.com")))
        assertEquals(listOf("pes", "a", "macka"), SearchTerms.wholeTokens(n("„pes, a mačka!“")))
    }

    @Test
    fun qrGetsWholeTokensOnly() {
        assertEquals(listOf("alza.sk"), SearchTerms.forQr(SearchTerms.wholeTokens(n("alza.sk"))))
        assertEquals(listOf("24.12.2025"), SearchTerms.forQr(SearchTerms.wholeTokens(n("24.12.2025"))))
        assertEquals(
            listOf("jan.novak@gmail.com"),
            SearchTerms.forQr(SearchTerms.wholeTokens(n("jan.novak@gmail.com"))),
        )
        // meno osoby sa stále porovnáva po slovách
        assertEquals(listOf("alza", "sk"), SearchTerms.meaningful(SearchTerms.split(n("alza.sk"))))
    }
}
