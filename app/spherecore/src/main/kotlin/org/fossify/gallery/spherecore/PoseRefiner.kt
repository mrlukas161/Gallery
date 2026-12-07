package org.fossify.gallery.spherecore

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

internal class RefineResult(
    val rot: Array<Mat3>,
    /** Násobok počiatočného ohniska (exp(s)). */
    val focalScale: Double,
    /** Radiálne skreslenie (pozri [Distortion]) v súradniciach normalizovaných doladeným ohniskom; 0 = nedolaďovalo sa. */
    val k1: Double,
    val rmsDeg: Double,
    val iterations: Int,
    val matchCount: Int,
    val initialRmsDeg: Double,
)

/**
 * Spoločné doladenie orientácií záberov, ohniska a skreslenia (Levenberg–Marquardt, husté normálové rovnice).
 * Parametre: pre každý voľný záber 3 (aditívna zmena rotácie sprava, exp mapa) + 1 (log mierky ohniska)
 * + 1 (k1, radiálne skreslenie, len pri dostatku zhôd). Rezíduum zhody: R_i·b_i − R_j·b_j, strata Huber;
 * slabé väzby na orientácie zo senzorov, na počiatočné ohnisko a k1 na nulu.
 */
internal object PoseRefiner {
    const val SIGMA_MATCH_DEG = 0.2
    const val HUBER_DEG = 0.3
    const val PRIOR_SIGMA_DEG = 3.0
    const val FOCAL_SIGMA = 0.08

    /** Slabá väzba k1 na nulu: smerodajná odchýlka radiálneho posunu v rohu záberu (podiel). */
    const val K1_SIGMA_CORNER = 0.05

    /** Väčší posun v rohu (podiel) je podozrivý (paralaxa, zlé zhody): doladenie sa zopakuje s k1 = 0. */
    const val K1_MAX_CORNER = 0.12

    /** k1 sa dolaďuje len pri aspoň toľkých zhodách a dvojiciach; inak ostáva 0. */
    const val K1_MIN_MATCHES = 400
    const val K1_MIN_PAIRS = 6

    /** Paralaxa (mobil sa otáčal okolo ruky): ohnisko ušlo aspoň o 5 % A zvyšková chyba je nad 0,2°. */
    const val PARALLAX_FOCAL_SCALE = 1.05
    const val PARALLAX_RMS_DEG = 0.2

    fun parallaxSuspected(focalScale: Double, rmsDeg: Double): Boolean =
        focalScale >= PARALLAX_FOCAL_SCALE && rmsDeg > PARALLAX_RMS_DEG

    /** Či sa k1 bude dolaďovať (dosť zhôd aj dvojíc). */
    fun canFitK1(matchCount: Int, pairCount: Int): Boolean =
        matchCount >= K1_MIN_MATCHES && pairCount >= K1_MIN_PAIRS

    fun refine(
        sens: Array<Mat3>,
        geoms: Array<FrameGeom>,
        fixed: Int,
        pairs: List<PairMatches>,
        cancel: () -> Unit,
        log: (String) -> Unit,
        fitK1: Boolean = true,
    ): RefineResult {
        var mc = 0
        for (p in pairs) mc += p.count
        val withK = fitK1 && canFitK1(mc, pairs.size)
        val res = Problem(sens, geoms, fixed, pairs, mc, withK).solve(cancel)
        val shift = Distortion.cornerShift(res.k1, geoms[0].w, geoms[0].h, geoms[0].f * res.focalScale)
        log(
            "LM: iter=${res.iterations} zhôd=$mc rms ${"%.3f".format(res.initialRmsDeg)}° → ${"%.3f".format(res.rmsDeg)}° " +
                "ohnisko ×${"%.4f".format(res.focalScale)}" +
                if (withK) " k1=${"%.4f".format(res.k1)} (roh ${"%.1f".format(shift * 100)} %)" else " k1 sa nedolaďuje"
        )
        if (withK && abs(shift) > K1_MAX_CORNER) {
            log("LM: skreslenie ${"%.1f".format(shift * 100)} % v rohu je podozrivé, opakujem bez skreslenia (k1 = 0)")
            return refine(sens, geoms, fixed, pairs, cancel, log, fitK1 = false)
        }
        // pri paralaxe by k1 len schovával posun mobilu (merané: chyba póz sa zhorší); ostáva dnešný model
        if (withK && parallaxSuspected(res.focalScale, res.rmsDeg)) {
            log("LM: zábery sa nekryjú ani so skreslením (pravdepodobne paralaxa), opakujem bez skreslenia (k1 = 0)")
            return refine(sens, geoms, fixed, pairs, cancel, log, fitK1 = false)
        }
        return res
    }

    /** Jedna úloha LM nad spoločným poľom zhôd. */
    private class Problem(
        val sens: Array<Mat3>,
        val geoms: Array<FrameGeom>,
        fixed: Int,
        pairs: List<PairMatches>,
        val mc: Int,
        withK: Boolean,
    ) {
        val n = sens.size
        val mi = IntArray(mc)
        val mj = IntArray(mc)
        val xy = DoubleArray(mc * 4)
        val idx = IntArray(n)
        val free: Int
        val sIdx: Int
        /** Index k1 v parametroch, −1 = k1 sa nedolaďuje (ostáva 0). */
        val kIdx: Int
        val nP: Int
        val sigM = Math.toRadians(SIGMA_MATCH_DEG)
        val hub = Math.toRadians(HUBER_DEG) / sigM
        val sigP = Math.toRadians(PRIOR_SIGMA_DEG)
        /** σ k1 z väzby na nulu (cez posun v rohu pri počiatočnom ohnisku). */
        val sigK = K1_SIGMA_CORNER / Distortion.cornerR2(geoms[0].w, geoms[0].h, geoms[0].f)
        val bigH: Array<DoubleArray>
        val g: DoubleArray

        // pomocné polia pre jednu zhodu
        private val bI = DoubleArray(3)
        private val bJ = DoubleArray(3)
        private val dbI = Array(2) { DoubleArray(3) }
        private val dbJ = Array(2) { DoubleArray(3) }
        private val ji = DoubleArray(9)
        private val jj = DoubleArray(9)
        private val jg = Array(2) { DoubleArray(3) }

        init {
            var o = 0
            for (p in pairs) for (k in 0 until p.count) {
                mi[o] = p.i; mj[o] = p.j
                for (c in 0..3) xy[4 * o + c] = p.xy[4 * k + c]
                o++
            }
            var fr = 0
            for (k in 0 until n) idx[k] = if (k == fixed) -1 else 3 * (fr++)
            free = fr
            sIdx = 3 * free
            kIdx = if (withK) sIdx + 1 else -1
            nP = 3 * free + if (withK) 2 else 1
            bigH = Array(nP) { DoubleArray(nP) }
            g = DoubleArray(nP)
        }

        /** Lúč pre bod (x, y) v px od stredu, ohnisko f, skreslenie k; derivácie podľa s (log ohniska) a k1. */
        fun bearingAndDeriv(x: Double, y: Double, f: Double, k: Double, b: DoubleArray, db: Array<DoubleArray>) {
            val xd = x / f
            val yd = y / f
            val r2 = xd * xd + yd * yd
            val sc = 1.0 + k * r2
            val vx = xd * sc
            val vy = yd * sc
            val nr = sqrt(vx * vx + vy * vy + 1.0)
            b[0] = vx / nr; b[1] = vy / nr; b[2] = 1.0 / nr
            // d(x_d)/ds = −x_d, teda d(x_u)/ds = −x_d·(1 + 3·k·r²); d(x_u)/dk = x_d·r²
            val ds = -(1.0 + 3.0 * k * r2)
            unitDeriv(b, nr, xd * ds, yd * ds, db[0])
            unitDeriv(b, nr, xd * r2, yd * r2, db[1])
        }

        /** Derivácia jednotkového vektora b = v/|v| pri zmene v o (dx, dy, 0). */
        private fun unitDeriv(b: DoubleArray, nr: Double, dx: Double, dy: Double, out: DoubleArray) {
            val bd = b[0] * dx + b[1] * dy
            out[0] = (dx - b[0] * bd) / nr
            out[1] = (dy - b[1] * bd) / nr
            out[2] = (0.0 - b[2] * bd) / nr
        }

        /** Spočíta cenu; ak build, naplní H a g (Gauss–Newton s IRLS váhami). */
        fun evaluate(r: Array<Mat3>, sv: Double, kv: Double, build: Boolean): Double {
            if (build) {
                for (a in 0 until nP) java.util.Arrays.fill(bigH[a], 0.0)
                java.util.Arrays.fill(g, 0.0)
            }
            var cost = 0.0
            val es = exp(sv)
            val inv2 = 1.0 / (sigM * sigM)
            val gIdx = intArrayOf(sIdx, kIdx)
            val nG = if (kIdx >= 0) 2 else 1
            val res = DoubleArray(3)
            for (m in 0 until mc) {
                val i = mi[m]
                val j = mj[m]
                bearingAndDeriv(xy[4 * m], xy[4 * m + 1], geoms[i].f * es, kv, bI, dbI)
                bearingAndDeriv(xy[4 * m + 2], xy[4 * m + 3], geoms[j].f * es, kv, bJ, dbJ)
                val wi = r[i].mul(bI)
                val wj = r[j].mul(bJ)
                res[0] = wi[0] - wj[0]; res[1] = wi[1] - wj[1]; res[2] = wi[2] - wj[2]
                val e = sqrt(res[0] * res[0] + res[1] * res[1] + res[2] * res[2]) / sigM
                val wgt: Double
                if (e <= hub) { cost += 0.5 * e * e; wgt = 1.0 } else { cost += hub * (e - 0.5 * hub); wgt = hub / e }
                if (!build) continue
                val ri = r[i].m
                val rj = r[j].m
                // Ji = −R_i [b_i]×, Jj = +R_j [b_j]×; globálne stĺpce (s, k1) = R_i·∂b_i − R_j·∂b_j
                crossMat(ri, bI, ji, -1.0)
                crossMat(rj, bJ, jj, 1.0)
                for (q in 0 until nG) {
                    val dwi = mulv(ri, dbI[q])
                    val dwj = mulv(rj, dbJ[q])
                    for (c in 0..2) jg[q][c] = dwi[c] - dwj[c]
                }
                val wv = wgt * inv2
                val a = idx[i]
                val b = idx[j]
                if (a >= 0) addBlock(a, ji, a, ji, res, wv)
                if (b >= 0) addBlock(b, jj, b, jj, res, wv)
                if (a >= 0 && b >= 0) {
                    for (p in 0..2) for (p2 in 0..2) {
                        var h = 0.0
                        for (q in 0..2) h += ji[q * 3 + p] * jj[q * 3 + p2]
                        bigH[a + p][b + p2] += wv * h
                        bigH[b + p2][a + p] += wv * h
                    }
                }
                for (q in 0 until nG) {
                    val gi = gIdx[q]
                    for (p in 0..2) {
                        if (a >= 0) {
                            var h = 0.0
                            for (c in 0..2) h += ji[c * 3 + p] * jg[q][c]
                            bigH[a + p][gi] += wv * h; bigH[gi][a + p] += wv * h
                        }
                        if (b >= 0) {
                            var h = 0.0
                            for (c in 0..2) h += jj[c * 3 + p] * jg[q][c]
                            bigH[b + p][gi] += wv * h; bigH[gi][b + p] += wv * h
                        }
                    }
                    for (q2 in 0 until nG) {
                        bigH[gi][gIdx[q2]] += wv * (jg[q][0] * jg[q2][0] + jg[q][1] * jg[q2][1] + jg[q][2] * jg[q2][2])
                    }
                    g[gi] += wv * (jg[q][0] * res[0] + jg[q][1] * res[1] + jg[q][2] * res[2])
                }
            }
            // väzby na senzory, ohnisko a skreslenie
            for (k in 0 until n) {
                if (idx[k] < 0) continue
                val p = (sens[k].transpose() * r[k]).log()
                val w = 1.0 / (sigP * sigP)
                cost += 0.5 * w * (p[0] * p[0] + p[1] * p[1] + p[2] * p[2])
                if (build) for (c in 0..2) { g[idx[k] + c] += w * p[c]; bigH[idx[k] + c][idx[k] + c] += w }
            }
            val wf = 1.0 / (FOCAL_SIGMA * FOCAL_SIGMA)
            cost += 0.5 * wf * sv * sv
            if (build) { g[sIdx] += wf * sv; bigH[sIdx][sIdx] += wf }
            if (kIdx >= 0) {
                val wk = 1.0 / (sigK * sigK)
                cost += 0.5 * wk * kv * kv
                if (build) { g[kIdx] += wk * kv; bigH[kIdx][kIdx] += wk }
            }
            return cost
        }

        /** Diagonálny blok rotácie záberu a jeho gradient. */
        private fun addBlock(a: Int, ja: DoubleArray, b: Int, jb: DoubleArray, res: DoubleArray, wv: Double) {
            for (p in 0..2) {
                var gv = 0.0
                for (q in 0..2) gv += ja[q * 3 + p] * res[q]
                g[a + p] += wv * gv
                for (p2 in 0..2) {
                    var h = 0.0
                    for (q in 0..2) h += ja[q * 3 + p] * jb[q * 3 + p2]
                    bigH[a + p][b + p2] += wv * h
                }
            }
        }

        fun rms(r: Array<Mat3>, sv: Double, kv: Double): Double {
            val es = exp(sv)
            var sum = 0.0
            var cnt = 0
            val lim = Math.toRadians(1.0)
            for (m in 0 until mc) {
                val i = mi[m]; val j = mj[m]
                bearingAndDeriv(xy[4 * m], xy[4 * m + 1], geoms[i].f * es, kv, bI, dbI)
                bearingAndDeriv(xy[4 * m + 2], xy[4 * m + 3], geoms[j].f * es, kv, bJ, dbJ)
                val wi = r[i].mul(bI); val wj = r[j].mul(bJ)
                val d2 = (wi[0] - wj[0]).let { it * it } + (wi[1] - wj[1]).let { it * it } + (wi[2] - wj[2]).let { it * it }
                if (d2 < lim * lim) { sum += d2; cnt++ }
            }
            return if (cnt == 0) Double.NaN else Math.toDegrees(sqrt(sum / cnt))
        }

        fun solve(cancel: () -> Unit): RefineResult {
            var rot = Array(n) { sens[it] }
            var s = 0.0
            var kv = 0.0
            val initialRms = if (mc > 0) rms(rot, s, kv) else Double.NaN
            if (mc == 0) return RefineResult(rot, 1.0, 0.0, Double.NaN, 0, 0, initialRms)

            var cost = evaluate(rot, s, kv, true)
            var mu = 1e-3
            var iter = 0
            var smallSteps = 0
            while (iter < 60) {
                cancel()
                iter++
                // LM krok
                var accepted = false
                var tries = 0
                while (tries < 12) {
                    tries++
                    val aM = Array(nP) { a -> DoubleArray(nP) { b -> bigH[a][b] } }
                    for (a in 0 until nP) aM[a][a] += mu * maxOf(bigH[a][a], 1e-9)
                    val rhs = DoubleArray(nP) { -g[it] }
                    val dx = solveCholesky(aM, rhs)
                    if (dx == null) { mu *= 10; continue }
                    val nr = Array(n) { k ->
                        if (idx[k] < 0) rot[k] else rot[k] * Mat3.exp(doubleArrayOf(dx[idx[k]], dx[idx[k] + 1], dx[idx[k] + 2]))
                    }
                    val ns = s + dx[sIdx]
                    val nk = if (kIdx >= 0) kv + dx[kIdx] else kv
                    val nc = evaluate(nr, ns, nk, false)
                    if (nc < cost) {
                        val rel = (cost - nc) / maxOf(cost, 1e-12)
                        var mx = 0.0
                        for (v in dx) mx = maxOf(mx, abs(v))
                        rot = nr; s = ns; kv = nk
                        cost = evaluate(rot, s, kv, true)
                        mu = maxOf(mu / 3, 1e-9)
                        accepted = true
                        if (rel < 1e-6 || mx < 1e-8) smallSteps++ else smallSteps = 0
                        break
                    } else {
                        mu *= 4
                    }
                }
                if (!accepted || smallSteps >= 2) break
            }
            return RefineResult(rot, exp(s), kv, rms(rot, s, kv), iter, mc, initialRms)
        }
    }

    /** out = k · M · [b]× (M riadkovo 3×3). */
    private fun crossMat(m: DoubleArray, b: DoubleArray, out: DoubleArray, k: Double) {
        // [b]× = [[0,−bz,by],[bz,0,−bx],[−by,bx,0]]
        for (r in 0..2) {
            val m0 = m[r * 3]; val m1 = m[r * 3 + 1]; val m2 = m[r * 3 + 2]
            out[r * 3] = k * (m1 * b[2] - m2 * b[1])
            out[r * 3 + 1] = k * (-m0 * b[2] + m2 * b[0])
            out[r * 3 + 2] = k * (m0 * b[1] - m1 * b[0])
        }
    }

    private fun mulv(m: DoubleArray, v: DoubleArray) = doubleArrayOf(
        m[0] * v[0] + m[1] * v[1] + m[2] * v[2],
        m[3] * v[0] + m[4] * v[1] + m[5] * v[2],
        m[6] * v[0] + m[7] * v[1] + m[8] * v[2],
    )

    /** Rieši A x = b pre symetrickú pozitívne definitnú A (Cholesky); null ak nie je PD. */
    fun solveCholesky(a: Array<DoubleArray>, b: DoubleArray): DoubleArray? {
        val n = b.size
        val l = Array(n) { DoubleArray(n) }
        for (i in 0 until n) {
            for (j in 0..i) {
                var sum = a[i][j]
                for (k in 0 until j) sum -= l[i][k] * l[j][k]
                if (i == j) {
                    if (sum <= 1e-18) return null
                    l[i][i] = sqrt(sum)
                } else l[i][j] = sum / l[j][j]
            }
        }
        val y = DoubleArray(n)
        for (i in 0 until n) {
            var sum = b[i]
            for (k in 0 until i) sum -= l[i][k] * y[k]
            y[i] = sum / l[i][i]
        }
        val x = DoubleArray(n)
        for (i in n - 1 downTo 0) {
            var sum = y[i]
            for (k in i + 1 until n) sum -= l[k][i] * x[k]
            x[i] = sum / l[i][i]
        }
        return x
    }
}
