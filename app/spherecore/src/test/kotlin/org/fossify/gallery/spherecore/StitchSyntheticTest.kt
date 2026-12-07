package org.fossify.gallery.spherecore

import nu.pattern.OpenCV
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.BeforeClass
import org.junit.Test
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.imgcodecs.Imgcodecs
import java.io.File
import kotlin.math.abs
import kotlin.math.log10

object SynthEval {
    val outDir: File = (if (File("E:/Galeria_praca").isDirectory) File("E:/Galeria_praca/sfera/out") else File("build/sfera-out")).also { it.mkdirs() }
    val workDir: File = (if (File("E:/Galeria_praca").isDirectory) File("E:/Galeria_praca/sfera/work") else File("build/sfera-work")).also { it.mkdirs() }

    fun fresh(name: String): File {
        val d = File(workDir, name)
        d.deleteRecursively()
        d.mkdirs()
        return d
    }

    class Cmp(val psnr: Double, val meanAbs: Double, val covered: Int)

    /** PSNR a stredná absolútna chyba voči pravde na pokrytých bodoch. `fitGain` doladí globálny jas výsledku. */
    fun compare(res: StitchResult, gt0: Mat, fitGain: Boolean = false, blur: Double = 0.0): Cmp {
        var gt = gt0
        val img = Imgcodecs.imread(res.outFile.absolutePath)
        if (blur > 0) {
            org.opencv.imgproc.Imgproc.GaussianBlur(img, img, org.opencv.core.Size(0.0, 0.0), blur)
            gt = Mat(); org.opencv.imgproc.Imgproc.GaussianBlur(gt0, gt, org.opencv.core.Size(0.0, 0.0), blur)
        }
        val w = img.cols()
        val h = img.rows()
        val a = ByteArray(w * h * 3)
        img.get(0, 0, a)
        val sub = gt.submat(Rect(res.cropLeft, res.cropTop, w, h))
        val b = ByteArray(w * h * 3)
        sub.get(0, 0, b)
        var sa = 0.0
        var sb = 0.0
        var n = 0
        for (p in 0 until w * h) {
            val o = p * 3
            if (((a[o].toInt() and 0xFF) + (a[o + 1].toInt() and 0xFF) + (a[o + 2].toInt() and 0xFF)) < 6) continue
            for (c in 0..2) { sa += a[o + c].toInt() and 0xFF; sb += b[o + c].toInt() and 0xFF }
            n++
        }
        val k = if (fitGain && sa > 0) sb / sa else 1.0
        var se = 0.0
        var ab = 0.0
        for (p in 0 until w * h) {
            val o = p * 3
            if (((a[o].toInt() and 0xFF) + (a[o + 1].toInt() and 0xFF) + (a[o + 2].toInt() and 0xFF)) < 6) continue
            for (c in 0..2) {
                val d = (a[o + c].toInt() and 0xFF) * k - (b[o + c].toInt() and 0xFF)
                se += d * d
                ab += Math.abs(d)
            }
        }
        val mse = se / (n * 3).coerceAtLeast(1)
        img.release(); sub.release()
        return Cmp(10 * log10(255.0 * 255.0 / mse.coerceAtLeast(1e-9)), ab / (n * 3).coerceAtLeast(1), n)
    }

    /** Stredná chyba rotácie záberov po odstránení spoločného posunu (stupne). */
    fun poseError(res: StitchResult, s: SynthSession): Double {
        val rr = res.refinedRotations
        val ids = res.usedFrameIndices
        val q = rr[0] * s.trueR[ids[0]].transpose()
        var sum = 0.0
        for ((k, i) in ids.withIndex()) {
            val e = (rr[k] * s.trueR[i].transpose()) * q.transpose()
            sum += e.angleDeg()
        }
        return sum / ids.size
    }

    fun saveSmall(src: File, dst: File, maxW: Int = 1600) {
        val m = Imgcodecs.imread(src.absolutePath)
        if (m.empty()) return
        val sc = minOf(1.0, maxW.toDouble() / m.cols())
        val s = Mat()
        org.opencv.imgproc.Imgproc.resize(m, s, org.opencv.core.Size(m.cols() * sc, m.rows() * sc), 0.0, 0.0, org.opencv.imgproc.Imgproc.INTER_AREA)
        Imgcodecs.imwrite(dst.absolutePath, s)
        m.release(); s.release()
    }
}

class StitchSyntheticTest {
    companion object {
        const val W = 2048
        /** Vzdialená scéna: kamera uprostred obrovskej miestnosti (podlaha aj strop ≥ 100 m), inak by podlaha pod 1,5 m robila paralaxu. */
        val FAR_PIVOT = doubleArrayOf(0.0, 0.0, 100.0)
        val farTex by lazy { SyntheticRoom.proceduralTextures(12, 1024, 7) }

        @BeforeClass @JvmStatic fun load() { OpenCV.loadLocally() }

        val farRoom by lazy { SyntheticRoom(400.0, 400.0, 200.0, 40.0, farTex) }
        val farMain: SynthSession by lazy {
            SyntheticSession.generate(farRoom, SynthEval.fresh("far_main"), SynthParams(armM = 0.25, sensorNoiseDeg = 1.5, seed = 11, pivot = FAR_PIVOT))
        }
    }

    private fun stitch(s: SynthSession, name: String, opt: StitchOptions): StitchResult {
        val out = File(SynthEval.outDir, "$name.jpg")
        out.delete()
        return PanoStitcher.stitch(s.session, s.dir, out, opt)
    }

    private fun opts(width: Int = W, name: String, block: StitchOptions.() -> Unit = {}): StitchOptions {
        val dbg = File(SynthEval.outDir, "${name}_dbg")
        return StitchOptions(outWidth = width, debugDir = dbg)
    }

    private fun checkFarScene(s: SynthSession, name: String, minPsnr: Double): StitchResult {
        val res = stitch(s, name, opts(name = name))
        val gtFrame = s.groundTruthPano(res.panoFrame!!)
        val gt = farRoom.renderEquirect(s.pivot, gtFrame, res.fullWidth)
        Imgcodecs.imwrite(File(SynthEval.outDir, "${name}_gt.jpg").absolutePath, gt)
        val raw = SynthEval.compare(res, gt)
        // textúra je takmer biely šum na úrovni pixelov plátna; rozdiel filtrov (INTER_AREA vs. LOD) preto vyhodnocujeme po mierom rozmazaní oboch
        val cmp = SynthEval.compare(res, gt, blur = 1.5)
        println("[$name] PSNR bez rozmazania ${"%.2f".format(raw.psnr)} dB")
        val pose = SynthEval.poseError(res, s)
        println("[$name] zábery ${res.framesUsed}, doladených ${res.framesRefined}, rms ${"%.3f".format(res.rmsErrorDeg)}°, chyba póz ${"%.3f".format(pose)}°, PSNR ${"%.2f".format(cmp.psnr)} dB, MAE ${"%.2f".format(cmp.meanAbs)}, pokrytie ${"%.4f".format(res.coverage)}, ohnisko ${"%.1f".format(res.focalPx)} px, nesúlad švov ${"%.2f".format(res.seamMismatch)} varovania=${res.warnings}")
        SynthEval.saveSmall(res.outFile, File(SynthEval.outDir, "${name}_small.jpg"))
        assertTrue("chyba póz $pose", pose < 0.15)
        assertTrue("PSNR ${cmp.psnr}", cmp.psnr > minPsnr)
        assertTrue("pokrytie ${res.coverage}", res.coverage > 0.995)
        val info = XmpGPano.read(res.outFile)
        assertNotNull(info)
        assertTrue(info!!.isFullSphere)
        assertEquals(res.fullWidth, info.fullPanoWidth)
        assertEquals(2 * info.fullPanoHeight, info.fullPanoWidth)
        assertEquals(res.height, res.fullHeight)
        // bez skreslenia ostane k1 pri nule; zhrnutie skladania je v XMP aj v logu
        val d = res.diagnostics!!
        assertTrue("skreslenie ${d.distortionCornerPct} %", abs(d.distortionCornerPct) < 0.6)
        val xd = info.diagnostics!!
        assertEquals(res.framesUsed, xd.framesUsed)
        assertEquals(res.fullWidth, xd.outWidth)
        assertEquals(d.k1, xd.k1, 1e-6)
        assertTrue(xd.pairs > 0)
        assertTrue(xd.phaseSeconds.keys.containsAll(listOf("load", "features", "matching", "refine", "blend")))
        val log = File(File(SynthEval.outDir, "${name}_dbg"), "stitch_log.txt").readText()
        assertTrue(log.contains("ZHRNUTIE SKLADANIA"))
        return res
    }

    @Test fun a_farSceneMainLens() {
        checkFarScene(farMain, "a_far_main", 27.0)
    }

    @Test fun b_farSceneUltraWide() {
        val s = SyntheticSession.generate(farRoom, SynthEval.fresh("far_uw"), SynthParams(hFovDeg = 85.6, vFovDeg = 102.0, armM = 0.25, sensorNoiseDeg = 1.5, seed = 12, pivot = FAR_PIVOT))
        checkFarScene(s, "b_far_ultrawide", 27.0)
    }

    @Test fun c_gainCompensation() {
        val s = SyntheticSession.generate(farRoom, SynthEval.fresh("far_gain"), SynthParams(armM = 0.25, sensorNoiseDeg = 1.5, gainRange = 0.25, seed = 13, pivot = FAR_PIVOT))
        val on = stitch(s, "c_gain_on", StitchOptions(outWidth = W, gainCompensation = true))
        val off = stitch(s, "c_gain_off", StitchOptions(outWidth = W, gainCompensation = false))
        val gt = farRoom.renderEquirect(s.pivot, s.groundTruthPano(on.panoFrame!!), on.fullWidth)
        val cOn = SynthEval.compare(on, gt, fitGain = true)
        val cOff = SynthEval.compare(off, gt, fitGain = true)
        println("[gain] zapnuté: MAE ${"%.2f".format(cOn.meanAbs)} PSNR ${"%.2f".format(cOn.psnr)} nesúlad ${"%.2f".format(on.seamMismatch)} | vypnuté: MAE ${"%.2f".format(cOff.meanAbs)} PSNR ${"%.2f".format(cOff.psnr)} nesúlad ${"%.2f".format(off.seamMismatch)}")
        assertTrue("MAE ${cOn.meanAbs} vs ${cOff.meanAbs}", cOn.meanAbs < cOff.meanAbs * 0.85)
        assertTrue("nesúlad ${on.seamMismatch} vs ${off.seamMismatch}", on.seamMismatch < off.seamMismatch * 0.7)
    }

    @Test fun d_nearRoomSeams() {
        val room = SyntheticRoom(4.2, 5.0, 2.6, 1.5, SyntheticRoom.defaultTextures(usePhotos = true))
        val s = SyntheticSession.generate(room, SynthEval.fresh("near"), SynthParams(armM = 0.25, sensorNoiseDeg = 1.5, seed = 14))
        val on = stitch(s, "d_near_seams_on", StitchOptions(outWidth = W, seamOptimization = true))
        val off = stitch(s, "d_near_seams_off", StitchOptions(outWidth = W, seamOptimization = false))
        val gt = room.renderEquirect(s.pivot, s.groundTruthPano(on.panoFrame!!), on.fullWidth)
        val cOn = SynthEval.compare(on, gt)
        val cOff = SynthEval.compare(off, gt)
        println("[blízka izba] švy zapnuté: nesúlad ${"%.3f".format(on.seamMismatch)} MAE voči pivotu ${"%.2f".format(cOn.meanAbs)} PSNR ${"%.2f".format(cOn.psnr)} | vypnuté: nesúlad ${"%.3f".format(off.seamMismatch)} MAE ${"%.2f".format(cOff.meanAbs)} PSNR ${"%.2f".format(cOff.psnr)}; pokrytie ${"%.4f".format(on.coverage)} doladených ${on.framesRefined}/${on.framesUsed}")
        SynthEval.saveSmall(on.outFile, File(SynthEval.outDir, "d_near_on_small.jpg"))
        SynthEval.saveSmall(off.outFile, File(SynthEval.outDir, "d_near_off_small.jpg"))
        assertTrue(on.coverage > 0.995)
        assertTrue("nesúlad zap ${on.seamMismatch} vs vyp ${off.seamMismatch}", on.seamMismatch <= off.seamMismatch)
        // mobil 25 cm pred osou otáčania v izbe: upozornenie na paralaxu, skreslenie sa pri nej nedolaďuje
        println("[blízka izba] ohnisko ×${"%.3f".format(on.focalPx / SphereGeo.focalPx(58.9, 1500.0))}, rms ${"%.3f".format(on.rmsErrorDeg)}°, varovania ${on.warnings.map { it.kind }}")
        assertTrue(on.warnings.any { it.kind == StitchWarning.Kind.PARALLAX })
        assertEquals(0.0, on.diagnostics!!.k1, 0.0)
    }

    @Test fun e_partialHorizonRing() {
        val s = SyntheticSession.generate(farRoom, SynthEval.fresh("far_ring"), SynthParams(armM = 0.25, sensorNoiseDeg = 1.5, seed = 15, pivot = FAR_PIVOT, targetFilter = { it.ring == 0 }))
        val res = stitch(s, "e_ring", StitchOptions(outWidth = W))
        val info = XmpGPano.read(res.outFile)!!
        println("[pás] ${res.width}×${res.height} z ${res.fullWidth}×${res.fullHeight}, top ${res.cropTop}, pokrytie ${"%.3f".format(res.coverage)}")
        assertTrue(res.height < res.fullHeight)
        assertEquals(res.fullWidth, 2 * res.fullHeight)
        assertEquals(res.height, info.croppedHeight)
        assertEquals(res.cropTop, info.croppedTop)
        assertEquals(res.fullWidth, info.fullPanoWidth)
        assertEquals(res.fullHeight, info.fullPanoHeight)
        assertFalse(info.isFullSphere)
        // úvodný pohľad = prvý záber na horizonte (relácia má kompas 90°)
        assertEquals(90.0, info.initialViewHeadingDeg, 1e-9)
        assertEquals(0.0, info.initialViewYawDeg(), 1e-9)
        assertEquals(0.0, info.initialViewPitchDeg(), 1e-9)
        val img = Imgcodecs.imread(res.outFile.absolutePath)
        assertEquals(res.height, img.rows())
        assertEquals(res.width, img.cols())
    }

    @Test fun f_noRefineAndFeatherPaths() {
        val a = stitch(farMain, "f_norefine", StitchOptions(outWidth = 1024, refine = false))
        assertTrue(a.outFile.exists())
        assertTrue(a.rmsErrorDeg.isNaN())
        assertEquals(0, a.framesRefined)
        val b = stitch(farMain, "f_feather", StitchOptions(outWidth = 1024, blendBands = 0, seamOptimization = false, gainCompensation = false))
        assertTrue(b.outFile.exists())
        assertTrue(b.coverage > 0.99)
        val c = stitch(farMain, "f_nolayers", StitchOptions(outWidth = 1024, blendBands = 2, cropUncovered = false))
        assertEquals(c.fullHeight, c.height)
    }

    @Test fun g_cancellation() {
        val out = File(SynthEval.outDir, "g_cancel.jpg")
        out.delete()
        var cancel = false
        try {
            PanoStitcher.stitch(farMain.session, farMain.dir, out, StitchOptions(
                outWidth = 1024,
                onProgress = { st, f -> if (st == StitchStage.BLEND && f > 0.6f) cancel = true },
                isCancelled = { cancel },
            ))
            fail("očakávala sa StitchCancelledException")
        } catch (e: StitchCancelledException) {
        }
        assertFalse(out.exists())
        // aj hneď na začiatku
        try {
            PanoStitcher.stitch(farMain.session, farMain.dir, out, StitchOptions(outWidth = 1024, isCancelled = { true }))
            fail()
        } catch (e: StitchCancelledException) {
        }
        assertFalse(out.exists())
    }

    @Test fun h_orientationMarkers() {
        // asymetrické značky vo svete: vpravo (yaw +90), hore-vpredu (pitch +45), vľavo-dole (yaw −90, pitch −30)
        val tp = PanoFrame(doubleArrayOf(Math.cos(Math.toRadians(30.0)), Math.sin(Math.toRadians(30.0)), 0.0),
            Vec.normalize(Vec.cross(doubleArrayOf(Math.cos(Math.toRadians(30.0)), Math.sin(Math.toRadians(30.0)), 0.0), SphereGeo.UP)), SphereGeo.UP)
        val markers = listOf(
            Marker(tp.dir(90.0, 0.0), 7.0, intArrayOf(0, 0, 255)), // červená (BGR)
            Marker(tp.dir(0.0, 45.0), 7.0, intArrayOf(0, 255, 0)), // zelená
            Marker(tp.dir(-90.0, -30.0), 7.0, intArrayOf(255, 0, 0)), // modrá
        )
        val room = SyntheticRoom(400.0, 400.0, 200.0, 40.0, farTex, markers)
        val s = SyntheticSession.generate(room, SynthEval.fresh("orient"), SynthParams(armM = 0.0, sensorNoiseDeg = 0.5, seed = 16, pivot = FAR_PIVOT, panoYawDeg = 30.0))
        val res = stitch(s, "h_orient", StitchOptions(outWidth = W))
        val img = Imgcodecs.imread(res.outFile.absolutePath)
        fun px(yaw: Double, pitch: Double): IntArray {
            val u = ((yaw / 360.0 + 0.5) * res.fullWidth).toInt()
            val v = ((0.5 - pitch / 180.0) * res.fullHeight).toInt() - res.cropTop
            val d = img.get(v, u)
            return intArrayOf(d[0].toInt(), d[1].toInt(), d[2].toInt())
        }
        val r = px(90.0, 0.0)
        val g = px(0.0, 45.0)
        val b = px(-90.0, -30.0)
        println("[orientácia] vpravo=${r.toList()} (BGR, čakám červenú), hore=${g.toList()} (zelená), vľavo-dole=${b.toList()} (modrá)")
        assertTrue("červená vpravo", r[2] > 200 && r[0] < 80 && r[1] < 80)
        assertTrue("zelená hore", g[1] > 200 && g[0] < 80 && g[2] < 80)
        assertTrue("modrá vľavo-dole", b[0] > 200 && b[1] < 80 && b[2] < 80)
    }

    @Test fun i_ultraWideDistortion() {
        // zvyškové súdkovité skreslenie 5 % v rohu: bez k1 zdvojené hrany pri švoch (dnes ~23 dB), s k1 výrazne lepšie
        val s = SyntheticSession.generate(farRoom, SynthEval.fresh("far_uw_k5"), SynthParams(hFovDeg = 85.6, vFovDeg = 102.0, armM = 0.25, sensorNoiseDeg = 1.5, seed = 12, pivot = FAR_PIVOT, distortionCorner = 0.05))
        val off = stitch(s, "i_uw_k5_off", StitchOptions(outWidth = W, fitDistortion = false))
        val on = stitch(s, "i_uw_k5_on", opts(name = "i_uw_k5_on"))
        val gt = farRoom.renderEquirect(s.pivot, s.groundTruthPano(on.panoFrame!!), on.fullWidth)
        val cOff = SynthEval.compare(off, gt, blur = 1.5)
        val cOn = SynthEval.compare(on, gt, blur = 1.5)
        val corner = on.diagnostics!!.distortionCornerPct
        val pose = SynthEval.poseError(on, s)
        println("[skreslenie 5 %] bez k1: PSNR ${"%.2f".format(cOff.psnr)} dB rms ${"%.3f".format(off.rmsErrorDeg)}° | s k1: PSNR ${"%.2f".format(cOn.psnr)} dB rms ${"%.3f".format(on.rmsErrorDeg)}°, roh ${"%.2f".format(corner)} %, chyba póz ${"%.3f".format(pose)}°")
        assertTrue("PSNR ${cOn.psnr} vs ${cOff.psnr}", cOn.psnr >= cOff.psnr + 6.0)
        assertEquals(5.0, corner, 0.7)
        assertTrue("chyba póz $pose", pose < 0.1)
        assertTrue(on.rmsErrorDeg < off.rmsErrorDeg * 0.5)
    }

    @Test fun j_partialArcCropsAllEdges() {
        // len pás okolo horizontu, ±60° od prvého záberu: orezať riadky aj stĺpce (nepokrytá časť je okolo ±180°)
        val s = SyntheticSession.generate(farRoom, SynthEval.fresh("far_arc"), SynthParams(armM = 0.25, sensorNoiseDeg = 1.5, seed = 17, pivot = FAR_PIVOT, targetFilter = { it.ring == 0 && abs(it.yawDeg) <= 60.0 }))
        val res = stitch(s, "j_arc", StitchOptions(outWidth = W))
        val info = XmpGPano.read(res.outFile)!!
        println("[výsek] ${res.width}×${res.height} z ${res.fullWidth}×${res.fullHeight}, vľavo ${res.cropLeft}, hore ${res.cropTop}")
        assertEquals(res.cropLeft, info.croppedLeft)
        assertEquals(res.cropTop, info.croppedTop)
        assertEquals(res.width, info.croppedWidth)
        assertEquals(res.height, info.croppedHeight)
        assertTrue(info.croppedLeft > 0 && info.croppedLeft + info.croppedWidth < info.fullPanoWidth)
        assertTrue(info.croppedTop > 0 && info.croppedTop + info.croppedHeight < info.fullPanoHeight)
        // zábery pokrývajú asi −90°..+90° (60° + polovica zorného poľa)
        assertEquals(0.5, res.width.toDouble() / res.fullWidth, 0.06)
        // prvý záber (stred plnej panorámy) je vnútri výrezu a úvodný pohľad naň smeruje
        assertTrue(res.cropLeft < res.fullWidth / 2 && res.cropLeft + res.width > res.fullWidth / 2)
        assertEquals(0.0, info.initialViewYawDeg(), 1e-9)
        val img = Imgcodecs.imread(res.outFile.absolutePath)
        assertEquals(res.width, img.cols())
        assertEquals(res.height, img.rows())
        // výrez sedí s pravdou na správnom mieste plnej panorámy (pás len z horizontu má ~22 dB aj bez orezania,
        // výrez posunutý o 2° by dal ~14 dB ako skladanie len podľa senzorov)
        val gt = farRoom.renderEquirect(s.pivot, s.groundTruthPano(res.panoFrame!!), res.fullWidth)
        val cmp = SynthEval.compare(res, gt, blur = 1.5)
        println("[výsek] PSNR ${"%.2f".format(cmp.psnr)} dB")
        assertTrue("PSNR ${cmp.psnr}", cmp.psnr > 20.0)
    }

    @Test fun k_oneWayArcAcrossSeamCropsColumns() {
        // bežný nekompletný horizont: od prvého záberu len doprava asi o 200° (yaw 0..+180 a −180..−160);
        // zábery pokrývajú asi −30°..+210°, pokrytá časť teda prechádza cez ±180° a medzera je vnútri plátna
        val s = SyntheticSession.generate(
            farRoom, SynthEval.fresh("far_arc_right"),
            SynthParams(armM = 0.25, sensorNoiseDeg = 1.5, seed = 18, pivot = FAR_PIVOT, targetFilter = { it.ring == 0 && (it.yawDeg >= 0.0 || it.yawDeg <= -160.0) }),
        )
        val res = stitch(s, "k_arc_right", StitchOptions(outWidth = W))
        val info = XmpGPano.read(res.outFile)!!
        println("[výsek doprava] ${res.width}×${res.height} z ${res.fullWidth}×${res.fullHeight}, vľavo ${res.cropLeft}, stred ${"%.1f".format(res.centerYawDeg)}°, úvodný yaw ${"%.1f".format(info.initialViewYawDeg())}°")
        // stĺpce sú orezané (predtým ostala celá šírka a asi tretina JPEG čierna) a výrez nepreteká cez okraj
        assertTrue("šírka ${res.width}", res.width < 0.8 * res.fullWidth && res.width > 0.55 * res.fullWidth)
        assertEquals(res.cropLeft, info.croppedLeft)
        assertEquals(res.width, info.croppedWidth)
        assertTrue(info.croppedLeft > 0 && info.croppedLeft + info.croppedWidth < info.fullPanoWidth)
        val img = Imgcodecs.imread(res.outFile.absolutePath)
        assertEquals(res.width, img.cols())
        // úvodný pohľad z GPano smeruje na prvý záber: ten je asi 90° vľavo od stredu pokrytej časti
        val yaw0 = info.initialViewYawDeg()
        assertEquals(-90.0, yaw0, 20.0)
        assertEquals(0.0, ((yaw0 + res.centerYawDeg) % 360.0 + 540.0) % 360.0 - 180.0, 1e-3)
        val lonStart = (info.croppedLeft.toDouble() / info.fullPanoWidth - 0.5) * 360.0
        val lonEnd = ((info.croppedLeft + info.croppedWidth).toDouble() / info.fullPanoWidth - 0.5) * 360.0
        assertTrue("prvý záber vo výreze: $yaw0 v $lonStart..$lonEnd", yaw0 > lonStart + 20 && yaw0 < lonEnd - 20)
        // pravda nezávisle od skladača: rám prvého záberu zo senzora otočený tak, aby prvý záber ležal na yaw0
        // z GPano; výrez (CroppedAreaLeft) potom musí sedieť s pravdou na správnom mieste plnej panorámy
        val outFrame = PanoFrame.fromFirstFrame(s.session.frames[0].rCw).rotatedYaw(-yaw0)
        val gt = farRoom.renderEquirect(s.pivot, s.groundTruthPano(outFrame), res.fullWidth)
        val cmp = SynthEval.compare(res, gt, blur = 1.5)
        println("[výsek doprava] PSNR ${"%.2f".format(cmp.psnr)} dB")
        assertTrue("PSNR ${cmp.psnr}", cmp.psnr > 20.0)
        // pokrytá je takmer celá šírka výrezu (len okraje záberov naklonené rolovaním)
        assertTrue(cmp.covered > 0.6 * res.width * res.height)
    }

    // ---------- rozloženie bodov, aké sníma appka (TargetLayout.forDensity) ----------

    private fun appLayout(density: SphereDensity): (Double, Double) -> List<Target> =
        { h, v -> TargetLayout.forDensity(h, v, density) }

    private fun stitchLog(name: String) = File(File(SynthEval.outDir, "${name}_dbg"), "stitch_log.txt").readText()

    /** Relácia s rozložením appky: všetky zábery použité a doladené, plný strop príznakov, PSNR a pokrytie ako a_. */
    private fun checkAppLayout(s: SynthSession, name: String, frames: Int, minPsnr: Double) {
        assertEquals(frames, s.session.frames.size)
        val res = checkFarScene(s, name, minPsnr)
        val d = res.diagnostics!!
        println("[$name] ${res.framesUsed} záberov, dvojíc ${d.pairs}, fázy ${d.phaseText()}")
        assertEquals(frames, res.framesUsed)
        assertEquals(frames, res.framesRefined)
        assertTrue(stitchLog(name).contains("strop príznakov na záber ${Matching.MAX_FEATURES},"))
    }

    @Test fun l_appLayoutMainStandard() {
        val s = SyntheticSession.generate(
            farRoom, SynthEval.fresh("far_main_std"),
            SynthParams(armM = 0.25, sensorNoiseDeg = 1.5, seed = 19, pivot = FAR_PIVOT, layout = appLayout(SphereDensity.STANDARD)),
        )
        checkAppLayout(s, "l_main_standard", 35, 27.0)
    }

    @Test fun m_appLayoutMainDetailed() {
        val s = SyntheticSession.generate(
            farRoom, SynthEval.fresh("far_main_det"),
            SynthParams(armM = 0.25, sensorNoiseDeg = 1.5, seed = 20, pivot = FAR_PIVOT, layout = appLayout(SphereDensity.DETAILED)),
        )
        checkAppLayout(s, "m_main_detailed", 53, 27.0)
    }

    @Test fun n_appLayoutUltraWideStandard() {
        val s = SyntheticSession.generate(
            farRoom, SynthEval.fresh("far_uw_std"),
            SynthParams(
                hFovDeg = 85.6, vFovDeg = 102.0, armM = 0.25, sensorNoiseDeg = 1.5, seed = 21, pivot = FAR_PIVOT,
                layout = appLayout(SphereDensity.STANDARD),
            ),
        )
        checkAppLayout(s, "n_uw_standard", s.session.frames.size, 27.0)
    }

    /**
     * Výrez 2× (≈ 31,5×41,2°) s pevnými radmi: 100+ záberov, menšie obrázky kvôli času. Skladanie musí dobehnúť
     * so zníženým stropom príznakov ([Matching.maxFeaturesFor]); čas a počet dvojíc sú východisko pre meranie na mobile.
     */
    @Test fun o_narrowLensManyFrames() {
        val tg = System.nanoTime()
        val s = SyntheticSession.generate(
            farRoom, SynthEval.fresh("far_2x"),
            SynthParams(
                hFovDeg = 31.5, vFovDeg = 41.2, imageWidth = 600, imageHeight = 800, armM = 0.25, sensorNoiseDeg = 1.5,
                seed = 22, pivot = FAR_PIVOT, layout = appLayout(SphereDensity.STANDARD),
            ),
        )
        val n = s.session.frames.size
        val genS = (System.nanoTime() - tg) / 1e9
        assertTrue("záberov $n", n >= 100)
        val name = "o_narrow_2x"
        val ts = System.nanoTime()
        val res = stitch(s, name, opts(name = name))
        val stitchS = (System.nanoTime() - ts) / 1e9
        val gt = farRoom.renderEquirect(s.pivot, s.groundTruthPano(res.panoFrame!!), res.fullWidth)
        val cmp = SynthEval.compare(res, gt, blur = 1.5)
        val d = res.diagnostics!!
        val cap = Matching.maxFeaturesFor(n)
        println(
            "[$name] záberov $n, strop príznakov $cap, dvojíc ${d.pairs}, doladených ${res.framesRefined}, " +
                "rms ${"%.3f".format(res.rmsErrorDeg)}°, PSNR ${"%.2f".format(cmp.psnr)} dB, pokrytie ${"%.4f".format(res.coverage)}, " +
                "generovanie ${"%.1f".format(genS)} s, skladanie ${"%.1f".format(stitchS)} s, fázy ${d.phaseText()}",
        )
        assertTrue(cap < Matching.MAX_FEATURES)
        assertTrue(stitchLog(name).contains("strop príznakov na záber $cap,"))
        assertEquals(n, res.framesUsed)
        assertTrue("doladených ${res.framesRefined}", res.framesRefined >= n - 2)
        // namerané: pokrytie 0,9998, PSNR 32,4 dB (prahy s rezervou ako pri a_)
        assertTrue("pokrytie ${res.coverage}", res.coverage > 0.995)
        assertTrue("PSNR ${cmp.psnr}", cmp.psnr > 27.0)
        assertTrue(d.pairs >= n)
    }
}
