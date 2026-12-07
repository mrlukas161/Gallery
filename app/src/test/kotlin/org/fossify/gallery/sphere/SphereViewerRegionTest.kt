package org.fossify.gallery.sphere

import org.fossify.gallery.spherecore.GPanoInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Výrez GPano → časť gule v prehliadači musí sedieť s tým, ako pixely zapisuje skladač. */
class SphereViewerRegionTest {
    private val fw = 8192
    private val fh = 4096

    /** Smer pixela (x, y) plnej panorámy podľa skladača (Warp.coarseMaps, stred pixela +0,5). */
    private fun stitcherLonLat(xFull: Double, yFull: Double) =
        doubleArrayOf((xFull / fw - 0.5) * 360.0, (0.5 - yFull / fh) * 180.0)

    private fun check(left: Int, top: Int, w: Int, h: Int) {
        val info = GPanoInfo(
            fullPanoWidth = fw, fullPanoHeight = fh, croppedWidth = w, croppedHeight = h,
            croppedLeft = left, croppedTop = top,
        )
        val r = SphereViewerLoader.regionOf(info)
        // sieť prehliadača: vrchol s UV (u, v) leží na lon = lonStart + u·Δlon, lat = latTop − v·Δlat
        for (u in listOf(0.0, 0.13, 0.5, 0.87, 1.0)) for (v in listOf(0.0, 0.31, 0.5, 1.0)) {
            val lon = r.lonStart + u * (r.lonEnd - r.lonStart)
            val lat = r.latTop - v * (r.latTop - r.latBottom)
            val exp = stitcherLonLat(left + u * w, top + v * h)
            assertEquals("lon u=$u", exp[0], lon, 1e-9)
            assertEquals("lat v=$v", exp[1], lat, 1e-9)
        }
    }

    @Test fun cropOnAllFourEdges() {
        // pás okolo prvého záberu orezaný zo všetkých strán (−100°..+97° × 52°..−31°)
        val left = 1820
        val top = 1100
        val w = 4480
        val h = 1890
        check(left, top, w, h)
        val r = SphereViewerLoader.regionOf(
            GPanoInfo(
                fullPanoWidth = fw, fullPanoHeight = fh, croppedWidth = w, croppedHeight = h,
                croppedLeft = left, croppedTop = top,
            )
        )
        assertTrue(r.lonStart > -180.0 && r.lonEnd < 180.0 && r.latTop < 90.0 && r.latBottom > -90.0)
        // úvodný pohľad (prvý záber = stred plnej panorámy, lon 0) je vnútri výrezu
        assertTrue(0.0 > r.lonStart && 0.0 < r.lonEnd)
    }

    @Test fun fullSphereAndRowsOnly() {
        check(0, 0, fw, fh)
        check(0, 700, fw, 2300)
        val full = GPanoInfo(fullPanoWidth = fw, fullPanoHeight = fh, croppedWidth = fw, croppedHeight = fh)
        assertEquals(SphereRegion.FULL, SphereViewerLoader.regionOf(full))
    }
}
