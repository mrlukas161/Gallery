package org.fossify.gallery.clip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkStemmerTest {
    private fun has(word: String, base: String) = SkStemmer.candidates(word).contains(base)

    private fun before(word: String, first: String, second: String) {
        val c = SkStemmer.candidates(word)
        assertTrue("$word: $c", c.indexOf(first) in 0 until c.indexOf(second))
    }

    @Test
    fun wordItselfComesFirst() {
        assertEquals("mikroskop", SkStemmer.candidates("mikroskop").first())
        assertEquals("pes", SkStemmer.candidates("pes").first())
    }

    @Test
    fun caseEndingsAreStripped() {
        assertTrue(has("mikroskopom", "mikroskop"))
        assertTrue(has("mikroskopy", "mikroskop"))
        assertTrue(has("kalkulackou", "kalkulacka"))
        assertTrue(has("lyzice", "lyzica"))
        assertTrue(has("lyzic", "lyzica")) // 2. pád množného čísla bez koncovky
        assertTrue(has("autami", "auto"))
        assertTrue(has("namestia", "namestie"))
        assertTrue(has("cerveneho", "cerveny"))
        assertTrue(has("bicyklovanim", "bicyklovanie"))
    }

    @Test
    fun pluralGenitiveAndAlternations() {
        assertTrue(has("ziaroviek", "ziarovka"))
        assertTrue(has("topanok", "topanky"))
        assertTrue(has("vtaci", "vtak"))
        assertTrue(has("svetra", "sveter"))
        assertTrue(has("kvietka", "kvietok"))
        assertTrue(has("chlapca", "chlapec"))
    }

    @Test
    fun diminutivePluralGenitiveBeforeBareStem() {
        before("kociek", "kocka", "koc")
        before("salok", "salka", "sal")
        before("lyziciek", "lyzicka", "lyzic")
        // slovo samo je vždy prvé (potok, zámok sa nemenia)
        assertEquals("potok", SkStemmer.candidates("potok").first())
        assertEquals("zamok", SkStemmer.candidates("zamok").first())
    }

    // 2. pád množného čísla s vloženým -ie-/-e-: kandidáti až za všetkými doterajšími (existujúce heslo vyhrá)
    @Test
    fun insertedVowelInPluralGenitive() {
        assertTrue(has("sluchadiel", "sluchadla"))
        assertTrue(has("spagiet", "spagety"))
        assertTrue(has("oviec", "ovca"))
        assertTrue(has("okien", "okno"))
        assertTrue(has("sestier", "sestra"))
        assertTrue(has("vajec", "vajce"))
        assertTrue(has("spagiet", "spagety"))
        before("oviec", "ovieca", "ovca") // až za doterajšími kandidátmi
        // krátky kmeň nič nepridá („pier" by inak dalo predložku „pre"), ani slovo bez vloženej samohlásky
        assertFalse(has("pier", "pre"))
        assertFalse(has("pes", "psa"))
    }

    @Test
    fun singularBeforePlural() {
        before("bicykla", "bicykel", "bicykle")
        before("restauracii", "restauracia", "restauracie")
        before("macke", "macka", "macky")
    }
}
