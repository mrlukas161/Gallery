package org.fossify.gallery.helpers

// Pravidlá, kedy smie bežať spracovanie knižnice (rodinné prepojenie F5, spec Časť 3).
// Čistá funkcia bez Android tried, aby sa dala overiť JUnit testom. Stav batérie, nastavenia
// a počet čakajúcich fotiek dodáva IndexingService.
//
// - Plný profil bez voľby „Nové fotky hneď, zvyšok pri nabíjaní“ = správanie ako doteraz (vždy RUN).
// - Ľahký profil = len tváre a poloha, automaticky len pri nabíjaní; ostatné indexery sa nespúšťajú.
// - Voľba „Nové fotky hneď…“: malá dávka (do SMALL_BATCH_MAX fotiek) beží hneď,
//   väčšia čaká na nabíjanie.
// - Ľahký profil alebo zapnutá voľba: pri batérii pod LOW_BATTERY_PCT % (bez nabíjania) sa automatické
//   spracovanie zastaví.
// - Ručné spustenie (ťuk používateľa) rešpektuje len výber indexerov podľa profilu.
// - Jednorazový prepočet odtlačkov tvárí na v2 (FACE_V2) a dopĺňanie údajov tvárí (FACE_META, E1) bežia
//   automaticky VŽDY len pri nabíjaní (v každom profile — patria k tváram), ručne kedykoľvek.
// - E3: detekcia malých tvárí v dlaždiciach (multiScale) len pri nabíjaní alebo v Plnom profile.
object ProcessingPolicy {
    enum class Profile { FULL, LIGHT }

    enum class Indexer { FACES, GEO, QR, OCR, PHASH, CLIP, OTHER, FACE_V2, FACE_META }

    enum class Trigger { AUTO, MANUAL }

    enum class Decision { RUN, WAIT_FOR_CHARGING, STOP_LOW_BATTERY, SKIP_PROFILE }

    // uložené hodnoty v Config.processingProfile
    const val PROFILE_FULL = 0
    const val PROFILE_LIGHT = 1

    const val LOW_BATTERY_PCT = 20
    const val SMALL_BATCH_MAX = 20

    // stav batérie alebo veľkosť dávky sa nepodarilo zistiť
    const val UNKNOWN = -1

    private val LIGHT_INDEXERS = setOf(Indexer.FACES, Indexer.GEO)

    // jednorazové prepočty tvárí — automaticky len pri nabíjaní
    private val CHARGING_ONLY = setOf(Indexer.FACE_V2, Indexer.FACE_META)

    fun profileOf(stored: Int): Profile = if (stored == PROFILE_LIGHT) Profile.LIGHT else Profile.FULL

    // batteryPct: 0–100 alebo UNKNOWN; batchSize: počet čakajúcich fotiek pre daný indexer alebo
    // UNKNOWN (neznáma dávka sa berie ako veľká, teda počká na nabíjanie)
    fun decide(
        profile: Profile,
        newOnlyFirst: Boolean,
        charging: Boolean,
        batteryPct: Int,
        batchSize: Int,
        indexerKind: Indexer,
        trigger: Trigger = Trigger.AUTO,
    ): Decision = when {
        indexerKind in CHARGING_ONLY ->
            if (trigger == Trigger.MANUAL || charging) Decision.RUN else Decision.WAIT_FOR_CHARGING
        profile == Profile.LIGHT && indexerKind !in LIGHT_INDEXERS -> Decision.SKIP_PROFILE
        trigger == Trigger.MANUAL || charging -> Decision.RUN
        profile == Profile.FULL && !newOnlyFirst -> Decision.RUN
        batteryPct in 0 until LOW_BATTERY_PCT -> Decision.STOP_LOW_BATTERY
        profile == Profile.LIGHT -> Decision.WAIT_FOR_CHARGING
        batchSize in 0..SMALL_BATCH_MAX -> Decision.RUN
        else -> Decision.WAIT_FOR_CHARGING
    }

    // treba pre rozhodnutie poznať veľkosť dávky? (jej zistenie číta MediaStore a indexové DB)
    fun needsBatchSize(profile: Profile, newOnlyFirst: Boolean, charging: Boolean, trigger: Trigger): Boolean =
        trigger == Trigger.AUTO && profile == Profile.FULL && newOnlyFirst && !charging

    // má služba počas behu sledovať batériu a nabíjanie?
    fun needsWatching(profile: Profile, newOnlyFirst: Boolean): Boolean =
        profile == Profile.LIGHT || newOnlyFirst

    // … pre konkrétnu úlohu: prepočet na v2 a dopĺňanie údajov tvárí sa po odpojení nabíjačky zastavia vždy
    fun needsWatching(profile: Profile, newOnlyFirst: Boolean, indexerKind: Indexer): Boolean =
        indexerKind in CHARGING_ONLY || needsWatching(profile, newOnlyFirst)

    // E3: detekcia vo viacerých mierkach a dlaždiciach (~5 detekcií a väčšie dekódovanie na fotku) — len pri
    // nabíjaní alebo v Plnom profile; v Ľahkom profile na batérii nie
    fun multiScale(profile: Profile, charging: Boolean): Boolean = charging || profile == Profile.FULL

    // automatický beh pri návrate do appky: od posledného dokončeného uplynulo viac ako AUTO_SCAN_INTERVAL_MS,
    // odložené čaká na nabíjanie a telefón sa nabíja, alebo beh prerušil denný limit Androidu (otvorenie
    // appky limit vynuluje — pokračuje sa hneď, nie až o 6 hodín)
    const val AUTO_SCAN_INTERVAL_MS = 6 * 60 * 60 * 1000L

    fun autoScanDue(sinceLastMs: Long, deferredAndCharging: Boolean, pausedByLimit: Boolean): Boolean =
        pausedByLimit || deferredAndCharging || sinceLastMs > AUTO_SCAN_INTERVAL_MS

    // Čiastočný wake lock: len kým služba naozaj spracúva A telefón je na nabíjačke (spracovanie aj so zhasnutou
    // obrazovkou, napr. cez noc). Na batérii nie — so zhasnutou obrazovkou sa nespracúva ako doteraz.
    fun keepAwake(processing: Boolean, charging: Boolean): Boolean = processing && charging

    // poistný čas wake locku (nikdy neostane visieť); kým spracovanie postupuje, obnovuje sa najviac raz za
    // WAKE_LOCK_RENEW_MS
    const val WAKE_LOCK_TIMEOUT_MS = 10 * 60 * 1000L
    const val WAKE_LOCK_RENEW_MS = 60 * 1000L

    fun renewWakeLock(held: Boolean, sinceRenewMs: Long): Boolean = !held || sinceRenewMs >= WAKE_LOCK_RENEW_MS

    // Prerušenie behu (denný limit Androidu, tlačidlo Zastaviť, vypnuté „Automatické spracovanie", nedostatok
    // pamäte). Vlastný objekt: ProcessingPolicy by inak prekročil limit funkcií v objekte (detekt).
    object Interruption {
        // Oznámenie o dennom limite smie sľúbiť „ťukni a pokračuje sa", len keď po otvorení appky naozaj
        // pokračuje automatický beh (zapnuté „Automatické spracovanie") a ten vie dobehnúť všetko prerušené
        // (autoCovered = úlohy automatického behu; napr. „Prepracovať tváre" medzi nimi nie je).
        fun limitNoticeResumes(
            autoIndex: Boolean,
            interrupted: Collection<String>,
            autoCovered: Collection<String>,
        ): Boolean = autoIndex && autoCovered.containsAll(interrupted)

        // Je hlásenie úlohy chybou na Domove? Nie po prerušení systémom (halted), po zastavení pravidlami
        // spracovania (policyStopped) ani v behu, ktorý používateľ zastavil (stoppedByUser: Zastaviť).
        fun isError(halted: Boolean, policyStopped: Boolean, stoppedByUser: Boolean): Boolean =
            !(halted || policyStopped || stoppedByUser)

        // Smie sa úloha spustiť? Ručná vždy (výslovná voľba používateľa); automatická len pri zapnutom
        // „Automatickom spracovaní" a pri nedostatku pamäte nie ťažká.
        fun autoTaskAllowed(auto: Boolean, autoIndex: Boolean, memoryLow: Boolean, heavy: Boolean): Boolean =
            !auto || (autoIndex && !(memoryLow && heavy))

        // Smie sa úloha spustiť teraz? Nie, keď jej indexer beží (running), ani keď jej predošlý beh v službe
        // ešte dobieha zastavenie (stillFinishing: stop() indexera vynuluje isRunning hneď, ale done príde až
        // po dokončení fotky). Nový beh by inak bežal popri starom a starý done by ho vyradil zo sledovania
        // (Zastaviť ani vypnutie „Automatického spracovania" by ho potom nezastavili). Preskočená úloha
        // dobehne pri ďalšom spustení.
        fun canStart(running: Boolean, stillFinishing: Boolean): Boolean = !running && !stillFinishing

        // Dobehne automatický beh úlohu tohto druhu v danom profile? Ľahký profil automaticky spúšťa len tváre
        // a polohu (a prepočty tvárí); OCR, QR, duplikáty a CLIP preskočí, aj keď ich používateľ spustil ručne.
        fun autoCovers(profile: Profile, kind: Indexer): Boolean =
            decide(profile, false, charging = true, UNKNOWN, UNKNOWN, kind, Trigger.AUTO) != Decision.SKIP_PROFILE

        // Čo sľúbi oznámenie o dennom limite: RESUMES = ťukni a pokračuje sa (automatický beh to dobehne hneď,
        // aj na batérii), AT_CHARGING = pokračuje sa, keď appku otvoríš pri nabíjaní (na batérii automatický
        // beh prácu len odloží), MANUAL = spracovanie treba spustiť znova v Nastaveniach.
        enum class LimitResume { RESUMES, AT_CHARGING, MANUAL }

        // Dobehne automatický beh úlohu tohto druhu hneď aj na batérii? Neznáma dávka sa berie ako veľká, teda
        // nie (Ľahký profil, prepočty tvárí FACE_V2 a FACE_META, voľba „Nové fotky hneď…" čakajú na nabíjanie).
        fun resumesOnBattery(profile: Profile, newOnlyFirst: Boolean, kind: Indexer): Boolean =
            decide(profile, newOnlyFirst, charging = false, UNKNOWN, UNKNOWN, kind, Trigger.AUTO) == Decision.RUN

        // resumes = limitNoticeResumes(…). Prázdny zoznam prerušených (limit prišiel medzi dvoma úlohami reťaze
        // alebo skôr, než sa úlohy vybrali) sa posudzuje ako bežná úloha automatického behu (tváre).
        fun limitResume(
            resumes: Boolean,
            profile: Profile,
            newOnlyFirst: Boolean,
            interruptedKinds: Collection<Indexer>,
        ): LimitResume {
            val kinds = interruptedKinds.ifEmpty { listOf(Indexer.FACES) }
            return when {
                !resumes -> LimitResume.MANUAL
                kinds.all { resumesOnBattery(profile, newOnlyFirst, it) } -> LimitResume.RESUMES
                else -> LimitResume.AT_CHARGING
            }
        }

        // Smú pravidlá batérie (odpojená nabíjačka, slabá batéria) zastaviť úlohu? Len bežiacu, ktorej terajší
        // beh spustil automatický beh (ručné spustenie je výslovná voľba používateľa), a nie dvakrát.
        fun batteryRuleApplies(running: Boolean, autoRun: Boolean, alreadyStopped: Boolean): Boolean =
            running && autoRun && !alreadyStopped
    }
}
