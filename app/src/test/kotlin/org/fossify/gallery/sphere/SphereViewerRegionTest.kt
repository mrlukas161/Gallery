package org.fossify.gallery.sphere

import org.fossify.gallery.spherecore.GPanoInfo
import org.fossify.gallery.spherecore.SphereGeo
import org.fossify.gallery.spherecore.StitchDiagnostics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Výrez GPano → sieť gule v prehliadači musí ležať tam, kam pixely kladie skladač. Strana skladača je
 * [SphereGeo.canvasLon] / [SphereGeo.canvasLat] / [SphereGeo.panoDir] (tie isté funkcie používa Warp.coarseMaps,
 * čo overuje WarpGeometryTest v spherecore), strana prehliadača je [SphereViewerLoader.regionOf] a
 * [SphereViewMath.meshLonLat] + [SphereViewMath.dir], z ktorých SphereRenderer.buildMesh skladá vrcholy siete.
 */
class SphereViewerRegionTest {
    private val fw = 8192
    private val fh = 4096

    private fun info(left: Int, top: Int, w: Int, h: Int, pose: Double? = null, initial: Double = 0.0) = GPanoInfo(
        fullPanoWidth = fw, fullPanoHeight = fh, croppedWidth = w, croppedHeight = h,
        croppedLeft = left, croppedTop = top, poseHeadingDeg = pose, initialViewHeadingDeg = initial,
    )

    /** Smer bodu (x, y) plnej panorámy podľa skladača. */
    private fun stitcherDir(xFull: Double, yFull: Double) =
        SphereGeo.panoDir(SphereGeo.canvasLon(xFull, fw), SphereGeo.canvasLat(yFull, fh))

    private fun assertDir(msg: String, exp: DoubleArray, act: DoubleArray) {
        for (k in 0..2) assertEquals("$msg [$k]", exp[k], act[k], 1e-9)
    }

    private fun check(i: GPanoInfo) {
        val r = SphereViewerLoader.regionOf(i)
        // vrchol siete s UV (u, v) ukazuje na textúru v bode (u·šírka, v·výška) výrezu
        for (u in listOf(0.0, 0.13, 0.5, 0.87, 1.0)) for (v in listOf(0.0, 0.31, 0.5, 1.0)) {
            val ll = SphereViewMath.meshLonLat(r, u, v)
            val exp = stitcherDir(i.croppedLeft + u * i.croppedWidth, i.croppedTop + v * i.croppedHeight)
            assertDir("u=$u v=$v", exp, SphereViewMath.dir(ll[0], ll[1]))
        }
    }

    @Test fun cropOnAllFourEdges() {
        // pás okolo prvého záberu orezaný zo všetkých strán (−100°..+97° × 52°..−31°)
        val i = info(1820, 1100, 4480, 1890)
        check(i)
        val r = SphereViewerLoader.regionOf(i)
        assertTrue(r.lonStart > -180.0 && r.lonEnd < 180.0 && r.latTop < 90.0 && r.latBottom > -90.0)
        // úvodný pohľad (prvý záber = stred plnej panorámy) mieri tam, kde skladač nakreslil stred plátna
        assertDir("úvodný pohľad", stitcherDir(fw / 2.0, fh / 2.0), SphereViewMath.dir(i.initialViewYawDeg(), 0.0))
        assertTrue(0.0 > r.lonStart && 0.0 < r.lonEnd)
    }

    @Test fun rotatedCanvasOpensOnFirstFrame() {
        // výsek cez ±180° (skladač otočil plátno): stred plnej panorámy je 90° vpravo od prvého záberu,
        // prvý záber leží v plátne skladača na stĺpci fw/4
        val shiftCols = fw / 4
        val center = shiftCols * 360.0 / fw
        val heading = 200.0
        val i = info(
            1365, 1500, 5462, 1200,
            pose = GPanoInfo.poseHeadingFor(heading, center), initial = GPanoInfo.initialHeadingFor(heading),
        ).copy(diagnostics = StitchDiagnostics(appVersion = "0.68.0", outWidth = fw))
        check(i)
        val r = SphereViewerLoader.regionOf(i)
        val yaw = i.initialViewYawDeg()
        assertEquals(-90.0, yaw, 1e-9)
        assertDir("prvý záber", stitcherDir(fw / 2.0 - shiftCols, fh / 2.0), SphereViewMath.dir(yaw, 0.0))
        assertTrue(yaw > r.lonStart && yaw < r.lonEnd)
    }

    @Test fun fullSphereAndRowsOnly() {
        check(info(0, 0, fw, fh))
        check(info(0, 700, fw, 2300))
        assertEquals(SphereRegion.FULL, SphereViewerLoader.regionOf(info(0, 0, fw, fh)))
    }
}
