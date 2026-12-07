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
        blockNetwork()
        catchBackgroundCrashes()
    }

    fun tearDown() {
        dismissDialogs()
        originalProxySelector?.let { ProxySelector.setDefault(it) }
        Thread.setDefaultUncaughtExceptionHandler(originalHandler)
        // App.onCreate volá Picasso.setSingletonInstance – na telefóne raz za proces, v Robolectricu
        // pri každom teste (statický stav prežíva v tom istom sandboxe), preto sa singleton po teste uvoľní
        resetPicasso()
    }

    fun idle() = shadowOf(Looper.getMainLooper()).idle()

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

    /** Výnimky z vlákien na pozadí (ensureBackgroundThread…) – na telefóne by zhodili appku. */
    fun assertNoBackgroundCrash(where: String) {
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
        backgroundErrors.clear()
        originalHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error -> backgroundErrors += thread.name to error }
    }

    // Testy nesmú ísť na internet (kontrola aktualizácií, sťahovanie modelu…): všetko okrem localhostu
    // ide na neexistujúci proxy a hneď zlyhá – appka musí zlyhanie siete zvládnuť sama.
    private fun blockNetwork() {
        originalProxySelector = ProxySelector.getDefault()
        ProxySelector.setDefault(object : ProxySelector() {
            override fun select(uri: URI?): List<Proxy> =
                if (uri?.host in LOCAL_HOSTS) listOf(Proxy.NO_PROXY) else listOf(DEAD_PROXY)

            override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) = Unit
        })
    }

    private fun resetPicasso() {
        val field = Picasso::class.java.getDeclaredField("singleton")
        field.isAccessible = true
        field.set(null, null)
    }

    private val LOCAL_HOSTS = setOf("localhost", "127.0.0.1", "::1")
    private val DEAD_PROXY = Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", 1))
}
