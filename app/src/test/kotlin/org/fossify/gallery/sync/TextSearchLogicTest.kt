package org.fossify.gallery.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextSearchLogicTest {
    @Test fun normalizacia() {
        assertEquals("sirka", TextSearchLogic.normalize("ŠÍRKA"))
        assertEquals("zlta ucet", TextSearchLogic.normalize("Žltá Účet"))
    }

    @Test fun tokeny() {
        assertEquals(listOf("faktura", "dph"), TextSearchLogic.tokens("  Faktúra   DPH "))
        assertEquals(listOf("a"), TextSearchLogic.tokens("a A"))
        assertTrue(TextSearchLogic.tokens("   ").isEmpty())
        assertTrue(TextSearchLogic.tokens(null).isEmpty())
        assertEquals(TextSearchLogic.MAX_TOKENS, TextSearchLogic.tokens("a1 b2 c3 d4 e5 f6 g7 h8 i9 j10").size)
    }

    @Test fun viacSlovVsetky() {
        val n = TextSearchLogic.normalize("Faktúra č. 123, celkom 45,00 EUR")
        assertTrue(TextSearchLogic.matchesAll(n, TextSearchLogic.tokens("faktura eur")))
        assertFalse(TextSearchLogic.matchesAll(n, TextSearchLogic.tokens("faktura dph")))
        assertFalse(TextSearchLogic.matchesAll(n, emptyList()))
    }

    @Test fun uryvokKratky() {
        assertEquals("Faktúra č. 123", TextSearchLogic.searchSnippet("Faktúra\nč.   123", listOf("faktura")))
    }

    @Test fun uryvokDlhyJeOrezanyAObsahujeZhodu() {
        val text = "x ".repeat(300) + "Účtovná ŠÍRKA pásma" + " y".repeat(300)
        val s = TextSearchLogic.searchSnippet(text, TextSearchLogic.tokens("sirka"))
        assertNotNull(s)
        assertTrue(s!!.length <= TextSearchLogic.SNIP_MAX)
        assertTrue(s.contains("ŠÍRKA"))
        assertTrue(s.startsWith("…") && s.endsWith("…"))
    }

    @Test fun uryvokNaZaciatku() {
        val text = "Zmluva o dielo " + "abc ".repeat(100)
        val s = TextSearchLogic.searchSnippet(text, listOf("zmluva"))!!
        assertTrue(s.startsWith("Zmluva"))
        assertTrue(s.length <= TextSearchLogic.SNIP_MAX)
    }

    @Test fun bezZhody() {
        assertNull(TextSearchLogic.searchSnippet("nejaky text", listOf("faktura")))
        assertNull(TextSearchLogic.searchSnippet("faktura", listOf("faktura", "dph")))
        assertNull(TextSearchLogic.searchSnippet("", listOf("a")))
    }

    @Test fun zaokruhlenie() {
        assertEquals(48.14816, TextSearchLogic.round5(48.1481649), 0.0)
        assertEquals(-17.10674, TextSearchLogic.round5(-17.106744), 0.0)
        assertEquals(48.14816 to 17.10674, TextSearchLogic.geoOrNull(48.1481649, 17.106744, true))
        assertNull(TextSearchLogic.geoOrNull(48.1, 17.1, false))
        assertNull(TextSearchLogic.geoOrNull(95.0, 17.1, true))
        assertNull(TextSearchLogic.geoOrNull(Double.NaN, 17.1, true))
    }

    @Test fun limit() {
        assertEquals(300, TextSearchLogic.clampLimit(null))
        assertEquals(300, TextSearchLogic.clampLimit("abc"))
        assertEquals(1, TextSearchLogic.clampLimit("0"))
        assertEquals(1000, TextSearchLogic.clampLimit("99999"))
        assertEquals(50, TextSearchLogic.clampLimit("50"))
    }

    @Test fun maskovanieParametrov() {
        val m = mapOf("q" to listOf("rodne cislo"), "token" to listOf("123456"), "limit" to listOf("300"))
        val s = TextSearchLogic.maskParams(m)
        assertEquals("q=*&limit=300", s)
        assertFalse(s.contains("rodne"))
    }
}
