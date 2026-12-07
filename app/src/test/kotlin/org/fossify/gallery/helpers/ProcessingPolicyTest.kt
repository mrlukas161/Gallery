package org.fossify.gallery.helpers

import org.fossify.gallery.helpers.ProcessingPolicy.Decision
import org.fossify.gallery.helpers.ProcessingPolicy.Indexer
import org.fossify.gallery.helpers.ProcessingPolicy.Interruption.LimitResume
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

    // brana2: oznámenie o dennom limite sľúbi „ťukni a pokračuje sa", len keď to automatický beh naozaj dobehne
    @Test
    fun limitNoticeResumesOnlyWhenAutoRunCoversInterrupted() {
        val covered = setOf("faces", "geo", "qr", "ocr", "phash", "clip", "clipml", "facev2", "facemeta")
        val policy = ProcessingPolicy.Interruption
        assertFalse(policy.limitNoticeResumes(false, listOf("faces"), covered))
        assertFalse(policy.limitNoticeResumes(true, listOf("reembed"), covered))
        assertFalse(policy.limitNoticeResumes(true, listOf("faces", "reembed"), covered))
        assertTrue(policy.limitNoticeResumes(true, listOf("faces", "ocr"), covered))
        assertTrue(policy.limitNoticeResumes(true, emptyList(), covered))
    }

    // „Zastaviť" (aj počas sťahovania modelu), prerušenie systémom a pravidlá spracovania nie sú chyba
    @Test
    fun stoppedTaskIsNotAnError() {
        val policy = ProcessingPolicy.Interruption
        assertTrue(policy.isError(halted = false, policyStopped = false, stoppedByUser = false))
        assertFalse(policy.isError(halted = false, policyStopped = false, stoppedByUser = true))
        assertFalse(policy.isError(halted = true, policyStopped = false, stoppedByUser = false))
        assertFalse(policy.isError(halted = false, policyStopped = true, stoppedByUser = false))
    }

    // vypnuté „Automatické spracovanie": automatická úloha sa nespustí, ručná áno; pri nedostatku pamäte
    // sa nepustí len automatická ťažká (ako doteraz)
    @Test
    fun autoTaskAllowedRespectsSwitchAndMemory() {
        val policy = ProcessingPolicy.Interruption
        // ručná vždy
        assertTrue(policy.autoTaskAllowed(auto = false, autoIndex = false, memoryLow = true, heavy = true))
        // automatická pri vypnutom nikdy
        assertFalse(policy.autoTaskAllowed(auto = true, autoIndex = false, memoryLow = false, heavy = false))
        assertFalse(policy.autoTaskAllowed(auto = true, autoIndex = false, memoryLow = false, heavy = true))
        // zapnuté: pri nedostatku pamäte len ťažká nie
        assertTrue(policy.autoTaskAllowed(auto = true, autoIndex = true, memoryLow = false, heavy = true))
        assertTrue(policy.autoTaskAllowed(auto = true, autoIndex = true, memoryLow = true, heavy = false))
        assertFalse(policy.autoTaskAllowed(auto = true, autoIndex = true, memoryLow = true, heavy = true))
    }

    // brana2: v Ľahkom profile automatický beh OCR, QR, duplikáty ani CLIP nespustí (SKIP_PROFILE) — oznámenie
    // o limite pri ručne spustenom OCR nesmie sľúbiť pokračovanie, pri tvárach áno
    @Test
    fun limitNoticeRespectsLightProfile() {
        val policy = ProcessingPolicy.Interruption
        val kinds = mapOf(
            "faces" to Indexer.FACES, "geo" to Indexer.GEO, "qr" to Indexer.QR, "ocr" to Indexer.OCR,
            "phash" to Indexer.PHASH, "clip" to Indexer.CLIP, "clipml" to Indexer.OTHER,
            "facev2" to Indexer.FACE_V2, "facemeta" to Indexer.FACE_META,
        )
        fun covered(profile: Profile) = kinds.filter { policy.autoCovers(profile, it.value) }.keys
        assertFalse(policy.limitNoticeResumes(true, listOf("ocr"), covered(Profile.LIGHT)))
        assertFalse(policy.limitNoticeResumes(true, listOf("clipml"), covered(Profile.LIGHT)))
        assertTrue(policy.limitNoticeResumes(true, listOf("faces"), covered(Profile.LIGHT)))
        assertTrue(policy.limitNoticeResumes(true, listOf("facev2", "geo"), covered(Profile.LIGHT)))
        assertTrue(policy.limitNoticeResumes(true, listOf("ocr", "clipml"), covered(Profile.FULL)))
        assertEquals(kinds.keys, covered(Profile.FULL))
        assertEquals(setOf("faces", "geo", "facev2", "facemeta"), covered(Profile.LIGHT))
    }

    // brana2: rýchle „vypnúť → zapnúť" — úloha, ktorej predošlý beh ešte dobieha zastavenie (indexer už hlási,
    // že nebeží), sa znova nespustí
    @Test
    fun taskStillFinishingIsNotStartedAgain() {
        val policy = ProcessingPolicy.Interruption
        assertTrue(policy.canStart(running = false, stillFinishing = false))
        assertFalse(policy.canStart(running = false, stillFinishing = true))
        assertFalse(policy.canStart(running = true, stillFinishing = false))
        assertFalse(policy.canStart(running = true, stillFinishing = true))
    }

    // brana4: automatický beh po ťuknutí na oznámenie dobehne úlohu hneď aj na batérii len v Plnom profile bez
    // voľby „Nové fotky hneď…" (neznáma dávka = veľká) a nie prepočty tvárí — tie čakajú na nabíjanie
    @Test
    fun resumesOnBatteryOnlyWhenAutoRunRunsWithoutCharger() {
        val policy = ProcessingPolicy.Interruption
        assertFalse(policy.resumesOnBattery(Profile.LIGHT, false, Indexer.FACES))
        assertFalse(policy.resumesOnBattery(Profile.LIGHT, false, Indexer.GEO))
        assertFalse(policy.resumesOnBattery(Profile.FULL, false, Indexer.FACE_V2))
        assertFalse(policy.resumesOnBattery(Profile.FULL, false, Indexer.FACE_META))
        assertTrue(policy.resumesOnBattery(Profile.FULL, false, Indexer.FACES))
        assertTrue(policy.resumesOnBattery(Profile.FULL, false, Indexer.OCR))
        assertTrue(policy.resumesOnBattery(Profile.FULL, false, Indexer.OTHER))
        assertFalse(policy.resumesOnBattery(Profile.FULL, true, Indexer.FACES))
        assertFalse(policy.resumesOnBattery(Profile.FULL, true, Indexer.CLIP))
    }

    // brana4: oznámenie o dennom limite má tri stavy — ťukni a pokračuje sa / pokračuje sa pri nabíjaní /
    // spusti znova v Nastaveniach (spolu s limitNoticeResumes a autoCovers ako v onTimeout)
    @Test
    fun limitResumeHasThreeStates() {
        val policy = ProcessingPolicy.Interruption
        val kinds = mapOf(
            "faces" to Indexer.FACES, "geo" to Indexer.GEO, "qr" to Indexer.QR, "ocr" to Indexer.OCR,
            "phash" to Indexer.PHASH, "clip" to Indexer.CLIP, "clipml" to Indexer.OTHER,
            "facev2" to Indexer.FACE_V2, "facemeta" to Indexer.FACE_META,
        )
        fun resume(
            autoIndex: Boolean,
            profile: Profile,
            newFirst: Boolean,
            vararg interrupted: String,
        ): LimitResume {
            val covered = kinds.filter { policy.autoCovers(profile, it.value) }.keys
            val resumes = policy.limitNoticeResumes(autoIndex, interrupted.toList(), covered)
            val interruptedKinds = interrupted.map { kinds[it] ?: Indexer.OTHER }
            return policy.limitResume(resumes, profile, newFirst, interruptedKinds)
        }
        assertEquals(LimitResume.MANUAL, resume(false, Profile.FULL, false, "faces"))
        assertEquals(LimitResume.MANUAL, resume(true, Profile.FULL, false, "faces", "reembed"))
        assertEquals(LimitResume.MANUAL, resume(true, Profile.LIGHT, false, "ocr"))
        assertEquals(LimitResume.AT_CHARGING, resume(true, Profile.LIGHT, false, "faces"))
        assertEquals(LimitResume.AT_CHARGING, resume(true, Profile.LIGHT, false, "faces", "geo"))
        assertEquals(LimitResume.RESUMES, resume(true, Profile.FULL, false, "faces", "ocr", "clip", "clipml"))
        assertEquals(LimitResume.AT_CHARGING, resume(true, Profile.FULL, false, "faces", "facev2"))
        assertEquals(LimitResume.AT_CHARGING, resume(true, Profile.FULL, true, "faces"))
        // limit medzi dvoma úlohami reťaze — posudzuje sa ako bežná úloha automatického behu (tváre)
        assertEquals(LimitResume.RESUMES, resume(true, Profile.FULL, false))
        assertEquals(LimitResume.AT_CHARGING, resume(true, Profile.LIGHT, false))
        assertEquals(LimitResume.AT_CHARGING, resume(true, Profile.FULL, true))
        assertEquals(LimitResume.MANUAL, resume(false, Profile.FULL, false))
    }

    // brana4: pravidlá batérie zastavia len bežiacu, automaticky spustenú a ešte nezastavenú úlohu — ručne
    // spustenú nie, ani keď po skoršom automatickom behe ostal jej záznam vo watched
    @Test
    fun batteryRuleAppliesOnlyToRunningAutoTask() {
        val policy = ProcessingPolicy.Interruption
        for (running in listOf(false, true)) {
            for (autoRun in listOf(false, true)) {
                for (alreadyStopped in listOf(false, true)) {
                    assertEquals(
                        "running=$running autoRun=$autoRun alreadyStopped=$alreadyStopped",
                        Triple(running, autoRun, alreadyStopped) == Triple(true, true, false),
                        policy.batteryRuleApplies(running, autoRun, alreadyStopped),
                    )
                }
            }
        }
    }
}
