package org.fossify.gallery.pccamera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class PcCameraHubTest {
    private class FakeCam(private val result: () -> String) : PcCameraHub.Camera {
        override val info = PcCameraHub.Info(960, 1280, 3000, 4000)
        override fun shoot(timeoutMs: Long): String = result()
    }

    private fun failureCode(block: () -> Unit): String? = try {
        block()
        null
    } catch (e: PcCameraHub.Failure) {
        e.code
    }

    @Test
    fun closedScreenMeansCameraClosed() {
        val hub = PcCameraHub()
        assertFalse(hub.isOpen)
        assertNull(hub.info())
        assertEquals(PcCameraHub.CLOSED, failureCode { hub.awaitFrame(-1, 10) })
        assertEquals(PcCameraHub.CLOSED, failureCode { hub.shoot(10) })
        hub.publish(byteArrayOf(1)) // bez obrazovky sa nič neuloží
        val cam = FakeCam { "content://x/1" }
        hub.attach(cam)
        assertTrue(hub.isOpen)
        assertEquals(3000, hub.info()?.photoW)
        assertNull("snímka spred otvorenia neostala", hub.awaitFrame(-1, 10))
    }

    @Test
    fun framesAreNewerThanAfterAndWaitWakesUp() {
        val hub = PcCameraHub()
        hub.attach(FakeCam { "u" })
        hub.publish(byteArrayOf(1))
        val f1 = hub.awaitFrame(-1, 10)
        assertNotNull(f1)
        assertNull("bez novej snímky po čakaní null", hub.awaitFrame(f1!!.seq, 20))
        val pool = Executors.newSingleThreadExecutor()
        try {
            val waiting = pool.submit<PcCameraHub.Frame?> { hub.awaitFrame(f1.seq, 5_000) }
            Thread.sleep(50)
            hub.publish(byteArrayOf(2))
            val f2 = waiting.get(2, TimeUnit.SECONDS)
            assertEquals(f1.seq + 1, f2?.seq)
            assertEquals(2.toByte(), f2?.jpeg?.get(0))
        } finally {
            pool.shutdownNow()
        }
        // klient s číslom z predošlého behu appky (vyššie ako posledné) dostane hneď poslednú snímku
        assertEquals(f1.seq + 1, hub.awaitFrame(9_999, 10)?.seq)
    }

    @Test
    fun closingWakesWaitersWithCameraClosed() {
        val hub = PcCameraHub()
        val cam = FakeCam { "u" }
        hub.attach(cam)
        val pool = Executors.newSingleThreadExecutor()
        try {
            val waiting = pool.submit<String?> { failureCode { hub.awaitFrame(-1, 5_000) } }
            Thread.sleep(50)
            hub.detach(cam)
            assertEquals(PcCameraHub.CLOSED, waiting.get(2, TimeUnit.SECONDS))
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun oldScreenCannotDetachNewOne() {
        val hub = PcCameraHub()
        val old = FakeCam { "a" }
        val new = FakeCam { "b" }
        hub.attach(old)
        hub.attach(new)
        hub.detach(old)
        assertTrue(hub.isOpen)
        assertEquals("b", hub.shoot(10))
        hub.detach(new)
        assertFalse(hub.isOpen)
    }

    @Test
    fun oneShotAtATimeAndCounter() {
        val hub = PcCameraHub()
        val inside = CountDownLatch(1)
        val release = CountDownLatch(1)
        hub.attach(
            FakeCam {
                inside.countDown()
                release.await(2, TimeUnit.SECONDS)
                "content://media/external/images/media/7"
            },
        )
        val pool = Executors.newSingleThreadExecutor()
        try {
            val first = pool.submit<String> { hub.shoot(1_000) }
            assertTrue(inside.await(2, TimeUnit.SECONDS))
            assertEquals(PcCameraHub.BUSY, failureCode { hub.shoot(10) })
            release.countDown()
            assertEquals("content://media/external/images/media/7", first.get(2, TimeUnit.SECONDS))
        } finally {
            pool.shutdownNow()
        }
        assertEquals(1, hub.shots)
        assertEquals("content://media/external/images/media/7", hub.shoot(10)) // po prvej fotke sa dá znova
        assertEquals(2, hub.shots)
    }

    @Test
    fun failedShotDoesNotCountAndDoesNotBlockNextOne() {
        val hub = PcCameraHub()
        var fail = true
        hub.attach(FakeCam { if (fail) throw PcCameraHub.Failure(PcCameraHub.FAILED) else "ok" })
        assertEquals(PcCameraHub.FAILED, failureCode { hub.shoot(10) })
        assertEquals(0, hub.shots)
        fail = false
        try {
            assertEquals("ok", hub.shoot(10))
        } catch (e: PcCameraHub.Failure) {
            fail("po chybe ostalo „fotí sa“: ${e.code}")
        }
        assertEquals(1, hub.shots)
    }

    @Test
    fun framesAreWantedOnlyWhilePcWatches() {
        var now = 1_000_000L
        val hub = PcCameraHub { now }
        assertFalse(hub.wantsFrames())
        hub.noteViewer()
        assertTrue(hub.wantsFrames())
        now += PcCameraHub.VIEWER_TTL_MS - 1
        assertTrue(hub.wantsFrames())
        now += 1
        assertFalse(hub.wantsFrames())
        hub.attach(FakeCam { "u" })
        hub.awaitFrame(-1, 0) // požiadavka na snímku = PC sa pozerá
        assertTrue(hub.wantsFrames())
    }
}
