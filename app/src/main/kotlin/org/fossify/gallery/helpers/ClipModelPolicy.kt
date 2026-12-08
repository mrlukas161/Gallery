package org.fossify.gallery.helpers

// Kedy smie spracovanie knižnice spustiť hľadanie predmetov a sťahovať jeho modely (L7: obnova modelov
// zmazaných Košom vo verzii 0.67.4). Čistá logika bez Android tried (ClipModelPolicyTest); stav siete
// a modelov dodáva IndexingService.
object ClipModelPolicy {
    // Hľadanie predmetov (CLIP) v automatickom behu: len ak sa používa (index má záznamy alebo je zapnuté
    // hľadanie po slovensky). Chýbajúci model (napr. zmazaný Košom vo verzii 0.67.4) sa automaticky stiahne
    // znova len na nemeranej sieti (Wi-Fi), na mobilných dátach nie.
    fun autoClip(inUse: Boolean, modelPresent: Boolean, metered: Boolean): Boolean =
        inUse && modelDownloadOk(modelPresent, metered, allowMetered = false)

    // Smie sa úloha s modelom hľadania spustiť teraz? Overuje sa pri výbere úloh AJ tesne pred sťahovaním
    // (tváre idú prvé, takže medzi tým môžu prejsť hodiny a telefón medzitým prejde na mobilné dáta).
    // Prítomný model netreba sťahovať; chýbajúci sa sťahuje na Wi-Fi, na mobilných dátach len po výslovnom
    // potvrdení (Nastavenia). Automatický beh potvrdenie nemá nikdy.
    fun modelDownloadOk(modelPresent: Boolean, metered: Boolean, allowMetered: Boolean): Boolean =
        modelPresent || allowMetered || !metered

    /** Čo s hľadaním predmetov pri ručnom „Spracovať všetko" ([manualClip]). */
    enum class ManualClip { RUN, SKIP_QUIETLY, SKIP_WITH_REASON }

    // Ručné „Spracovať všetko" (IndexingService.allTasks): ľahký profil hľadanie predmetov nespúšťa vôbec a vedomá
    // voľba „Spustiť bez hľadania predmetov" (IndexStartFlow, [withoutObjects]) ho v tomto behu vynechá potichu –
    // ani jedno nie je chyba. Inak beží, ak smie sťahovať model ([modelDownloadOk]); chýbajúci model na mobilných
    // dátach bez potvrdenia sa nesťahuje a dôvod sa ukáže (a3_clip_metered_skipped).
    fun manualClip(
        light: Boolean,
        withoutObjects: Boolean,
        modelPresent: Boolean,
        metered: Boolean,
        allowMetered: Boolean,
    ): ManualClip = when {
        light || withoutObjects -> ManualClip.SKIP_QUIETLY
        modelDownloadOk(modelPresent, metered, allowMetered) -> ManualClip.RUN
        else -> ManualClip.SKIP_WITH_REASON
    }

    // zapnuté hľadanie po slovensky, ktorého model chýba (napr. zmazaný Košom vo verzii 0.67.4): automatický
    // beh ho stiahne znova len na nemeranej sieti; prítomný model sa automaticky nesťahuje ani neaktualizuje
    fun autoRestoreMl(enabled: Boolean, modelPresent: Boolean, metered: Boolean): Boolean =
        enabled && !modelPresent && modelDownloadOk(modelPresent = false, metered, allowMetered = false)
}
