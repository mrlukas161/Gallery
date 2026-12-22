package org.fossify.gallery.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class MoveLogicTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun dir_platny() {
        assertEquals("DCIM/Triedenie", MoveLogic.normalizeDir("DCIM/Triedenie"))
        assertEquals("DCIM/Triedenie", MoveLogic.normalizeDir("DCIM/Triedenie/"))
        assertEquals("Obrázky/Žiaci a ľudia", MoveLogic.normalizeDir("Obrázky/Žiaci a ľudia"))
        assertEquals("a/b/c/d/e/f", MoveLogic.normalizeDir("a/b/c/d/e/f"))
    }

    @Test fun dir_neplatny() {
        listOf(
            null, "", "/", "/DCIM", "DCIM//x", "..", "a/../b", ".", "a/./b", "a\\b", "a/b:c", "a<b", "a>b",
            "a\"b", "a|b", "a?b", "a*b", "a\u0001b", "Android/data/x", "android/obb", ".skryte", "DCIM/.skryte",
            "a/b/c/d/e/f/g", "a/ /b", "a/b.",
        ).forEach { assertNull("dir=$it", MoveLogic.normalizeDir(it)) }
    }

    @Test fun volne_meno() {
        assertEquals("foto.jpg", MoveLogic.freeName("foto.jpg") { false })
        assertEquals("foto_1.jpg", MoveLogic.freeName("foto.jpg") { it == "foto.jpg" })
        assertEquals("foto_2.jpg", MoveLogic.freeName("foto.jpg") { it == "foto.jpg" || it == "foto_1.jpg" })
        assertEquals("a_1", MoveLogic.freeName("a") { it == "a" })
    }

    @Test fun same_dir() {
        assertTrue(MoveLogic.sameDir("/storage/emulated/0/DCIM/Camera", "/storage/emulated/0/dcim/camera/"))
        assertFalse(MoveLogic.sameDir("/storage/emulated/0/DCIM/Camera", "/storage/emulated/0/DCIM"))
    }

    @Test fun pocet_premenovanych() {
        assertEquals(2, MoveLogic.countRenamed(listOf("a.jpg", "a.jpg", "b.jpg")) { it == "b.jpg" })
    }

    private fun src(name: String, text: String = "data", dir: String = "src"): File {
        val d = File(tmp.root, dir).apply { mkdirs() }
        return File(d, name).apply { writeText(text); setLastModified(1_000_000_000_000L) }
    }

    @Test fun presun_zachova_obsah_a_datum() {
        val s = src("a.jpg", "abc")
        val r = MoveLogic.transfer(s, File(tmp.root, "dst"), 1, copy = false) as MoveLogic.Outcome.Ok
        assertFalse(s.exists())
        assertEquals("abc", r.to.readText())
        assertEquals(1_000_000_000_000L, r.to.lastModified())
    }

    @Test fun kolizia_neprepise() {
        val dst = File(tmp.root, "dst").apply { mkdirs() }
        File(dst, "a.jpg").writeText("stare")
        val s = src("a.jpg", "nove")
        val r = MoveLogic.transfer(s, dst, 1, copy = false) as MoveLogic.Outcome.Ok
        assertEquals("a_1.jpg", r.to.name)
        assertEquals("stare", File(dst, "a.jpg").readText())
        assertEquals("nove", r.to.readText())
    }

    @Test fun kopia_necha_original_a_nezanecha_tmp() {
        val s = src("a.jpg", "abc")
        val dst = File(tmp.root, "dst")
        val r = MoveLogic.transfer(s, dst, 7, copy = true) as MoveLogic.Outcome.Ok
        assertTrue(s.exists())
        assertEquals("abc", r.to.readText())
        assertEquals(1_000_000_000_000L, r.to.lastModified())
        assertEquals(listOf("a.jpg"), dst.list()!!.toList())
    }

    @Test fun malo_miesta_original_ostane() {
        val s = src("a.jpg", "abc")
        val dst = File(tmp.root, "dst")
        val r = MoveLogic.transfer(s, dst, 7, copy = true, freeSpace = { 10L })
        assertEquals(MoveLogic.Outcome.Fail("no space"), r)
        assertTrue(s.exists())
        assertTrue(dst.list()!!.isEmpty())
    }

    @Test fun chybajuci_zdroj() {
        val r = MoveLogic.transfer(File(tmp.root, "nie.jpg"), File(tmp.root, "dst"), 1, copy = false)
        assertEquals(MoveLogic.Outcome.Fail("missing"), r)
    }

    @Test fun cielom_je_subor_nie_priecinok() {
        val s = src("a.jpg")
        val notDir = File(tmp.root, "blok").apply { writeText("x") }
        val r = MoveLogic.transfer(s, notDir, 1, copy = false)
        assertTrue(r is MoveLogic.Outcome.Fail)
        assertTrue(s.exists())
    }

    @Test
    fun dirOfFullPath() {
        assertEquals("DCIM/Camera/", MoveLogic.dirOf("/storage/emulated/0/DCIM/Camera/a.jpg", "/storage/emulated/0"))
        assertEquals("Pictures/Screenshots/", MoveLogic.dirOf("/storage/emulated/0/Pictures/Screenshots/a.png", "/storage/emulated/0/"))
        assertEquals("", MoveLogic.dirOf("/storage/emulated/0/a.jpg", "/storage/emulated/0"))
        assertEquals("/storage/1234-ABCD/DCIM/Camera/", MoveLogic.dirOf("/storage/1234-ABCD/DCIM/Camera/a.jpg", "/storage/emulated/0"))
    }
}
