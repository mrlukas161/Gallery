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

    @Test fun lockLabel_table() {
        assertEquals(LockLabel.OFF, ExposureWatch.lockLabel(false, false, false, null, null))
        assertEquals(LockLabel.OFF, ExposureWatch.lockLabel(false, true, true, false, false))
        assertEquals(LockLabel.PENDING, ExposureWatch.lockLabel(true, false, false, null, null))
        assertEquals(LockLabel.LOCKING, ExposureWatch.lockLabel(true, true, false, null, null))
        assertEquals(LockLabel.NOT_HELD, ExposureWatch.lockLabel(true, true, true, true, false))
        assertEquals(LockLabel.NOT_HELD, ExposureWatch.lockLabel(true, true, true, false, false))
        assertEquals(LockLabel.UNCONFIRMED, ExposureWatch.lockLabel(true, true, true, false, true))
        assertEquals(LockLabel.UNCONFIRMED, ExposureWatch.lockLabel(true, true, true, false, null))
        assertEquals(LockLabel.LOCKED, ExposureWatch.lockLabel(true, true, true, true, true))
        assertEquals(LockLabel.LOCKED, ExposureWatch.lockLabel(true, true, true, null, null))
    }

    @Test fun previewHeld_cases() {
        val ref = ExposureSnap(3, true, 10_000_000L, 100, 0L)
        assertNull(ExposureWatch.previewHeld(null, ref))
        assertNull(ExposureWatch.previewHeld(ref, null))
        assertNull(ExposureWatch.previewHeld(ref, ExposureSnap(3, true, 0L, 100, 0L)))
        assertNull(ExposureWatch.previewHeld(ref, ExposureSnap(3, true, 10_000_000L, 0, 0L)))
        assertEquals(true, ExposureWatch.previewHeld(ref, ExposureSnap(3, true, 10_000_000L, 100, 0L)))
        assertEquals(true, ExposureWatch.previewHeld(ref, ExposureSnap(3, true, 13_195_079L, 100, 0L)))
        assertEquals(false, ExposureWatch.previewHeld(ref, ExposureSnap(3, true, 20_000_000L, 100, 0L)))
        assertEquals(false, ExposureWatch.previewHeld(ref, ExposureSnap(3, true, 5_000_000L, 100, 0L)))
    }

    @Test fun mergeHeld_cases() {
        assertNull(ExposureWatch.mergeHeld(null, null))
        assertEquals(true, ExposureWatch.mergeHeld(true, null))
        assertEquals(false, ExposureWatch.mergeHeld(null, false))
        assertEquals(false, ExposureWatch.mergeHeld(true, false))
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
