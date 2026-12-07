package org.fossify.gallery.spherecore

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** Diagnostika fotoaparátu v session.json: nové polia sú voliteľné a staré relácie sa načítajú ďalej. */
class SphereSessionDiagTest {
    private val lens = SphereLens(1.0, 58.9, 73.9, 3000, 4000, "capture_result")

    private fun frame(name: String, shot: SphereShotDiag? = null) =
        SphereFrame(name, 0, 1_000L, Mat3.identity(), 0.2, shot)

    private fun session(frames: List<SphereFrame>, camera: SphereCameraDiag? = null) = SphereSession(
        id = "s1", device = "Xiaomi 15", lens = lens, sensor = "game_rotation_vector", headingDeg = 12.0,
        exposureLocked = true, frames = frames, startedMs = 5L, finished = false, camera = camera,
    )

    /** Mat3 nemá equals: porovnajú sa polia relácie a záberov okrem natočenia. */
    private fun assertSame(a: SphereSession, b: SphereSession) {
        assertEquals(a.copy(frames = emptyList()), b.copy(frames = emptyList()))
        val r = Mat3.identity() // jedna inštancia, aby sa porovnali ostatné polia záberu
        assertEquals(a.frames.map { it.copy(rCw = r) }, b.frames.map { it.copy(rCw = r) })
        for (i in a.frames.indices) assertEquals(a.frames[i].rCw.m.toList(), b.frames[i].rCw.m.toList())
    }

    @Test fun diagnosticsRoundTrip() {
        val camera = SphereCameraDiag(
            cameraId = "0",
            backCameras = listOf(
                SphereCamSpec("0", 6.5, 9.8, 7.4, logical = true),
                SphereCamSpec("2", 15.0, 5.6, 4.2),
            ),
            lensChip = "1x", zoomRatio = 1.0, density = "STANDARD", targetCount = 35,
        )
        val shot = SphereShotDiag(
            source = "still", focalMm = 6.5, zoomRatio = 1.0, cropRegion = listOf(0, 0, 8160, 6144),
            exposureNs = 16_666_666L, iso = 320, focusDiopters = 0.4, afState = 4, physicalId = "2",
            distortion = listOf(0.01, -0.02, 0.0, 0.0, 0.0), intrinsics = listOf(4000.0, 4000.0, 2000.0, 1500.0, 0.0),
        )
        val s = session(listOf(frame("f_000.jpg", shot), frame("f_001.jpg")), camera)
        val back = SphereSession.fromJson(s.toJson())
        assertSame(s, back)
        assertEquals(shot, back.frames[0].shot)
        assertNull(back.frames[1].shot)
    }

    @Test fun oldSessionWithoutDiagnosticsLoads() {
        val old = session(listOf(frame("f_000.jpg")))
        val o = JSONObject(old.toJson())
        assertFalse(o.has("camera"))
        assertFalse(o.getJSONArray("frames").getJSONObject(0).has("shot"))
        val back = SphereSession.fromJson(old.toJson())
        assertNull(back.camera)
        assertSame(old, back)
    }

    @Test fun missingValuesStayNullAndNaNIsSkipped() {
        val shot = SphereShotDiag(source = "preview", focalMm = Double.NaN, exposureNs = 1_000_000L)
        val s = session(listOf(frame("f_000.jpg", shot)), SphereCameraDiag(zoomRatio = Double.NaN))
        val o = JSONObject(s.toJson())
        val so = o.getJSONArray("frames").getJSONObject(0).getJSONObject("shot")
        assertFalse(so.has("focalMm"))
        val back = SphereSession.fromJson(s.toJson())
        val b = back.frames[0].shot!!
        assertEquals("preview", b.source)
        assertNull(b.focalMm)
        assertNull(b.iso)
        assertNull(b.distortion)
        assertEquals(1_000_000L, b.exposureNs)
        assertNull(back.camera!!.zoomRatio)
    }

    @Test fun brokenDiagnosticsDoNotBreakSession() {
        val o = JSONObject(session(listOf(frame("f_000.jpg"))).toJson())
        o.put("camera", JSONObject().put("backCameras", "nie je pole").put("targetCount", "x"))
        o.getJSONArray("frames").getJSONObject(0).put("shot", JSONObject().put("cropRegion", "zle"))
        val back = SphereSession.fromJson(o.toString())
        assertEquals(1, back.frames.size)
        assertEquals("f_000.jpg", back.frames[0].file)
    }
}
