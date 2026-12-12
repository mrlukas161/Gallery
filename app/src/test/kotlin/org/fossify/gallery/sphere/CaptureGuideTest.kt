package org.fossify.gallery.sphere

import org.fossify.gallery.spherecore.Mat3
import org.fossify.gallery.spherecore.PanoFrame
import org.fossify.gallery.spherecore.SphereGeo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.tan

class CaptureGuideTest {
    private val world = PanoFrame(doubleArrayOf(0.0, 1.0, 0.0), doubleArrayOf(1.0, 0.0, 0.0), doubleArrayOf(0.0, 0.0, 1.0))
    private val fovH = 58.9
    private val fovV = 73.9

    private fun horizonShot() = PanoFrame.cameraLookingAt(world, 0.0, 0.0)

    private fun guideWithFirst(h: Double = fovH, v: Double = fovV): CaptureGuide {
        val g = CaptureGuide(h, v)
        g.setFirstFrame(horizonShot())
        return g
    }

    private fun poseOf(g: CaptureGuide, i: Int): Mat3 {
        val t = g.targets[i]
        return PanoFrame.cameraLookingAt(g.panoFrame!!, t.yawDeg, t.pitchDeg)
    }

    /** Podrží pózu `ms` milisekúnd v krokoch po 50 ms, vráti počet spustení. */
    private fun hold(g: CaptureGuide, r: Mat3, speed: Double, ms: Int, from: Long = 0L): Int {
        var triggers = 0
        var t = 0
        while (t <= ms) {
            if (g.update(r, speed, from + t).shouldCapture) triggers++
            t += 50
        }
        return triggers
    }

    @Test
    fun firstFrameNeedsHorizonAndStillness() {
        val g = CaptureGuide(fovH, fovV)
        val ok = g.update(horizonShot(), 0.0, 0)
        assertFalse(ok.hasFirstFrame)
        assertTrue(ok.firstFrameReady)
        assertEquals(GuideHint.NONE, ok.hint)

        val up = PanoFrame.cameraLookingAt(world, 0.0, 40.0)
        val aim = g.update(up, 0.0, 10)
        assertFalse(aim.firstFrameReady)
        assertEquals(GuideHint.AIM_HORIZON, aim.hint)

        var moving = g.update(horizonShot(), 0.5, 20)
        for (k in 1..10) moving = g.update(horizonShot(), 0.5, 20L + k * 50) // vyhladená rýchlosť potrebuje čas
        assertFalse(moving.firstFrameReady)
        assertEquals(GuideHint.SLOWER, moving.hint)
        assertFalse(ok.shouldCapture)
    }

    @Test
    fun firstFrameMarksTargetZeroAndBuildsTargets() {
        val g = guideWithFirst()
        assertTrue(g.hasFirstFrame)
        assertTrue(g.isCaptured(0))
        assertEquals(1, g.capturedCount)
        assertEquals(g.total - 1, g.remaining.size)
        assertFalse(g.isComplete)
    }

    @Test
    fun alignedAndHeldTriggersExactlyOnce() {
        val g = guideWithFirst()
        val i = g.remaining.first()
        val r = poseOf(g, i)
        // kým sa drží menej než 350 ms, nespustí
        assertEquals(0, hold(g, r, 0.0, 300))
        val g2 = guideWithFirst()
        val s = g2.update(poseOf(g2, i), 0.0, 0)
        assertTrue(s.aligned)
        assertEquals(i, s.nearest)
        assertEquals(1, hold(g2, poseOf(g2, i), 0.0, 2000, from = 0L))
    }

    @Test
    fun holdProgressGrowsToOne() {
        val g = guideWithFirst()
        val r = poseOf(g, g.remaining.first())
        g.update(r, 0.0, 0)
        val mid = g.update(r, 0.0, 200)
        assertEquals(200f / 350f, mid.holdProgress, 0.01f)
        assertEquals(GuideHint.HOLD, mid.hint)
    }

    @Test
    fun movingFastGivesSlowerAndNoTrigger() {
        val g = guideWithFirst()
        val r = poseOf(g, g.remaining.first())
        assertEquals(0, hold(g, r, 0.4, 2000))
        assertEquals(GuideHint.SLOWER, g.update(r, 0.4, 3000).hint)
    }

    @Test
    fun movingFastDrainsProgressAndNeverTriggers() {
        val g = guideWithFirst()
        val r = poseOf(g, g.remaining.first())
        g.update(r, 0.0, 0)
        val before = g.update(r, 0.0, 200)
        assertTrue(before.holdProgress > 0.5f)
        var last = before
        var t = 220L
        while (t <= 800) { // rýchly pohyb: odpočet klesá, nespustí sa
            last = g.update(r, 2.0, t)
            assertFalse(last.shouldCapture)
            t += 20
        }
        assertEquals(0f, last.holdProgress, 0.001f)
    }

    @Test
    fun jitteryHandStillTriggersWithinOneSecond() {
        val g = guideWithFirst()
        val r = poseOf(g, g.remaining.first())
        var triggers = 0
        var t = 0L
        while (t <= 1000) { // okamžitá rýchlosť striedavo 0,05 a 0,30 rad/s
            val speed = if ((t / 20) % 2 == 0L) 0.05 else 0.30
            if (g.update(r, speed, t).shouldCapture) triggers++
            t += 20
        }
        assertEquals(1, triggers)
    }

    private fun offTarget(g: CaptureGuide, i: Int, deg: Double) = poseOf(g, i) * Mat3.axisAngleDeg(doubleArrayOf(0.0, 1.0, 0.0), deg)

    private fun horizonTarget(g: CaptureGuide) = g.remaining.first { g.targets[it].ring == 0 }

    @Test
    fun hysteresisKeepsCountdownWhenWobbling() {
        val g = guideWithFirst()
        val i = horizonTarget(g)
        val a = offTarget(g, i, 3.2)
        val b = offTarget(g, i, 5.0)
        var triggers = 0
        var t = 0L
        while (t <= 2000) {
            if (g.update(if ((t / 50) % 2 == 0L) a else b, 0.0, t).shouldCapture) triggers++
            t += 50
        }
        assertEquals(1, triggers)
        // 6,5° nestačí na presné zarovnanie
        val g2 = guideWithFirst()
        val s = g2.update(offTarget(g2, i, 6.5), 0.0, 0)
        assertFalse(s.aligned)
        assertEquals(0, hold(g2, offTarget(g2, i, 6.5), 0.0, 1000))
        // 5,0° hneď na začiatku tiež nie (vstup je 3,5°)
        val g3 = guideWithFirst()
        assertEquals(0, hold(g3, offTarget(g3, i, 5.0), 0.0, 1000))
    }

    @Test
    fun nearAssistTriggersAt6DegreesButNotAt8() {
        val g = guideWithFirst()
        val i = horizonTarget(g)
        val r = offTarget(g, i, 6.0)
        var fired: GuideState? = null
        var t = 0L
        while (t <= 1300) {
            val s = g.update(r, 0.0, t)
            if (s.shouldCapture) fired = s
            t += 50
        }
        assertNotNull(fired)
        assertTrue(fired!!.assisted)
        assertEquals(i, fired.nearest)

        val g2 = guideWithFirst()
        assertEquals(0, hold(g2, offTarget(g2, i, 8.0), 0.0, 3000))
        // presné zarovnanie nie je „poistka“
        val g3 = guideWithFirst()
        var normal: GuideState? = null
        t = 0L
        while (t <= 600) {
            val s = g3.update(poseOf(g3, i), 0.0, t)
            if (s.shouldCapture) normal = s
            t += 50
        }
        assertNotNull(normal)
        assertFalse(normal!!.assisted)
    }

    @Test
    fun fastMovementNeverTriggers() {
        val g = guideWithFirst()
        val r = poseOf(g, g.remaining.first())
        assertEquals(0, hold(g, r, 0.6, 5000))
    }

    @Test
    fun targetForManualShotUsesTenDegrees() {
        val g = guideWithFirst()
        val i = horizonTarget(g)
        assertEquals(i, g.targetForManualShot(offTarget(g, i, 8.0)))
        assertEquals(-1, g.targetForManualShot(offTarget(g, i, 15.0)))
        assertEquals(-1, CaptureGuide(fovH, fovV).targetForManualShot(horizonShot())) // pred prvým záberom
    }

    private fun lonelyTarget(g: CaptureGuide, keep: Int) {
        for (i in g.remaining) if (i != keep) g.markCaptured(i)
    }

    @Test
    fun directionHints() {
        val g = guideWithFirst()
        val i = horizonTarget(g)
        lonelyTarget(g, i)
        val pf = g.panoFrame!!
        val t = g.targets[i]
        fun hintAt(yaw: Double, pitch: Double) = g.update(PanoFrame.cameraLookingAt(pf, yaw, pitch), 0.0, 0).hint
        assertEquals(GuideHint.TURN_RIGHT, hintAt(t.yawDeg - 40, t.pitchDeg))
        assertEquals(GuideHint.TURN_LEFT, hintAt(t.yawDeg + 40, t.pitchDeg))
        assertEquals(GuideHint.AIM_UP, hintAt(t.yawDeg, t.pitchDeg - 30))
        assertEquals(GuideHint.AIM_DOWN, hintAt(t.yawDeg, t.pitchDeg + 30))
    }

    @Test
    fun poleHintsAreVertical() {
        for (north in listOf(true, false)) {
            val g = guideWithFirst()
            val idx = g.targets.indexOfFirst { it.isPole && (it.pitchDeg > 0) == north }
            lonelyTarget(g, idx)
            val pf = g.panoFrame!!
            val r = PanoFrame.cameraLookingAt(pf, 0.0, if (north) 60.0 else -60.0)
            val h = g.update(r, 0.0, 0).hint
            assertEquals(if (north) GuideHint.AIM_UP else GuideHint.AIM_DOWN, h)
        }
    }

    @Test
    fun rollHintLeadsBackToZero() {
        // rollDeg > 0 = mobil natočený v smere hodinových ručičiek pri pohľade cez kameru (kameru aj používateľa
        // vidno pozerať tým istým smerom, dopredu): pravý okraj mobilu klesá. Oprava = pootočiť proti smeru
        // hodinových ručičiek (ROLL_LEFT), teda okolo optickej osi o záporný uhol. Pre záporný náklon naopak.
        val z = doubleArrayOf(0.0, 0.0, 1.0)
        for (a in listOf(30.0, -30.0)) {
            val g = guideWithFirst()
            val i = horizonTarget(g)
            val r = poseOf(g, i) * Mat3.axisAngleDeg(z, a)
            val roll = SphereGeo.rollDeg(r)
            assertEquals(a, roll, 0.01)
            assertEquals(0, hold(g, r, 0.0, 2000))
            val hint = g.update(r, 0.0, 3000).hint
            assertEquals(if (roll > 0) GuideHint.ROLL_LEFT else GuideHint.ROLL_RIGHT, hint)
            // overenie smeru: pootočenie podľa rady zmenšuje |náklon|
            val turn = if (hint == GuideHint.ROLL_LEFT) -10.0 else 10.0
            val fixed = r * Mat3.axisAngleDeg(z, turn)
            assertTrue(abs(SphereGeo.rollDeg(fixed)) < abs(roll))
        }
    }

    @Test
    fun steepRollGivesPortrait() {
        val g = guideWithFirst()
        val r = poseOf(g, horizonTarget(g)) * Mat3.axisAngleDeg(doubleArrayOf(0.0, 0.0, 1.0), 60.0)
        assertEquals(GuideHint.PORTRAIT, g.update(r, 0.0, 0).hint)
    }

    @Test
    fun targetFrameCornersMatchPreviewAtTarget() {
        val r = PanoFrame.cameraLookingAt(world, 10.0, 0.0)
        val out = FloatArray(8)
        val (left, top, w, h) = listOf(0.0, 200.0, 1080.0, 1440.0)
        assertTrue(SphereProjection.targetFrameCorners(r, r, fovH, fovV, 0.8, left, top, w, h, out))
        val xs = floatArrayOf(108f, 972f, 972f, 108f)
        val ys = floatArrayOf(344f, 344f, 1496f, 1496f) // 920 ± 0,8·720
        for (k in 0..3) {
            assertEquals(xs[k].toDouble(), out[k * 2].toDouble(), 1.0)
            assertEquals(ys[k].toDouble(), out[k * 2 + 1].toDouble(), 1.0)
        }
        // za kamerou
        val back = PanoFrame.cameraLookingAt(world, 190.0, 0.0)
        assertFalse(SphereProjection.targetFrameCorners(r, back, fovH, fovV, 0.8, left, top, w, h, out))
    }

    @Test
    fun targetFrameCornersRotateOppositeToViewRoll() {
        val target = PanoFrame.cameraLookingAt(world, 0.0, 0.0)
        val view = target * Mat3.axisAngleDeg(doubleArrayOf(0.0, 0.0, 1.0), 20.0)
        val a = FloatArray(8)
        val b = FloatArray(8)
        // štvorcový náhľad a rovnaké zorné polia: otočenie okolo osi je v pixeloch tuhé
        assertTrue(SphereProjection.targetFrameCorners(target, target, 60.0, 60.0, 0.8, 0.0, 0.0, 1000.0, 1000.0, a))
        assertTrue(SphereProjection.targetFrameCorners(view, target, 60.0, 60.0, 0.8, 0.0, 0.0, 1000.0, 1000.0, b))
        for (k in 0..3) {
            val a0 = Math.toDegrees(atan2((a[k * 2 + 1] - 500f).toDouble(), (a[k * 2] - 500f).toDouble()))
            val a1 = Math.toDegrees(atan2((b[k * 2 + 1] - 500f).toDouble(), (b[k * 2] - 500f).toDouble()))
            var d = a1 - a0
            while (d > 180) d -= 360
            while (d < -180) d += 360
            assertEquals(-20.0, d, 0.01) // pohľad natočený o +20° → obrys je na obrazovke natočený o −20°
        }
    }
    @Test
    fun poleTargetIgnoresRoll() {
        val g = guideWithFirst()
        val poleIdx = g.targets.indexOfFirst { it.isPole && it.pitchDeg > 0 }
        for (i in g.remaining) if (i != poleIdx) g.markCaptured(i)
        assertEquals(listOf(poleIdx), g.remaining)
        val r = poseOf(g, poleIdx) * Mat3.axisAngleDeg(doubleArrayOf(0.0, 0.0, 1.0), 40.0)
        assertEquals(1, hold(g, r, 0.0, 2000))
    }

    @Test
    fun captureBlocksFurtherTriggersUntilFinished() {
        val g = guideWithFirst()
        val i = g.remaining.first()
        val r = poseOf(g, i)
        assertEquals(1, hold(g, r, 0.0, 600))
        g.onCaptureStarted(r)
        assertEquals(0, hold(g, r, 0.0, 2000, from = 1000L))
        val moved = g.onCaptureFinished(r)
        assertEquals(0.0, moved, 1e-6)
        g.abortCapture()
        assertEquals(1, hold(g, r, 0.0, 600, from = 5000L)) // po ukončení znova (cieľ nebol označený)
    }

    @Test
    fun movedDuringCaptureIsReported() {
        val g = guideWithFirst()
        val r = poseOf(g, g.remaining.first())
        g.onCaptureStarted(r)
        val r2 = r * Mat3.axisAngleDeg(doubleArrayOf(0.0, 1.0, 0.0), 4.0)
        val moved = g.onCaptureFinished(r2)
        assertEquals(4.0, moved, 0.01)
        assertTrue(moved > CaptureGuide.MAX_MOVE_DEG)
    }

    @Test
    fun undoLastRestoresTarget() {
        val g = guideWithFirst()
        val i = g.remaining.first()
        g.markCaptured(i)
        assertTrue(g.isCaptured(i))
        assertEquals(2, g.capturedCount)
        assertEquals(i, g.undoLast())
        assertFalse(g.isCaptured(i))
        assertEquals(i, g.remaining.first())
        // ručný záber mimo cieľov
        g.markCaptured(-1)
        assertEquals(-1, g.undoLast())
        // zrušenie prvého záberu zruší rám
        assertEquals(0, g.undoLast())
        assertFalse(g.hasFirstFrame)
        assertNull(g.undoLast())
    }

    @Test
    fun capturingAllTargetsCompletes() {
        val g = guideWithFirst()
        assertFalse(g.horizonComplete)
        for (i in g.remaining) g.markCaptured(i)
        assertTrue(g.isComplete)
        assertTrue(g.horizonComplete)
        assertTrue(g.remaining.isEmpty())
        assertEquals(-1, g.update(poseOf(g, 3), 0.0, 0).nearest)
    }

    @Test
    fun fullSweepCapturesEverythingFor29And20Targets() {
        for ((h, v) in listOf(58.9 to 73.9, 85.6 to 102.0)) {
            val total = sweep(h, v, false)
            assertTrue("počet cieľov $total", total in 12..40)
        }
    }

    @Test
    fun fullSweepWithHandJitterCompletes() {
        for ((h, v) in listOf(58.9 to 73.9, 85.6 to 102.0)) {
            val total = sweep(h, v, true)
            assertTrue("počet cieľov $total", total in 12..46)
        }
    }

    /** To isté, čo robí DemoOrientationSource: pomalý presun k prvému nenasnímanému cieľu, stojí, kým sa záber dokončí. */
    private fun sweep(h: Double, v: Double, jitter: Boolean): Int {
        val g = CaptureGuide(h, v)
        val first = horizonShot()
        g.setFirstFrame(first)
        val slewer = DemoSlewer(first)
        val shake = DemoJitter()
        fun pose(t: Long) = if (jitter) shake.apply(slewer.r, t / 1000.0) else slewer.r
        var now = 0L
        val dt = 20L
        var busyUntil = -1L
        var pendingTarget = -1
        var captures = 1
        while (!g.isComplete && now < 900_000L) {
            val busy = now < busyUntil
            if (!busy && pendingTarget >= 0) {
                val moved = g.onCaptureFinished(pose(now))
                assertTrue(moved <= CaptureGuide.MAX_MOVE_DEG)
                g.markCaptured(pendingTarget)
                captures++
                pendingTarget = -1
                continue
            }
            val target = if (busy) null else g.remaining.firstOrNull()?.let { poseOf(g, it) }
            val speed = slewer.step(target, dt / 1000.0)
            val noise = if (jitter) shake.speedNoise(now / 1000.0) else 0.0
            val s = g.update(pose(now), speed + noise, now)
            if (s.shouldCapture && !busy) {
                g.onCaptureStarted(pose(now))
                busyUntil = now + 300
                pendingTarget = s.nearest
            }
            now += dt
        }
        assertTrue("sweep nedobehol (h=$h, v=$v, ostáva ${g.remaining})", g.isComplete)
        assertEquals(g.total, g.capturedCount)
        assertEquals(g.total, captures)
        return g.total
    }

    // ---- projekcia ----

    @Test
    fun projectionCentreRightEdgeAndUp() {
        val g = guideWithFirst()
        val pf = g.panoFrame!!
        val r = PanoFrame.cameraLookingAt(pf, 0.0, 0.0)
        val out = DoubleArray(3)
        val left = 0.0
        val top = 200.0
        val w = 1080.0
        val hgt = 1440.0

        assertTrue(SphereProjection.project(r, pf.dir(0.0, 0.0), fovH, fovV, left, top, w, hgt, out))
        assertEquals(540.0, out[0], 0.01)
        assertEquals(920.0, out[1], 0.01)

        assertTrue(SphereProjection.project(r, pf.dir(fovH / 2, 0.0), fovH, fovV, left, top, w, hgt, out))
        assertEquals(left + w, out[0], 0.5)
        assertEquals(920.0, out[1], 0.5)

        assertTrue(SphereProjection.project(r, pf.dir(0.0, 10.0), fovH, fovV, left, top, w, hgt, out))
        assertTrue("nad stredom má byť menšie y", out[1] < 920.0)
        val fy = (hgt / 2) / tan(Math.toRadians(fovV) / 2)
        assertEquals(920.0 - fy * tan(Math.toRadians(10.0)), out[1], 0.5)
        assertEquals(540.0, out[0], 0.5)

        // za kamerou sa neprojektuje
        assertFalse(SphereProjection.project(r, pf.dir(180.0, 0.0), fovH, fovV, left, top, w, hgt, out))
    }

    @Test
    fun projectionFollowsCameraTurningRight() {
        val g = guideWithFirst()
        val pf = g.panoFrame!!
        val out = DoubleArray(3)
        // kamera otočená doprava o 20° → bod v smere 0° je vľavo od stredu
        val r = PanoFrame.cameraLookingAt(pf, 20.0, 0.0)
        assertTrue(SphereProjection.project(r, pf.dir(0.0, 0.0), fovH, fovV, 0.0, 0.0, 1080.0, 1440.0, out))
        assertTrue(out[0] < 540.0)
    }

    @Test
    fun lensFovFromSensor() {
        // 1/1.3" snímač ~ 9.8 x 7.4 mm, ohnisko 6.9 mm (hlavný 23 mm ekv.)
        val f = LensFov.fromSensor(6.9, 9.8, 7.4)
        assertNotNull(f)
        assertTrue(abs(f!!.hDeg - 56.0) < 6.0)
        assertTrue(f.vDeg > f.hDeg)
        // snímač 16:9 sa oreže na 4:3
        val wide = LensFov.fromSensor(6.9, 9.8, 5.5)
        assertNotNull(wide)
        assertEquals(wide!!.vDeg, Math.toDegrees(2 * Math.atan(5.5 * 4.0 / 3.0 / 2 / 6.9)), 0.01)
        assertNull(LensFov.fromSensor(0.0, 9.8, 7.4))
        // priblíženie 0,5 zdvojnásobí tangens polovice uhla
        val z = LensFov.withZoom(f, 0.5)
        assertEquals(2 * tan(Math.toRadians(f.hDeg / 2)), tan(Math.toRadians(z.hDeg / 2)), 1e-9)
    }
}
