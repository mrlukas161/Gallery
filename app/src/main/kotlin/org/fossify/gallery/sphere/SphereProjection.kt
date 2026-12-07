package org.fossify.gallery.sphere

import org.fossify.gallery.spherecore.Mat3
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.math.tan

/** Premietanie svetových smerov do náhľadu (dierková kamera so zorným poľom aktuálneho objektívu). */
object SphereProjection {
    const val MIN_Z = 0.05

    /**
     * Smer `d` (jednotkový, svet) → súradnice v pixeloch obdĺžnika, v ktorom sa zobrazuje obraz z kamery
     * (vľavo, hore, šírka, výška). `out` = x, y, z (z v súradniciach kamery). Vráti true, ak je smer
     * pred kamerou (z > MIN_Z). Obraz na výšku: hFov = šírka obrázka, vFov = výška.
     */
    fun project(
        rCw: Mat3, d: DoubleArray, hFovDeg: Double, vFovDeg: Double,
        left: Double, top: Double, width: Double, height: Double, out: DoubleArray,
    ): Boolean {
        // Rᵀ · d bez pomocného poľa (volá sa pri každom prekreslení mnohokrát)
        val cz = rCw[0, 2] * d[0] + rCw[1, 2] * d[1] + rCw[2, 2] * d[2]
        out[2] = cz
        if (cz <= MIN_Z) return false
        val cx = rCw[0, 0] * d[0] + rCw[1, 0] * d[1] + rCw[2, 0] * d[2]
        val cy = rCw[0, 1] * d[0] + rCw[1, 1] * d[1] + rCw[2, 1] * d[2]
        val fx = (width / 2) / tan(Math.toRadians(hFovDeg) / 2)
        val fy = (height / 2) / tan(Math.toRadians(vFovDeg) / 2)
        out[0] = left + width / 2 + cx / cz * fx
        out[1] = top + height / 2 + cy / cz * fy
        return true
    }

    /** Roh miniatúry sa kreslí, len ak je jasne pred kamerou. */
    const val MIN_THUMB_Z = 0.1

    /** Na koľko dlaždíc (v každom smere) sa miniatúra rozdelí, keď je časť za kamerou. */
    const val THUMB_TILES = 6
    private const val XYZ = 3 // výstup project(): x, y a hĺbka

    /** Rezerva pri vyraďovaní miniatúr mimo obrazovky (radiány). */
    private const val CULL_MARGIN = 0.05

    /**
     * Cieľ dlaždice: rám náhľadu (vľavo, hore, šírka, výška) a jeho natočenie a zorné pole. Rám je vycentrovaný
     * v obrazovke, ktorá začína v (0, 0) (FIT_CENTER), takže obrazovka siaha `left` / `top` za každý jeho okraj.
     */
    class ViewRect(
        val rCw: Mat3, val hFovDeg: Double, val vFovDeg: Double,
        val left: Double, val top: Double, val width: Double, val height: Double,
    )

    /**
     * Miniatúra nasnímaného záberu (natočenie `rThumb`, zorné pole `thumbH`×`thumbV`) premietnutá do náhľadu.
     * Ak sú pred kamerou všetky štyri rohy, vráti jednu dlaždicu (celý záber); inak záber rozdelí na
     * [THUMB_TILES]² dlaždíc a vráti tie, ktorých rohy sú pred kamerou — miniatúra tak pri okraji nezmizne celá.
     * Dlaždica = 16 čísel: zdroj (u, v v 0..1: vľavo hore, vpravo hore, vpravo dole, vľavo dole) a cieľ (x, y).
     */
    fun thumbTiles(view: ViewRect, rThumb: Mat3, thumbH: Double, thumbV: Double): List<FloatArray> {
        if (!mayBeOnScreen(view, rThumb, thumbH, thumbV)) return emptyList()
        val full = thumbGrid(view, rThumb, thumbH, thumbV, 1)
        return if (full.size == 1) full else thumbGrid(view, rThumb, thumbH, thumbV, THUMB_TILES)
    }

    /**
     * Rýchle vyradenie miniatúry, ktorá je celá mimo obrazovky (napr. za chrbtom): uhol medzi osou miniatúry
     * a osou náhľadu je väčší než polovica uhlopriečky miniatúry plus polovica uhlopriečky obrazovky.
     * Pri 100+ záberoch tak väčšina miniatúr nemusí počítať dlaždice pri každom prekreslení.
     */
    fun mayBeOnScreen(view: ViewRect, rThumb: Mat3, thumbH: Double, thumbV: Double): Boolean {
        val thumbHalf = atan(hypot(tan(Math.toRadians(thumbH / 2)), tan(Math.toRadians(thumbV / 2))))
        val tanH = tan(Math.toRadians(view.hFovDeg / 2))
        val tanV = tan(Math.toRadians(view.vFovDeg / 2))
        // obrazovka siaha za rám náhľadu o left / top na každú stranu
        val sx = if (view.width > 0) tanH * (view.width / 2 + max(view.left, 0.0)) / (view.width / 2) else tanH
        val sy = if (view.height > 0) tanV * (view.height / 2 + max(view.top, 0.0)) / (view.height / 2) else tanV
        val limit = thumbHalf + atan(hypot(sx, sy)) + CULL_MARGIN
        if (limit >= PI) return true
        val b = view.rCw
        // osi z oboch kamier vo svete (tretie stĺpce rotácií)
        val dot = rThumb[0, 2] * b[0, 2] + rThumb[1, 2] * b[1, 2] + rThumb[2, 2] * b[2, 2]
        return acos(dot.coerceIn(-1.0, 1.0)) <= limit
    }

    internal fun thumbGrid(view: ViewRect, rThumb: Mat3, thumbH: Double, thumbV: Double, n: Int): List<FloatArray> {
        val tx = tan(Math.toRadians(thumbH / 2))
        val ty = tan(Math.toRadians(thumbV / 2))
        val side = n + 1
        val xs = FloatArray(side * side)
        val ys = FloatArray(side * side)
        val ok = BooleanArray(side * side)
        val o = DoubleArray(XYZ)
        val d = DoubleArray(XYZ)
        val r = rThumb
        for (j in 0..n) for (i in 0..n) {
            val x = (2.0 * i / n - 1) * tx
            val y = (2.0 * j / n - 1) * ty
            d[0] = r[0, 0] * x + r[0, 1] * y + r[0, 2]
            d[1] = r[1, 0] * x + r[1, 1] * y + r[1, 2]
            d[2] = r[2, 0] * x + r[2, 1] * y + r[2, 2]
            val len = sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2])
            d[0] /= len
            d[1] /= len
            d[2] /= len
            val k = j * side + i
            ok[k] = project(
                view.rCw, d, view.hFovDeg, view.vFovDeg, view.left, view.top, view.width, view.height, o
            ) && o[2] > MIN_THUMB_Z
            xs[k] = o[0].toFloat()
            ys[k] = o[1].toFloat()
        }
        val out = ArrayList<FloatArray>()
        for (j in 0 until n) for (i in 0 until n) {
            val c0 = j * side + i
            val front = ok[c0] && ok[c0 + 1] // horné rohy
            if (front && ok[c0 + side + 1] && ok[c0 + side]) out.add(tile(i, j, n, xs, ys))
        }
        return out
    }

    /** Dlaždica (i, j) mriežky n×n: zdroj v 0..1 a cieľ z premietnutých rohov (vľavo hore, v smere hodín). */
    private fun tile(i: Int, j: Int, n: Int, xs: FloatArray, ys: FloatArray): FloatArray {
        val side = n + 1
        val c0 = j * side + i
        val u0 = i.toFloat() / n
        val u1 = (i + 1).toFloat() / n
        val v0 = j.toFloat() / n
        val v1 = (j + 1).toFloat() / n
        val t = FloatArray(TILE_SIZE)
        floatArrayOf(u0, v0, u1, v0, u1, v1, u0, v1).copyInto(t)
        val corners = intArrayOf(c0, c0 + 1, c0 + side + 1, c0 + side)
        for (k in corners.indices) {
            t[SRC_SIZE + k * 2] = xs[corners[k]]
            t[SRC_SIZE + k * 2 + 1] = ys[corners[k]]
        }
        return t
    }

    const val SRC_SIZE = 8
    const val TILE_SIZE = 16
}

/** Zorné pole objektívu pre obraz na výšku. */
object LensFov {
    data class Fov(val hDeg: Double, val vDeg: Double)

    /** Odhad, keď charakteristiky chýbajú: ekvivalent 24 mm na 35 mm filme. */
    val ASSUMED = Fov(58.0, 73.0)

    /**
     * Zo skutočného ohniska a rozmeru snímača (mm; po zohľadnení aktívnej oblasti). Snímač sa oreže na 4:3.
     * Vráti zorné pole pre portrét pri priblížení 1,0, null pri nezmyselných vstupoch.
     */
    fun fromSensor(focalMm: Double, sensorWmm: Double, sensorHmm: Double): Fov? {
        if (focalMm <= 0 || sensorWmm <= 0 || sensorHmm <= 0) return null
        var long = maxOf(sensorWmm, sensorHmm)
        var short = minOf(sensorWmm, sensorHmm)
        if (long / short > 4.0 / 3.0) long = short * 4.0 / 3.0 else short = long * 3.0 / 4.0
        val landscapeH = Math.toDegrees(2 * atan(long / (2 * focalMm)))
        val landscapeV = Math.toDegrees(2 * atan(short / (2 * focalMm)))
        val f = Fov(hDeg = landscapeV, vDeg = landscapeH) // portrét: šírka obrázka = kratšia strana
        return if (f.hDeg in 20.0..140.0 && f.vDeg in 20.0..160.0) f else null
    }

    /** Priblíženie z: polovica uhla `atan(tan(pol)/z)`. */
    fun withZoom(f: Fov, zoom: Double): Fov {
        if (zoom <= 0 || zoom == 1.0) return f
        fun one(deg: Double) = Math.toDegrees(2 * atan(tan(Math.toRadians(deg) / 2) / zoom))
        return Fov(one(f.hDeg), one(f.vDeg))
    }
}
