package org.fossify.gallery.spherecore

import nu.pattern.OpenCV
import org.junit.Assert.assertEquals
import org.junit.BeforeClass
import org.junit.Test
import org.opencv.core.Mat

/**
 * Pixel plátna ↔ smer: skladač ([Warp.coarseMaps]) musí kresliť bod plátna presne tam, kam ho kladie
 * [SphereGeo.canvasLon] / [SphereGeo.canvasLat] / [SphereGeo.panoDir]. Tie isté funkcie používa test prehliadača
 * (výrez GPano → sieť gule), takže skladač a prehliadač sa nemôžu rozísť bez toho, aby niektorý test spadol.
 */
class WarpGeometryTest {
    companion object {
        @BeforeClass @JvmStatic fun load() { OpenCV.loadLocally() }
    }

    /** Kamera (R_cp, stĺpce = osi kamery v súradniciach panorámy), ktorej optická os mieri na smer [d]. */
    private fun cameraAt(d: DoubleArray): Mat3 {
        val helper = if (kotlin.math.abs(d[1]) < 0.9) doubleArrayOf(0.0, 1.0, 0.0) else doubleArrayOf(1.0, 0.0, 0.0)
        val a = Vec.normalize(Vec.cross(helper, d))
        val b = Vec.normalize(Vec.cross(d, a))
        return Mat3.fromCols(a, b, d)
    }

    @Test fun canvasPixelMapsToImageCenterOfCameraAimedAtIt() {
        val w = 2048
        val h = 1024
        val cases = listOf(intArrayOf(100, 300), intArrayOf(1500, 700), intArrayOf(1024, 512), intArrayOf(2010, 200), intArrayOf(40, 950))
        for (c in cases) {
            val xc = c[0]
            val yc = c[1]
            val d = SphereGeo.panoDir(SphereGeo.canvasLon(xc + 0.5, w), SphereGeo.canvasLat(yc + 0.5, h))
            val cam = FrameCam(cameraAt(d), 500.0, 800, 600)
            val mx = Mat()
            val my = Mat()
            Warp.coarseMaps(cam, 1.0, w, h, 0, Roi(xc - 16, yc - 16, 32, 32), mx, my)
            // stred zdroja v indexoch pixelov: (800 − 1) / 2, (600 − 1) / 2
            assertEquals("x pre $xc,$yc", 399.5, mx.get(16, 16)[0], 0.25)
            assertEquals("y pre $xc,$yc", 299.5, my.get(16, 16)[0], 0.25)
            mx.release(); my.release()
        }
    }

    @Test fun lonLatConventions() {
        // stred plátna = prvý záber (dopredu), doprava kladná dĺžka, hore kladná šírka
        val f = SphereGeo.panoDir(SphereGeo.canvasLon(1024.0, 2048), SphereGeo.canvasLat(512.0, 1024))
        assertEquals(1.0, f[2], 1e-12)
        val r = SphereGeo.panoDir(SphereGeo.canvasLon(1536.0, 2048), 0.0)
        assertEquals(1.0, r[0], 1e-12)
        val up = SphereGeo.panoDir(0.0, SphereGeo.canvasLat(0.0, 1024))
        assertEquals(1.0, up[1], 1e-12)
    }
}
