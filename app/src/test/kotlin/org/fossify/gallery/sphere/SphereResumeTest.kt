package org.fossify.gallery.sphere

import org.fossify.gallery.sphere.SphereStitchService.State
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SphereResumeTest {
    private val dir = File("/sdcard/Android/data/sk.havrila.galeria/files/sfera/20261207_101500")
    private val other = File("/sdcard/Android/data/sk.havrila.galeria/files/sfera/20261201_080000")

    private fun done(d: File) =
        State.Done(d.absolutePath, "/sdcard/Pictures/Sfera/x.jpg", "content://x", 8192, 4096, emptyList())

    @Test
    fun runningSessionIsExcluded() {
        val st = State.Running(dir.absolutePath, "load", 0.4f)
        assertEquals(setOf(dir.absolutePath), SphereResume.exclude(st))
        assertTrue(SphereResume.isBusy(st, dir))
        assertFalse("staršia nezložená relácia sa ponúka ďalej", SphereResume.isBusy(st, other))
    }

    @Test
    fun doneSessionIsExcludedBeforeMarkerIsWritten() {
        // Done sa nastaví skôr, než sa zapíše stitched.txt
        assertEquals(setOf(dir.absolutePath), SphereResume.exclude(done(dir)))
        assertTrue(SphereResume.isBusy(done(dir), dir))
        assertFalse(SphereResume.isBusy(done(dir), other))
    }

    @Test
    fun idleAndFailedExcludeNothing() {
        assertEquals(emptySet<String>(), SphereResume.exclude(State.Idle))
        // zlyhanú (aj zrušenú) reláciu treba ponúknuť na doskladanie
        assertEquals(emptySet<String>(), SphereResume.exclude(State.Failed(dir.absolutePath, "pamäť", false)))
        assertEquals(emptySet<String>(), SphereResume.exclude(State.Failed(dir.absolutePath, "", true)))
        assertFalse(SphereResume.isBusy(State.Failed(dir.absolutePath, "pamäť", false), dir))
        // zlyhanie bez relácie (služba sa nespustila)
        assertEquals(emptySet<String>(), SphereResume.exclude(State.Running("", "load", 0f)))
    }

    @Test
    fun openingDuringStitchingShowsProgress() {
        val running = State.Running(dir.absolutePath, "load", 0.1f)
        // z menu galérie (bez EXTRA_SHOW_RESULT) počas skladania: priebeh, nie fotoaparát
        assertTrue(SphereResume.showResultOnOpen(running, showResultExtra = false))
        assertTrue(SphereResume.showResultOnOpen(running, showResultExtra = true))
        // po skladaní z menu: fotoaparát (nová guľa)
        assertFalse(SphereResume.showResultOnOpen(done(dir), showResultExtra = false))
        assertFalse(SphereResume.showResultOnOpen(State.Failed(dir.absolutePath, "x", false), false))
        assertFalse(SphereResume.showResultOnOpen(State.Idle, showResultExtra = false))
        // z notifikácie: výsledok, ak je čo ukázať
        assertTrue(SphereResume.showResultOnOpen(done(dir), showResultExtra = true))
        assertTrue(SphereResume.showResultOnOpen(State.Failed(dir.absolutePath, "x", false), true))
        assertFalse(SphereResume.showResultOnOpen(State.Idle, showResultExtra = true))
    }

    @Test
    fun tapOnOldFailureDoesNotInterruptCapture() {
        val failed = State.Failed(dir.absolutePath, "pamäť", false)
        // staré „Skladanie zlyhalo" počas snímania novej gule: snímanie pokračuje
        assertFalse(SphereResume.showResultOnNewIntent(failed, showResultExtra = true, capturing = true))
        // bez rozrobeného snímania (alebo už vo výsledku): výsledok so starou chybou
        assertTrue(SphereResume.showResultOnNewIntent(failed, showResultExtra = true, capturing = false))
        assertTrue(SphereResume.showResultOnNewIntent(done(dir), showResultExtra = true, capturing = false))
        assertFalse(SphereResume.showResultOnNewIntent(done(dir), showResultExtra = true, capturing = true))
        // bez EXTRA_SHOW_RESULT alebo bez výsledku sa nič neprepína
        assertFalse(SphereResume.showResultOnNewIntent(failed, showResultExtra = false, capturing = false))
        assertFalse(SphereResume.showResultOnNewIntent(State.Idle, showResultExtra = true, capturing = false))
    }
}
