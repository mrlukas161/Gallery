package org.fossify.gallery.spherecore

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Orezanie podľa pokrytia: riadky aj stĺpce, šev ±180° na okrajoch plátna. */
class PanoCropTest {
    private fun cov(n: Int, vararg ranges: IntRange): IntArray {
        val c = IntArray(n)
        for (r in ranges) for (i in r) c[i] = 5
        return c
    }

    @Test fun spanCutsUncoveredEdges() {
        // pás okolo prvého záberu (stred plátna): nepokrytá medzera ide cez šev ±180° → orež z oboch strán
        assertArrayEquals(intArrayOf(90, 180), PanoCrop.span(cov(360, 90..269)))
        // nič nepokryté: celý rozsah
        assertArrayEquals(intArrayOf(0, 360), PanoCrop.span(IntArray(360)))
        // všetko pokryté
        assertArrayEquals(intArrayOf(0, 360), PanoCrop.span(cov(360, 0..359)))
        assertNull(PanoCrop.innerGap(cov(360, 90..269), 90, 180))
    }

    @Test fun coveredPartAcrossSeamStaysWhole() {
        // zábery od −30° doprava až po +300° (= −60°): pokrytá časť prechádza cez ±180°, medzera je vnútri
        val c = cov(360, 0..119, 150..359)
        assertArrayEquals(intArrayOf(0, 360), PanoCrop.span(c))
        assertArrayEquals(intArrayOf(120, 30), PanoCrop.innerGap(c, 0, 360))
        // malá vnútorná medzera (pod 10°) sa ani nehlási
        assertNull(PanoCrop.innerGap(cov(360, 0..199, 205..359), 0, 360))
    }
}
