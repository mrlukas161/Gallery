package org.fossify.gallery.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

// Oznámenie Servera pre PC sa bez telefónu overiť nedá, preto strážime zdroje: na zamknutej obrazovke nesmie byť
// PIN ani odkaz s tokenom (VISIBILITY_PRIVATE ukáže plný text pri predvolenom nastavení systému) a text oznámenia
// nesmie tvrdiť, že server beží donekonečna.
class ServerNoticeTest {
    private fun source(path: String): String {
        val f = listOf(File(path), File("app/$path")).first { it.exists() }
        return f.readText(Charsets.UTF_8)
    }

    @Test
    fun oznamenieNaZamknutejObrazovkeNieJeVidiet() {
        val svc = source("src/main/kotlin/org/fossify/gallery/services/HttpSyncService.kt")
        assertTrue(svc.contains(".setVisibility(NotificationCompat.VISIBILITY_SECRET)"))
        // kanál je spoločný aj pre upozornenia bez PIN-u (hádanie PIN-u, vypnutie), tie sa na zamknutej smú ukázať
        assertFalse(svc.contains("lockscreenVisibility"))
        assertFalse(svc.contains("VISIBILITY_PRIVATE"))
        assertFalse(svc.contains("VISIBILITY_PUBLIC"))
    }

    @Test
    fun verejnaVerziaNemaPinAniOdkaz() {
        val text = source("src/main/res/values/strings_web068.xml")
        val public = Regex("name=\"web068_notif_public\">([^<]*)<").find(text)!!.groupValues[1]
        assertFalse(public.contains("%"))
        assertFalse(public.contains("token"))
        assertFalse(public.contains("http"))
    }

    @Test
    fun textOznamenia() {
        val text = source("src/main/res/values/strings.xml")
        val notif = Regex("name=\"pc_server_notif_text\">([^<]*)<").find(text)!!.groupValues[1]
        assertFalse(notif.contains("nezastavíš"))
        assertTrue(notif.contains("%3\$d min"))
        // %1$s adresa, %2$s PIN, %3$d minúty nečinnosti = IDLE_STOP_MS
        assertEquals(30L, IdleClock.IDLE_STOP_MS / 60_000L)
    }
}
