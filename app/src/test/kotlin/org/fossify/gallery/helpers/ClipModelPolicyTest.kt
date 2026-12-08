package org.fossify.gallery.helpers

import org.fossify.gallery.helpers.ClipModelPolicy.ManualClip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipModelPolicyTest {
    // L7: zmazaný model hľadania predmetov sa automaticky stiahne len na Wi-Fi (nemeraná sieť)
    @Test
    fun missingClipModelRestoredOnlyOnUnmeteredNetwork() {
        assertTrue(ClipModelPolicy.autoClip(inUse = true, modelPresent = true, metered = true))
        assertTrue(ClipModelPolicy.autoClip(inUse = true, modelPresent = false, metered = false))
        assertFalse(ClipModelPolicy.autoClip(inUse = true, modelPresent = false, metered = true))
        // nepoužívané hľadanie predmetov sa automaticky nespúšťa ani nesťahuje
        assertFalse(ClipModelPolicy.autoClip(inUse = false, modelPresent = true, metered = false))
        assertFalse(ClipModelPolicy.autoClip(inUse = false, modelPresent = false, metered = false))
    }

    // L7: sieť sa overí znova tesne pred sťahovaním — automatický beh na mobilných dátach nesťahuje nikdy,
    // ručný len s potvrdením; prítomný model netreba sťahovať
    @Test
    fun modelDownloadNeedsUnmeteredNetworkOrConfirmation() {
        assertTrue(ClipModelPolicy.modelDownloadOk(modelPresent = true, metered = true, allowMetered = false))
        assertTrue(ClipModelPolicy.modelDownloadOk(modelPresent = false, metered = false, allowMetered = false))
        assertFalse(ClipModelPolicy.modelDownloadOk(modelPresent = false, metered = true, allowMetered = false))
        assertTrue(ClipModelPolicy.modelDownloadOk(modelPresent = false, metered = true, allowMetered = true))
    }

    // E2a D1: ručné „Spracovať všetko" – všetky kombinácie (profil × vedomá voľba × model × sieť × potvrdenie)
    @Test
    fun manualClip_vsetkyKombinacie() {
        // 32 kombinácií piatich príznakov (bity čísla 0..31)
        for (bits in 0 until COMBINATIONS) {
            val flag = List(FLAGS) { bits shr it and 1 == 1 }
            val light = flag[0]
            val without = flag[1]
            val present = flag[2]
            val metered = flag[3]
            val allow = flag[4]
            val expected = when {
                // ľahký profil hľadanie predmetov nespúšťa vôbec; vedomá voľba ho vynechá – ani jedno nie je chyba
                light || without -> ManualClip.SKIP_QUIETLY
                // chýbajúci model na mobilných dátach bez potvrdenia: nesťahuje sa, dôvod sa ukáže ako doteraz
                !present && metered && !allow -> ManualClip.SKIP_WITH_REASON
                else -> ManualClip.RUN
            }
            val case = "light=$light without=$without present=$present metered=$metered allow=$allow"
            assertEquals(case, expected, ClipModelPolicy.manualClip(light, without, present, metered, allow))
        }
    }

    // E2a D1: bez vedomej voľby a v plnom profile je výsledok ten istý ako doterajšie pravidlo sťahovania
    @Test
    fun manualClip_bezVolbyAkoDoteraz() {
        assertEquals(ManualClip.SKIP_WITH_REASON, ClipModelPolicy.manualClip(false, false, false, true, false))
        assertEquals(ManualClip.RUN, ClipModelPolicy.manualClip(false, false, false, true, true))
        assertEquals(ManualClip.RUN, ClipModelPolicy.manualClip(false, false, false, false, false))
        assertEquals(ManualClip.RUN, ClipModelPolicy.manualClip(false, false, true, true, false))
        // „Spustiť bez hľadania predmetov" na mobilných dátach bez modelu: žiadna chyba, úloha sa nespustí
        assertEquals(ManualClip.SKIP_QUIETLY, ClipModelPolicy.manualClip(false, true, false, true, false))
    }

    // L7: zmazaný model hľadania po slovensky sa obnoví len keď je hľadanie zapnuté, model chýba a je Wi-Fi
    @Test
    fun missingMultilingualModelRestoredOnlyWhenEnabledOnWifi() {
        assertTrue(ClipModelPolicy.autoRestoreMl(enabled = true, modelPresent = false, metered = false))
        assertFalse(ClipModelPolicy.autoRestoreMl(enabled = true, modelPresent = false, metered = true))
        assertFalse(ClipModelPolicy.autoRestoreMl(enabled = true, modelPresent = true, metered = false))
        assertFalse(ClipModelPolicy.autoRestoreMl(enabled = false, modelPresent = false, metered = false))
    }

    private companion object {
        const val FLAGS = 5
        const val COMBINATIONS = 1 shl FLAGS
    }
}
