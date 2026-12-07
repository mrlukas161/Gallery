package org.fossify.gallery.spherecore

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Orezanie podľa pokrytia: riadky aj stĺpce, kruhová medzera cez šev ±180° a otočenie plátna. */
class PanoCropTest {
    private fun cov(n: Int, vararg ranges: IntRange): IntArray {
        val c = IntArray(n)
        for (r in ranges) for (i in r) c[i] = 5
        return c
    }

    /** Stĺpce výstupu (otočené plátno, výrez) ako zoznam pôvodných stĺpcov plátna. */
    private fun outCols(c: PanoCrop.Cols): List<Int> = (c.left until c.left + c.width).map { (it + c.shift) % c.total }

    @Test fun spanCutsUncoveredEdges() {
        // riadky: pás okolo horizontu
        assertArrayEquals(intArrayOf(90, 180), PanoCrop.span(cov(360, 90..269)))
        // nič nepokryté: celý rozsah
        assertArrayEquals(intArrayOf(0, 360), PanoCrop.span(IntArray(360)))
        // všetko pokryté
        assertArrayEquals(intArrayOf(0, 360), PanoCrop.span(cov(360, 0..359)))
    }

    @Test fun symmetricArcNeedsNoRotation() {
        // výsek okolo prvého záberu (stred plátna): medzera ide cez šev ±180° → orež z oboch strán, bez otočenia
        val c = PanoCrop.columns(cov(360, 90..269))
        assertEquals(90, c.left)
        assertEquals(180, c.width)
        assertEquals(0, c.shift)
        assertEquals(0.0, c.centerYawDeg, 1e-12)
    }

    @Test fun oneWayArcAcrossSeamRotatesCanvas() {
        // jednosmerný výsek od prvého záberu doprava: lon −30°..+210° = stĺpce 150..359 a 0..29 (+ 180 = stred)
        val cv = cov(360, 150..359, 0..29)
        assertArrayEquals(intArrayOf(30, 120), PanoCrop.largestCircularGap(cv))
        val c = PanoCrop.columns(cv)
        assertEquals(240, c.width)
        // výrez nepreteká cez okraj plnej panorámy a pokrytá časť je v strede
        assertEquals(60, c.left)
        assertEquals((150..359).toList() + (0..29).toList(), outCols(c))
        // stred výstupu = pôvodný stĺpec 270 = lon +90° = stred pokrytej časti (−30° + 210°) / 2
        assertEquals(90.0, c.centerYawDeg, 1e-9)
    }

    @Test fun gapWrappingOverArrayEndsIsFound() {
        // medzera cez koniec a začiatok poľa (stĺpce 340..359 a 0..19) je najväčšia
        val cv = cov(360, 20..339)
        assertArrayEquals(intArrayOf(340, 40), PanoCrop.largestCircularGap(cv))
        val c = PanoCrop.columns(cv)
        assertEquals(20, c.left)
        assertEquals(320, c.width)
        assertEquals(0, c.shift)
        // dve medzery: berie sa väčšia (tá vnútri), menšia ostane vo výreze
        val two = cov(360, 0..99, 110..199, 300..359)
        assertArrayEquals(intArrayOf(200, 100), PanoCrop.largestCircularGap(two))
        val c2 = PanoCrop.columns(two)
        assertEquals(260, c2.width)
        assertEquals((300..359).toList() + (0..199).toList(), outCols(c2))
        assertEquals(50, c2.left)
    }

    @Test fun fullOrTinyGapKeepsWholeSphere() {
        assertNull(PanoCrop.largestCircularGap(cov(360, 0..359)))
        for (cv in listOf(cov(360, 0..359), IntArray(360), cov(3600, 0..1799, 1805..3599))) {
            val c = PanoCrop.columns(cv)
            assertEquals(0, c.left)
            assertEquals(cv.size, c.width)
            assertEquals(0, c.shift)
        }
        // medzera aspoň 1° sa už oreže
        assertEquals(3590, PanoCrop.columns(cov(3600, 0..1799, 1810..3599)).width)
    }
}
