package org.fossify.gallery.helpers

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

    // L7: zmazaný model hľadania po slovensky sa obnoví len keď je hľadanie zapnuté, model chýba a je Wi-Fi
    @Test
    fun missingMultilingualModelRestoredOnlyWhenEnabledOnWifi() {
        assertTrue(ClipModelPolicy.autoRestoreMl(enabled = true, modelPresent = false, metered = false))
        assertFalse(ClipModelPolicy.autoRestoreMl(enabled = true, modelPresent = false, metered = true))
        assertFalse(ClipModelPolicy.autoRestoreMl(enabled = true, modelPresent = true, metered = false))
        assertFalse(ClipModelPolicy.autoRestoreMl(enabled = false, modelPresent = false, metered = false))
    }
}
