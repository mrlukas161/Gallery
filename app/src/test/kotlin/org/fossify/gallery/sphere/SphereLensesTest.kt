package org.fossify.gallery.sphere

import org.fossify.gallery.spherecore.PanoFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.tan

class SphereLensesTest {
    // Xiaomi 15 (približne): logická zadná kamera „0" a fyzické 14 mm / 23 mm / 60 mm ekvivalent
    private val main = CamSpec("2", 6.9, 9.8, 7.35)
    private val uw = CamSpec("3", 2.2, 5.6, 4.2)
    private val tele = CamSpec("4", 10.3, 5.6, 4.2)
    private val logical = CamSpec("0", 2.2, 9.8, 7.35, logical = true) // prvé ohnisko patrí ultraširokému
    private val cams = listOf(logical, main, uw, tele)
    private val mainFov = main.fov!!

    @Test
    fun baseFovPrefersActivePhysicalCamera() {
        val b = SphereLenses.resolveBase("2", 6.9, logical, cams)
        assertEquals(SphereLenses.SOURCE_ACTIVE, b.source)
        assertEquals(mainFov, b.fov)
    }

    @Test
    fun baseFovFromResultFocalUsesMatchingSensor() {
        // bez ID aktívnej kamery: ohnisko z výsledku snímania, snímač fyzickej kamery s rovnakým ohniskom
        val b = SphereLenses.resolveBase(null, 6.92, logical, cams)
        assertEquals(SphereLenses.SOURCE_RESULT, b.source)
        assertEquals(LensFov.fromSensor(6.92, 9.8, 7.35), b.fov)
        // neznáma fyzická kamera: snímač logickej
        val c = SphereLenses.resolveBase("99", 6.9, logical, listOf(logical))
        assertEquals(SphereLenses.SOURCE_RESULT, c.source)
        assertEquals(LensFov.fromSensor(6.9, 9.8, 7.35), c.fov)
    }

    @Test
    fun baseFovFallsBackToCharacteristicsThenAssumed() {
        val b = SphereLenses.resolveBase(null, null, logical, cams)
        assertEquals(SphereLenses.SOURCE_CHARACTERISTICS, b.source)
        assertEquals(logical.fov, b.fov)
        val a = SphereLenses.resolveBase(null, null, null, emptyList())
        assertEquals(SphereLenses.SOURCE_ASSUMED, a.source)
        assertEquals(LensFov.ASSUMED, a.fov)
    }

    @Test
    fun chipsForFullPhone() {
        val chips = SphereLenses.chips(0.6, 60.0, mainFov, cams, longLenses = true)
        assertEquals(listOf("uw", "1x", "2x", "tele"), chips.map { it.key })
        assertEquals(listOf("0,6×", "1×", "2×"), chips.take(3).map { it.label })
        val t = chips.last()
        val ratio = tan(Math.toRadians(mainFov.hDeg / 2)) / tan(Math.toRadians(tele.fov!!.hDeg / 2))
        assertEquals(ratio, t.zoom, 1e-9)
        assertEquals(SphereLenses.label(ratio), t.label)
        assertTrue(t.zoom >= SphereLenses.TELE_MIN_RATIO)
        // zorné pole čipu = zorné pole pri 1× zmenšené priblížením
        for (c in chips) assertEquals(LensFov.withZoom(mainFov, c.zoom), c.fov)
        assertTrue(chips[0].fov.hDeg > chips[1].fov.hDeg && chips[1].fov.hDeg > chips[2].fov.hDeg)
    }

    @Test
    fun chipsOnlyForWhatPhoneHas() {
        // bez ultraširokého a bez priblíženia: len 1×
        assertEquals(listOf("1x"), SphereLenses.chips(1.0, 1.0, mainFov, cams, longLenses = true).map { it.key })
        // 2× výrezom, ale tele nie je (alebo maxZoom < 3)
        val noTele = SphereLenses.chips(1.0, 8.0, mainFov, listOf(logical, main), longLenses = true)
        assertEquals(listOf("1x", "2x"), noTele.map { it.key })
        assertEquals(listOf("1x", "2x"), SphereLenses.chips(1.0, 2.5, mainFov, cams, longLenses = true).map { it.key })
        // zoom 0,96 ešte nie je ultraširoký
        val noUw = SphereLenses.chips(0.96, 1.0, mainFov, cams, longLenses = true)
        assertFalse(noUw.any { it.key == SphereLenses.KEY_UW })
        // „tele" kratšie než 2,2× hlavného sa neponúkne
        val shortTele = CamSpec("5", 13.0, 9.8, 7.35)
        assertNull(SphereLenses.teleRatio(mainFov, listOf(main, shortTele)))
        // logická kamera sa za tele nepovažuje
        assertNull(SphereLenses.teleRatio(mainFov, listOf(CamSpec("6", 20.0, 9.8, 7.35, logical = true))))
    }

    @Test
    fun pickDefaultsToMainLens() {
        val chips = SphereLenses.chips(0.6, 10.0, mainFov, cams, longLenses = true)
        assertEquals("1x", SphereLenses.pick(chips, null).key)
        assertEquals("uw", SphereLenses.pick(chips, "uw").key)
        val noUw = SphereLenses.chips(1.0, 1.0, mainFov, cams, longLenses = true)
        assertEquals("1x", SphereLenses.pick(noUw, "uw").key) // zapamätaný objektív telefón nemá
    }

    @Test
    fun longLensesHiddenByDefault() {
        // 0.68: Sféra ponúka len 0,6× a 1×, aj keď telefón má 2× aj tele
        assertFalse(SphereLenses.LONG_LENSES)
        val chips = SphereLenses.chips(0.6, 60.0, mainFov, cams)
        assertEquals(listOf("uw", "1x"), chips.map { it.key })
        assertEquals(listOf("1x"), SphereLenses.chips(1.0, 60.0, mainFov, cams).map { it.key })
        // zapamätaná voľba „2x"/„tele" z predchádzajúcej verzie → hlavný objektív, bez pádu
        assertEquals("1x", SphereLenses.pick(chips, "2x").key)
        assertEquals("1x", SphereLenses.pick(chips, "tele").key)
        assertEquals(1.0, SphereLenses.pick(chips, SphereLenses.KEY_TELE).zoom, 0.0)
    }

    @Test
    fun labelsAndEstimate() {
        assertEquals("0,6×", SphereLenses.label(0.6))
        assertEquals("0,5×", SphereLenses.label(0.5))
        assertEquals("1×", SphereLenses.label(1.0))
        assertEquals("2,6×", SphereLenses.label(2.61))
        assertEquals("3×", SphereLenses.label(2.98))
        assertEquals(2, SphereLenses.estimateMinutes(35))
        assertEquals(1, SphereLenses.estimateMinutes(5))
        assertTrue(SphereLenses.estimateMinutes(104) >= 5)
    }

    // ---- CameraGate (B2) ----

    @Test
    fun cameraDiagKeepsAllBackCameras() {
        val d = SphereLenses.cameraDiag("0", cams, SphereLenses.KEY_UW, 0.6, "DETAILED", 39)
        assertEquals("0", d.cameraId)
        assertEquals(listOf("0", "2", "3", "4"), d.backCameras.map { it.id })
        val l = d.backCameras.first()
        assertTrue(l.logical)
        assertEquals(2.2, l.focalMm, 1e-9)
        assertEquals(9.8, l.sensorWmm, 1e-9)
        assertEquals(7.35, l.sensorHmm, 1e-9)
        assertFalse(d.backCameras[1].logical)
        assertEquals(SphereLenses.KEY_UW, d.lensChip)
        assertEquals(0.6, d.zoomRatio!!, 1e-9)
        assertEquals("DETAILED", d.density)
        assertEquals(39, d.targetCount)
    }

    @Test
    fun gateBlocksUntilZoomConfirmed() {
        val g = CameraGate()
        val t = g.requestZoom(0.6)
        assertFalse(g.ready)
        g.zoomResult(t, ok = false)
        assertFalse(g.ready)
        val t2 = g.requestZoom(0.6)
        g.zoomResult(t, ok = true) // staršia požiadavka sa ignoruje
        assertFalse(g.ready)
        g.zoomResult(t2, ok = true)
        assertTrue(g.ready)
    }

    @Test
    fun gateReappliesZoomAfterReopen() {
        val g = CameraGate()
        g.zoomResult(g.requestZoom(0.6), ok = true)
        assertTrue(g.ready)
        // návrat z pozadia: CameraX zoom vynulovala, kamera sa znova otvorila
        val t = g.cameraOpened(exposureLocked = true)
        assertFalse(g.ready)
        assertEquals(0.6, g.zoom, 0.0)
        g.zoomResult(t, ok = true)
        assertFalse("expozícia ešte nie je znova zamknutá", g.ready)
        g.relocked()
        assertTrue(g.ready)
        // bez zámku expozície stačí potvrdený zoom
        g.zoomResult(g.cameraOpened(exposureLocked = false), ok = true)
        assertTrue(g.ready)
    }

    @Test
    fun gateNoticesZoomResetBehindItsBack() {
        val g = CameraGate()
        assertNull(g.zoomObserved(1.0)) // nič potvrdené, čaká sa
        g.zoomResult(g.requestZoom(0.6), ok = true)
        assertNull(g.zoomObserved(0.6))
        val t = g.zoomObserved(1.0)
        assertTrue(t != null && g.isCurrent(t))
        assertFalse(g.ready)
        assertEquals(0.6, g.zoom, 0.0)
    }

    @Test
    fun gateClosedAfterStopUntilReopened() {
        val g = CameraGate()
        g.zoomResult(g.selectZoom(1.0), ok = true) // predvolený 1×
        assertTrue(g.ready)
        // odchod do pozadia: CameraX vynuluje priblíženie na 1,0 = zvolené, zoomObserved to nepostrehne
        val stale = g.requestZoom(1.0)
        g.zoomResult(stale, ok = false)
        g.zoomResult(g.selectZoom(1.0), ok = true)
        g.cameraClosed()
        assertFalse("po zatvorení kamery sa nesmie fotiť", g.ready)
        assertNull(g.zoomObserved(1.0))
        assertFalse(g.ready)
        // po otvorení: najprv potvrdený zoom, potom obnovené zámky
        val t = g.cameraOpened(exposureLocked = true)
        assertFalse(g.ready)
        g.zoomResult(t, ok = true)
        assertFalse(g.ready)
        g.relocked()
        assertTrue(g.ready)
    }

    @Test
    fun lateZoomResultAfterCloseIsIgnored() {
        val g = CameraGate()
        val t = g.selectZoom(2.0)
        g.cameraClosed()
        g.zoomResult(t, ok = true) // výsledok z kamery, ktorá sa medzitým zavrela
        assertFalse(g.ready)
        assertFalse(g.isCurrent(t))
    }

    @Test
    fun gateStallsAfterRetriesAndManualRetryRestarts() {
        val g = CameraGate()
        g.selectZoom(2.0)
        repeat(CameraGate.MAX_RETRIES) {
            assertTrue(g.zoomFailed())
            assertFalse(g.stalled)
        }
        assertFalse("po vyčerpaní pokusov sa to vzdá", g.zoomFailed())
        assertTrue(g.stalled)
        // ručná spúšť: nový pokus s čerstvými opakovaniami
        val t = g.retry()
        assertFalse(g.stalled)
        assertEquals(2.0, g.zoom, 0.0)
        assertTrue(g.zoomFailed())
        g.zoomResult(t, ok = true)
        assertTrue(g.ready)
        assertFalse(g.stalled)
    }

    @Test
    fun fallbackLensStartsWithFreshRetries() {
        val g = CameraGate()
        g.selectZoom(3.0)
        repeat(CameraGate.MAX_RETRIES + 1) { g.zoomFailed() }
        assertTrue(g.stalled)
        g.selectZoom(1.0) // záloha na hlavný objektív
        assertFalse(g.stalled)
        assertTrue("záloha má vlastné pokusy", g.zoomFailed())
        // znovuotvorenie kamery tiež začína s čerstvými pokusmi
        repeat(CameraGate.MAX_RETRIES) { g.zoomFailed() }
        g.cameraOpened(exposureLocked = false)
        assertTrue(g.zoomFailed())
    }

    // ---- miniatúry (B8) ----

    private val world = PanoFrame(
        doubleArrayOf(0.0, 1.0, 0.0), doubleArrayOf(1.0, 0.0, 0.0), doubleArrayOf(0.0, 0.0, 1.0)
    )
    private val view = SphereProjection.ViewRect(
        PanoFrame.cameraLookingAt(world, 0.0, 0.0), 58.9, 73.9, 0.0, 0.0, 1080.0, 1440.0
    )

    @Test
    fun thumbFullyInFrontIsOneTile() {
        val r = PanoFrame.cameraLookingAt(world, 20.0, 0.0)
        val tiles = SphereProjection.thumbTiles(view, r, 58.9, 73.9)
        assertEquals(1, tiles.size)
        val out = DoubleArray(3)
        // ľavý horný roh dlaždice = ľavý horný roh záberu
        val tx = tan(Math.toRadians(58.9 / 2))
        val ty = tan(Math.toRadians(73.9 / 2))
        val w = r.mul(doubleArrayOf(-tx, -ty, 1.0))
        val n = Math.sqrt(w[0] * w[0] + w[1] * w[1] + w[2] * w[2])
        val d = doubleArrayOf(w[0] / n, w[1] / n, w[2] / n)
        SphereProjection.project(view.rCw, d, 58.9, 73.9, 0.0, 0.0, 1080.0, 1440.0, out)
        assertEquals(out[0], tiles[0][SphereProjection.SRC_SIZE].toDouble(), 0.5)
        assertEquals(out[1], tiles[0][SphereProjection.SRC_SIZE + 1].toDouble(), 0.5)
        assertEquals(0f, tiles[0][0])
        assertEquals(1f, tiles[0][4])
    }

    @Test
    fun thumbPartlyBehindCameraKeepsVisibleTiles() {
        // ultraširoký záber otočený o 80°: jeho pravý okraj je za kamerou, ľavá časť je v obraze
        val r = PanoFrame.cameraLookingAt(world, 80.0, 0.0)
        val tiles = SphereProjection.thumbTiles(view, r, 85.7, 102.1)
        val all = SphereProjection.THUMB_TILES * SphereProjection.THUMB_TILES
        assertTrue("dlaždíc ${tiles.size}", tiles.isNotEmpty() && tiles.size < all)
        for (t in tiles) for (v in t) assertTrue(v.isFinite())
        // viditeľná je ľavá časť záberu (u od 0)
        assertEquals(0f, tiles.minOf { it[0] })
        // úplne za kamerou: nič
        val behind = PanoFrame.cameraLookingAt(world, 180.0, 0.0)
        assertTrue(SphereProjection.thumbTiles(view, behind, 58.9, 73.9).isEmpty())
    }

    @Test
    fun thumbBehindIsCulledWithoutTiling() {
        val behind = PanoFrame.cameraLookingAt(world, 180.0, 0.0)
        assertFalse(SphereProjection.mayBeOnScreen(view, behind, 58.9, 73.9))
        assertFalse(SphereProjection.mayBeOnScreen(view, PanoFrame.cameraLookingAt(world, 120.0, 0.0), 31.5, 41.2))
        // čiastočne viditeľné ostávajú
        assertTrue(SphereProjection.mayBeOnScreen(view, PanoFrame.cameraLookingAt(world, 80.0, 0.0), 85.7, 102.1))
        assertTrue(SphereProjection.mayBeOnScreen(view, PanoFrame.cameraLookingAt(world, 0.0, 0.0), 24.4, 32.2))
    }

    @Test
    fun cullingNeverHidesAnythingOnScreen() {
        // náhľad s pásmi nad a pod obrazom (FIT_CENTER): obrazovka 1080 × 1840
        val views = listOf(
            view,
            SphereProjection.ViewRect(
                PanoFrame.cameraLookingAt(world, 10.0, 30.0), 58.9, 73.9, 0.0, 200.0, 1080.0, 1440.0
            ),
            SphereProjection.ViewRect(
                PanoFrame.cameraLookingAt(world, -40.0, -60.0), 85.7, 102.1, 100.0, 0.0, 880.0, 1840.0
            ),
        )
        val fovs = listOf(85.7 to 102.1, 58.9 to 73.9, 31.5 to 41.2, 24.4 to 32.2)
        val rots = ArrayList<Pair<String, org.fossify.gallery.spherecore.Mat3>>()
        for (yaw in -180 until 180 step 10) for (pitch in -90..90 step 15) {
            rots.add("yaw $yaw, pitch $pitch" to PanoFrame.cameraLookingAt(world, yaw.toDouble(), pitch.toDouble()))
        }
        var culled = 0
        for (k in 0 until views.size * rots.size * fovs.size) {
            val v = views[k % views.size]
            val (label, r) = rots[k / views.size % rots.size]
            val (h, fv) = fovs[k / (views.size * rots.size)]
            if (SphereProjection.mayBeOnScreen(v, r, h, fv)) continue
            culled++
            val tiles = SphereProjection.thumbGrid(v, r, h, fv, SphereProjection.THUMB_TILES)
            assertEquals("vyradená miniatúra je na obrazovke ($label, $h°)", 0, tiles.count { !offScreen(v, it) })
        }
        assertTrue("väčšina miniatúr za chrbtom sa vyradí: $culled", culled > 500)
    }

    /** Dlaždica celá mimo obrazovky (rám náhľadu je v nej vycentrovaný). */
    private fun offScreen(v: SphereProjection.ViewRect, t: FloatArray): Boolean {
        val xs = (SphereProjection.SRC_SIZE until SphereProjection.TILE_SIZE step 2).map { t[it] }
        val ys = (SphereProjection.SRC_SIZE + 1 until SphereProjection.TILE_SIZE step 2).map { t[it] }
        val offX = xs.max() < 0 || xs.min() > v.width + 2 * v.left
        return offX || ys.max() < 0 || ys.min() > v.height + 2 * v.top
    }

    @Test
    fun planChangesOnlyBeforeFirstFrameAndNotWhileSaving() {
        assertTrue("pred prvým záberom", SphereLenses.canChangePlan(framesEmpty = true, busy = false))
        // prvý záber sa ukladá: zmena by zapísala zorné pole iného objektívu, než ktorým bol nafotený
        assertFalse("počas ukladania prvého záberu", SphereLenses.canChangePlan(framesEmpty = true, busy = true))
        assertFalse("po prvom zábere", SphereLenses.canChangePlan(framesEmpty = false, busy = false))
        assertFalse("počas ďalšieho záberu", SphereLenses.canChangePlan(framesEmpty = false, busy = true))
    }
}
