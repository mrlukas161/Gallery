package org.fossify.gallery.helpers

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Dočasné prepínače žijú len v pamäti procesu (A10): reset = stav nového procesu. Cez Config ich stráži
// ui/ConfigTempFlagsTest (Robolectric, beží s -Pui).
class TemporaryTogglesTest {

    @After
    fun tearDown() = TemporaryToggles.reset()

    @Test
    fun noveProcesZacinaVypnuty() {
        TemporaryToggles.showHidden = true
        TemporaryToggles.showExcluded = true
        assertTrue(TemporaryToggles.showHidden && TemporaryToggles.showExcluded)
        TemporaryToggles.reset()
        assertFalse(TemporaryToggles.showHidden)
        assertFalse(TemporaryToggles.showExcluded)
    }

    @Test
    fun prepinaceSuNezavisle() {
        TemporaryToggles.reset()
        TemporaryToggles.showHidden = true
        assertFalse(TemporaryToggles.showExcluded)
        TemporaryToggles.showExcluded = true
        TemporaryToggles.showHidden = false
        assertTrue(TemporaryToggles.showExcluded)
    }
}
