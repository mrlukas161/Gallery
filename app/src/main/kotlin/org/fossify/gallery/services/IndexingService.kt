package org.fossify.gallery.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.app.PendingIntent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import org.fossify.gallery.R
import org.fossify.gallery.clip.ClipIndexer
import org.fossify.gallery.clip.ClipSearch
import org.fossify.gallery.faces.FaceIndexer
import org.fossify.gallery.faces.GeoIndexer
import org.fossify.gallery.faces.OcrIndexer
import org.fossify.gallery.faces.PhashIndexer
import org.fossify.gallery.faces.QrIndexer
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.AutoIndexSwitch
import org.fossify.gallery.helpers.ClipModelPolicy
import org.fossify.gallery.helpers.IndexOrder
import org.fossify.gallery.helpers.IndexPerf
import org.fossify.gallery.helpers.IndexProgress
import org.fossify.gallery.helpers.IndexWakeLock
import org.fossify.gallery.helpers.MemoryPressure
import org.fossify.gallery.helpers.PendingCounter
import org.fossify.gallery.helpers.ProcessingPolicy
import org.fossify.gallery.helpers.ServerActivity
import org.fossify.gallery.helpers.ServerYield
import org.fossify.gallery.helpers.TaskChain
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

// Foreground služba pre indexovanie. V režime Max/nabíjanie bežia ľahké funkcie PARALELNE (všetko naraz),
// v obmedzenom režime postupne. Ťažké úlohy (tváre, OCR, CLIP, prepracovanie a prepočet tvárí) však
// v každom režime idú za sebou v pevnom poradí (IndexOrder: tváre → CLIP → OCR) — najviac jedna naraz
// (HeavyGate; ručne spustená úloha sa zaradí za bežiacu, v notifikácii má „čaká…“).
// Na nabíjačke drží čiastočný wake lock (spracovanie aj so zhasnutou obrazovkou), na batérii nie.
// Notifikácia ukazuje priebeh KAŽDEJ bežiacej funkcie. Ref-counted:
// viac spustení (aj z rôznych tlačidiel) beží súčasne; služba skončí až keď dobehnú všetky.
class IndexingService : Service() {
    private val progressMap = ConcurrentHashMap<String, String>()
    private val active = AtomicInteger(0)

    // bežal v tejto službe auto-sken? (po dobehnutí sa zapíše čas pre autoScanIfStale)
    @Volatile
    private var autoRan = false

    // úlohy, ktoré táto služba práve spustila (pri časovom limite systému sa zastavia práve tie)
    private val launched: MutableSet<String> = ConcurrentHashMap.newKeySet()

    // štruktúrovaný priebeh úloh pre notifikáciu (počty, percentá, odhad času); kľúč = názov úlohy
    private val progressState = ConcurrentHashMap<String, IndexProgress>()
    private val progressPhase = ConcurrentHashMap<String, String>()

    // po finish() už neposielať notifikáciu priebehu — oneskorený callback indexera by inak
    // vyvesil „trvalú" notifikáciu, ktorú už nikto nezruší
    @Volatile
    private var stopped = false

    // spracovanie sa muselo ukončiť bez dokončenia (časový limit systému, Android 15+, alebo systém nepustil
    // službu do popredia) — ďalšie úlohy v poradí už nespúšťať; „zastavené" z indexerov nie je chyba
    @Volatile
    private var halted = false

    // číslo zastavenia: tlačidlo Zastaviť, limit Androidu aj zamietnuté popredie ho zvýšia. Každé spustenie
    // (launch) si pamätá číslo zo svojho začiatku — keď sa zmení, jeho reťaz ďalšie úlohy nespustí. Na rozdiel
    // od príznaku sa nenuluje novým spustením, takže zastavený beh sa nerozbehne znova.
    private val stopGen = AtomicInteger(0)

    // číslo zastavenia posledného spustenia, ktoré niečo rozbehlo — po Zastaviť sa wake lock už nezíska,
    // kým zastavované úlohy dobiehajú
    @Volatile
    private var latestGen = 0

    // telefón je na nabíjačke (prijímač stavu batérie) — rozhoduje o wake locku
    @Volatile
    private var charging = false

    private val wake by lazy { IndexWakeLock(this) }

    // F5: automaticky spustené úlohy pod dohľadom ProcessingPolicy (úloha -> veľkosť dávky pri štarte);
    // pri zmene batérie/nabíjania sa rozhodnutie zopakuje a úloha sa prípadne zastaví. Pravidlá batérie platia
    // len pre automaticky spustené behy: záznam po done ostáva (iné automatické spustenie môže mať úlohu ešte
    // v reťazi), ale ručne spustený beh tej istej úlohy nezastaví (onBatteryChanged: autoRunning, chain)
    private val watched = ConcurrentHashMap<String, Int>()

    // úlohy zastavené pravidlami spracovania (slabá batéria, odpojená nabíjačka) — nie sú to chyby
    private val policyStopped: MutableSet<String> = ConcurrentHashMap.newKeySet()

    // niečo z automatického spracovania počká na nabíjanie (autoScanIfStale to potom dobehne)
    @Volatile
    private var deferred = false

    @Volatile
    private var batteryReceiver: BroadcastReceiver? = null

    // automaticky spustené úlohy, ktoré práve bežia (pri kritickom nedostatku pamäte sa ťažké zastavia)
    private val autoRunning: MutableSet<String> = ConcurrentHashMap.newKeySet()

    // kritický nedostatok pamäte počas tejto služby — ďalšie automatické ťažké úlohy sa odložia
    @Volatile
    private var memoryLow = false

    private val memoryListener: () -> Unit = { onMemoryCritical() }

    private val autoOffListener: () -> Unit = { onAutoDisabled() }

    // server-rychlost: úloha ustupuje LAN serveru pre PC (ServerYield) — v notifikácii „čaká – PC práve sťahuje“
    private val pcListener = object : ServerYield.Listener {
        override fun onPause(task: String) {
            if (stopped || task !in launched) return
            progressState.getOrPut(task) { IndexProgress(taskName(task)) }.markWaitingForPc(true)
            prog(task, describe(task))
        }

        override fun onResume(task: String) {
            val p = progressState[task] ?: return
            p.markWaitingForPc(false)
            if (!stopped && task in launched) prog(task, describe(task))
        }
    }

    override fun onCreate() {
        super.onCreate()
        MemoryPressure.addCriticalListener(memoryListener)
        AutoIndexSwitch.addOffListener(autoOffListener)
        ServerYield.SHARED.addListener(pcListener)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // chybu z minulého behu NEMAZAŤ pri každom štarte (auto-štart pri otvorení appky by ju
        // zmazal skôr, než ju používateľ stihne vidieť) — maže sa až pri štarte rovnakého typu
        // úlohy v runOne(); tu sa len obnoví prípadná chyba uložená pred reštartom appky
        lastErrorPersisted(this)
        stopped = false
        halted = false
        ensureChannel()
        val denied = startForegroundCompat(buildInitial())
        if (denied != null) {
            onForegroundDenied(denied)
            return START_NOT_STICKY
        }
        if (intent?.getStringExtra(EXTRA_TASK) == TASK_STOP) {
            // tlačidlo Zastaviť v notifikácii: zastav všetko, čo beží; nič nové sa nespustí — ani ďalšie
            // úlohy reťaze (CLIP, OCR po zastavených tvárach)
            stopGen.incrementAndGet()
            wake.release()
            val running = launched.toList()
            running.forEach { stopTask(it) }
            if (running.isEmpty()) finish()
            return START_NOT_STICKY
        }
        // stav nabíjačky pre wake lock (prijímač ho potom priebežne aktualizuje)
        charging = IndexPerf.battery(this).charging
        registerBatteryWatch()
        when (val task = intent?.getStringExtra(EXTRA_TASK)) {
            null, TASK_AUTO -> {
                // výber funkcií (autoTasks) aj pravidlá spracovania (applyPolicy) bežia mimo hlavného
                // vlákna (Room, MediaStore)
                autoRan = true
                // Zastaviť ťuknuté skôr, než sa na pozadí rozhodne, čo pobeží, zruší aj toto spustenie
                val run = Launch(auto = true, allowMetered = false, gen = stopGen.get())
                // rezervácia HNEĎ (synchrónne): kým sa na pozadí rozhodne, čo pobeží, počítadlo nesmie
                // klesnúť na 0 — iné spustenie by medzitým zavolalo finish() a indexovanie by bežalo
                // bez foreground ochrany; rezerváciu uvoľní finally až po launch()
                active.incrementAndGet()
                org.fossify.commons.helpers.ensureBackgroundThread {
                    try {
                        val tasks = applyPolicy(autoTasks(), ProcessingPolicy.Trigger.AUTO)
                        // beh prerušený limitom systému týmto pokračuje (ak ho server pre PC neodložil)
                        if (autoRan) IndexLimitNotice.clear(this)
                        launch(tasks, sequential = !IndexPerf.parallel(this), run)
                    } finally {
                        taskFinished()
                    }
                }
            }

            TASK_ALL -> {
                // jedným ťukom rozbehni VŠETKO naraz (podľa perf režimu paralelne/postupne);
                // ľahký profil z toho nechá len tváre a polohu
                val allowMetered = intent?.getBooleanExtra(EXTRA_ALLOW_METERED, false) == true
                val withoutObjects = intent?.getBooleanExtra(EXTRA_WITHOUT_OBJECTS, false) == true
                val tasks = applyPolicy(allTasks(allowMetered, withoutObjects), ProcessingPolicy.Trigger.MANUAL)
                IndexLimitNotice.clear(this)
                launch(tasks, sequential = !IndexPerf.parallel(this), Launch(false, allowMetered, stopGen.get()))
            }

            // jedna konkrétna funkcia spustená ručne z Nastavení beží vždy (výslovná voľba používateľa; sťahovanie
            // modelu na mobilných dátach Nastavenia potvrdia vopred)
            else -> launch(listOf(task), sequential = false, Launch(false, allowMetered = true, gen = stopGen.get()))
        }
        return START_NOT_STICKY
    }

    // Nové fotky sa automaticky zaradia do VŠETKÉHO, čo už používaš: tváre/poloha/QR vždy,
    // a navyše tie funkcie, ktoré už majú svoj index (OCR, duplikáty, CLIP) — aby nové
    // fotky nezaostávali za zvyškom knižnice. Volá sa mimo hlavného vlákna (Room).
    private fun autoTasks(): List<String> {
        val list = arrayListOf(TASK_FACES, TASK_GEO, TASK_QR)
        // jednorazový prepočet odtlačkov tvárí na v2 (len pri nabíjaní, ProcessingPolicy) — pred tvárami
        if (org.fossify.gallery.faces.FaceEmbedVersion.isPending(this)) list.add(0, TASK_FACE_V2)
        // E1: dopĺňanie údajov starých tvárí (kvalita, priestor rámčeka, dátum) — len pri nabíjaní, po tvárach
        if (org.fossify.gallery.faces.FaceMetaBackfill.isPending(this)) {
            list.add(list.indexOf(TASK_FACES) + 1, TASK_FACE_META)
        }
        if (autoOcrEnabled() || hasData { org.fossify.gallery.faces.OcrDatabase.getInstance(this).OcrDao().count() }) {
            list.add(TASK_OCR)
        }
        if (hasData { org.fossify.gallery.faces.PhashDatabase.getInstance(this).PhashDao().count() }) {
            list.add(TASK_PHASH)
        }
        // hľadanie predmetov: aj keď model chýba (0.67.4 ho omylom zmazala pri vysypaní Koša) — na Wi-Fi
        // sa stiahne znova a pokračuje sa, na mobilných dátach nie (ClipModelPolicy.autoClip)
        val clipInUse = clipMlEnabled() ||
            hasData { org.fossify.gallery.clip.ClipDatabase.getInstance(this).ClipDao().count() }
        val clipModel = org.fossify.gallery.clip.ClipModels.bothPresent(this)
        val metered = !clipModel && org.fossify.gallery.clip.ClipModels.isMeteredNetwork(this)
        if (ClipModelPolicy.autoClip(clipInUse, clipModel, metered)) list.add(TASK_CLIP)
        // zapnuté hľadanie po slovensky, ale jeho model chýba (tiež Kôš v 0.67.4) — na Wi-Fi sa stiahne znova
        val mlPresent = org.fossify.gallery.clip.ClipMlModels.present(this)
        val mlMetered = !mlPresent && org.fossify.gallery.clip.ClipModels.isMeteredNetwork(this)
        if (ClipModelPolicy.autoRestoreMl(clipMlEnabled(), mlPresent, mlMetered)) list.add(TASK_CLIP_ML)
        return list
    }

    private fun allTasks(allowMetered: Boolean, withoutObjects: Boolean): List<String> {
        val list = arrayListOf(TASK_FACES, TASK_GEO, TASK_QR, TASK_OCR, TASK_PHASH)
        // CLIP vždy — ak model chýba, stiahne sa (inak „hľadanie predmetov" nikdy nefunguje
        // a používateľ nevie prečo). Na mobilných dátach sa ale model (~150 MB) bez
        // výslovného potvrdenia NESŤAHUJE — namiesto tichého míňania dát sa zapíše
        // viditeľná chyba; Nastavenia posielajú potvrdenie cez EXTRA_ALLOW_METERED. Ľahký profil
        // a vedomá voľba „Spustiť bez hľadania predmetov" (EXTRA_WITHOUT_OBJECTS) ho vynechajú bez chyby.
        val modelPresent = org.fossify.gallery.clip.ClipModels.bothPresent(this)
        val metered = !modelPresent && org.fossify.gallery.clip.ClipModels.isMeteredNetwork(this)
        val light = currentProfile() == ProcessingPolicy.Profile.LIGHT
        when (ClipModelPolicy.manualClip(light, withoutObjects, modelPresent, metered, allowMetered)) {
            ClipModelPolicy.ManualClip.RUN -> list.add(TASK_CLIP)
            ClipModelPolicy.ManualClip.SKIP_QUIETLY -> Unit
            ClipModelPolicy.ManualClip.SKIP_WITH_REASON -> fail(TASK_CLIP, getString(R.string.a3_clip_metered_skipped))
        }
        return list
    }

    // --- pravidlá spracovania (F5: profil, „Nové fotky hneď, zvyšok pri nabíjaní“, batéria) ---

    private fun currentProfile(): ProcessingPolicy.Profile = ProcessingPolicy.profileOf(config.processingProfile)

    // Vráti úlohy, ktoré smú bežať teraz. Automatické úlohy pri ľahkom profile alebo zapnutej voľbe
    // „Nové fotky hneď…“ sa počas behu sledujú (batéria, nabíjanie).
    // Pri AUTO volať mimo hlavného vlákna (PendingCounter číta MediaStore a Room).
    private fun applyPolicy(tasks: List<String>, trigger: ProcessingPolicy.Trigger): List<String> {
        // server-rychlost: PC práve sťahuje cez LAN server — automatické spracovanie počká (čas auto-skenu
        // sa nezapíše, takže ho autoScanIfStale spustí pri ďalšom otvorení appky); ručné beží vždy
        if (!ServerActivity.autoStartAllowed(trigger == ProcessingPolicy.Trigger.MANUAL)) {
            autoRan = false
            return emptyList()
        }
        val profile = currentProfile()
        val newFirst = config.processNewPhotosFirst
        val battery = IndexPerf.battery(this)
        val pending = if (ProcessingPolicy.needsBatchSize(profile, newFirst, battery.charging, trigger)) {
            PendingCounter.count(this, tasks)
        } else {
            emptyMap()
        }
        val run = ArrayList<String>()
        for (task in tasks) {
            // už bežiacu alebo ešte dobiehajúcu úlohu preskočí launch(); nesledovať ju (mohla ju spustiť
            // ručne iná cesta)
            if (!canStart(task)) continue
            val batch = pending[task] ?: ProcessingPolicy.UNKNOWN
            val decision = ProcessingPolicy.decide(
                profile, newFirst, battery.charging, battery.percent, batch, kindOf(task), trigger,
            )
            when (decision) {
                ProcessingPolicy.Decision.RUN -> {
                    run.add(task)
                    val watch = trigger == ProcessingPolicy.Trigger.AUTO &&
                        ProcessingPolicy.needsWatching(profile, newFirst, kindOf(task))
                    if (watch) watched[task] = batch
                }

                ProcessingPolicy.Decision.SKIP_PROFILE -> Unit
                else -> deferred = true
            }
        }
        if (watched.isNotEmpty()) registerBatteryWatch()
        return run
    }

    // smie sledovaná úloha bežať aj teraz? (pred štartom ďalšej úlohy v postupnom poradí)
    private fun allowedNow(task: String): Boolean {
        val batch = watched[task] ?: return true
        val battery = IndexPerf.battery(this)
        val decision = ProcessingPolicy.decide(
            currentProfile(), config.processNewPhotosFirst, battery.charging, battery.percent, batch, kindOf(task),
        )
        val ok = decision == ProcessingPolicy.Decision.RUN
        if (!ok) deferred = true
        return ok
    }

    // Pravidlá batérie zastavia len úlohu, ktorej terajší beh spustil automatický beh (autoRunning); ručne
    // spustenú nie, ani keď po skoršom automatickom behe ostal jej záznam vo watched.
    private fun onBatteryChanged(battery: IndexPerf.Battery) {
        // odpojenie nabíjačky → wake lock sa hneď uvoľní
        charging = battery.charging
        updateWake()
        val profile = currentProfile()
        val newFirst = config.processNewPhotosFirst
        for ((task, batch) in watched) {
            val applies = ProcessingPolicy.Interruption.batteryRuleApplies(
                task in launched, task in autoRunning, task in policyStopped,
            )
            if (!applies) continue
            val decision = ProcessingPolicy.decide(
                profile, newFirst, battery.charging, battery.percent, batch, kindOf(task),
            )
            if (decision != ProcessingPolicy.Decision.RUN) {
                policyStopped.add(task)
                deferred = true
                stopTask(task)
            }
        }
    }

    @Synchronized
    private fun registerBatteryWatch() {
        if (batteryReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                onBatteryChanged(IndexPerf.batteryFrom(intent))
            }
        }
        try {
            ContextCompat.registerReceiver(
                this, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            batteryReceiver = receiver
        } catch (ignored: Throwable) {
        }
    }

    @Synchronized
    private fun unregisterBatteryWatch() {
        val receiver = batteryReceiver ?: return
        batteryReceiver = null
        try {
            unregisterReceiver(receiver)
        } catch (ignored: Throwable) {
        }
    }

    // App.onTrimMemory (RUNNING_CRITICAL / COMPLETE): automaticky spustené ťažké úlohy sa zastavia
    // a odložia — ProcessingPolicy ich pustí znova neskôr (okno pri nabíjaní, autoScanIfStale).
    // Ručne spustené úlohy bežia ďalej (výslovná voľba používateľa). Volá sa z vlákna na pozadí.
    private fun onMemoryCritical() {
        memoryLow = true
        for (task in autoRunning) {
            if (task !in HEAVY_TASKS || task in policyStopped) continue
            policyStopped.add(task)
            deferred = true
            stopTask(task)
        }
    }

    // Nastavenia: používateľ vypol „Automatické spracovanie" (AutoIndexSwitch). Automaticky spustené úlohy
    // (všetky, nielen ťažké) sa zastavia a ďalšie automatické úlohy reťaze runOne nespustí (auto_index).
    // Nie je to chyba ani odklad na nabíjanie (voľba používateľa) a čas auto-skenu sa nezapíše — beh sa
    // nedokončil. Ručne spustené úlohy bežia ďalej. Volá sa z hlavného vlákna.
    private fun onAutoDisabled() {
        autoRan = false
        for (task in autoRunning) {
            if (task in policyStopped) continue
            policyStopped.add(task)
            stopTask(task)
        }
    }

    override fun onDestroy() {
        MemoryPressure.removeCriticalListener(memoryListener)
        AutoIndexSwitch.removeOffListener(autoOffListener)
        ServerYield.SHARED.removeListener(pcListener)
        unregisterBatteryWatch()
        wake.release()
        super.onDestroy()
    }

    // --- orchestrácia (ref-counted, paralelne alebo postupne) ---

    // jedno spustenie služby: auto = automatický beh, allowMetered = smie sa sťahovať model na mobilných dátach,
    // gen = číslo zastavenia pri spustení (stopGen)
    private class Launch(val auto: Boolean, val allowMetered: Boolean, val gen: Int)

    private fun isStopped(run: Launch): Boolean = halted || run.gen != stopGen.get()

    private fun launch(tasks: List<String>, sequential: Boolean, run: Launch) {
        val toRun = if (isStopped(run)) emptyList() else tasks.filter { canStart(it) }
        if (toRun.isEmpty()) {
            maybeFinish()
            return
        }
        active.addAndGet(toRun.size)
        latestGen = run.gen
        if (sequential) {
            chain(run).run(IndexOrder.sequential(toRun))
        } else {
            // ľahké naraz, ťažké jedna po druhej v pevnom poradí (tváre → CLIP → OCR)
            IndexOrder.light(toRun).forEach { t -> runOne(t, run) { taskFinished() } }
            chain(run).run(IndexOrder.heavyChain(toRun))
        }
    }

    // po zastavení sa ďalšie úlohy reťaze nespustia, len odpočítajú; úlohu, ktorú pravidlá spracovania
    // teraz nepustia (batéria / nabíjanie), preskočí — dobehne neskôr. Pravidlá batérie platia len pre
    // automatické spustenie; pri ručnom sa allowedNow ani nevolá (číta batériu a nastavuje deferred).
    private fun chain(run: Launch) = TaskChain(
        stopped = { isStopped(run) },
        allowed = { task -> !run.auto || allowedNow(task) },
        start = { task, done -> runOne(task, run, done) },
        release = ::taskFinished,
    )

    private fun taskFinished() {
        active.decrementAndGet()
        maybeFinish()
    }

    private fun maybeFinish() {
        if (active.get() <= 0) finish()
    }

    // bežiaca úloha alebo úloha, ktorej predošlý beh ešte dobieha zastavenie (je v launched), sa nespustí znova
    private fun canStart(task: String): Boolean =
        ProcessingPolicy.Interruption.canStart(isTaskRunning(task), task in launched)

    private fun runOne(task: String, run: Launch, finished: () -> Unit) {
        // ťažká úloha reťaze sa spúšťa až po predošlej — medzitým ju mohlo spustiť iné spustenie služby
        if (!canStart(task)) {
            finished()
            return
        }
        val auto = run.auto
        // najprv zapísať, potom skontrolovať príznak: onMemoryCritical príznak (onAutoDisabled predvoľbu
        // auto_index) nastaví pred prechodom autoRunning, takže úlohu buď zastaví, alebo ju táto kontrola
        // vôbec nespustí
        if (auto) autoRunning.add(task)
        // vypnuté „Automatické spracovanie" → ďalšie automatické úlohy sa nespúšťajú (voľba používateľa,
        // nič sa neodkladá); po kritickom nedostatku pamäte ťažké nie — dobehnú neskôr
        val autoIndex = auto && autoIndexOn()
        if (!ProcessingPolicy.Interruption.autoTaskAllowed(auto, autoIndex, memoryLow, task in HEAVY_TASKS)) {
            autoRunning.remove(task)
            if (autoIndex) deferred = true
            finished()
            return
        }
        // chyba z minula sa maže až keď sa ROVNAKÝ typ úlohy reálne spúšťa znova — ak zlyhá
        // opäť, fail() ju nastaví nanovo; iné úlohy ju nechávajú viditeľnú
        if (task == lastErrorTask) clearLastError()
        launched.add(task)
        progressState[task] = IndexProgress(taskName(task))
        updateWake()
        refreshNotification()
        val done = {
            launched.remove(task)
            if (auto) autoRunning.remove(task)
            // zastavenie pravidlami platilo pre tento beh úlohy (fail sa volá pred done); úlohu spustenú
            // znova v tej istej službe (vypnúť → zapnúť → vypnúť) treba vedieť zastaviť znova
            policyStopped.remove(task)
            updateWake()
            finished()
        }
        dispatch(task, run, done)
    }

    private fun dispatch(task: String, run: Launch, done: () -> Unit) {
        when (task) {
            TASK_FACES -> runFaces(done)
            TASK_GEO -> runGeo(done)
            TASK_QR -> runQr(done)
            TASK_OCR -> runOcr(done)
            TASK_PHASH -> runPhash(done)
            TASK_CLIP -> runClip(run, done)
            TASK_CLIP_ML -> runClipMl(run, done)
            TASK_REEMBED -> runReembed(done)
            TASK_FACE_V2 -> runFaceV2(done)
            TASK_FACE_META -> runFaceMeta(done)
            else -> done()
        }
    }

    // --- jednotlivé indexery (bežia na vlastnom vlákne, hlásia progres kľúčom) ---

    private fun runFaces(next: () -> Unit) {
        if (FaceIndexer.isRunning) {
            next(); return
        }
        // E3: malé tváre v dlaždiciach len pri nabíjaní alebo v Plnom profile
        val multiScale = ProcessingPolicy.multiScale(currentProfile(), IndexPerf.battery(this).charging)
        FaceIndexer.index(
            applicationContext, notify = false, multiScale = multiScale,
            onWaiting = { waiting("faces", R.string.lk_task_faces) },
            onProgress = { d, t -> progN("faces", d, t) },
            onDone = { _, _ -> clearProg("faces"); next() },
            onError = { fail("faces", it); next() },
        )
    }

    private fun runGeo(next: () -> Unit) {
        if (GeoIndexer.isRunning) {
            next(); return
        }
        GeoIndexer.index(
            applicationContext,
            onProgress = { d, t -> progN("geo", d, t) },
            onDone = { _, _ -> clearProg("geo"); next() },
            onError = { fail("geo", it); next() },
        )
    }

    private fun runQr(next: () -> Unit) {
        if (QrIndexer.isRunning) {
            next(); return
        }
        QrIndexer.index(
            applicationContext, notify = false,
            onProgress = { d, t -> progN("qr", d, t) },
            onDone = { _, _ -> clearProg("qr"); next() },
            onError = { fail("qr", it); next() },
        )
    }

    private fun runOcr(next: () -> Unit) {
        if (OcrIndexer.isRunning) {
            next(); return
        }
        OcrIndexer.index(
            applicationContext, notify = false,
            onWaiting = { waiting("ocr", R.string.lk_task_ocr) },
            onProgress = { d, t -> progN("ocr", d, t) },
            onDone = { _, _ -> clearProg("ocr"); next() },
            onError = { fail("ocr", it); next() },
        )
    }

    private fun runPhash(next: () -> Unit) {
        if (PhashIndexer.isRunning) {
            next(); return
        }
        PhashIndexer.index(
            applicationContext, notify = false,
            onProgress = { d, t -> progN("phash", d, t) },
            onDone = { _ -> clearProg("phash"); next() },
            onError = { fail("phash", it); next() },
        )
    }

    private fun runClip(run: Launch, next: () -> Unit) {
        if (ClipIndexer.isRunning) {
            next(); return
        }
        // sieť sa overí znova tesne pred sťahovaním: od výberu úloh mohli prejsť hodiny (tváre idú prvé)
        // a telefón medzitým mohol prejsť z Wi-Fi na mobilné dáta
        if (!modelDownloadOk(org.fossify.gallery.clip.ClipModels.bothPresent(this), run)) {
            skipMetered(TASK_CLIP, run)
            next(); return
        }
        ClipIndexer.index(
            applicationContext, notify = false,
            onWaiting = { waiting("clip", R.string.lk_task_clip) },
            onProgress = { phase, d, t -> progN("clip", d, t, phase) },
            onDone = { _ -> ClipSearch.invalidate(); clearProg("clip"); next() },
            onError = { fail("clip", it, run); next() },
        )
    }

    private fun runClipMl(run: Launch, next: () -> Unit) {
        if (org.fossify.gallery.clip.ClipMlModels.isRunning) {
            next(); return
        }
        if (!modelDownloadOk(org.fossify.gallery.clip.ClipMlModels.present(this), run)) {
            skipMetered(TASK_CLIP_ML, run)
            next(); return
        }
        org.fossify.gallery.clip.ClipMlModels.download(
            applicationContext,
            onProgress = { phase, d, t -> progN("clipml", d, t, phase) },
            onDone = { org.fossify.gallery.clip.ClipSearch.releaseMl(); clearProg("clipml"); next() },
            onError = { fail("clipml", it, run); next() },
        )
    }

    // „Prepracovať tváre" — nahrádza staré prepočítanie odtlačkov: navyše opraví otočenie (EXIF)
    // a doplní predtým nenájdené (vzdialené) tváre, pričom menovky ostávajú zachované
    private fun runReembed(next: () -> Unit) {
        if (org.fossify.gallery.faces.RefreshFaces.isRunning) {
            next(); return
        }
        org.fossify.gallery.faces.RefreshFaces.run(
            applicationContext,
            onWaiting = { waiting("reembed", R.string.lk_task_reembed) },
            onProgress = { d, t -> progN("reembed", d, t) },
            onDone = { _, _ -> clearProg("reembed"); next() },
            onError = { fail("reembed", it); next() },
        )
    }

    // Jednorazový prepočet odtlačkov tvárí na v2 (FaceReembedV2): priebeh v notifikácii služby
    // a v Nastaveniach; prerušený (nabíjačka, časový limit) pokračuje pri ďalšom nabíjaní
    private fun runFaceV2(next: () -> Unit) {
        if (org.fossify.gallery.faces.FaceReembedV2.isRunning) {
            next(); return
        }
        org.fossify.gallery.faces.FaceReembedV2.run(
            applicationContext,
            onWaiting = { waiting("facev2", R.string.lk_task_face_v2) },
            onProgress = { d, t -> progN("facev2", d, t) },
            onDone = { switched ->
                clearProg("facev2")
                // nedokončené (prerušenie, nepripojená karta) → počká na ďalšie nabíjanie
                if (!switched) deferred = true
                next()
            },
            onError = { fail("facev2", it); next() },
        )
    }

    // E1: dopĺňanie údajov starých tvárí (FaceMetaBackfill) — nedokončené počká na ďalšie nabíjanie
    private fun runFaceMeta(next: () -> Unit) {
        if (org.fossify.gallery.faces.FaceMetaBackfill.isRunning) {
            next(); return
        }
        org.fossify.gallery.faces.FaceMetaBackfill.run(
            applicationContext,
            onWaiting = { waiting("facemeta", R.string.te_task_face_meta) },
            onProgress = { d, t -> progN("facemeta", d, t) },
            onDone = { finished ->
                clearProg("facemeta")
                if (!finished) deferred = true
                next()
            },
            onError = { fail("facemeta", it); next() },
        )
    }

    // smie sa teraz sťahovať chýbajúci model? (ClipModelPolicy.modelDownloadOk)
    private fun modelDownloadOk(present: Boolean, run: Launch): Boolean =
        present || ClipModelPolicy.modelDownloadOk(
            modelPresent = false,
            metered = org.fossify.gallery.clip.ClipModels.isMeteredNetwork(this),
            allowMetered = run.allowMetered,
        )

    // model sa na mobilných dátach nestiahol: automatický beh to pokojne odloží (dobehne pri ďalšom behu
    // na Wi-Fi), ručný „Spracovať všetko" ukáže dôvod ako pri výbere úloh (allTasks)
    private fun skipMetered(task: String, run: Launch) {
        if (run.auto) {
            deferred = true
        } else {
            fail(task, getString(R.string.a3_clip_metered_skipped), run)
        }
    }

    // funkcia je „používaná", ak už má v indexe nejaké záznamy
    private inline fun hasData(block: () -> Int): Boolean = try {
        block() > 0
    } catch (e: Throwable) {
        false
    }

    private fun autoOcrEnabled(): Boolean =
        getSharedPreferences("galeria_faces", Context.MODE_PRIVATE).getBoolean("auto_ocr", false)

    // „Automatické spracovanie" v Nastaveniach (vypnuté = spracovanie len ručne)
    private fun autoIndexOn(): Boolean = try {
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_AUTO_INDEX, true)
    } catch (ignored: RuntimeException) {
        true
    }

    // zapnuté hľadanie po slovensky = hľadanie predmetov sa používa (aj keď index ešte nemá záznamy)
    private fun clipMlEnabled(): Boolean =
        getSharedPreferences("galeria_faces", Context.MODE_PRIVATE).getBoolean("clip_ml", false)

    // čiastočný wake lock len kým sa naozaj spracúva a telefón sa nabíja (ProcessingPolicy.keepAwake);
    // zmena sa ukáže v notifikácii
    private fun updateWake() {
        val processing = !stopped && !halted && latestGen == stopGen.get() && launched.isNotEmpty()
        if (wake.update(processing, charging)) refreshNotification()
    }

    // --- notifikácia s per-task priebehom ---

    // run = spustenie, ktoré chybu hlási (ak je v dosahu): po Zastaviť má staré číslo zastavenia
    private fun fail(key: String, msg: String, run: Launch? = null) {
        // po prerušení systémom ostáva viditeľný dôvod prerušenia, nie následné „zastavené" z indexerov;
        // zastavenie pravidlami spracovania (batéria, nabíjanie, vypnuté automatické spracovanie) ani
        // tlačidlom Zastaviť (aj počas sťahovania modelu) tiež nie je chyba
        val stoppedByUser = run != null && run.gen != stopGen.get()
        if (!ProcessingPolicy.Interruption.isError(halted, key in policyStopped, stoppedByUser)) {
            clearProg(key)
            return
        }
        lastError ="$key: ${msg.take(160)}"
        lastErrorTask = key
        // chyba prežije aj reštart appky (Nastavenia/Domov ju vedia zobraziť aj neskôr)
        try {
            getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_LAST_ERROR, lastError)
                .putString(KEY_LAST_ERROR_TASK, key)
                .apply()
        } catch (ignored: Throwable) {
        }
        clearProg(key)
    }

    private fun clearLastError() {
        lastError = null
        lastErrorTask = null
        try {
            getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .remove(KEY_LAST_ERROR)
                .remove(KEY_LAST_ERROR_TASK)
                .apply()
        } catch (ignored: Throwable) {
        }
    }

    // ťažká úloha čaká na miesto (HeavyGate) — v notifikácii aj v Nastaveniach je vidno, že nestojí
    private fun waiting(key: String, nameRes: Int) {
        progressState.getOrPut(key) { IndexProgress(getString(nameRes)) }.markWaiting()
        prog(key, getString(R.string.lk_prog_waiting, getString(nameRes)))
    }

    // priebeh s počtami (notifikácia ukáže percentá, pruh a odhad času); phase = napr. fáza sťahovania CLIP
    private fun progN(key: String, done: Int, total: Int, phase: String? = null) {
        progressState.getOrPut(key) { IndexProgress(taskName(key)) }.update(done, total)
        if (phase != null) progressPhase[key] = phase else progressPhase.remove(key)
        // spracovanie postupuje → poistný čas wake locku sa posunie (len na nabíjačke)
        updateWake()
        prog(key, describe(key))
    }

    private fun taskName(key: String): String = getString(
        when (key) {
            TASK_FACES -> R.string.lk_task_faces
            TASK_GEO -> R.string.nt_task_geo
            TASK_QR -> R.string.nt_task_qr
            TASK_OCR -> R.string.lk_task_ocr
            TASK_PHASH -> R.string.nt_task_phash
            TASK_CLIP -> R.string.lk_task_clip
            TASK_CLIP_ML -> R.string.nt_task_clip_ml
            TASK_REEMBED -> R.string.lk_task_reembed
            TASK_FACE_V2 -> R.string.lk_task_face_v2
            TASK_FACE_META -> R.string.te_task_face_meta
            else -> R.string.indexing_running
        },
    )

    // „Tváre: 120 z 3 400 (3 %) · zostáva ~25 min“ / „Tváre: pripravujem…“ / „Tváre: čaká…“
    private fun describe(key: String): String {
        val p = progressState[key] ?: return progressMap[key] ?: ""
        val name = progressPhase[key]?.let { "${p.name} – $it" } ?: p.name
        return when {
            p.waitingForPc -> getString(R.string.srv_prog_waiting_pc, name)
            p.waiting -> getString(R.string.lk_prog_waiting, name)
            !p.started -> getString(R.string.nt_preparing, name)
            else -> {
                val eta = p.remainingMs()?.let {
                    IndexProgress.formatEta(
                        it,
                        getString(R.string.nt_eta_less_minute),
                        { m -> getString(R.string.nt_eta_minutes, m) },
                        { h, m -> getString(R.string.nt_eta_hours, h, m) },
                    )
                }
                val base = getString(R.string.nt_progress, name, p.done, p.total, p.percent)
                if (eta == null) base else getString(R.string.nt_with_eta, base, eta)
            }
        }
    }

    private fun prog(key: String, text: String) {
        liveProgress = (progressMap + (key to text)).values.joinToString(" · ")
        progressMap[key] = text
        refreshNotification()
    }

    private fun clearProg(key: String) {
        liveProgress = (progressMap - key).values.joinToString(" · ")
        progressMap.remove(key)
        progressState.remove(key)
        progressPhase.remove(key)
        refreshNotification()
    }

    private fun refreshNotification() {
        if (stopped) return
        try {
            getSystemService(NotificationManager::class.java)?.notify(NOTIF_ID, buildProgressNotification())
        } catch (ignored: Throwable) {
        }
    }

    // Notifikácia ukáže, ČO sa práve spracúva, koľko ostáva (pruh + percentá + odhad času), ďalšie
    // úlohy v rozbalenom texte; ťuk otvorí appku, tlačidlo Zastaviť spracovanie zastaví.
    private fun buildProgressNotification(): Notification {
        val keys = launched.toList().ifEmpty { progressState.keys.toList() }
        val lines = keys.map { describe(it).ifEmpty { taskName(it) } }
        val big = lines.joinToString("\n").ifEmpty { getString(R.string.indexing_running) }
        // hlavná úloha: tá, ktorá naozaj beží a má počty (nie čakajúca)
        val main = keys.mapNotNull { k -> progressState[k]?.takeIf { it.started && !it.waiting } }.firstOrNull()
        val title = if (keys.size > 1) {
            getString(R.string.nt_title_many, keys.size)
        } else {
            getString(R.string.nt_title)
        }
        val b = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(title)
            .setContentText(lines.firstOrNull() ?: getString(R.string.indexing_running))
            .setStyle(NotificationCompat.BigTextStyle().bigText(big))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent())
            .addAction(0, getString(R.string.nt_stop), stopIntent())
        if (wake.held) b.setSubText(getString(R.string.spr_notif_screen_off))
        if (main != null) b.setProgress(main.total, main.done, false) else b.setProgress(0, 0, true)
        return b.build()
    }

    private fun openAppIntent(): PendingIntent? {
        val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return null
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(this, 0, launch, flags)
    }

    private fun stopIntent(): PendingIntent = PendingIntent.getService(
        this,
        1,
        Intent(this, IndexingService::class.java).putExtra(EXTRA_TASK, TASK_STOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun buildInitial(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(getString(R.string.app_name_brand))
            .setContentText(getString(R.string.indexing_running))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent())
            .build()

    // Android 15+: služba typu dataSync smie bežať ~6 h (bdelého času) za 24 h. Po vyčerpaní systém zavolá
    // onTimeout a službu treba do pár sekúnd zastaviť, inak appku ukončí s chybou. Zastav bežiace
    // spracovanie a NEzapisuj čas auto-skenu. Nie je to chyba: zapíše sa príznak „pozastavené limitom"
    // (pri ďalšom otvorení appky — to limit vynuluje — sa pokračuje hneď, indexery sú resumovateľné)
    // a ukáže sa bežné oznámenie, ktoré ťuknutím otvorí appku.
    // Oznámenie má tri texty (ProcessingPolicy.Interruption.limitResume): „ťukni a pokračuje sa" len keď
    // automatický beh po otvorení appky prerušené naozaj dobehne hneď, aj na batérii; „pokračuje sa, keď appku
    // otvoríš pri nabíjaní", keď ho na batérii len odloží (Ľahký profil, prepočty tvárí FACE_V2 a FACE_META,
    // voľba „Nové fotky hneď…" — veľkosť zvyšnej dávky tu nepoznáme); inak „spusti znova v Nastaveniach"
    // (vypnuté „Automatické spracovanie", „Prepracovať tváre", v Ľahkom profile OCR, QR, duplikáty a CLIP —
    // limitNoticeResumes, autoCovers). autoTasks() sa tu nevolá — číta Room a onTimeout beží na hlavnom
    // vlákne. Profil a voľba sa čítajú z predvolieb (bez Room).
    override fun onTimeout(startId: Int, fgsType: Int) {
        halted = true
        stopGen.incrementAndGet()
        wake.release()
        val interrupted = launched.toList()
        val profile = currentProfile()
        val covered = AUTO_COVERED.filter { ProcessingPolicy.Interruption.autoCovers(profile, kindOf(it)) }
        val resumes = ProcessingPolicy.Interruption.limitNoticeResumes(autoIndexOn(), interrupted, covered)
        val newFirst = config.processNewPhotosFirst
        val kinds = interrupted.map { kindOf(it) }
        val resume = ProcessingPolicy.Interruption.limitResume(resumes, profile, newFirst, kinds)
        IndexLimitNotice.mark(this)
        IndexLimitNotice.show(this, CHANNEL_ID, openAppIntent(), resume)
        interrupted.forEach { stopTask(it) }
        autoRan = false
        finish()
    }

    // Systém nepustil službu do popredia (ForegroundServiceStartNotAllowedException pri vyčerpanom limite
    // alebo štarte z pozadia, SecurityException, IllegalStateException): bez ochrany služby sa nepracuje —
    // bežiace úlohy sa zastavia, spracovanie sa odloží (ako pri čakaní na nabíjanie) a služba sa ukončí.
    // Vyčerpaný denný limit (ForegroundServiceStartNotAllowedException, Android 12+) sa navyše zapíše ako
    // „pozastavené limitom" — pri ďalšom otvorení appky sa pokračuje hneď, nie až na nabíjačke.
    private fun onForegroundDenied(e: RuntimeException) {
        halted = true
        stopGen.incrementAndGet()
        deferred = true
        autoRan = false
        val limit = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            e is android.app.ForegroundServiceStartNotAllowedException
        if (limit) IndexLimitNotice.mark(this)
        launched.toList().forEach { stopTask(it) }
        finish()
    }

    private fun stopTask(task: String) {
        when (task) {
            TASK_FACES -> FaceIndexer.stop()
            TASK_GEO -> GeoIndexer.stop()
            TASK_QR -> QrIndexer.stop()
            TASK_OCR -> OcrIndexer.stop()
            TASK_PHASH -> PhashIndexer.stop()
            TASK_CLIP -> ClipIndexer.stop()
            TASK_CLIP_ML -> org.fossify.gallery.clip.ClipMlModels.stop()
            TASK_REEMBED -> org.fossify.gallery.faces.RefreshFaces.stop()
            TASK_FACE_V2 -> org.fossify.gallery.faces.FaceReembedV2.stop()
            TASK_FACE_META -> org.fossify.gallery.faces.FaceMetaBackfill.stop()
        }
    }

    private fun finish() {
        stopped = true
        wake.release()
        unregisterBatteryWatch()
        // auto-sken si po dobehnutí zapíše čas — autoScanIfStale ho potom 6 hodín nespúšťa znova;
        // čo počká na nabíjanie, si poznačí (autoScanIfStale to pri nabíjaní spustí aj skôr)
        if (autoRan || deferred) {
            val ran = autoRan
            val wait = deferred
            autoRan = false
            deferred = false
            try {
                val edit = getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                if (ran) edit.putLong(KEY_LAST_AUTO_SCAN, System.currentTimeMillis())
                edit.putBoolean(KEY_DEFERRED, wait).apply()
            } catch (ignored: Throwable) {
            }
            // odložené na nabíjanie → okno pri nabíjaní ho dobehne (FamilySyncJob)
            if (wait) {
                val app = applicationContext
                org.fossify.commons.helpers.ensureBackgroundThread {
                    try {
                        org.fossify.gallery.jobs.FamilySyncJob.refresh(app)
                    } catch (ignored: Throwable) {
                    }
                }
            }
        }
        watched.clear()
        policyStopped.clear()
        autoRunning.clear()
        memoryLow = false
        progressMap.clear()
        progressState.clear()
        progressPhase.clear()
        stopForegroundCompat()
        stopSelf()
    }

    // null = služba je v popredí; inak výnimka, pre ktorú ju systém nepustil — volajúci nesmie spúšťať
    // spracovanie
    private fun startForegroundCompat(n: Notification): RuntimeException? {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(NOTIF_ID, n)
            }
            return null
        } catch (ignored: RuntimeException) {
        }
        // záloha: typ služby podľa manifestu
        return try {
            startForeground(NOTIF_ID, n)
            null
        } catch (ignoredStart: RuntimeException) {
            // dôvod sa nezahadzuje: vyčerpaný denný limit sa spracuje inak (onForegroundDenied)
            ignoredStart
        }
    }

    private fun stopForegroundCompat() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        } catch (ignored: Throwable) {
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            // vždy (aj keď kanál existuje) — systém tak premenuje kanál vytvorený staršou verziou
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, getString(R.string.q1_channel_indexing), NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    companion object {
        // živý text priebehu pre Nastavenia (poll) + posledná chyba (inak boli chyby neviditeľné)
        @Volatile
        var liveProgress: String = ""

        @Volatile
        var lastError: String? = null

        // ktorá úloha chybu spôsobila — maže sa až pri jej ďalšom štarte
        @Volatile
        private var lastErrorTask: String? = null

        private const val PREFS = "galeria_faces"
        private const val KEY_LAST_ERROR = "index_last_error"
        private const val KEY_LAST_ERROR_TASK = "index_last_error_task"
        private const val KEY_LAST_AUTO_SCAN = "last_auto_scan"
        private const val KEY_DEFERRED = "auto_scan_deferred"
        private const val KEY_AUTO_INDEX = "auto_index"

        const val EXTRA_TASK = "task"
        const val EXTRA_ALLOW_METERED = "allow_metered"

        // „Spracovať všetko" s vedomou voľbou „Spustiť bez hľadania predmetov" (IndexStartFlow): TASK_CLIP sa v tomto
        // behu vynechá bez chyby; chýba = false (správanie ako predtým)
        const val EXTRA_WITHOUT_OBJECTS = "without_objects"
        const val TASK_AUTO = "auto"
        const val TASK_ALL = "all"
        const val TASK_FACES = "faces"
        const val TASK_GEO = "geo"
        const val TASK_OCR = "ocr"
        const val TASK_QR = "qr"
        const val TASK_PHASH = "phash"
        const val TASK_CLIP = "clip"
        const val TASK_CLIP_ML = "clipml"
        const val TASK_REEMBED = "reembed"
        const val TASK_FACE_V2 = "facev2"
        const val TASK_STOP = "stop"
        const val TASK_FACE_META = "facemeta"
        private const val CHANNEL_ID = "indexing_service"
        private const val NOTIF_ID = 49240

        @Volatile
        private var autoStarted = false

        // ťažké úlohy (veľké modely) — idú za sebou cez HeavyGate; pri nedostatku pamäte sa odložia
        private val HEAVY_TASKS = IndexOrder.HEAVY.toSet()

        // úlohy, ktoré vie dobehnúť automatický beh (TASK_AUTO, autoTasks) v Plnom profile: tváre, poloha a QR
        // vždy, prepočty tvárí, kým sú nedokončené, a OCR, duplikáty a CLIP, keď sa používajú (prerušené teda
        // áno); „Prepracovať tváre" (TASK_REEMBED) nie. Ľahký profil z nich dobehne len tie, ktoré pravidlá
        // spracovania nepreskočia (ProcessingPolicy.Interruption.autoCovers — onTimeout)
        private val AUTO_COVERED = setOf(
            TASK_FACES, TASK_GEO, TASK_QR, TASK_OCR, TASK_PHASH, TASK_CLIP, TASK_CLIP_ML, TASK_FACE_V2,
            TASK_FACE_META,
        )

        private fun kindOf(task: String): ProcessingPolicy.Indexer = when (task) {
            TASK_FACES -> ProcessingPolicy.Indexer.FACES
            TASK_GEO -> ProcessingPolicy.Indexer.GEO
            TASK_QR -> ProcessingPolicy.Indexer.QR
            TASK_OCR -> ProcessingPolicy.Indexer.OCR
            TASK_PHASH -> ProcessingPolicy.Indexer.PHASH
            TASK_CLIP -> ProcessingPolicy.Indexer.CLIP
            TASK_FACE_V2 -> ProcessingPolicy.Indexer.FACE_V2
            TASK_FACE_META -> ProcessingPolicy.Indexer.FACE_META
            else -> ProcessingPolicy.Indexer.OTHER
        }

        private fun isTaskRunning(task: String): Boolean = when (task) {
            TASK_FACES -> FaceIndexer.isRunning
            TASK_GEO -> GeoIndexer.isRunning
            TASK_QR -> QrIndexer.isRunning
            TASK_OCR -> OcrIndexer.isRunning
            TASK_PHASH -> PhashIndexer.isRunning
            TASK_CLIP -> ClipIndexer.isRunning
            TASK_CLIP_ML -> org.fossify.gallery.clip.ClipMlModels.isRunning
            TASK_REEMBED -> org.fossify.gallery.faces.RefreshFaces.isRunning
            TASK_FACE_V2 -> org.fossify.gallery.faces.FaceReembedV2.isRunning
            TASK_FACE_META -> org.fossify.gallery.faces.FaceMetaBackfill.isRunning
            else -> false
        }

        // server-rychlost: práve bežiace spracovanie knižnice (diagnostika /api/stats)
        fun runningTasks(): List<String> = listOf(
            TASK_FACES, TASK_GEO, TASK_QR, TASK_OCR, TASK_PHASH, TASK_CLIP, TASK_CLIP_ML, TASK_REEMBED,
            TASK_FACE_V2, TASK_FACE_META,
        ).filter { isTaskRunning(it) }

        fun startAutoOnce(context: Context) {
            if (autoStarted) return
            autoStarted = true
            start(context, TASK_AUTO)
        }

        // zapnutie „Automatického spracovania" v Nastaveniach: automatický beh hneď, aj keď už v tomto procese
        // raz bežal (po vypnutí sa zastavil a inak by stál až do ďalšieho auto-skenu); úlohy, ktoré ešte
        // dobiehajú zastavenie (sú v launched, hoci stop() indexera už vynuloval isRunning), služba preskočí
        // (canStart) — dobehnú pri ďalšom automatickom spustení
        fun startAutoNow(context: Context) {
            autoStarted = true
            start(context, TASK_AUTO)
        }

        // Auto-sken pri návrate do appky (MainActivity.onResume): spustí TASK_AUTO, keď od
        // posledného auto-skenu ubehlo viac ako 6 hodín — fotky odfotené počas dňa tak dostanú
        // tváre/OCR/CLIP aj bez zabitia a nového spustenia appky — alebo hneď, keď predošlý beh
        // prerušil denný limit Androidu. Rešpektuje vypnuté auto-indexovanie v Nastaveniach;
        // bežiace úlohy služba sama preskočí (ref-counted).
        fun autoScanIfStale(context: Context) {
            try {
                val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                if (!prefs.getBoolean("auto_index", true)) return
                val last = prefs.getLong(KEY_LAST_AUTO_SCAN, 0L)
                // F5: spracovanie odložené na nabíjanie sa spustí hneď, keď je telefón na nabíjačke
                val deferredNow = prefs.getBoolean(KEY_DEFERRED, false) && IndexPerf.battery(context).charging
                val due = ProcessingPolicy.autoScanDue(
                    System.currentTimeMillis() - last, deferredNow, IndexLimitNotice.isPaused(context),
                )
                if (!due) return
                start(context, TASK_AUTO)
            } catch (ignored: Throwable) {
            }
        }

        // spracovanie pozastavil denný limit Androidu a ešte nepokračovalo — Domov a Nastavenia to ukážu
        // ako pokojný stav, nie ako chybu
        fun pausedByLimit(context: Context): Boolean = IndexLimitNotice.isPaused(context)

        // posledná chyba indexovania vrátane tej z minulého behu appky (prefs) — číta ju
        // prehľad v Nastaveniach; zároveň ju obnoví do lastError pre ostatných čitateľov
        fun lastErrorPersisted(context: Context): String? {
            lastError?.let { return it }
            return try {
                val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                val stored = prefs.getString(KEY_LAST_ERROR, null)
                if (stored != null) {
                    lastError = stored
                    lastErrorTask = prefs.getString(KEY_LAST_ERROR_TASK, null)
                }
                stored
            } catch (e: Throwable) {
                null
            }
        }

        // false = službu sa nepodarilo spustiť (napr. z pozadia na Androide 12+)
        fun start(
            context: Context,
            task: String,
            allowMetered: Boolean = false,
            withoutObjects: Boolean = false,
        ): Boolean {
            return try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, IndexingService::class.java)
                        .putExtra(EXTRA_TASK, task)
                        .putExtra(EXTRA_ALLOW_METERED, allowMetered)
                        .putExtra(EXTRA_WITHOUT_OBJECTS, withoutObjects),
                )
                true
            } catch (ignored: Throwable) {
                false
            }
        }

        // F5: čaká niečo z automatického spracovania na nabíjanie? (okno pri nabíjaní, FamilySyncJob)
        fun deferredWorkPending(context: Context): Boolean = try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            prefs.getBoolean("auto_index", true) && prefs.getBoolean(KEY_DEFERRED, false)
        } catch (ignored: Throwable) {
            false
        }
    }
}
