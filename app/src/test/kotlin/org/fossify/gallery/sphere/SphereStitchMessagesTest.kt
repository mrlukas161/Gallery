package org.fossify.gallery.sphere

import org.fossify.gallery.sphere.SphereStitchMessages.Failure
import org.fossify.gallery.sphere.SphereStitchMessages.Notice
import org.fossify.gallery.spherecore.StitchFailedException
import org.fossify.gallery.spherecore.StitchWarning
import org.fossify.gallery.spherecore.StitchWarning.Kind
import org.junit.Assert.assertEquals
import org.junit.Test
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
}
