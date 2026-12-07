package org.fossify.gallery.spherecore

import nu.pattern.OpenCV
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Chyby skladania majú typ (pre preklad v appke) a technický detail len v stitch_log.txt. */
class StitchFailureTest {
    companion object {
        @BeforeClass @JvmStatic fun load() { OpenCV.loadLocally() }

        private val room by lazy { SyntheticRoom(400.0, 400.0, 200.0, 40.0, SyntheticRoom.proceduralTextures(6, 512, 7)) }
    }

    /** Malá relácia (len rad na horizonte, 600×800) v dočasnom priečinku. */
    private fun ringSession(name: String): SynthSession {
        val dir = Files.createTempDirectory(name).toFile()
        val p = SynthParams(
            imageWidth = 600, imageHeight = 800, armM = 0.0, sensorNoiseDeg = 0.5, seed = 23,
            pivot = doubleArrayOf(0.0, 0.0, 100.0), targetFilter = { it.ring == 0 },
        )
        return SyntheticSession.generate(room, dir, p)
    }

    /** Pri prvom hlásení fázy švov (všetko je už načítané) zmaže zábery, ktoré vyberie [which]. */
    private fun deleteAtSeams(s: SynthSession, which: (Int) -> Boolean, deleted: MutableList<String>) =
        { stage: String, _: Float ->
            if (stage == StitchStage.SEAMS && deleted.isEmpty()) {
                for ((k, f) in s.session.frames.withIndex()) {
                    if (which(k) && File(s.dir, f.file).delete()) deleted.add(f.file)
                }
            }
        }

    @Test fun framesGoneBeforeBlendingFailWithoutOutput() {
        val s = ringSession("stitchgone")
        val out = File(s.dir, "pano_tmp.jpg")
        val deleted = ArrayList<String>()
        try {
            PanoStitcher.stitch(
                s.session, s.dir, out,
                StitchOptions(outWidth = 1024, debugDir = s.dir, onProgress = deleteAtSeams(s, { true }, deleted)),
            )
            fail("očakávala sa StitchFailedException")
        } catch (e: StitchFailedException) {
            assertEquals(StitchFailedException.Reason.NO_FRAMES, e.reason)
        }
        try {
            assertEquals(s.session.frames.size, deleted.size)
            // žiadna čierna guľa označená ako hotová
            assertFalse(out.exists())
            val log = File(s.dir, "stitch_log.txt").readText()
            assertTrue(log, log.contains("VAROVANIE (FRAME_UNREADABLE)"))
            assertTrue(log, log.contains("pri prelínaní"))
            assertTrue(log, log.contains("prelínaných záberov 0 z ${s.session.frames.size}"))
        } finally {
            s.dir.deleteRecursively()
        }
    }

    @Test fun someFramesGoneBeforeBlendingFinishWithWarning() {
        val s = ringSession("stitchpart")
        val out = File(s.dir, "pano_tmp.jpg")
        val deleted = ArrayList<String>()
        try {
            val res = PanoStitcher.stitch(
                s.session, s.dir, out,
                StitchOptions(outWidth = 1024, debugDir = s.dir, onProgress = deleteAtSeams(s, { it % 3 == 1 }, deleted)),
            )
            val n = s.session.frames.size
            println("[zmiznuté zábery] ${deleted.size} z $n, varovania ${res.warnings.map { it.kind }}")
            assertTrue(deleted.isNotEmpty() && deleted.size < n)
            assertTrue(out.exists())
            val unreadable = res.warnings.filter { it.kind == StitchWarning.Kind.FRAME_UNREADABLE }
            assertEquals(deleted.size, unreadable.size)
            for (f in deleted) assertTrue(f, unreadable.any { it.detail.contains(f) })
            val log = File(s.dir, "stitch_log.txt").readText()
            assertTrue(log, log.contains("prelínaných záberov ${n - deleted.size} z $n"))
        } finally {
            s.dir.deleteRecursively()
        }
    }

    @Test fun missingFramesGiveTypedFailureAndLog() {
        val dir = Files.createTempDirectory("stitchfail").toFile().also { it.deleteOnExit() }
        val lens = SphereLens(1.0, 58.9, 73.9, 3000, 4000, "assumed")
        val frames = listOf(
            SphereFrame("f_000.jpg", 0, 1000L, Mat3.identity()),
            SphereFrame("f_001.jpg", 1, 2000L, Mat3.identity()),
        )
        val session = SphereSession("t", "test", lens, "game_rotation_vector", 12.0, false, frames)
        val out = File(dir, "pano.jpg")
        try {
            PanoStitcher.stitch(session, dir, out, StitchOptions(outWidth = 1024, debugDir = dir))
            fail("očakávala sa StitchFailedException")
        } catch (e: StitchFailedException) {
            assertEquals(StitchFailedException.Reason.NO_FRAMES, e.reason)
        }
        assertFalse(out.exists())
        val log = File(dir, "stitch_log.txt").readText()
        assertTrue(log, log.contains("VAROVANIE (FRAME_UNREADABLE)"))
        assertTrue(log, log.contains("f_001.jpg"))
    }
}
