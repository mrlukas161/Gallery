package org.fossify.gallery.sphere

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExposureWatchTest {
    @Test fun evDiff_same_zero() = assertEquals(0.0, evDiff(0.01, 100, 0.01, 100), 1e-9)

    @Test fun evDiff_doubleTime_plusOne() = assertEquals(1.0, evDiff(0.01, 100, 0.02, 100), 1e-9)

    @Test fun evDiff_halfIso_minusOne() = assertEquals(-1.0, evDiff(0.01, 200, 0.01, 100), 1e-9)

    @Test fun aeSettled_states() {
        assertTrue(aeSettled(2))
        assertTrue(aeSettled(4))
        assertFalse(aeSettled(1)) // SEARCHING
        assertFalse(aeSettled(3)) // LOCKED
        assertFalse(aeSettled(null))
    }

    @Test fun lockConfirmed_decision() {
        assertEquals(true, lockConfirmed(true, 3))
        assertEquals(false, lockConfirmed(true, 2))
        assertEquals(false, lockConfirmed(false, 3))
        assertEquals(false, lockConfirmed(true, null))
        assertNull(lockConfirmed(null, null))
    }

    @Test fun freshness_and_threshold() {
        val s = ExposureSnap(2, false, 10_000_000L, 100, atMs = 10_000L)
        assertEquals(0.01, s.expSec, 1e-12)
        assertTrue(ExposureWatch.isFresh(s, 12_900L))
        assertFalse(ExposureWatch.isFresh(s, 13_100L))
        assertFalse(ExposureWatch.isFresh(null, 1L))
        assertTrue(ExposureWatch.exceeds(0.6))
        assertTrue(ExposureWatch.exceeds(-0.6))
        assertFalse(ExposureWatch.exceeds(0.5))
    }
}
