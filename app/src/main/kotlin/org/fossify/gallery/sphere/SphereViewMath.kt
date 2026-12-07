package org.fossify.gallery.sphere

import kotlin.math.atan
import kotlin.math.tan

/**
 * Zorné pole prehliadača gule. Uhol [fovLongDeg] platí pozdĺž DLHŠEJ strany obrazovky (na výšku zvisle, na šírku
 * vodorovne), takže otočenie displeja nemení priblíženie a na výšku nevznikne zvislý uhol 120°+ s okrajmi
 * natiahnutými 4× až 11× (tak to bolo, keď sa uhol bral pozdĺž kratšej strany).
 */
object SphereViewMath {
    const val DEFAULT_FOV_LONG = 95.0
    const val MIN_FOV_LONG = 25.0
    const val MAX_FOV_LONG = 110.0

    /** Polovičné rozmery projekčnej roviny vo vzdialenosti 1 (tan polovičných uhlov): [šírka, výška]. */
    fun halfExtents(widthPx: Int, heightPx: Int, fovLongDeg: Double): DoubleArray {
        val w = widthPx.coerceAtLeast(1).toDouble()
        val h = heightPx.coerceAtLeast(1).toDouble()
        val t = tan(Math.toRadians(fovLongDeg / 2))
        return if (w >= h) doubleArrayOf(t, t * h / w) else doubleArrayOf(t * w / h, t)
    }

    /** Vodorovné zorné pole (stupne) pre obrazovku [widthPx] × [heightPx]. */
    fun horizontalFovDeg(widthPx: Int, heightPx: Int, fovLongDeg: Double): Double =
        Math.toDegrees(2 * atan(halfExtents(widthPx, heightPx, fovLongDeg)[0]))

    /** Zvislé zorné pole (stupne) pre obrazovku [widthPx] × [heightPx]. */
    fun verticalFovDeg(widthPx: Int, heightPx: Int, fovLongDeg: Double): Double =
        Math.toDegrees(2 * atan(halfExtents(widthPx, heightPx, fovLongDeg)[1]))

    /**
     * Stupne na pixel v strede obrazovky (1/f pri priamočiarej projekcii): ťahanie prstom posúva obraz presne
     * s prstom, pri každom priblížení aj otočení.
     */
    fun degPerPx(widthPx: Int, heightPx: Int, fovLongDeg: Double): Double {
        val longPx = maxOf(widthPx, heightPx).coerceAtLeast(1)
        return Math.toDegrees(2 * tan(Math.toRadians(fovLongDeg / 2)) / longPx)
    }

    fun clampFov(fovLongDeg: Double): Double = fovLongDeg.coerceIn(MIN_FOV_LONG, MAX_FOV_LONG)
}
