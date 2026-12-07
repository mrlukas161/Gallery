package org.fossify.gallery.spherecore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.atan
import kotlin.math.tan

class TargetLayoutTest {
    private val fovs = listOf(
        58.9 to 73.9, // hlavný objektív
        85.6 to 102.0, // širokouhlý
        45.0 to 60.0, 66.0 to 82.0, 50.0 to 65.0,
    )

    private val pano = PanoFrame(doubleArrayOf(0.0, 1.0, 0.0), doubleArrayOf(1.0, 0.0, 0.0), doubleArrayOf(0.0, 0.0, 1.0))

    /** Je smer v centrálnych `frac` (po osiach, v normovaných súradniciach obrazu) záberu s rotáciou r? */
    private fun inside(r: Mat3, d: DoubleArray, h: Double, v: Double, frac: Double): Boolean {
        val c = r.mulT(d)
        if (c[2] <= 1e-6) return false
        val xn = c[0] / c[2] / tan(Math.toRadians(h / 2))
        val yn = c[1] / c[2] / tan(Math.toRadians(v / 2))
        return Math.abs(xn) <= frac && Math.abs(yn) <= frac
    }

    private fun dirs(stepDeg: Double): List<DoubleArray> {
        val out = ArrayList<DoubleArray>()
        var lat = -90.0
        while (lat <= 90.0 + 1e-9) {
            val n = if (Math.abs(lat) > 89.9) 1 else maxOf(1, Math.round(360.0 / stepDeg * Math.cos(Math.toRadians(lat))).toInt()) // rovnomerne po ploche
            for (i in 0 until n) out.add(pano.dir(i * 360.0 / n, lat))
            lat += stepDeg
        }
        return out
    }

    @Test fun coverageForPortraitFovs() {
        val ds = dirs(2.5)
        for ((h, v) in fovs) {
            val targets = TargetLayout.generate(h, v)
            val cams = targets.map { PanoFrame.cameraLookingAt(pano, it.yawDeg, it.pitchDeg) }
            // pokrytie
            var uncovered = 0
            var twice = 0
            for (d in ds) {
                var cnt = 0
                for (r in cams) if (inside(r, d, h, v, 0.92)) cnt++
                if (cnt == 0) uncovered++
                if (cnt >= 2) twice++
            }
            val twiceFrac = twice.toDouble() / ds.size
            // prekryv každého záberu s ostatnými
            var minOverlap = 1.0
            var minIdx = -1
            for ((i, r) in cams.withIndex()) {
                var tot = 0
                var shared = 0
                for (d in ds) {
                    if (!inside(r, d, h, v, 1.0)) continue
                    tot++
                    for ((j, r2) in cams.withIndex()) if (j != i && inside(r2, d, h, v, 1.0)) { shared++; break }
                }
                val f = if (tot == 0) 0.0 else shared.toDouble() / tot
                if (f < minOverlap) { minOverlap = f; minIdx = i }
            }
            println("TargetLayout h=$h v=$v: n=${targets.size} uncovered=$uncovered dvojitéPokrytie=${"%.3f".format(twiceFrac)} minPrekryv=${"%.2f".format(minOverlap)} (cieľ $minIdx)")
            assertEquals("nepokryté smery pre $h×$v", 0, uncovered)
            assertTrue("dvojité pokrytie $twiceFrac pre $h×$v", twiceFrac >= 0.93)
            assertTrue("prekryv $minOverlap pre $h×$v", minOverlap >= 0.20)
            assertTrue("počet ${targets.size} pre $h×$v", targets.size <= 46)
            assertEquals(0.0, targets[0].yawDeg, 0.0)
            assertEquals(0.0, targets[0].pitchDeg, 0.0)
            for ((i, t) in targets.withIndex()) assertEquals(i, t.index)
        }
    }

    // ---- pevné rady podľa hustoty (appka) ----

    /** Zorné polia na výšku: ultraširoký 14 mm, hlavný 23 mm, výrez 2× (46 mm), tele 60 mm (Xiaomi 15). */
    private val uw = 85.7 to 102.1
    private val main = 58.9 to 73.9
    private val crop2 = 31.5 to 41.2
    private val tele = 24.4 to 32.2

    /** Body obrazu záberu r (rovnomerne v pixeloch) ako svetové smery. */
    private fun pixels(r: Mat3, h: Double, v: Double, nx: Int = 24, ny: Int = 32): List<DoubleArray> {
        val tx = tan(Math.toRadians(h / 2))
        val ty = tan(Math.toRadians(v / 2))
        val out = ArrayList<DoubleArray>(nx * ny)
        for (j in 0 until ny) for (i in 0 until nx) {
            val x = ((i + 0.5) / nx * 2 - 1) * tx
            val y = ((j + 0.5) / ny * 2 - 1) * ty
            out.add(Vec.normalize(r.mul(doubleArrayOf(x, y, 1.0))))
        }
        return out
    }

    /** Podiel plochy záberu `a`, ktorý vidí aspoň jeden zo záberov `others`. */
    private fun share(a: Mat3, others: List<Mat3>, h: Double, v: Double): Double {
        val px = pixels(a, h, v)
        return px.count { d -> others.any { inside(it, d, h, v, 1.0) } }.toDouble() / px.size
    }

    private fun cam(t: Target) = PanoFrame.cameraLookingAt(pano, t.yawDeg, t.pitchDeg)

    private data class Overlaps(val horizontal: Double, val rings: Double, val ringToPole: Double, val poleCovered: Double)

    /** Najmenší prekryv so susedom: v rade, medzi susednými radmi (oboma smermi) a medzi najvyšším radom a pólom. */
    private fun overlaps(t: List<Target>, h: Double, v: Double): Overlaps {
        val rings = t.filter { !it.isPole }.groupBy { it.ring }
        var minH = 1.0
        var minRing = 1.0
        var minToPole = 1.0
        var minPole = 1.0
        for ((ring, list) in rings) {
            val sorted = list.sortedBy { it.yawDeg }
            minH = minOf(minH, share(cam(sorted[0]), listOf(cam(sorted[1])), h, v))
            val sign = if (ring >= 0) 1 else -1
            val outer = rings[ring + sign]
            val inner = if (ring == 0) null else rings[ring - sign]
            for (f in list) {
                if (outer != null) minRing = minOf(minRing, share(cam(f), outer.map { cam(it) }, h, v))
                if (inner != null) minRing = minOf(minRing, share(cam(f), inner.map { cam(it) }, h, v))
            }
            if (outer == null && ring != 0) {
                val pole = cam(t.first { it.isPole && it.pitchDeg * sign > 0 })
                for (f in list) minToPole = minOf(minToPole, share(cam(f), listOf(pole), h, v))
                minPole = minOf(minPole, share(pole, list.map { cam(it) }, h, v))
            }
        }
        return Overlaps(minH, minRing, minToPole, minPole)
    }

    private fun uncovered(t: List<Target>, h: Double, v: Double, ds: List<DoubleArray>): Int {
        val cams = t.map { cam(it) }
        return ds.count { d -> cams.none { inside(it, d, h, v, 0.92) } }
    }

    @Test fun densityCountsForPhoneLenses() {
        val std = SphereDensity.STANDARD
        val det = SphereDensity.DETAILED
        fun n(f: Pair<Double, Double>, d: SphereDensity) = TargetLayout.forDensity(f.first, f.second, d).size
        assertTrue("UW štandard ${n(uw, std)}", n(uw, std) in 25..29)
        assertTrue("UW detailná ${n(uw, det)}", n(uw, det) in 37..41)
        assertTrue("1× štandard ${n(main, std)}", n(main, std) in 33..37)
        assertTrue("1× detailná ${n(main, det)}", n(main, det) in 51..55)
        for (f in listOf(crop2, tele)) {
            assertTrue("úzky štandard ${n(f, std)}", n(f, std) >= 100)
            assertTrue("úzky detailná ${n(f, det)} > ${n(f, std)}", n(f, det) > n(f, std))
            assertEquals(TargetLayout.NARROW_OVERLAP_H, TargetLayout.params(f.first, f.second, std).overlapH, 1e-9)
        }
        // širšie zábery nikdy nedajú viac bodov než užšie
        var prev = Int.MAX_VALUE
        for (h in 20..110 step 5) {
            val c = n(h.toDouble() to portraitV(h.toDouble()), std)
            assertTrue("počet pri $h° ($c) > $prev", c <= prev)
            prev = c
        }
    }

    @Test fun densityNeighbourOverlap() {
        for ((f, name) in listOf(uw to "UW", main to "1×", crop2 to "2×", tele to "tele")) {
            val (h, v) = f
            for (d in SphereDensity.values()) {
                val t = TargetLayout.forDensity(h, v, d)
                val p = TargetLayout.params(h, v, d)
                val o = overlaps(t, h, v)
                println("hustota $name $d: n=${t.size} radov ±${p.rings} najvyšší ${"%.1f".format(p.topPitchDeg)}° $o")
                assertTrue("$name $d v rade ${o.horizontal}", o.horizontal >= p.overlapH - 0.03)
                assertTrue("$name $d medzi radmi ${o.rings}", o.rings >= TargetLayout.MIN_RING_SHARE)
                assertTrue("$name $d rad→pól ${o.ringToPole}", o.ringToPole >= TargetLayout.MIN_POLE_SHARE)
                assertTrue("$name $d pól pokrytý ${o.poleCovered}", o.poleCovered >= 0.85)
                assertEquals(0.0, t[0].yawDeg, 0.0)
                assertEquals(0.0, t[0].pitchDeg, 0.0)
                for ((i, x) in t.withIndex()) assertEquals(i, x.index)
            }
        }
    }

    @Test fun densityCoversSphereFrom20To110Degrees() {
        val ds = dirs(2.5)
        for (h in 20..110 step 5) {
            val v = portraitV(h.toDouble())
            for (d in SphereDensity.values()) {
                val t = TargetLayout.forDensity(h.toDouble(), v, d)
                assertEquals("nepokryté smery pre $h×${"%.1f".format(v)} $d", 0, uncovered(t, h.toDouble(), v, ds))
            }
        }
    }

    /** Zvislé zorné pole obrazu 4:3 na výšku k vodorovnému. */
    private fun portraitV(h: Double) = Math.toDegrees(2 * atan(tan(Math.toRadians(h / 2)) * 4.0 / 3.0))
}
