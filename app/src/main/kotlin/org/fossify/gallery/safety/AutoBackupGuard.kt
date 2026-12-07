package org.fossify.gallery.safety

import org.fossify.gallery.family.OpType
import org.fossify.gallery.family.PeopleBackupFormat

// Ochrana dobrých záloh po vymazaní dát appky či preinštalovaní (0.68) a poznámka v Nastaveniach.
// Doplnok k AutoBackupHealth (N8). Čistá logika bez Androidu (AutoBackupHealthTest).
object AutoBackupGuard {
    // Zdravie novej zálohy (AutoBackup.run). baseline = posledná zdravá z metadát v preferenciách, v ZIP-och
    // existujúcich záloh a odvodených z F6 záloh bez metadát (derive; zálohy z 0.67.x metadáta nemajú).
    // unknownOlder = na disku je záloha, ktorej obsah sa nepodarilo prečítať (poškodený súbor…).
    // Prázdna záloha (0 osôb aj priradení) pri neprázdnom východisku nie je zdravá ani ručná (prázdnu nie je
    // čo obnovovať a „Zálohovať teraz“ hneď po preinštalovaní je skôr omyl než potvrdenie).
    // Bez východiska a s nečitateľnou staršou zálohou je zdravá len ručná neprázdna (vedomé potvrdenie).
    // Inak platí isHealthy.
    fun isHealthyNew(
        baseline: AutoBackupHealth.Meta?,
        unknownOlder: Boolean,
        persons: Int,
        assignments: Int,
        manual: Boolean,
        corrupted: Boolean,
    ): Boolean {
        val empty = persons <= 0 && assignments <= 0
        if (isUnverified(baseline, unknownOlder)) return manual && !corrupted && !empty
        val keepBaseline = baseline != null && (baseline.persons > 0 || baseline.assignments > 0)
        if (empty && keepBaseline) return false
        return AutoBackupHealth.isHealthy(baseline, persons, assignments, manual, corrupted)
    }

    // novú zálohu nie je s čím porovnať, hoci na disku je staršia (nečitateľná) záloha
    fun isUnverified(baseline: AutoBackupHealth.Meta?, unknownOlder: Boolean): Boolean =
        baseline == null && unknownOlder

    // Počty zo zálohy osôb F6 rovnako ako PeopleBackup.Summary: osoby = PersonCreate, priradenia = ručné AssignFace.
    fun countsOf(backup: PeopleBackupFormat.Backup): Pair<Int, Int> =
        backup.ops.count { it.type == OpType.PERSON_CREATE } to backup.ops.count { it.type == OpType.ASSIGN_FACE }

    // Metadáta pre zálohy bez nich (z 0.67.x) z počtov prečítaných z ich F6. Zdravie sa posúdi od najstaršej ako
    // pri automatickej zálohe: výrazný pokles oproti predošlej zdravej (aj na nulu) = podozrivá.
    fun derive(
        known: Map<String, AutoBackupHealth.Meta>,
        counts: Map<String, Pair<Int, Int>>,
    ): Map<String, AutoBackupHealth.Meta> {
        val result = known.toMutableMap()
        counts.keys.filter { it !in known }.sorted().forEach { stamp ->
            val (persons, assignments) = counts.getValue(stamp)
            val baseline = result.values.filter { it.healthy && it.stamp < stamp }.maxByOrNull { it.stamp }
            val healthy = !AutoBackupHealth.isSuspect(baseline, persons, assignments)
            result[stamp] = AutoBackupHealth.Meta(stamp, persons, assignments, -1, healthy)
        }
        return result
    }

    // poznámka k automatickej zálohe v Nastaveniach
    enum class Note { NONE, SKIPPED, CORRUPTED, EMPTY, UNVERIFIED_EMPTY, UNVERIFIED, SUSPECT }

    // corruptionOpen = neuzavreté poškodenie zálohovanej DB: ďalšie „Zálohovať teraz“ nepomôže, najprv obnova
    // lastUnverified = posledná záloha sa nemala s čím porovnať (isUnverified)
    fun note(
        enabled: Boolean,
        lastAt: Long,
        lastFailedAt: Long,
        lastSkippedAt: Long,
        lastSuspect: Boolean,
        lastPersons: Int,
        corruptionOpen: Boolean,
        lastUnverified: Boolean = false,
    ): Note = when {
        !enabled -> Note.NONE
        lastSkippedAt > lastAt && lastSkippedAt >= lastFailedAt -> Note.SKIPPED
        lastAt <= 0L || !lastSuspect -> Note.NONE
        corruptionOpen -> Note.CORRUPTED
        lastUnverified && lastPersons <= 0 -> Note.UNVERIFIED_EMPTY
        lastUnverified -> Note.UNVERIFIED
        lastPersons <= 0 -> Note.EMPTY
        else -> Note.SUSPECT
    }

    // existuje záloha (F6 alebo ZIP), ku ktorej nepoznáme metadáta
    fun hasUnknown(names: Collection<String>, metas: Map<String, AutoBackupHealth.Meta>): Boolean =
        names.mapNotNull { AutoBackupNames.stampOf(it) }.any { it !in metas }
}
