package org.fossify.gallery.sphere

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.tan

class SphereViewMathTest {
    // Xiaomi 15: displej 1200 × 2670
    private val shortPx = 1200
    private val longPx = 2670

    /** Radiálne natiahnutie na okraji pozdĺž dlhšej strany (priamočiara projekcia): 1/cos²(polovica uhla). */
    private fun edgeStretch(fovDeg: Double) = 1 / cos(Math.toRadians(fovDeg / 2)).pow(2)

    @Test fun portraitXiaomi15UsesLongSide() {
        val fov = SphereViewMath.DEFAULT_FOV_LONG
        val v = SphereViewMath.verticalFovDeg(shortPx, longPx, fov)
        val h = SphereViewMath.horizontalFovDeg(shortPx, longPx, fov)
        assertEquals(fov, v, 1e-9)
        val expectH = Math.toDegrees(2 * atan(tan(Math.toRadians(fov / 2)) * shortPx / longPx))
        assertEquals(expectH, h, 1e-9)
        assertEquals(52.2, h, 0.1)
        // pôvodne 75° pre kratšiu stranu = zvisle 119° a okraj 3,9×; teraz menej ako 2,3×
        assertTrue(edgeStretch(v) < 2.3)
    }

    @Test fun landscapeXiaomi15SameZoom() {
        val fov = SphereViewMath.DEFAULT_FOV_LONG
        assertEquals(fov, SphereViewMath.horizontalFovDeg(longPx, shortPx, fov), 1e-9)
        assertEquals(
            SphereViewMath.horizontalFovDeg(shortPx, longPx, fov),
            SphereViewMath.verticalFovDeg(longPx, shortPx, fov),
            1e-9
        )
        // otočenie displeja nemení mierku (stupne na pixel)
        assertEquals(
            SphereViewMath.degPerPx(shortPx, longPx, fov),
            SphereViewMath.degPerPx(longPx, shortPx, fov),
            1e-12
        )
    }

    @Test fun projectionExtentsKeepPixelsSquare() {
        for ((w, h) in listOf(shortPx to longPx, longPx to shortPx, 1000 to 1000)) {
            val e = SphereViewMath.halfExtents(w, h, 80.0)
            assertEquals(e[0] / w, e[1] / h, 1e-12)
            assertEquals(tan(Math.toRadians(40.0)), maxOf(e[0], e[1]), 1e-12)
        }
    }

    @Test fun zoomRangeLimitsStretch() {
        assertEquals(SphereViewMath.MAX_FOV_LONG, SphereViewMath.clampFov(170.0), 0.0)
        assertEquals(SphereViewMath.MIN_FOV_LONG, SphereViewMath.clampFov(5.0), 0.0)
        assertTrue(SphereViewMath.MIN_FOV_LONG in 20.0..30.0)
        // maximálne oddialenie: okraj najviac ~3× (pôvodne 145° zvisle a 11×)
        assertTrue(edgeStretch(SphereViewMath.MAX_FOV_LONG) < 3.1)
    }

    @Test fun dragFollowsFingerAtCenter() {
        val fov = SphereViewMath.DEFAULT_FOV_LONG
        val k = SphereViewMath.degPerPx(shortPx, longPx, fov)
        // posun o d px zo stredu má zodpovedať uhlu atan(d / f), f = (dlhá/2) / tan(fov/2)
        val f = (longPx / 2.0) / tan(Math.toRadians(fov / 2))
        val d = 10.0
        assertEquals(Math.toDegrees(atan(d / f)), d * k, 1e-4)
        // pri priblížení sa citlivosť zmenší
        assertTrue(SphereViewMath.degPerPx(shortPx, longPx, 30.0) < k / 3)
    }
}
