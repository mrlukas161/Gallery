package org.fossify.gallery.safety

import org.fossify.gallery.family.OpEntity
import org.fossify.gallery.family.OpType
import org.fossify.gallery.family.PeopleBackupFormat
import org.fossify.gallery.helpers.VisibilityRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// N8: po poškodení DB nesmie záloha vytlačiť dobré a obnova nesmie ponúknuť zálohu po poškodení.
// N13: obľúbené v zálohe. 0.68 (data): prázdna záloha po vymazaní dát appky nevytlačí dobré.
class AutoBackupHealthTest {
    private fun f6(stamp: String) = AutoBackupNames.f6Name(stamp)
    private fun db(stamp: String) = AutoBackupNames.dbName(stamp)
    private fun meta(stamp: String, persons: Int, assignments: Int = persons * 10, healthy: Boolean = true) =
        AutoBackupHealth.Meta(stamp, persons, assignments, 0, healthy)

    @Test
    fun metaRoundTrip() {
        val m = AutoBackupHealth.Meta("20261101-031500", 25, 1200, 340, false)
        assertEquals(m, AutoBackupHealth.decode(AutoBackupHealth.encode(m)))
        assertEquals(m, AutoBackupHealth.decode(AutoBackupHealth.encode(m) + "\n"))
        assertNull(AutoBackupHealth.decode(""))
        assertNull(AutoBackupHealth.decode("x|1|2|3"))
        assertNull(AutoBackupHealth.decode("x|a|2|3|1"))
        assertNull(AutoBackupHealth.decode("x|1|2|3|2"))
    }

    @Test
    fun stampOfPairsF6AndZip() {
        assertEquals("20261101-031500", AutoBackupNames.stampOf(f6("20261101-031500")))
        assertEquals("20261101-031500", AutoBackupNames.stampOf(db("20261101-031500")))
        assertNull(AutoBackupNames.stampOf("galeria-osoby-rucna.galeria-family"))
        assertNull(AutoBackupNames.stampOf("galeria-databazy-auto-2026.zip"))
    }

    @Test
    fun skipWhileBackedUpDbIsCorrupted() {
        assertTrue(AutoBackupHealth.shouldSkip(listOf(DbFiles.PEOPLE), manual = false))
        assertTrue(AutoBackupHealth.shouldSkip(listOf(DbFiles.FACES, DbFiles.FAMILY), manual = false))
        // faces.db sa nezálohuje — jej poškodenie zálohu osôb nezastaví
        assertFalse(AutoBackupHealth.shouldSkip(listOf(DbFiles.FACES), manual = false))
        assertFalse(AutoBackupHealth.shouldSkip(emptyList(), manual = false))
        assertFalse(AutoBackupHealth.shouldSkip(listOf(DbFiles.PEOPLE), manual = true))
    }

    @Test
    fun significantDrop() {
        assertTrue(AutoBackupHealth.dropped(25, 0, AutoBackupHealth.MIN_PERSON_DROP))
        assertTrue(AutoBackupHealth.dropped(2, 0, AutoBackupHealth.MIN_PERSON_DROP))
        assertTrue(AutoBackupHealth.dropped(25, 10, AutoBackupHealth.MIN_PERSON_DROP))
        // zlúčenie pár osôb nie je pokles
        assertFalse(AutoBackupHealth.dropped(25, 23, AutoBackupHealth.MIN_PERSON_DROP))
        // malé čísla: 4 → 2 je síce 50 %, ale len o 2
        assertFalse(AutoBackupHealth.dropped(4, 2, AutoBackupHealth.MIN_PERSON_DROP))
        assertFalse(AutoBackupHealth.dropped(0, 0, AutoBackupHealth.MIN_PERSON_DROP))
        assertFalse(AutoBackupHealth.dropped(10, 30, AutoBackupHealth.MIN_PERSON_DROP))
        assertFalse(AutoBackupHealth.dropped(-1, 0, AutoBackupHealth.MIN_PERSON_DROP))
    }

    @Test
    fun suspectByPersonsOrAssignments() {
        val base = meta("a", 25, 1200)
        assertFalse(AutoBackupHealth.isSuspect(null, 0, 0))
        assertFalse(AutoBackupHealth.isSuspect(base, 26, 1250))
        assertTrue(AutoBackupHealth.isSuspect(base, 0, 0))
        assertTrue(AutoBackupHealth.isSuspect(base, 25, 300))
        // neznáme priradenia vo východisku (záloha spred tejto verzie)
        assertFalse(AutoBackupHealth.isSuspect(meta("", 25, -1), 25, 0))
    }

    @Test
    fun healthyRules() {
        val base = meta("a", 25, 1200)
        assertTrue(AutoBackupHealth.isHealthy(base, 25, 1200, manual = false, corrupted = false))
        assertFalse(AutoBackupHealth.isHealthy(base, 0, 0, manual = false, corrupted = false))
        // ručná záloha bez poškodenia = vedomé potvrdenie (napr. po upratovaní osôb)
        assertTrue(AutoBackupHealth.isHealthy(base, 5, 100, manual = true, corrupted = false))
        // ručná záloha počas poškodenia nikdy nie je zdravá
        assertFalse(AutoBackupHealth.isHealthy(base, 25, 1200, manual = true, corrupted = true))
    }

    @Test
    fun baselineIsNewestHealthy() {
        val metas = listOf(
            meta("20261101-000000", 20),
            meta("20261108-000000", 25),
            meta("20261115-000000", 0, healthy = false),
        )
        assertEquals("20261108-000000", AutoBackupHealth.baseline(metas, 0, -1)?.stamp)
        // bez metadát: uložené počty poslednej zdravej zálohy
        assertEquals(25, AutoBackupHealth.baseline(emptyList(), 25, -1)?.persons)
        assertEquals(25, AutoBackupHealth.baseline(listOf(meta("x", 0, healthy = false)), 25, 300)?.persons)
        assertNull(AutoBackupHealth.baseline(emptyList(), 0, -1))
    }

    @Test
    fun rotationNeverDropsLastHealthy() {
        // 1 zdravá + 4 podozrivé (prázdna DB po poškodení, týždeň po týždni)
        val stamps = listOf("01", "08", "15", "22", "29").map { "202610$it-000000" }
        val names = stamps.flatMap { listOf(f6(it), db(it)) }
        val metas = mapOf(stamps[0] to meta(stamps[0], 25)) +
            stamps.drop(1).associateWith { meta(it, 0, healthy = false) }
        val drop = AutoBackupHealth.toRotate(names, metas)
        assertTrue(drop.isEmpty())
        // ďalšia podozrivá: vypadne najstaršia podozrivá, zdravá ostane
        val next = "20261105-000000"
        val metas2 = metas + (next to meta(next, 0, healthy = false))
        val drop2 = AutoBackupHealth.toRotate(names + f6(next) + db(next), metas2)
        assertEquals(setOf(f6(stamps[1]), db(stamps[1])), drop2.toSet())
    }

    @Test
    fun rotationNormalWhenAllHealthy() {
        val stamps = (1..6).map { "202611%02d-000000".format(it) }
        val names = stamps.flatMap { listOf(f6(it), db(it)) }
        val metas = stamps.associateWith { meta(it, 25) }
        assertEquals(
            setOf(f6(stamps[0]), db(stamps[0]), f6(stamps[1]), db(stamps[1])),
            AutoBackupHealth.toRotate(names, metas).toSet(),
        )
    }

    @Test
    fun rotationProtectsNewestLegacyWithoutMeta() {
        // staré zálohy bez metadát + 4 podozrivé po aktualizácii
        val legacy = "20260901-000000"
        val suspect = (1..4).map { "202610%02d-000000".format(it) }
        val names = (listOf(legacy) + suspect).flatMap { listOf(f6(it), db(it)) } + f6("20260801-000000")
        val metas = suspect.associateWith { meta(it, 0, healthy = false) }
        val drop = AutoBackupHealth.toRotate(names, metas)
        assertEquals(listOf(f6("20260801-000000")), drop)
    }

    @Test
    fun candidatesOnlyBeforeCorruption() {
        val items = listOf(
            db("20261101-000000") to 1_000L,
            db("20261108-000000") to 2_000L,
            db("20261115-000000") to 3_000L,
        )
        val metas = mapOf(
            "20261101-000000" to meta("20261101-000000", 25),
            "20261108-000000" to meta("20261108-000000", 0, healthy = false),
        )
        val c = AutoBackupHealth.candidates(items, metas, corruptedAt = 2_500L)
        assertEquals(listOf(db("20261108-000000"), db("20261101-000000")), c.map { it.name })
        assertTrue(c[0].suspect)
        assertEquals(db("20261101-000000"), AutoBackupHealth.recommended(c)?.name)
        assertEquals(25, AutoBackupHealth.recommended(c)?.meta?.persons)
        // bez poškodenia všetky; bez metadát nie je podozrivá
        val all = AutoBackupHealth.candidates(items, emptyMap(), null)
        assertEquals(3, all.size)
        assertEquals(db("20261115-000000"), AutoBackupHealth.recommended(all)?.name)
        assertNull(AutoBackupHealth.recommended(AutoBackupHealth.candidates(items, metas, corruptedAt = 500L)))
    }

    @Test
    fun recommendedFallsBackToNewestWhenAllSuspect() {
        val items = listOf(db("20261101-000000") to 1_000L, db("20261108-000000") to 2_000L)
        val metas = mapOf(
            "20261101-000000" to meta("20261101-000000", 0, healthy = false),
            "20261108-000000" to meta("20261108-000000", 0, healthy = false),
        )
        val c = AutoBackupHealth.candidates(items, metas, null)
        assertEquals(db("20261108-000000"), AutoBackupHealth.recommended(c)?.name)
    }

    // --- 0.68: nová záloha po vymazaní dát appky / preinštalovaní (východisko aj zo ZIP-ov) ---

    private fun healthyNew(
        baseline: AutoBackupHealth.Meta?,
        persons: Int,
        assignments: Int = persons * 10,
        unknownOlder: Boolean = false,
        manual: Boolean = false,
        corrupted: Boolean = false,
    ) = AutoBackupGuard.isHealthyNew(baseline, unknownOlder, persons, assignments, manual, corrupted)

    @Test
    fun emptyDbAfterDataClearIsNotHealthy() {
        // preferencie prázdne, východisko z metadát v ZIP-e staršej zálohy
        val zipMetas = listOf(meta("20261101-000000", 25, 1200), meta("20261108-000000", 26, 1250))
        val baseline = AutoBackupHealth.baseline(zipMetas, 0, -1)
        assertEquals(26, baseline?.persons)
        assertFalse(healthyNew(baseline, 0))
        // ani ručná „Zálohovať teraz“ hneď po preinštalovaní prázdnou zálohou dobrú nenahradí
        assertFalse(healthyNew(baseline, 0, manual = true))
    }

    @Test
    fun unreadableOlderBackupWithoutBaselineIsNotReplaced() {
        // staršia záloha sa nedala prečítať a preferencie sú prázdne: nie je s čím porovnať
        assertFalse(healthyNew(null, 0, unknownOlder = true))
        // ani ručná prázdna (po preinštalovaní skôr omyl) ani automatická s pár osobami ju nevytlačí
        assertFalse(healthyNew(null, 0, unknownOlder = true, manual = true))
        assertFalse(healthyNew(null, 2, unknownOlder = true))
        assertFalse(healthyNew(null, 40, unknownOlder = true))
        // vedomé potvrdenie neprázdneho stavu je zdravé, pri poškodení nie
        assertTrue(healthyNew(null, 2, unknownOlder = true, manual = true))
        assertFalse(healthyNew(null, 2, unknownOlder = true, manual = true, corrupted = true))
        assertTrue(AutoBackupGuard.isUnverified(null, true))
        assertFalse(AutoBackupGuard.isUnverified(meta("a", 0, 0), true))
        assertFalse(AutoBackupGuard.isUnverified(null, false))
    }

    // --- 0.68: zálohy z 0.67.x bez metadát (počty z ich F6) ---

    private fun op(type: String, n: Int) = OpEntity("b:$n", "backup:b", n.toLong(), type, "{}")

    private fun f6Backup(persons: Int, assignments: Int): PeopleBackupFormat.Backup {
        val ops = List(persons) { OpType.PERSON_CREATE } + List(persons) { OpType.PERSON_RENAME } +
            List(assignments) { OpType.ASSIGN_FACE } + OpType.GROUP_SET + OpType.ANCHORS_SET
        return PeopleBackupFormat.Backup("b", 0L, null, "m", ops.mapIndexed { i, t -> op(t, i + 1) })
    }

    @Test
    fun countsFromF6MatchSummary() {
        assertEquals(25 to 1200, AutoBackupGuard.countsOf(f6Backup(25, 1200)))
        assertEquals(0 to 0, AutoBackupGuard.countsOf(f6Backup(0, 0)))
    }

    @Test
    fun deriveJudgesOldBackupsChronologically() {
        val counts = mapOf(
            "20261001-000000" to (0 to 0), // ešte pred pomenovaním osôb
            "20261008-000000" to (25 to 1200),
            "20261015-000000" to (26 to 1250),
            "20261022-000000" to (0 to 0), // poškodenie v 0.67
        )
        val derived = AutoBackupGuard.derive(emptyMap(), counts)
        assertEquals(listOf(true, true, true, false), counts.keys.sorted().map { derived.getValue(it).healthy })
        assertEquals(26, AutoBackupHealth.baseline(derived.values, 0, -1)?.persons)
        // známe metadáta sa neprepíšu a slúžia ako východisko pre novšie odvodené
        val known = mapOf("20260901-000000" to meta("20260901-000000", 30, 1500, healthy = true))
        val withKnown = AutoBackupGuard.derive(known, mapOf("20261001-000000" to (5 to 50)))
        assertEquals(known.getValue("20260901-000000"), withKnown.getValue("20260901-000000"))
        assertFalse(withKnown.getValue("20261001-000000").healthy)
        // telefón bez osôb: prázdne staré zálohy sú zdravé a prázdna nová tiež
        val empty = AutoBackupGuard.derive(emptyMap(), mapOf("20261001-000000" to (0 to 0)))
        val emptyBase = AutoBackupHealth.baseline(empty.values, 0, -1)
        assertTrue(healthyNew(emptyBase, 0, unknownOlder = AutoBackupGuard.hasUnknown(emptyList(), empty)))
    }

    @Test
    fun manualEmptyAfterReinstallWithOldBackupsKeepsGoodOne() {
        // 4 zálohy z 0.67.x (bez metadát), vymazané dáta appky: ručná prázdna, potom automatické prázdne
        val old = (1..4).map { "202610%02d-000000".format(it) }
        var names = old.flatMap { listOf(f6(it), db(it)) }
        var metas = AutoBackupGuard.derive(emptyMap(), old.associateWith { 25 to 1200 })
        (1..6).forEach { week ->
            val stamp = "202611%02d-000000".format(week)
            val baseline = AutoBackupHealth.baseline(metas.values, 0, -1)
            assertEquals(25, baseline?.persons)
            val unknown = AutoBackupGuard.hasUnknown(names, metas)
            val healthy = healthyNew(baseline, 0, 0, unknownOlder = unknown, manual = week == 1)
            assertFalse(healthy)
            metas = metas + (stamp to meta(stamp, 0, 0, healthy = healthy))
            names = names + f6(stamp) + db(stamp)
            val drop = AutoBackupHealth.toRotate(names, metas).toSet()
            names = names.filter { it !in drop }
        }
        assertTrue(f6(old.last()) in names)
        assertTrue(db(old.last()) in names)
    }

    @Test
    fun fewNewPersonsAfterReinstallDoNotReplaceGoodOldBackup() {
        val old = (1..4).map { "202610%02d-000000".format(it) }
        val metas = AutoBackupGuard.derive(emptyMap(), old.associateWith { 25 to 1200 })
        val baseline = AutoBackupHealth.baseline(metas.values, 0, -1)
        // automatická záloha s 2 novými osobami je podozrivá, ručná je vedomé potvrdenie
        assertFalse(healthyNew(baseline, 2, 20))
        assertTrue(healthyNew(baseline, 2, 20, manual = true))
    }

    @Test
    fun rotationKeepsUnreadableBackupNewerThanLastHealthy() {
        val good = "20261001-000000"
        val unreadable = "20261008-000000"
        val suspects = (1..5).map { "202611%02d-000000".format(it) }
        val names = (listOf(good, unreadable) + suspects).flatMap { listOf(f6(it), db(it)) }
        val metas = mapOf(good to meta(good, 25)) + suspects.associateWith { meta(it, 0, healthy = false) }
        val drop = AutoBackupHealth.toRotate(names, metas)
        assertFalse(drop.contains(db(good)))
        assertFalse(drop.contains(db(unreadable)))
        // nečitateľná staršia než posledná zdravá ochranu nepotrebuje
        val older = mapOf(unreadable to meta(unreadable, 25)) + suspects.associateWith { meta(it, 0, healthy = false) }
        val dropOlder = AutoBackupHealth.toRotate(names, older)
        assertTrue(dropOlder.contains(db(good)))
        assertFalse(dropOlder.contains(db(unreadable)))
    }

    @Test
    fun freshInstallWithoutBackupsIsHealthy() {
        assertTrue(healthyNew(null, 0))
        assertTrue(healthyNew(null, 0, manual = true))
        assertTrue(healthyNew(null, 4))
    }

    @Test
    fun emptyBaselineDoesNotBlockEmptyBackup() {
        // telefón, kde nikdy neboli osoby: prázdna záloha po prázdnej je v poriadku (aj pri starých neznámych)
        val empty = meta("20261101-000000", 0, 0)
        assertTrue(healthyNew(empty, 0, unknownOlder = true))
        assertTrue(healthyNew(empty, 0))
    }

    @Test
    fun corruptedDbIsNeverHealthy() {
        val base = meta("a", 25, 1200)
        assertFalse(healthyNew(base, 25, corrupted = true))
        assertFalse(healthyNew(base, 0, manual = true, corrupted = true))
        assertFalse(healthyNew(null, 10, manual = true, corrupted = true))
    }

    @Test
    fun normalGrowthIsHealthy() {
        val base = meta("a", 25, 1200)
        assertTrue(healthyNew(base, 25, 1200))
        assertTrue(healthyNew(base, 30, 1500))
        // zlúčenie pár osôb nie je pokles
        assertTrue(healthyNew(base, 23, 1180))
    }

    @Test
    fun legitimateDeletionNeedsManualConfirmation() {
        val base = meta("a", 25, 1200)
        // automatická záloha po veľkom upratovaní je podozrivá (nevytlačí poslednú zdravú)
        assertFalse(healthyNew(base, 8, 400))
        // ručná „Zálohovať teraz“ ju potvrdí a stane sa novým východiskom
        assertTrue(healthyNew(base, 8, 400, manual = true))
        // zmazanie úplne všetkých osôb ani ručne nevytlačí poslednú zálohu s osobami
        assertFalse(healthyNew(base, 0, 0, manual = true))
    }

    @Test
    fun unknownStampsAreDetected() {
        val names = listOf(f6("20261101-000000"), db("20261101-000000"), f6("20261108-000000"), "ina.zip")
        assertTrue(AutoBackupGuard.hasUnknown(names, mapOf("20261101-000000" to meta("20261101-000000", 5))))
        val all = listOf("20261101-000000", "20261108-000000").associateWith { meta(it, 5) }
        assertFalse(AutoBackupGuard.hasUnknown(names, all))
        assertFalse(AutoBackupGuard.hasUnknown(emptyList(), emptyMap()))
    }

    @Test
    fun rotationAfterDataClearKeepsGoodBackupForMonths() {
        // na disku 4 dobré zálohy (metadáta len v ZIP-och, preferencie po vymazaní dát prázdne)
        val good = (1..4).map { "202610%02d-000000".format(it) }
        val zipMetas = good.associateWith { meta(it, 25, 1200) }
        var names = good.flatMap { listOf(f6(it), db(it)) }
        var metas: Map<String, AutoBackupHealth.Meta> = zipMetas
        // 8 týždňov automatických záloh s prázdnou DB
        (1..8).forEach { week ->
            val stamp = "202611%02d-000000".format(week)
            val baseline = AutoBackupHealth.baseline(metas.values, 0, -1)
            val healthy = healthyNew(baseline, 0, 0, unknownOlder = AutoBackupGuard.hasUnknown(names, metas))
            assertFalse(healthy)
            metas = metas + (stamp to meta(stamp, 0, 0, healthy = healthy))
            names = names + f6(stamp) + db(stamp)
            val drop = AutoBackupHealth.toRotate(names, metas).toSet()
            names = names.filter { it !in drop }
        }
        // najnovšia dobrá záloha ostala (F6 aj ZIP)
        assertTrue(f6(good.last()) in names)
        assertTrue(db(good.last()) in names)
    }

    @Test
    fun rotationWithoutZipMetaWouldProtectOlderSuspect() {
        // prečo rotácia potrebuje metadáta aj zo ZIP-ov: staršia podozrivá (po dávnom poškodení) je novšia
        // než posledná zdravá; bez jej metadát by ochranu dostala ona a zdravá by vypadla
        val goodStamp = "20261001-000000"
        val suspect = (2..5).map { "202610%02d-000000".format(it) }
        val newStamp = "20261101-000000"
        val names = (listOf(goodStamp) + suspect + newStamp).flatMap { listOf(f6(it), db(it)) }
        val zipMetas = mapOf(goodStamp to meta(goodStamp, 25)) + suspect.associateWith { meta(it, 0, healthy = false) }
        val withZip = zipMetas + (newStamp to meta(newStamp, 0, healthy = false))
        assertFalse(AutoBackupHealth.toRotate(names, withZip).contains(db(goodStamp)))
        val prefsOnly = mapOf(newStamp to meta(newStamp, 0, healthy = false))
        assertTrue(AutoBackupHealth.toRotate(names, prefsOnly).contains(db(goodStamp)))
    }

    // --- 0.68: poznámka v Nastaveniach ---

    private fun note(
        lastSuspect: Boolean,
        lastPersons: Int = 25,
        corruptionOpen: Boolean = false,
        enabled: Boolean = true,
        lastAt: Long = 2_000L,
        lastFailedAt: Long = 0L,
        lastSkippedAt: Long = 0L,
    ) = AutoBackupGuard.note(enabled, lastAt, lastFailedAt, lastSkippedAt, lastSuspect, lastPersons, corruptionOpen)

    @Test
    fun settingsNoteDuringCorruptionAsksForRestore() {
        // ručná záloha počas poškodenia: nie „daj Zálohovať teraz“, ale najprv obnova
        assertEquals(AutoBackupGuard.Note.CORRUPTED, note(lastSuspect = true, corruptionOpen = true))
        assertEquals(AutoBackupGuard.Note.CORRUPTED, note(lastSuspect = true, lastPersons = 0, corruptionOpen = true))
        assertEquals(AutoBackupGuard.Note.SUSPECT, note(lastSuspect = true))
        assertEquals(AutoBackupGuard.Note.EMPTY, note(lastSuspect = true, lastPersons = 0))
        // poškodenie bez podozrivej zálohy nič nepíše (vyriešené alebo záloha je zdravá)
        assertEquals(AutoBackupGuard.Note.NONE, note(lastSuspect = false, corruptionOpen = true))
    }

    @Test
    fun settingsNoteWhenOlderBackupIsUnreadable() {
        val n = { persons: Int, unverified: Boolean ->
            AutoBackupGuard.note(true, 2_000L, 0L, 0L, true, persons, false, unverified)
        }
        assertEquals(AutoBackupGuard.Note.UNVERIFIED_EMPTY, n(0, true))
        assertEquals(AutoBackupGuard.Note.UNVERIFIED, n(3, true))
        assertEquals(AutoBackupGuard.Note.EMPTY, n(0, false))
        assertEquals(AutoBackupGuard.Note.SUSPECT, n(3, false))
        // poškodenie má prednosť
        assertEquals(
            AutoBackupGuard.Note.CORRUPTED,
            AutoBackupGuard.note(true, 2_000L, 0L, 0L, true, 0, true, true),
        )
    }

    @Test
    fun settingsNoteSkippedAndDisabled() {
        assertEquals(AutoBackupGuard.Note.SKIPPED, note(lastSuspect = true, lastSkippedAt = 3_000L))
        // zlyhanie po vynechaní: poznámka o vynechaní už neplatí
        assertEquals(
            AutoBackupGuard.Note.SUSPECT,
            note(lastSuspect = true, lastSkippedAt = 3_000L, lastFailedAt = 4_000L),
        )
        assertEquals(AutoBackupGuard.Note.NONE, note(lastSuspect = true, enabled = false))
        assertEquals(AutoBackupGuard.Note.NONE, note(lastSuspect = true, lastAt = 0L))
    }

    // --- N13: obľúbené ---

    @Test
    fun favoritesSkipLockedSubfoldersAndExcluded() {
        val root = "/storage/emulated/0"
        val rules = VisibilityRules(
            lockedFolders = listOf("$root/DCIM/Sukromne"),
            excludedFolders = listOf("$root/Pictures/Vylucene"),
            includedFolders = emptyList(),
            showHidden = false,
            hasNoMedia = { it == "$root/Pictures/Skryte" },
        )
        val favorites = listOf(
            "$root/DCIM/Camera/a.jpg",
            "$root/DCIM/Sukromne/b.jpg",
            "$root/DCIM/Sukromne/2026/c.jpg",
            "$root/Pictures/Vylucene/d.jpg",
            "$root/Pictures/Vylucene/Pod/e.jpg",
            "$root/Pictures/Skryte/f.jpg",
        )
        // skryté (.nomedia) sa zálohujú, zamknuté (aj podpriečinky) a vylúčené nie
        assertEquals(
            listOf("$root/DCIM/Camera/a.jpg", "$root/Pictures/Skryte/f.jpg"),
            FavoritesBackup.shareable(favorites) { rules.allows(it) },
        )
        // chyba pri overení = nezálohovať
        assertTrue(FavoritesBackup.shareable(favorites) { throw IllegalStateException("x") }.isEmpty())
    }

    @Test
    fun favoritesRoundTrip() {
        val paths = listOf("a.jpg", "b c.jpg", "A.jpg").map { "/storage/emulated/0/DCIM/$it" }
        val text = FavoritesBackup.encode(paths)
        assertEquals("/storage/emulated/0/DCIM/a.jpg\n/storage/emulated/0/DCIM/b c.jpg\n", text)
        assertEquals(paths.take(2), FavoritesBackup.decode(text))
        assertEquals("", FavoritesBackup.encode(emptyList()))
        assertTrue(FavoritesBackup.decode("").isEmpty())
        assertEquals(listOf("/x/y.jpg"), FavoritesBackup.decode("/x/y.jpg\r\nrelative.jpg\n\n"))
    }

    @Test
    fun favoritesMissingOnlyExistingAndNotPresent() {
        val backup = listOf("/a/1.jpg", "/a/2.jpg", "/a/3.jpg", "/a/gone.jpg")
        val current = listOf("/A/1.JPG")
        val exists = { p: String -> p != "/a/gone.jpg" }
        assertEquals(listOf("/a/2.jpg", "/a/3.jpg"), FavoritesBackup.missing(backup, current, exists))
        assertTrue(FavoritesBackup.missing(backup, backup, { true }).isEmpty())
    }
}
