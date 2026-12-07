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
