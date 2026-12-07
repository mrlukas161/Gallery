package org.fossify.gallery.pccamera

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PcCameraIdleTest {
    private var now = 5_000_000L
    private fun idle() = PcCameraIdle { now }

    @Test
    fun poDesiatichMinutachBezAktivityVyprsi() {
        val t = idle()
        now += PcCameraIdle.IDLE_MS - 1
        assertFalse(t.expired(viewerWatching = false, shots = 0))
        now += 1
        assertTrue(t.expired(viewerWatching = false, shots = 0))
    }

    @Test
    fun pohladZPcOdpocetNuluje() {
        val t = idle()
        now += PcCameraIdle.IDLE_MS - 1000
        assertFalse(t.expired(viewerWatching = true, shots = 0))
        now += PcCameraIdle.IDLE_MS - 1
        assertFalse(t.expired(viewerWatching = false, shots = 0))
        now += 1
        assertTrue(t.expired(viewerWatching = false, shots = 0))
    }

    @Test
    fun odfotenyZaberOdpocetNuluje() {
        val t = idle()
        now += PcCameraIdle.IDLE_MS - 1000
        assertFalse(t.expired(viewerWatching = false, shots = 1))
        now += PcCameraIdle.IDLE_MS - 1
        assertFalse(t.expired(viewerWatching = false, shots = 1))
        now += 1
        assertTrue(t.expired(viewerWatching = false, shots = 1))
    }

    @Test
    fun tuknutieANovyZaciatokOdpocetNulujuOdznova() {
        val t = idle()
        now += PcCameraIdle.IDLE_MS
        assertTrue(t.expired(false, 0))
        t.restart(shots = 3) // „Pokračovať“ / návrat do obrazovky; počítadlo záberov už nie je 0
        assertFalse(t.expired(false, 3))
        now += PcCameraIdle.IDLE_MS - 1
        t.touch()
        now += PcCameraIdle.IDLE_MS - 1
        assertFalse(t.expired(false, 3))
        now += 1
        assertTrue(t.expired(false, 3))
    }

    @Test
    fun uspataObrazovkaOstaneUspataKymNepridePokracovat() {
        val t = idle()
        now += PcCameraIdle.IDLE_MS
        assertTrue(t.expired(viewerWatching = false, shots = 0))
        t.sleep()
        assertTrue(t.sleeping)
        // po odomknutí (onResume) sa nič nezapína: ani dlho po uspatí, ani pohľad z PC ju nezobudí
        now += PcCameraIdle.IDLE_MS * 3
        assertTrue(t.sleeping)
        assertFalse(t.expired(viewerWatching = true, shots = 5))
        assertTrue(t.sleeping)
        // „Pokračovať“ = odznova
        t.restart(shots = 5)
        assertFalse(t.sleeping)
        assertFalse(t.expired(viewerWatching = false, shots = 5))
        now += PcCameraIdle.IDLE_MS
        assertTrue(t.expired(viewerWatching = false, shots = 5))
    }
}
