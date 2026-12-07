package org.fossify.gallery.spherecore

import nu.pattern.OpenCV
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfDMatch
import org.opencv.core.MatOfKeyPoint
import org.opencv.core.Scalar
import org.opencv.features2d.BFMatcher
import org.opencv.imgproc.Imgproc

/** Príznaky SIFT v bajtoch (bitovo rovnaké zhody) a rozpočet príznakov podľa počtu záberov. */
class MatchingTest {
    companion object {
        @BeforeClass @JvmStatic fun load() { OpenCV.loadLocally() }

        private const val W = 600
        private const val H = 800

        /** Pohľad hlavného objektívu do vzdialenej texturovanej miestnosti (sivý obrázok W×H). */
        private val room by lazy { SyntheticRoom(400.0, 400.0, 200.0, 40.0, SyntheticRoom.proceduralTextures(4, 512, 7)) }

        private fun grayView(yawDeg: Double): Mat {
            val pano = PanoFrame(doubleArrayOf(1.0, 0.0, 0.0), doubleArrayOf(0.0, -1.0, 0.0), SphereGeo.UP)
            val rCw = PanoFrame.cameraLookingAt(pano, yawDeg, 10.0)
            val bgr = room.renderView(rCw, doubleArrayOf(0.0, 0.0, 100.0), SphereGeo.focalPx(58.9, W.toDouble()), W, H)
            val gray = Mat()
            Imgproc.cvtColor(bgr, gray, Imgproc.COLOR_BGR2GRAY)
            bgr.release()
            return gray
        }
    }

    @Test fun siftFloatDescriptorsAreWholeNumbersInByteRange() {
        val gray = grayView(20.0)
        val sift = Matching.createSift(Matching.MAX_FEATURES)
        val kp = MatOfKeyPoint()
        val desc = Mat()
        sift.detectAndCompute(gray, Mat(), kp, desc)
        assertEquals(CvType.CV_32F, desc.type())
        assertEquals(128, desc.cols())
        assertTrue("príznakov ${desc.rows()}", desc.rows() > 500)
        val f = FloatArray(desc.rows() * 128)
        desc.get(0, 0, f)
        var nonZero = 0
        var max = 0f
        for (x in f) {
            assertTrue("hodnota $x nie je celé číslo 0..255", x >= 0f && x <= 255f && x == Math.round(x).toFloat())
            if (x > 0f) nonZero++
            max = maxOf(max, x)
        }
        println("[SIFT] ${desc.rows()} príznakov, ${f.size} hodnôt, nenulových $nonZero, najväčšia $max")
        // nejde o samé nuly: bajty naozaj nesú celý rozsah deskriptora
        assertTrue(max > 100f)
        desc.release(); kp.release(); gray.release()
    }

    /** SIFT raz: body a pôvodné deskriptory CV_32F (porovnanie nezávisí od poradia príznakov medzi behmi SIFT). */
    private class Sift(val kp: MatOfKeyPoint, val desc: Mat) {
        fun release() { kp.release(); desc.release() }
    }

    private fun sift(gray: Mat): Sift {
        val kp = MatOfKeyPoint()
        val desc = Mat()
        val mask = Mat()
        Matching.createSift(Matching.MAX_FEATURES).detectAndCompute(gray, mask, kp, desc)
        mask.release()
        return Sift(kp, desc)
    }

    private fun knn(a: Mat, b: Mat): List<List<String>> {
        val out = ArrayList<MatOfDMatch>()
        BFMatcher.create(Core.NORM_L2, false).knnMatch(a, b, out, 2)
        return out.map { m -> m.toArray().map { "${it.queryIdx}/${it.trainIdx}/${it.distance}" }.also { m.release() } }
    }

    @Test fun byteDescriptorsGiveTheSameMatrixAsFloat() {
        val gray = grayView(20.0)
        val s = sift(gray)
        val feat = Matching.toFeat(s.kp, s.desc, 2.0, 2.0)
        assertEquals(s.desc.rows(), feat.n)
        assertEquals(feat.n * 128, feat.desc.size)
        // poloha v plnom zábere (2× väčší ako pracovná kópia), stred pixela +0,5
        val pts = s.kp.toArray()
        assertEquals(((pts[0].pt.x + 0.5) * 2).toFloat(), feat.u[0], 1e-3f)
        assertEquals(((pts[0].pt.y + 0.5) * 2).toFloat(), feat.v[0], 1e-3f)
        val back = Matching.descMat(feat, IntArray(feat.n) { it })
        assertEquals(CvType.CV_32F, back.type())
        assertEquals(s.desc.rows(), back.rows())
        assertEquals(0.0, Core.norm(s.desc, back, Core.NORM_INF), 0.0)
        // aj vybraná podmnožina v inom poradí
        val idx = intArrayOf(feat.n - 1, 0, feat.n / 2)
        val sub = Matching.descMat(feat, idx)
        for ((r, k) in idx.withIndex()) {
            val a = s.desc.row(k)
            val b = sub.row(r)
            assertEquals(0.0, Core.norm(a, b, Core.NORM_INF), 0.0)
            a.release(); b.release()
        }
        sub.release(); back.release(); s.release(); gray.release()
    }

    @Test fun byteDescriptorsGiveBitIdenticalMatches() {
        // dva prekrývajúce sa pohľady: BFMatcher dá z bajtov presne tie isté dvojice a vzdialenosti ako z floatov
        val g1 = grayView(20.0)
        val g2 = grayView(45.0)
        val s1 = sift(g1)
        val s2 = sift(g2)
        val f1 = Matching.toFeat(s1.kp, s1.desc, 1.0, 1.0)
        val f2 = Matching.toFeat(s2.kp, s2.desc, 1.0, 1.0)
        val m1 = Matching.descMat(f1, IntArray(f1.n) { it })
        val m2 = Matching.descMat(f2, IntArray(f2.n) { it })
        val ref = knn(s1.desc, s2.desc)
        val got = knn(m1, m2)
        val good = ref.count { it.size == 2 && it[0].substringAfterLast('/').toFloat() < 0.75f * it[1].substringAfterLast('/').toFloat() }
        println("[zhody float vs. bajty] ${ref.size} dotazov, po pomere $good")
        assertTrue("dobrých zhôd $good", good > 100)
        assertEquals(ref, got)
        m1.release(); m2.release(); s1.release(); s2.release(); g1.release(); g2.release()
    }

    @Test fun detectReturnsByteFeatures() {
        val gray = grayView(20.0)
        val feat = Matching.detect(gray, 2 * W, 2 * H)
        // SIFT strop dodrží len približne: retainBest ponechá aj príznaky so zhodnou odozvou ako posledný
        assertTrue("príznakov ${feat.n}", feat.n in 501..Matching.MAX_FEATURES * 11 / 10)
        assertEquals(feat.n * 128, feat.desc.size)
        assertEquals(feat.n, feat.u.size)
        assertTrue(feat.u.all { it > 0f && it < 2 * W } && feat.v.all { it > 0f && it < 2 * H })
        val few = Matching.detect(gray, W, H, Matching.MIN_FEATURES)
        println("[strop príznakov] ${Matching.MAX_FEATURES} → ${feat.n}, ${Matching.MIN_FEATURES} → ${few.n}")
        assertTrue("príznakov ${few.n}", few.n in 1..Matching.MIN_FEATURES * 11 / 10 && few.n < feat.n)
        gray.release()
    }

    @Test fun emptyFrameHasNoFeatures() {
        val flat = Mat(H, W, CvType.CV_8U, Scalar(128.0))
        val feat = Matching.detect(flat, W, H)
        assertEquals(0, feat.n)
        assertEquals(0, feat.desc.size)
        flat.release()
    }

    @Test fun featureBudgetKeepsFullDetailForAppCounts() {
        // 0,6× a 1× v 0.68: Štandardná 35, Detailná 53 záberov – bez zmeny
        assertEquals(3000, Matching.maxFeaturesFor(1))
        assertEquals(3000, Matching.maxFeaturesFor(35))
        assertEquals(3000, Matching.maxFeaturesFor(46))
        assertEquals(3000, Matching.maxFeaturesFor(53))
        assertEquals(3000, Matching.maxFeaturesFor(60))
        assertEquals(3000, Matching.maxFeaturesFor(0))
    }

    @Test fun featureBudgetShrinksSmoothlyWithManyFrames() {
        assertEquals(2950, Matching.maxFeaturesFor(61))
        assertEquals(1730, Matching.maxFeaturesFor(104))
        assertEquals(1161, Matching.maxFeaturesFor(155))
        assertEquals(1090, Matching.maxFeaturesFor(165))
        assertEquals(1000, Matching.maxFeaturesFor(180))
        assertEquals(1000, Matching.maxFeaturesFor(238))
        assertEquals(1000, Matching.maxFeaturesFor(10_000))
        var prev = Matching.maxFeaturesFor(1)
        for (n in 2..1000) {
            val m = Matching.maxFeaturesFor(n)
            assertTrue("n=$n: $m > $prev", m <= prev)
            assertTrue("n=$n: $m", m in Matching.MIN_FEATURES..Matching.MAX_FEATURES)
            // nad dolnou hranicou sa súčet príznakov drží v rozpočte
            if (m > Matching.MIN_FEATURES) assertTrue("n=$n", n.toLong() * m <= Matching.FEATURE_BUDGET)
            // plynulo: medzi susednými počtami záberov nanajvýš 2 %
            assertTrue("n=$n: skok $prev → $m", prev - m <= prev / 50)
            prev = m
        }
    }
}
