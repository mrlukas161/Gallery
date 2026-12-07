package org.fossify.gallery.safety

// Ochrana dobrých záloh po vymazaní dát appky či preinštalovaní (0.68) a poznámka v Nastaveniach.
// Doplnok k AutoBackupHealth (N8). Čistá logika bez Androidu (AutoBackupHealthTest).
object AutoBackupGuard {
    // Zdravie novej zálohy (AutoBackup.run). baseline = posledná zdravá z metadát v preferenciách AJ v ZIP-och
    // existujúcich záloh (po vymazaní dát appky či preinštalovaní ostanú len ZIP-y v Documents).
    // unknownOlder = na disku je staršia záloha bez čitateľných metadát (spred N8, poškodený ZIP…).
    // Prázdna záloha (0 osôb aj priradení) nie je zdravá, kým je čo chrániť: neprázdne východisko (ani ručná —
    // prázdnu nie je čo obnovovať a „Zálohovať teraz“ hneď po preinštalovaní je skôr omyl než potvrdenie),
    // alebo bez východiska neznáma staršia záloha (len automatická). Inak platí isHealthy.
    fun isHealthyNew(
        baseline: AutoBackupHealth.Meta?,
        unknownOlder: Boolean,
        persons: Int,
        assignments: Int,
        manual: Boolean,
        corrupted: Boolean,
    ): Boolean {
        val empty = persons <= 0 && assignments <= 0
        val keepBaseline = baseline != null && (baseline.persons > 0 || baseline.assignments > 0)
        // bez východiska rozhodne ručná záloha (napr. telefón, kde nikdy neboli pomenované osoby)
        val keepUnknown = baseline == null && unknownOlder && !manual
        if (empty && (keepBaseline || keepUnknown)) return false
        return AutoBackupHealth.isHealthy(baseline, persons, assignments, manual, corrupted)
    }

    // poznámka k automatickej zálohe v Nastaveniach
    enum class Note { NONE, SKIPPED, CORRUPTED, EMPTY, SUSPECT }

    // corruptionOpen = neuzavreté poškodenie zálohovanej DB: ďalšie „Zálohovať teraz“ nepomôže, najprv obnova
    fun note(
        enabled: Boolean,
        lastAt: Long,
        lastFailedAt: Long,
        lastSkippedAt: Long,
        lastSuspect: Boolean,
        lastPersons: Int,
        corruptionOpen: Boolean,
    ): Note = when {
        !enabled -> Note.NONE
        lastSkippedAt > lastAt && lastSkippedAt >= lastFailedAt -> Note.SKIPPED
        lastAt <= 0L || !lastSuspect -> Note.NONE
        corruptionOpen -> Note.CORRUPTED
        lastPersons <= 0 -> Note.EMPTY
        else -> Note.SUSPECT
    }

    // existuje záloha (F6 alebo ZIP), ku ktorej nepoznáme metadáta
    fun hasUnknown(names: Collection<String>, metas: Map<String, AutoBackupHealth.Meta>): Boolean =
        names.mapNotNull { AutoBackupNames.stampOf(it) }.any { it !in metas }
}
