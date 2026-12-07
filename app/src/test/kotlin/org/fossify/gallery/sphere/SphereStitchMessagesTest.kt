package org.fossify.gallery.sphere

import org.fossify.gallery.sphere.SphereStitchMessages.Failure
import org.fossify.gallery.sphere.SphereStitchMessages.Notice
import org.fossify.gallery.sphere.SphereStitchService.State
import org.fossify.gallery.spherecore.StitchFailedException
import org.fossify.gallery.spherecore.StitchWarning
import org.fossify.gallery.spherecore.StitchWarning.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

class SphereStitchMessagesTest {
    private fun w(kind: Kind) = StitchWarning(kind, "záber f_012.jpg sa po doladení vzdialil o 13,4°")

    @Test fun warningsBecomeShortDistinctNotices() {
        val list = listOf(
            w(Kind.FOV_MISMATCH), w(Kind.FRAME_REVERTED), w(Kind.FRAME_UNREADABLE),
            w(Kind.FRAME_REVERTED), w(Kind.FRAMES_UNREFINED), w(Kind.FRAME_OUTSIDE),
        )
        assertEquals(listOf(Notice.WEAK_MATCHES, Notice.MISSING_FRAMES), SphereStitchMessages.notices(list))
        assertEquals(listOf(Notice.SENSORS_ONLY), SphereStitchMessages.notices(listOf(w(Kind.NO_MATCHES))))
        assertEquals(emptyList<Notice>(), SphereStitchMessages.notices(listOf(w(Kind.FOV_MISMATCH))))
        // paralaxa = rada pre nabudúce, popri iných upozorneniach
        assertEquals(
            listOf(Notice.WEAK_MATCHES, Notice.PARALLAX),
            SphereStitchMessages.notices(listOf(w(Kind.FRAMES_UNREFINED), w(Kind.PARALLAX), w(Kind.PARALLAX)))
        )
    }

    @Test fun noticesAreWholeSentencesOnOwnLines() {
        // obrazovka výsledku spája položky ako „Upozornenia: a; b“ → jedna položka, každá veta na vlastnom riadku
        val a = "Pár záberov sa nepodarilo presne spojiť, na švoch môžu byť posuny."
        val b = "Zábery sa presne nekryjú. Nabudúce drž mobil nad jedným miestom a otáčaj sa okolo neho."
        assertEquals(listOf("\n$a\n$b"), SphereStitchMessages.joinNotices(listOf(a, b)))
        assertEquals(listOf("\n$a"), SphereStitchMessages.joinNotices(listOf(a)))
        assertEquals(emptyList<String>(), SphereStitchMessages.joinNotices(emptyList()))
    }

    @Test fun noticeStringsAreWholeSentences() {
        val rel = "src/main/res/values/strings_sfera_viewer.xml"
        val f = listOf(File(rel), File("app/$rel")).first { it.isFile }
        val re = Regex("<string name=\"(sphere_stitch_notice_[a-z]+)\">([^<]*)</string>")
        val found = re.findAll(f.readText()).map { it.groupValues[1] to it.groupValues[2] }.toList()
        assertEquals(Notice.values().size, found.size)
        for ((name, text) in found) {
            assertTrue("$name: $text", text.first().isUpperCase() && text.endsWith("."))
        }
    }

    @Test fun everyWarningKindIsHandled() {
        // nový typ varovania musí dostať preklad alebo výslovne null
        for (k in Kind.values()) SphereStitchMessages.notices(listOf(w(k)))
    }

    @Test fun failuresNeverExposeRawText() {
        assertEquals(
            Failure.NO_FRAMES,
            SphereStitchMessages.failureOf(StitchFailedException(StitchFailedException.Reason.NO_FRAMES, "x"))
        )
        assertEquals(
            Failure.STORAGE,
            SphereStitchMessages.failureOf(StitchFailedException(StitchFailedException.Reason.WRITE_FAILED, "x"))
        )
        assertEquals(Failure.MEMORY, SphereStitchMessages.failureOf(OutOfMemoryError("Failed to allocate")))
        assertEquals(Failure.STORAGE, SphereStitchMessages.failureOf(IOException("ENOSPC")))
        assertEquals(
            Failure.GENERIC,
            SphereStitchMessages.failureOf(RuntimeException("OpenCV(4.12.0) error: (-215:Assertion failed)"))
        )
    }

    @Test fun nativeOpenCvOutOfMemoryIsMemory() {
        // CvException z väzieb OpenCV (cv::Error::StsNoMem) a std::bad_alloc z JNI (java.lang.Exception)
        val cv = org.opencv.core.CvException(
            "cv::Exception: OpenCV(4.12.0) /build/modules/core/src/alloc.cpp:73: error: (-4:Insufficient memory) " +
                "Failed to allocate 3686400 bytes in function 'OutOfMemoryError'"
        )
        assertEquals(Failure.MEMORY, SphereStitchMessages.failureOf(cv))
        assertEquals(Failure.MEMORY, SphereStitchMessages.failureOf(Exception("std::exception: std::bad_alloc")))
        // zabalené do inej výnimky (napr. z vlákna fondu)
        assertEquals(
            Failure.MEMORY,
            SphereStitchMessages.failureOf(IllegalStateException("skladanie", Exception("std::bad_alloc")))
        )
        assertEquals(
            Failure.MEMORY,
            SphereStitchMessages.failureOf(RuntimeException("x", OutOfMemoryError("Failed to allocate")))
        )
        // iná chyba OpenCV ostáva všeobecná, bez výnimky bez textu
        assertEquals(Failure.GENERIC, SphereStitchMessages.failureOf(org.opencv.core.CvException("(-215:Assertion)")))
        assertEquals(Failure.GENERIC, SphereStitchMessages.failureOf(RuntimeException()))
        assertTrue(SphereStitchMessages.isNativeOutOfMemory(cv))
    }

    @Test fun backgroundFailureIsNotifiedButCancelIsNot() {
        val dir = "/sdcard/Android/data/sk.havrila.galeria/files/sfera/20261207_101500"
        val failed = State.Failed(dir, "x", false)
        assertTrue("pamäť, časový limit, iná chyba", SphereStitchMessages.notifyOnFailure(failed))
        assertFalse("zrušenie používateľom", SphereStitchMessages.notifyOnFailure(State.Failed(dir, "x", true)))
        val done = State.Done(dir, "/sdcard/Pictures/Sfera/x.jpg", "content://x", 8192, 4096, emptyList())
        assertFalse("úspech (má vlastné oznámenie)", SphereStitchMessages.notifyOnFailure(done))
        assertFalse("beh", SphereStitchMessages.notifyOnFailure(State.Running(dir, "load", 0.4f)))
        assertFalse("nečinnosť", SphereStitchMessages.notifyOnFailure(State.Idle))
    }
}
