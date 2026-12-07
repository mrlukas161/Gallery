package org.fossify.gallery.spherecore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Doladenie polôh, ohniska a skreslenia k1 na presne známych zhodách (bez obrázkov a OpenCV). */
class PoseRefinerTest {
    private val w = 1500
    private val h = 2000
    private val fTrue = SphereGeo.focalPx(58.9, w.toDouble())

    private class Scene(val trueR: Array<Mat3>, val sens: Array<Mat3>, val pairs: List<PairMatches>)

    private fun camera(yawDeg: Double, pitchDeg: Double): Mat3 {
        val y = Math.toRadians(yawDeg)
        val p = Math.toRadians(pitchDeg)
        val fwd = doubleArrayOf(cos(p) * cos(y), cos(p) * sin(y), sin(p))
        val right = Vec.normalize(Vec.cross(fwd, SphereGeo.UP))
        val down = Vec.cross(fwd, right)
        return Mat3.fromCols(right, down, fwd)
    }

    /** Pixel (od stredu záberu) smeru d v kamere r so skreslením k1; null mimo záberu. */
    private fun project(r: Mat3, d: DoubleArray, k1: Double): DoubleArray? {
        val c = r.mulT(d)
        if (c[2] < 0.1) return null
        val xu = c[0] / c[2]
        val yu = c[1] / c[2]
        val q = Distortion.distortRatio(k1, sqrt(xu * xu + yu * yu))
        if (q.isNaN()) return null
        val x = xu * q * fTrue
        val y = yu * q * fTrue
        return if (abs(x) < w / 2.0 - 1 && abs(y) < h / 2.0 - 1) doubleArrayOf(x, y) else null
    }

    /**
     * Tri pásy záberov (horizont 10, ±45° po 6), zhody z náhodných smerov s šumom 0,3 px, senzory s chybou 1,5°.
     * [maxPairs] obmedzí počet dvojíc, [perPair] počet zhôd v dvojici. [armM] > 0 = mobil sa otáča okolo ruky
     * (objektív [armM] metra pred osou otáčania) a body sú 1,5–3 m od osi, teda paralaxa.
     */
    private fun scene(k1: Double, seed: Long = 5, maxPairs: Int = Int.MAX_VALUE, perPair: Int = 150, armM: Double = 0.0): Scene {
        val rnd = Random(seed)
        val cams = ArrayList<Mat3>()
        for (k in 0 until 10) cams.add(camera(k * 36.0, 0.0))
        for (k in 0 until 6) cams.add(camera(k * 60.0 + 18, 45.0))
        for (k in 0 until 6) cams.add(camera(k * 60.0 + 18, -45.0))
        val trueR = cams.toTypedArray()
        val sens = Array(trueR.size) { i ->
            if (i == 0) trueR[0] else {
                val ax = Vec.normalize(doubleArrayOf(rnd.nextGaussian(), rnd.nextGaussian(), rnd.nextGaussian()))
                Mat3.exp(Vec.scale(ax, Math.toRadians(1.5))) * trueR[i]
            }
        }
        val pairs = ArrayList<PairMatches>()
        loop@ for (i in trueR.indices) for (j in i + 1 until trueR.size) {
            if (pairs.size >= maxPairs) break@loop
            val xy = ArrayList<Double>()
            var tries = 0
            while (xy.size < 4 * perPair && tries < 20000) {
                tries++
                // náhodný smer v okolí osi záberu i
                val c = trueR[i].mulT(Vec.normalize(doubleArrayOf(rnd.nextGaussian(), rnd.nextGaussian(), rnd.nextGaussian())))
                if (c[2] < 0.3) continue
                val p = Vec.scale(Vec.normalize(trueR[i].mul(c)), 1.5 + 1.5 * rnd.nextDouble())
                fun from(r: Mat3): DoubleArray {
                    val z = r.col(2)
                    return Vec.normalize(doubleArrayOf(p[0] - armM * z[0], p[1] - armM * z[1], p[2] - armM * z[2]))
                }
                val a = project(trueR[i], from(trueR[i]), k1) ?: continue
                val b = project(trueR[j], from(trueR[j]), k1) ?: continue
                xy.add(a[0] + rnd.nextGaussian() * 0.3); xy.add(a[1] + rnd.nextGaussian() * 0.3)
                xy.add(b[0] + rnd.nextGaussian() * 0.3); xy.add(b[1] + rnd.nextGaussian() * 0.3)
            }
            val cnt = xy.size / 4
            if (cnt >= Matching.MIN_INLIERS) pairs.add(PairMatches(i, j, xy.toDoubleArray(), cnt, cnt, cnt, cnt))
        }
        return Scene(trueR, sens, pairs)
    }

    private fun refine(s: Scene, fitK1: Boolean = true, log: (String) -> Unit = {}): RefineResult {
        val geoms = Array(s.trueR.size) { FrameGeom(w, h, fTrue) }
        return PoseRefiner.refine(s.sens, geoms, 0, s.pairs, {}, log, fitK1)
    }

    private fun poseErrorDeg(res: RefineResult, s: Scene): Double {
        var sum = 0.0
        for (k in s.trueR.indices) sum += (res.rot[k] * s.trueR[k].transpose()).angleDeg()
        return sum / s.trueR.size
    }

    private fun corner(res: RefineResult) = Distortion.cornerShift(res.k1, w, h, fTrue * res.focalScale)

    @Test fun withoutDistortionK1StaysZero() {
        val s = scene(0.0)
        val res = refine(s)
        val pose = poseErrorDeg(res, s)
        println("[k1=0] roh ${corner(res)}, ohnisko ×${res.focalScale}, rms ${res.rmsDeg}°, chyba póz $pose°")
        assertTrue("posun v rohu ${corner(res)}", abs(corner(res)) < 0.003)
        assertEquals(1.0, res.focalScale, 0.003)
        assertTrue("chyba póz $pose", pose < 0.03)
        // rovnaký výsledok ako bez k1 (dnešné správanie)
        val old = refine(s, fitK1 = false)
        assertEquals(0.0, old.k1, 0.0)
        assertEquals(old.rmsDeg, res.rmsDeg, 0.003)
    }

    @Test fun recoversFivePercentBarrel() {
        val k1 = 0.05 / Distortion.cornerR2(w, h, fTrue)
        val s = scene(k1)
        val res = refine(s)
        val old = refine(s, fitK1 = false)
        println("[k1 5 %] roh ${corner(res)}, ohnisko ×${res.focalScale}, rms ${res.rmsDeg}° (bez k1 ${old.rmsDeg}°)")
        assertEquals(0.05, corner(res), 0.004)
        assertEquals(1.0, res.focalScale, 0.005)
        assertTrue("chyba póz ${poseErrorDeg(res, s)} vs ${poseErrorDeg(old, s)}", poseErrorDeg(res, s) < 0.03)
        assertTrue("rms ${res.rmsDeg} vs ${old.rmsDeg}", res.rmsDeg < old.rmsDeg * 0.5)
    }

    @Test fun fewMatchesKeepK1AtZero() {
        val k1 = 0.05 / Distortion.cornerR2(w, h, fTrue)
        val s = scene(k1, maxPairs = 4, perPair = 30)
        assertFalse(PoseRefiner.canFitK1(s.pairs.sumOf { it.count }, s.pairs.size))
        val res = refine(s)
        assertEquals(0.0, res.k1, 0.0)
    }

    @Test fun suspiciousK1FallsBackToZero() {
        // 25 % v rohu je mimo prípustného rozsahu → doladenie sa zopakuje bez skreslenia
        val k1 = 0.25 / Distortion.cornerR2(w, h, fTrue)
        val s = scene(k1)
        val lines = ArrayList<String>()
        val res = refine(s) { lines.add(it) }
        assertEquals(0.0, res.k1, 0.0)
        assertTrue(lines.toString(), lines.any { it.contains("podozrivé") })
    }

    @Test fun parallaxKeepsK1AtZero() {
        // rameno 20 cm: k1 by schovával posun mobilu, preto sa doladenie zopakuje bez skreslenia
        val s = scene(0.0, armM = 0.2)
        val lines = ArrayList<String>()
        val res = refine(s) { lines.add(it) }
        println("[paralaxa] ohnisko ×${res.focalScale}, rms ${res.rmsDeg}°, k1 ${res.k1}; ${lines.joinToString(" | ")}")
        assertEquals(0.0, res.k1, 0.0)
        assertTrue(PoseRefiner.parallaxSuspected(res.focalScale, res.rmsDeg))
        val old = refine(s, fitK1 = false)
        assertEquals(old.focalScale, res.focalScale, 1e-12)
        assertEquals(poseErrorDeg(old, s), poseErrorDeg(res, s), 1e-12)
    }

    @Test fun parallaxRule() {
        assertTrue(PoseRefiner.parallaxSuspected(1.13, 0.51))
        assertTrue(PoseRefiner.parallaxSuspected(1.05, 0.21))
        assertFalse(PoseRefiner.parallaxSuspected(1.04, 0.5)) // ohnisko v norme
        assertFalse(PoseRefiner.parallaxSuspected(1.13, 0.2)) // zhody sedia
        assertFalse(PoseRefiner.parallaxSuspected(1.0, Double.NaN)) // nedolaďovalo sa
    }

    @Test fun distortRatioInvertsModel() {
        for (k1 in doubleArrayOf(-0.04, 0.0, 0.02, 0.1)) for (rd in doubleArrayOf(0.0, 0.3, 0.9, 1.4)) {
            val ru = rd * (1 + k1 * rd * rd)
            val q = Distortion.distortRatio(k1, ru)
            if (ru > 0) assertEquals("k1=$k1 rd=$rd", rd, q * ru, 1e-9)
        }
        // poduškovité ďaleko za okrajom: riešenie na rastúcej vetve neexistuje
        assertTrue(Distortion.distortRatio(-0.1, 10.0).isNaN())
        // súdkovité ďaleko mimo záberu (lúč takmer kolmo na os) ostane ďaleko mimo
        assertTrue(Distortion.distortRatio(0.02, 1000.0) * 1000.0 > 30.0)
    }
}
