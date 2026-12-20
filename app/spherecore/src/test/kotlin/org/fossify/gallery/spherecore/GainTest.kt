package org.fossify.gallery.spherecore

import org.junit.Assert.assertEquals
import org.junit.Test

class GainTest {
    @Test fun normalizeGains_equalWeights_meanOneRatioKept() {
        val r = GainCompensator.normalizeGains(doubleArrayOf(0.68, 1.16), doubleArrayOf(100.0, 100.0))
        assertEquals(1.0, (r[0] + r[1]) / 2, 1e-9)
        assertEquals(1.16 / 0.68, r[1] / r[0], 1e-9)
    }

    @Test fun normalizeGains_zeroWeightIgnored() {
        val r = GainCompensator.normalizeGains(doubleArrayOf(0.5, 0.5, 1.0), doubleArrayOf(10.0, 30.0, 0.0))
        assertEquals(1.0, r[0], 1e-9)
        assertEquals(1.0, r[1], 1e-9)
        assertEquals(1.0, r[2], 1e-9)
    }

    @Test fun normalizeGains_weighted() {
        val r = GainCompensator.normalizeGains(doubleArrayOf(0.8, 1.0), doubleArrayOf(300.0, 100.0))
        assertEquals(1.0, (r[0] * 300 + r[1] * 100) / 400, 1e-9)
    }

    @Test fun normalizeGains_clipped() {
        val r = GainCompensator.normalizeGains(doubleArrayOf(0.5, 2.0), doubleArrayOf(1.0, 1.0))
        // priemer 1,25 → k = 0,8 → 0,4 a 1,6
        assertEquals(0.4, r[0], 1e-9)
        assertEquals(1.6, r[1], 1e-9)
    }

    @Test fun brightnessBoost_values() {
        assertEquals(1.8, GainCompensator.brightnessBoost(100.0), 1e-9)
        assertEquals(1.5, GainCompensator.brightnessBoost(150.0), 1e-9)
        assertEquals(1.0, GainCompensator.brightnessBoost(210.0), 1e-9)
        assertEquals(1.8, GainCompensator.brightnessBoost(0.0), 1e-9)
    }
}
