package org.fossify.gallery.helpers

import org.junit.Assert.assertEquals
import org.junit.Test

class AutoIndexSwitchTest {
    @Test
    fun listenerIsCalledUntilRemoved() {
        var calls = 0
        val listener: () -> Unit = { calls++ }
        AutoIndexSwitch.addOffListener(listener)
        try {
            AutoIndexSwitch.notifyOff()
            assertEquals(1, calls)
        } finally {
            AutoIndexSwitch.removeOffListener(listener)
        }
        AutoIndexSwitch.notifyOff()
        assertEquals(1, calls)
    }

    // výnimka jedného poslucháča nezhodí ostatných
    @Test
    fun failingListenerDoesNotBlockOthers() {
        var calls = 0
        val failing: () -> Unit = { throw IllegalStateException("test") }
        val counting: () -> Unit = { calls++ }
        AutoIndexSwitch.addOffListener(failing)
        AutoIndexSwitch.addOffListener(counting)
        try {
            AutoIndexSwitch.notifyOff()
            assertEquals(1, calls)
        } finally {
            AutoIndexSwitch.removeOffListener(failing)
            AutoIndexSwitch.removeOffListener(counting)
        }
    }

    // keď služba nebeží, nie je kto by počúval — nič sa nestane (ani výnimka)
    @Test
    fun notifyWithoutListenersDoesNothing() {
        AutoIndexSwitch.notifyOff()
    }
}
