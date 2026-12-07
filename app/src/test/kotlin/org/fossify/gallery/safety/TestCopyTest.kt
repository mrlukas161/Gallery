package org.fossify.gallery.safety

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Skúšobná kópia (ladiaca zostava s iným ID balíka): vlastný priečinok záloh a jednorazové upozornenie.
// Ostrá appka (sk.havrila.galeria) sa nesmie zmeniť ani o znak.
class TestCopyTest {

    @Test
    fun liveAppKeepsItsBackupFolderLiterally() {
        assertEquals("Documents/Galeria+/zalohy/", AutoBackupNames.relativeDir("sk.havrila.galeria"))
        assertEquals("Galeria+", AutoBackupNames.dirName("sk.havrila.galeria"))
        assertEquals("Documents/Galeria+/zalohy", AutoBackupNames.shownDir("sk.havrila.galeria"))
    }

    @Test
    fun otherBuildsUseTestCopyFolder() {
        for (id in listOf("sk.havrila.galeria.debug", "sk.havrila.galeria.beta", "org.fossify.gallery", "")) {
            assertEquals(id, "Documents/Galeria+ skuska/zalohy/", AutoBackupNames.relativeDir(id))
            assertEquals(id, "Galeria+ skuska", AutoBackupNames.dirName(id))
            assertEquals(id, "Documents/Galeria+ skuska/zalohy", AutoBackupNames.shownDir(id))
        }
    }

    @Test
    fun onlyExactLivePackageIsLive() {
        assertTrue(TestCopy.isLive("sk.havrila.galeria"))
        assertFalse(TestCopy.isLive("sk.havrila.galeria.debug"))
        assertFalse(TestCopy.isLive("sk.havrila.galeri"))
        assertFalse(TestCopy.isLive("SK.HAVRILA.GALERIA"))
        assertNotEquals(
            AutoBackupNames.relativeDir("sk.havrila.galeria"),
            AutoBackupNames.relativeDir("sk.havrila.galeria.debug"),
        )
    }

    @Test
    fun noticeOnlyOnceAndOnlyInTestCopy() {
        assertTrue(TestCopy.shouldShowNotice("sk.havrila.galeria.debug") { false })
        assertFalse(TestCopy.shouldShowNotice("sk.havrila.galeria.debug") { true })
        assertFalse(TestCopy.shouldShowNotice("sk.havrila.galeria") { false })
    }

    @Test
    fun liveAppNeverReadsNoticePreference() {
        var asked = false
        val show = TestCopy.shouldShowNotice("sk.havrila.galeria") {
            asked = true
            false
        }
        assertFalse(show)
        assertFalse(asked)
    }

    @Test
    fun introOnlyInLiveApp() {
        assertTrue(TestCopy.showsIntro("sk.havrila.galeria"))
        assertFalse(TestCopy.showsIntro("sk.havrila.galeria.debug"))
        assertFalse(TestCopy.showsIntro(""))
    }

    @Test
    fun familyLinkOnlyInLiveApp() {
        // ostrá appka (foss aj gplay majú rovnaké ID balíka): prepojenie vždy povolené, bez ďalších podmienok
        assertTrue(TestCopy.allowsFamily("sk.havrila.galeria"))
        assertTrue(TestCopy.allowsFamily(TestCopy.LIVE_PACKAGE))
        // skúšobná kópia a čokoľvek iné: sieťová časť prepojenia je nečinná
        assertFalse(TestCopy.allowsFamily("sk.havrila.galeria.debug"))
        assertFalse(TestCopy.allowsFamily(""))
        assertFalse(TestCopy.allowsFamily("org.fossify.gallery"))
    }

    @Test
    fun autoIndexOffByDefaultOnlyInTestCopy() {
        assertTrue(TestCopy.shouldDisableAutoIndex("sk.havrila.galeria.debug") { false })
        // používateľ si ho už nastavil (aj zapol) — nechá sa tak
        assertFalse(TestCopy.shouldDisableAutoIndex("sk.havrila.galeria.debug") { true })
    }

    @Test
    fun liveAppNeverTouchesAutoIndexSetting() {
        var asked = false
        val disable = TestCopy.shouldDisableAutoIndex("sk.havrila.galeria") {
            asked = true
            false
        }
        assertFalse(disable)
        assertFalse(asked)
    }

    @Test
    fun onlyLiveAppUpdatesItself() {
        // vydávaný APK má balík ostrej appky: v kópii by „aktualizácia“ prepísala ostrú appku
        assertTrue(TestCopy.allowsSelfUpdate("sk.havrila.galeria"))
        assertFalse(TestCopy.allowsSelfUpdate("sk.havrila.galeria.debug"))
        assertFalse(TestCopy.allowsSelfUpdate(""))
    }
}
