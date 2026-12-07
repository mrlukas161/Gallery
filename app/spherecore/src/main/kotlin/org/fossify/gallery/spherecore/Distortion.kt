package org.fossify.gallery.spherecore

import kotlin.math.abs
import kotlin.math.cbrt

/**
 * Radiálne skreslenie objektívu s jedným parametrom k1, spoločným pre všetky zábery relácie.
 *
 * SMER MODELU (zvolený zámerne): zo ZMERANÉHO (skresleného) bodu na lúč dierkovej kamery
 *   r_u = r_d · (1 + k1 · r_d²),  teda (x_u, y_u) = (x_d, y_d) · (1 + k1 · r_d²),
 * kde (x_d, y_d) = ((px − cx) / f, (py − cy) / f) sú súradnice pixela normalizované (doladeným) ohniskom
 * a (x_u, y_u, 1) je smer lúča v kamere. k1 > 0 = súdkovité skreslenie (ultraširoký objektív), k1 < 0 = poduškovité.
 * Takto sa lúč zo zhody (Matching, PoseRefiner) počíta priamo a derivácie sú jednoduché; opačný smer
 * (lúč → pixel, mapy v Warp) rieši [distortRatio] Newtonovou metódou. k1 = 0 je presne dnešná dierková kamera.
 */
internal object Distortion {
    private const val NEWTON_ITER = 8

    /** Násobok normalizovaných súradníc pixela, ktorý dá súradnice lúča: 1 + k1·r_d². */
    fun undistortScale(k1: Double, xd: Double, yd: Double): Double = 1.0 + k1 * (xd * xd + yd * yd)

    /**
     * Pre polomer lúča r_u nájde polomer v obraze r_d (r_d·(1 + k1·r_d²) = r_u) a vráti pomer r_d / r_u.
     * NaN, ak riešenie na rastúcej vetve neexistuje (len pri k1 < 0 ďaleko za okrajom záberu).
     */
    fun distortRatio(k1: Double, ru: Double): Double {
        if (k1 == 0.0 || ru < 1e-12) return 1.0
        // k1 > 0: obe hodnoty sú horné odhady koreňa, Newton na konvexnej funkcii zhora konverguje monotónne;
        // k1 < 0: štart r_u je dolný odhad, na konkávnej vetve konverguje zdola
        var rd = if (k1 > 0) minOf(ru, cbrt(ru / k1)) else ru
        repeat(NEWTON_ITER) {
            val d = 1.0 + 3.0 * k1 * rd * rd
            if (d <= 1e-9) return Double.NaN
            rd -= (rd + k1 * rd * rd * rd - ru) / d
        }
        if (k1 < 0 && (1.0 + 3.0 * k1 * rd * rd <= 0 || abs(rd + k1 * rd * rd * rd - ru) > 1e-6 * maxOf(1.0, ru))) {
            return Double.NaN
        }
        return rd / ru
    }

    /** Štvorec normalizovaného polomeru rohu záberu (w × h, ohnisko f). */
    fun cornerR2(w: Int, h: Int, f: Double): Double {
        val x = w / 2.0 / f
        val y = h / 2.0 / f
        return x * x + y * y
    }

    /** Relatívny radiálny posun v rohu záberu (k1·r_c²), napr. 0,05 = 5 %. */
    fun cornerShift(k1: Double, w: Int, h: Int, f: Double): Double = k1 * cornerR2(w, h, f)
}
