package org.fossify.gallery.helpers

import org.fossify.gallery.helpers.ProcessingPolicy.Decision
import org.fossify.gallery.helpers.ProcessingPolicy.Indexer
import org.fossify.gallery.helpers.ProcessingPolicy.Profile
import org.fossify.gallery.helpers.ProcessingPolicy.Trigger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProcessingPolicyTest {
    private fun decide(
        profile: Profile = Profile.FULL,
        newOnlyFirst: Boolean = false,
        charging: Boolean = false,
        batteryPct: Int = 80,
        batchSize: Int = 5,
        indexer: Indexer = Indexer.FACES,
        trigger: Trigger = Trigger.AUTO,
    ) = ProcessingPolicy.decide(profile, newOnlyFirst, charging, batteryPct, batchSize, indexer, trigger)

    @Test
    fun fullProfileWithoutOptionBehavesAsBefore() {
        // ani slabá batéria, ani veľká dávka nič nemenia — správanie ako doteraz
        for (indexer in Indexer.values().filter { it != Indexer.FACE_V2 && it != Indexer.FACE_META }) {
            assertEquals(Decision.RUN, decide(indexer = indexer, batteryPct = 5, batchSize = 10_000))
            assertEquals(Decision.RUN, decide(indexer = indexer, batteryPct = ProcessingPolicy.UNKNOWN))
        }
    }

    @Test
    fun lightProfileRunsOnlyFacesAndGeo() {
        val allowed = setOf(Indexer.FACES, Indexer.GEO)
        for (indexer in Indexer.values().filter { it != Indexer.FACE_V2 && it != Indexer.FACE_META }) {
            val auto = decide(profile = Profile.LIGHT, charging = true, indexer = indexer)
            val manual = decide(profile = Profile.LIGHT, indexer = indexer, trigger = Trigger.MANUAL)
            if (indexer in allowed) {
                assertEquals(Decision.RUN, auto)
                assertEquals(Decision.RUN, manual)
            } else {
                assertEquals(Decision.SKIP_PROFILE, auto)
                assertEquals(Decision.SKIP_PROFILE, manual)
            }
        }
    }

    @Test
    fun lightProfileAutoWaitsForCharging() {
        assertEquals(Decision.WAIT_FOR_CHARGING, decide(profile = Profile.LIGHT, batchSize = 1))
        assertEquals(Decision.RUN, decide(profile = Profile.LIGHT, charging = true, batchSize = 10_000))
    }

    @Test
    fun lowBatteryStopsWhenPolicyActive() {
        val low = ProcessingPolicy.LOW_BATTERY_PCT - 1
        assertEquals(Decision.STOP_LOW_BATTERY, decide(newOnlyFirst = true, batteryPct = low, batchSize = 1))
        assertEquals(Decision.STOP_LOW_BATTERY, decide(profile = Profile.LIGHT, batteryPct = low))
        // pri nabíjaní sa nezastavuje ani pri slabej batérii
        assertEquals(Decision.RUN, decide(newOnlyFirst = true, charging = true, batteryPct = low))
        // presne na hranici ešte beží
        val edge = ProcessingPolicy.LOW_BATTERY_PCT
        assertEquals(Decision.RUN, decide(newOnlyFirst = true, batteryPct = edge, batchSize = 1))
    }

    @Test
    fun newPhotosFirstRunsSmallBatchAndDefersLarge() {
        val small = ProcessingPolicy.SMALL_BATCH_MAX
        assertEquals(Decision.RUN, decide(newOnlyFirst = true, batchSize = 0))
        assertEquals(Decision.RUN, decide(newOnlyFirst = true, batchSize = small))
        assertEquals(Decision.WAIT_FOR_CHARGING, decide(newOnlyFirst = true, batchSize = small + 1))
        // neznáma dávka sa berie ako veľká
        assertEquals(Decision.WAIT_FOR_CHARGING, decide(newOnlyFirst = true, batchSize = ProcessingPolicy.UNKNOWN))
        // pri nabíjaní beží aj veľká dávka
        assertEquals(Decision.RUN, decide(newOnlyFirst = true, charging = true, batchSize = small + 1))
    }

    @Test
    fun unknownBatteryDoesNotStop() {
        assertEquals(
            Decision.RUN,
            decide(newOnlyFirst = true, batteryPct = ProcessingPolicy.UNKNOWN, batchSize = 1),
        )
    }

    @Test
    fun manualStartIgnoresBatteryAndBatch() {
        assertEquals(
            Decision.RUN,
            decide(newOnlyFirst = true, batteryPct = 1, batchSize = 10_000, trigger = Trigger.MANUAL),
        )
    }

    @Test
    fun helpersMatchRules() {
        assertTrue(ProcessingPolicy.needsBatchSize(Profile.FULL, true, false, Trigger.AUTO))
        assertFalse(ProcessingPolicy.needsBatchSize(Profile.FULL, false, false, Trigger.AUTO))
        assertFalse(ProcessingPolicy.needsBatchSize(Profile.FULL, true, true, Trigger.AUTO))
        assertFalse(ProcessingPolicy.needsBatchSize(Profile.LIGHT, true, false, Trigger.AUTO))
        assertFalse(ProcessingPolicy.needsBatchSize(Profile.FULL, true, false, Trigger.MANUAL))
        assertTrue(ProcessingPolicy.needsWatching(Profile.LIGHT, false))
        assertTrue(ProcessingPolicy.needsWatching(Profile.FULL, true))
        assertFalse(ProcessingPolicy.needsWatching(Profile.FULL, false))
        assertEquals(Profile.LIGHT, ProcessingPolicy.profileOf(ProcessingPolicy.PROFILE_LIGHT))
        assertEquals(Profile.FULL, ProcessingPolicy.profileOf(ProcessingPolicy.PROFILE_FULL))
        assertEquals(Profile.FULL, ProcessingPolicy.profileOf(42))
    }

    @Test
    fun faceV2RunsOnlyWhileChargingInEveryProfile() {
        for (profile in Profile.values()) {
            for (newFirst in listOf(false, true)) {
                assertEquals(
                    Decision.WAIT_FOR_CHARGING,
                    decide(profile = profile, newOnlyFirst = newFirst, batchSize = 1, indexer = Indexer.FACE_V2),
                )
                val charging = decide(
                    profile = profile, newOnlyFirst = newFirst, charging = true, batteryPct = 5,
                    indexer = Indexer.FACE_V2,
                )
                assertEquals(Decision.RUN, charging)
                // ručné spustenie z Nastavení beží vždy
                val manual = decide(
                    profile = profile, newOnlyFirst = newFirst, indexer = Indexer.FACE_V2, trigger = Trigger.MANUAL,
                )
                assertEquals(Decision.RUN, manual)
                assertTrue(ProcessingPolicy.needsWatching(profile, newFirst, Indexer.FACE_V2))
            }
        }
        assertFalse(ProcessingPolicy.needsWatching(Profile.FULL, false, Indexer.FACES))
    }

    // E1: dopĺňanie údajov tvárí ako prepočet v2 — automaticky len pri nabíjaní, ručne vždy
    @Test
    fun faceMetaRunsOnlyWhileCharging() {
        for (profile in Profile.values()) {
            val auto = decide(profile = profile, batchSize = 1, indexer = Indexer.FACE_META)
            assertEquals(Decision.WAIT_FOR_CHARGING, auto)
            assertEquals(Decision.RUN, decide(profile = profile, charging = true, indexer = Indexer.FACE_META))
            assertEquals(Decision.RUN, decide(profile = profile, indexer = Indexer.FACE_META, trigger = Trigger.MANUAL))
            assertTrue(ProcessingPolicy.needsWatching(profile, false, Indexer.FACE_META))
        }
    }

    // E3: dlaždice len pri nabíjaní alebo v Plnom profile
    @Test
    fun multiScaleOnlyChargingOrFull() {
        assertTrue(ProcessingPolicy.multiScale(Profile.FULL, charging = false))
        assertTrue(ProcessingPolicy.multiScale(Profile.LIGHT, charging = true))
        assertFalse(ProcessingPolicy.multiScale(Profile.LIGHT, charging = false))
    }

    // L3: po prerušení denným limitom sa pokračuje hneď pri otvorení appky, nie až po 6 hodinách
    @Test
    fun autoScanResumesRightAfterLimitPause() {
        val recent = 10 * 60 * 1000L
        assertFalse(ProcessingPolicy.autoScanDue(recent, deferredAndCharging = false, pausedByLimit = false))
        assertTrue(ProcessingPolicy.autoScanDue(recent, deferredAndCharging = false, pausedByLimit = true))
        assertTrue(ProcessingPolicy.autoScanDue(recent, deferredAndCharging = true, pausedByLimit = false))
        val old = ProcessingPolicy.AUTO_SCAN_INTERVAL_MS + 1
        assertTrue(ProcessingPolicy.autoScanDue(old, deferredAndCharging = false, pausedByLimit = false))
    }

    // L6: wake lock len počas spracovania na nabíjačke; na batérii sa so zhasnutou obrazovkou nespracúva
    @Test
    fun wakeLockOnlyWhileProcessingAndCharging() {
        assertTrue(ProcessingPolicy.keepAwake(processing = true, charging = true))
        assertFalse(ProcessingPolicy.keepAwake(processing = true, charging = false))
        assertFalse(ProcessingPolicy.keepAwake(processing = false, charging = true))
        assertFalse(ProcessingPolicy.keepAwake(processing = false, charging = false))
    }

    // wake lock vždy s poistným časom, obnovuje sa najviac raz za WAKE_LOCK_RENEW_MS
    @Test
    fun wakeLockHasSafetyTimeoutAndThrottledRenewal() {
        assertTrue(ProcessingPolicy.WAKE_LOCK_TIMEOUT_MS > ProcessingPolicy.WAKE_LOCK_RENEW_MS)
        assertTrue(ProcessingPolicy.WAKE_LOCK_TIMEOUT_MS <= 15 * 60 * 1000L)
        assertTrue(ProcessingPolicy.renewWakeLock(held = false, sinceRenewMs = 0))
        assertFalse(ProcessingPolicy.renewWakeLock(held = true, sinceRenewMs = 1000))
        assertTrue(ProcessingPolicy.renewWakeLock(held = true, sinceRenewMs = ProcessingPolicy.WAKE_LOCK_RENEW_MS))
    }

    // L7: zmazaný model hľadania predmetov sa automaticky stiahne len na Wi-Fi (nemeraná sieť)
    @Test
    fun missingClipModelRestoredOnlyOnUnmeteredNetwork() {
        assertTrue(ProcessingPolicy.autoClip(inUse = true, modelPresent = true, metered = true))
        assertTrue(ProcessingPolicy.autoClip(inUse = true, modelPresent = false, metered = false))
        assertFalse(ProcessingPolicy.autoClip(inUse = true, modelPresent = false, metered = true))
        // nepoužívané hľadanie predmetov sa automaticky nespúšťa ani nesťahuje
        assertFalse(ProcessingPolicy.autoClip(inUse = false, modelPresent = true, metered = false))
        assertFalse(ProcessingPolicy.autoClip(inUse = false, modelPresent = false, metered = false))
    }
}
