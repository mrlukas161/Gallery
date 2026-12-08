package org.fossify.gallery.ui

import android.Manifest
import android.app.Activity
import android.app.AppOpsManager
import android.app.AppOpsManager.MODE_ALLOWED
import android.app.Application
import android.content.Context
import android.os.Looper
import android.os.Process
import com.squareup.picasso.Picasso
import org.fossify.commons.extensions.baseConfig
import org.fossify.gallery.BuildConfig
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.TemporaryToggles
import org.junit.Assert.fail
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowEnvironment
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.time.Duration
import java.util.Collections

// Poistka (dymové testy): spoločné prostredie pre Robolectric testy v tomto balíku.
// Pripraví appku tak, ako ju má bežný používateľ po prvom spustení (oprávnenia udelené, uvítanie
// videné), ale BEZ automatického spracovania, kontroly aktualizácií a bez siete.
object SmokeEnv {

    const val FACES_PREFS = "galeria_faces"

    // AppOpsManager.OPSTR_MANAGE_EXTERNAL_STORAGE je skryté API (nie je v android.jar)
    private const val OPSTR_MANAGE_EXTERNAL_STORAGE = "android:manage_external_storage"

    private val PERMISSIONS = listOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        Manifest.permission.ACCESS_MEDIA_LOCATION,
        Manifest.permission.POST_NOTIFICATIONS,
        Manifest.permission.WRITE_EXTERNAL_STORAGE,
    )

    private val backgroundErrors: MutableList<Pair<String, Throwable>> = Collections.synchronizedList(mutableListOf())
    private var originalProxySelector: ProxySelector? = null
    private var originalHandler: Thread.UncaughtExceptionHandler? = null

    // vlákna, ktoré bežali pred testom (JUnit, Robolectric, Gradle) – settle čaká len na tie, čo vznikli v teste
    private var threadsBefore: Set<Thread>? = null

    fun setUp(app: Application) {
        PERMISSIONS.forEach { shadowOf(app).grantPermissions(it) }
        // telefón má vždy aspoň jedno vonkajšie úložisko (/storage/emulated/0); Robolectric žiadne
        ShadowEnvironment.addExternalDir("emulated/0")
        // Robolectric nepozná balík pre vlastné uid appky – Environment.isExternalStorageManager by spadol
        shadowOf(app.packageManager).setPackagesForUid(Process.myUid(), app.packageName)
        // „Prístup ku všetkým súborom" (MANAGE_EXTERNAL_STORAGE) – Environment.isExternalStorageManager číta AppOps
        val appOps = app.getSystemService(AppOpsManager::class.java)
        shadowOf(appOps).setMode(OPSTR_MANAGE_EXTERNAL_STORAGE, Process.myUid(), app.packageName, MODE_ALLOWED)
        app.getSharedPreferences(FACES_PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("auto_index", false) // žiadne automatické spracovanie knižnice
            .putBoolean("intro_shown", true) // uvítanie už videné
            .commit()
        app.config.checkForAppUpdates = false
        app.config.wereFavoritesMigrated = true
        app.baseConfig.lastVersion = BuildConfig.VERSION_CODE // bez dialógu „Čo je nové"
        // dočasné prepínače žijú v pamäti procesu (statický stav prežíva medzi testami) – každý test ako nový proces
        TemporaryToggles.reset()
        blockNetwork()
        catchBackgroundCrashes()
    }

    /**
     * Po teste: počká na vlákna na pozadí a zlyhá, ak niektoré spadlo (aj po poslednom assertNoBackgroundCrash).
     * Vlákno, ktoré beží dlhšie ako [SETTLE_TIMEOUT_MS], si handler podrží až do ďalšieho testu – jeho neskorá
     * výnimka sa tak nestratí (ďalší setUp zlyhá s jej popisom).
     */
    fun tearDown() {
        try {
            dismissDialogs()
            assertNoBackgroundCrash("po skončení testu")
        } finally {
            restoreNetwork()
            if (busyThreads(includeDaemons = true).isEmpty()) releaseCrashHandler()
            threadsBefore = null
            // App.onCreate volá Picasso.setSingletonInstance – na telefóne raz za proces, v Robolectricu
            // pri každom teste (statický stav prežíva v tom istom sandboxe), preto sa singleton po teste uvoľní
            resetPicasso()
        }
    }

    fun idle() = shadowOf(Looper.getMainLooper()).idle()

    /**
     * Nechá dobehnúť prácu na pozadí tak, ako by dobehla na telefóne: opakovane vyprázdni hlavný looper
     * (posúva aj hodiny Robolectricu, takže prebehnú aj odložené správy a animácie) a čaká, kým neskončia
     * vlákna založené počas testu (ensureBackgroundThread = obyčajný Thread) a ich runOnUiThread.
     * Nečinné vlákna zásobníkov (Glide, Room, korutiny, Picasso, loopery) ani daemon vlákna (servery a ich
     * dobeh – na telefóne bežia ďalej) sa nečakajú; ich výnimku zachytí handler. Najviac [timeoutMs] reálneho času.
     * Vráti mená vlákien, ktoré do limitu neskončili (vypíše ich).
     */
    fun settle(minFakeMs: Long = SETTLE_MIN_FAKE_MS, timeoutMs: Long = SETTLE_TIMEOUT_MS): List<String> {
        val looper = shadowOf(Looper.getMainLooper())
        val deadline = System.nanoTime() + Duration.ofMillis(timeoutMs).toNanos()
        var fakeMs = 0L
        var quietRounds = 0
        while (true) {
            looper.idleFor(Duration.ofMillis(SETTLE_STEP_MS))
            fakeMs += SETTLE_STEP_MS
            val busy = busyThreads()
            quietRounds = if (busy.isEmpty() && looper.isIdle) quietRounds + 1 else 0
            if (quietRounds >= SETTLE_QUIET_ROUNDS && fakeMs >= minFakeMs) return emptyList()
            if (System.nanoTime() > deadline) {
                val names = busy.map { it.name }
                if (names.isNotEmpty()) {
                    println("DYM settle: vlákna bežia aj po $timeoutMs ms: ${describeThreads(busy)}")
                }
                return names
            }
            Thread.sleep(SETTLE_STEP_MS)
        }
    }

    /** Vlákna založené počas testu, ktoré ešte niečo robia (nie nečinné vlákna zásobníkov a looperov). */
    private fun busyThreads(includeDaemons: Boolean = false): List<Thread> {
        val before = threadsBefore ?: return emptyList()
        return Thread.getAllStackTraces()
            .filter { (thread, stack) ->
                thread !in before && thread.isAlive && (includeDaemons || !thread.isDaemon) && !isIdleWorker(stack)
            }
            .keys.toList()
    }

    private fun isIdleWorker(stack: Array<StackTraceElement>): Boolean =
        stack.take(IDLE_FRAMES).any { frame -> IDLE_MARKERS.any { it in "${frame.className}.${frame.methodName}" } }

    private fun describeThreads(threads: List<Thread>): String = threads.joinToString("; ") { thread ->
        val top = thread.stackTrace.take(TOP_FRAMES).joinToString(" < ")
        "${thread.name} [$top]"
    }

    /** Zatvorí všetky zobrazené dialógy a vráti ich triedy (na záznam, čo sa otvorilo). */
    fun dismissDialogs(): List<String> {
        val shown = ShadowDialog.getShownDialogs().filter { it.isShowing }
        shown.forEach { runCatching { it.dismiss() } }
        ShadowDialog.reset()
        if (shown.isNotEmpty()) idle()
        return shown.map { it.javaClass.simpleName }
    }

    /** Čo aktivita spustila (aktivity a služby) od posledného volania. */
    fun drainStarted(activity: Activity): List<String> {
        val out = mutableListOf<String>()
        val shadow = shadowOf(activity)
        generateSequence { shadow.nextStartedActivity }.forEach { out += "aktivita " + describe(it) }
        val app = shadowOf(activity.application)
        generateSequence { app.nextStartedActivity }.forEach { out += "aktivita " + describe(it) }
        generateSequence { app.nextStartedService }.forEach { out += "služba " + describe(it) }
        return out
    }

    private fun describe(intent: android.content.Intent): String =
        intent.component?.className?.substringAfterLast('.') ?: (intent.action ?: intent.toString())

    /**
     * Výnimky z vlákien na pozadí (ensureBackgroundThread…) – na telefóne by zhodili appku.
     * Najprv počká na vlákna založené v teste ([settle]), aby neskorá výnimka nevypadla z testu.
     */
    fun assertNoBackgroundCrash(where: String) {
        settle()
        checkCollectedErrors(where)
    }

    private fun checkCollectedErrors(where: String) {
        val all = synchronized(backgroundErrors) { backgroundErrors.toList().also { backgroundErrors.clear() } }
        val (artifacts, errors) = all.partition { (_, error) -> robolectricArtifact(error) != null }
        artifacts.forEach { (thread, error) ->
            println("DYM $where: ignorovaná výnimka na pozadí ($thread) – ${robolectricArtifact(error)}: $error")
        }
        if (errors.isNotEmpty()) {
            val first = errors.first().second
            fail("$where: výnimka na vlákne na pozadí (${errors.size}×): " +
                errors.joinToString("; ") { "${it.first}: ${it.second}" } + "\n" + first.stackTraceToString())
        }
    }

    // Výnimky, ktoré na telefóne nenastanú, lebo ich spôsobuje chýbajúca časť Androidu v Robolectricu.
    // Pridávaj len s presným dôvodom – nič iné sa ignorovať nesmie.
    private fun robolectricArtifact(error: Throwable): String? {
        val text = generateSequence(error) { it.cause }.joinToString(" | ") { it.toString() }
        return when {
            // orezávač (canhub cropper) zisťuje max. veľkosť textúry cez EGL10, ktoré Robolectric nemá
            "javax/microedition/khronos/egl" in text -> "Robolectric nemá EGL (OpenGL)"
            else -> null
        }
    }

    private fun catchBackgroundCrashes() {
        threadsBefore = Thread.getAllStackTraces().keys.toSet()
        if (Thread.getDefaultUncaughtExceptionHandler() !is CrashCatcher) {
            originalHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler(CrashCatcher)
        }
        // výnimka z vlákna, ktoré predošlý test nechal bežať dlhšie ako limit – nezahodiť potichu
        checkCollectedErrors("výnimka z vlákna predošlého testu (bežalo dlhšie ako $SETTLE_TIMEOUT_MS ms)")
    }

    private fun releaseCrashHandler() {
        if (Thread.getDefaultUncaughtExceptionHandler() is CrashCatcher) {
            Thread.setDefaultUncaughtExceptionHandler(originalHandler)
        }
    }

    private object CrashCatcher : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(thread: Thread, error: Throwable) {
            backgroundErrors += thread.name to error
        }
    }

    // Testy nesmú ísť na internet (kontrola aktualizácií, sťahovanie modelu…): všetko okrem localhostu
    // ide na neexistujúci proxy a hneď zlyhá – appka musí zlyhanie siete zvládnuť sama.
    private fun blockNetwork() {
        if (ProxySelector.getDefault() !is NoNetwork) {
            originalProxySelector = ProxySelector.getDefault()
            ProxySelector.setDefault(NoNetwork)
        }
    }

    private fun restoreNetwork() {
        if (ProxySelector.getDefault() is NoNetwork) ProxySelector.setDefault(originalProxySelector)
    }

    private object NoNetwork : ProxySelector() {
        override fun select(uri: URI?): List<Proxy> =
            if (uri?.host in LOCAL_HOSTS) listOf(Proxy.NO_PROXY) else listOf(DEAD_PROXY)

        override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) = Unit
    }

    private fun resetPicasso() {
        val field = Picasso::class.java.getDeclaredField("singleton")
        field.isAccessible = true
        field.set(null, null)
    }

    private const val SETTLE_STEP_MS = 50L
    private const val SETTLE_MIN_FAKE_MS = 100L
    private const val SETTLE_QUIET_ROUNDS = 2
    const val SETTLE_TIMEOUT_MS = 3000L
    private const val IDLE_FRAMES = 8
    private const val TOP_FRAMES = 4

    // Rámce, v ktorých dlhožijúce vlákno nečinne čaká na prácu (zásobník vlákien, looper, upratovanie referencií)
    private val IDLE_MARKERS = listOf(
        "java.util.concurrent.ThreadPoolExecutor.getTask",
        "java.util.concurrent.ForkJoinPool.awaitWork",
        "kotlinx.coroutines.scheduling.CoroutineScheduler\$Worker.park",
        "android.os.MessageQueue.next",
        "org.robolectric.shadows.ShadowPausedMessageQueue.nativePollOnce", // looper (HandlerThread) v Robolectricu
        "android.opengl.GLSurfaceView\$GLThread", // vykresľovacie vlákno GL čaká na plochu, ktorú Robolectric nemá
        "java.net.ServerSocket.implAccept", // server čaká na spojenie
        "java.lang.ref.ReferenceQueue.remove",
        "java.util.TimerThread.mainLoop",
    )

    private val LOCAL_HOSTS = setOf("localhost", "127.0.0.1", "::1")
    private val DEAD_PROXY = Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", 1))
}
