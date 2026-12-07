package org.fossify.gallery.sphere

import org.fossify.gallery.spherecore.Mat3
import kotlin.math.atan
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
        val c = rCw.mulT(d)
        out[2] = c[2]
        if (c[2] <= MIN_Z) return false
        val fx = (width / 2) / tan(Math.toRadians(hFovDeg) / 2)
        val fy = (height / 2) / tan(Math.toRadians(vFovDeg) / 2)
        out[0] = left + width / 2 + c[0] / c[2] * fx
        out[1] = top + height / 2 + c[1] / c[2] * fy
        return true
    }

    /** Roh miniatúry sa kreslí, len ak je jasne pred kamerou. */
    const val MIN_THUMB_Z = 0.1

    /** Na koľko dlaždíc (v každom smere) sa miniatúra rozdelí, keď je časť za kamerou. */
    const val THUMB_TILES = 6
    private const val XYZ = 3 // výstup project(): x, y a hĺbka

    /** Cieľ dlaždice: rám náhľadu (vľavo, hore, šírka, výška) a jeho natočenie a zorné pole. */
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
        val full = thumbGrid(view, rThumb, thumbH, thumbV, 1)
        return if (full.size == 1) full else thumbGrid(view, rThumb, thumbH, thumbV, THUMB_TILES)
    }

    private fun thumbGrid(view: ViewRect, rThumb: Mat3, thumbH: Double, thumbV: Double, n: Int): List<FloatArray> {
        val tx = tan(Math.toRadians(thumbH / 2))
        val ty = tan(Math.toRadians(thumbV / 2))
        val pts = arrayOfNulls<FloatArray>((n + 1) * (n + 1))
        val o = DoubleArray(XYZ)
        for (j in 0..n) for (i in 0..n) {
            val w = rThumb.mul(doubleArrayOf((2.0 * i / n - 1) * tx, (2.0 * j / n - 1) * ty, 1.0))
            val len = sqrt(w[0] * w[0] + w[1] * w[1] + w[2] * w[2])
            val d = doubleArrayOf(w[0] / len, w[1] / len, w[2] / len)
            val ok = project(
                view.rCw, d, view.hFovDeg, view.vFovDeg, view.left, view.top, view.width, view.height, o
            ) && o[2] > MIN_THUMB_Z
            if (ok) pts[j * (n + 1) + i] = floatArrayOf(o[0].toFloat(), o[1].toFloat())
        }
        val out = ArrayList<FloatArray>()
        for (j in 0 until n) for (i in 0 until n) {
            val row = j * (n + 1) + i
            val corners = intArrayOf(row, row + 1, row + n + 2, row + n + 1)
            if (corners.any { pts[it] == null }) continue
            val u0 = i.toFloat() / n
            val u1 = (i + 1).toFloat() / n
            val v0 = j.toFloat() / n
            val v1 = (j + 1).toFloat() / n
            val tile = FloatArray(TILE_SIZE)
            floatArrayOf(u0, v0, u1, v0, u1, v1, u0, v1).copyInto(tile)
            for ((k, c) in corners.withIndex()) {
                tile[SRC_SIZE + k * 2] = pts[c]!![0]
                tile[SRC_SIZE + k * 2 + 1] = pts[c]!![1]
            }
            out.add(tile)
        }
        return out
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
