package org.fossify.gallery.ui

import android.app.Activity
import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.fossify.gallery.R
import org.fossify.gallery.extensions.config
import org.fossify.gallery.services.IndexingService
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog
import java.io.File

/**
 * Mapa vstupov BEZ novej obrazovky aplikácie: vstup → očakávaný účinok (spustená služba s úlohou, dialóg, prepínač
 * v nastaveniach, schránka…). Dopĺňa [NavigationMap] (D8). Riadky: hlavná obrazovka (spracovanie knižnice a ⋮
 * položky z audit 0.69 `audit-1-mapa.md` tab. 1) a spúšťače v Nastaveniach (tab. 3, S1–S30).
 *
 * Dymový test `FunctionMapTest` vyvolá každý riadok v novej obrazovke a overí účinok v režime, v ktorom beží
 * (ostrá appka / skúšobná kópia, [Row.expectedInCopy]). Statický test `conventions.FunctionMapStaticTest` (beží vždy)
 * overí, že id existuje a má obsluhu, a pri [Trigger.Static] a [Row.hiddenInTest] aj kľúčové miesta v kóde.
 * Pri presune vstupu na iné miesto sa riadok PREPÍŠE (obrazovka, spúšťač); účinok sa mení len so správaním.
 */
object FunctionMap {

    enum class Screen(val title: String, val handlerFile: String) {
        MAIN("hlavná obrazovka", "activities/MainActivity.kt"),
        SETTINGS("Nastavenia", "activities/SettingsActivity.kt"),
    }

    sealed interface Trigger {
        /** Položka menu v hornej lište hlavnej obrazovky cez `performIdentifierAction`. */
        data class Menu(val id: String) : Trigger

        /** Ťuk na pohľad s týmto id. */
        data class Click(val id: String) : Trigger

        /** Podržanie pohľadu s týmto id. */
        data class LongClick(val id: String) : Trigger

        /** Bez ťuku: overí sa len stav pohľadu (napr. či sa riadok dá ťuknúť). */
        data class Inspect(val id: String) : Trigger

        /** Prvé spustenie appky (uvítanie ešte nevidené). */
        data object FirstStart : Trigger

        /**
         * V Robolectricu sa nedá vyvolať ([why]); stráži ho statický test: [needles] v [file]
         * (ak je [inFunction], tak v tele tejto funkcie).
         */
        data class Static(
            val why: String,
            val file: String,
            val needles: List<String>,
            val inFunction: String? = null,
        ) : Trigger
    }

    sealed interface Effect {
        /** Spustená služba spracovania knižnice s úlohou [task] (a príznakom mobilných dát, ak nie je null). */
        data class Indexing(val task: String, val allowMetered: Boolean? = null) : Effect

        /** Spracovanie knižnice sa NEspustilo. */
        data object NoIndexing : Effect

        /** Spustená iná služba (jednoduché meno triedy). */
        data class Service(val simpleName: String) : Effect

        /** Spustená systémová obrazovka (akcia intentu) alebo obrazovka appky (jednoduché meno triedy). */
        data class Screen(val target: String) : Effect

        /** Otvorený dialóg; ak je [text] (meno textu), dialóg ho musí obsahovať. */
        data class Dialog(val text: String? = null) : Effect

        /** Ukázaná hláška (Toast) s textom [text] (meno textu z appky alebo commons). */
        data class Toast(val text: String) : Effect

        /** Po ťuku je vidieť pohľad s id [id]. */
        data class Visible(val id: String) : Effect

        /** Pohľad sa (ne)dá ťuknúť. */
        data class Clickable(val clickable: Boolean) : Effect

        /** Stav po ťuku: [what] → [check]. */
        class State(val what: String, val check: (Context) -> Boolean) : Effect {
            override fun toString() = "State($what)"
        }

        /**
         * Účinok beží na pozadí a v teste ho nevidno ([why]); dymový test overí len ťuk bez pádu a bez obrazovky,
         * statický test [needles] v obsluhe.
         */
        data class Quiet(val why: String, val needles: List<String>) : Effect
    }

    class Row(
        val audit: String,
        val screen: Screen,
        val label: String,
        val trigger: Trigger,
        val expected: List<Effect>,
        val expectedInCopy: List<Effect> = expected,
        /** Po ťuku potvrdiť otvorený dialóg kladným tlačidlom (ak sa ukázal) a až potom overiť účinok. */
        val confirm: Boolean = false,
        /** Riadok je v Nastaveniach pod „Pokročilé nástroje“ – pred ťukom ich test rozbalí. */
        val advanced: Boolean = false,
        /** Pred spustením obrazovky (dáta appky, systém). */
        val prepare: (Application) -> Unit = {},
        /** Po spustení obrazovky, tesne pred ťukom (stav aktivity, ktorý obrazovka nastavuje sama). */
        val prepareActivity: (Activity) -> Unit = {},
        /**
         * Riadok sa v Robolectricu môže neukázať (dôvod); vtedy ho stráži statický test cez [hiddenNeedles].
         * Keď je vidieť, overí sa ťukom ako ostatné.
         */
        val hiddenInTest: String? = null,
        val hiddenNeedles: List<String> = emptyList(),
        /** Súbor s obsluhou, ak nie je v [Screen.handlerFile]. */
        val handlerFile: String = screen.handlerFile,
        val note: String = "",
    )

    private const val FACES_PREFS = "galeria_faces"
    private const val CACHE_PROBE = "function-map-probe.txt"
    private const val INDEX_OVERVIEW = "settings_index_overview_holder"
    private const val FACE_ACCURACY = "FaceAccuracy.compute(this)"
    private const val START_TAB = "start_tab"
    private const val MORE_TAB = "activities/main/MoreTab.kt"

    // jeden dialóg pred ručným spustením spracovania (IndexStartFlow, A5, A11)
    private const val START_DIALOG = "e2a_index_start_title"

    // živý priebeh služby = spracovanie beží (IndexStartFlow.isProcessingRunning); FunctionMapTest ho po riadku nuluje
    private const val RUNNING_PROGRESS = "Tváre 10 %"

    private fun prefs(context: Context) = context.getSharedPreferences(FACES_PREFS, Context.MODE_PRIVATE)

    private fun prefFlag(key: String, value: Boolean) =
        Effect.State("$key = $value") { c -> prefs(c).getBoolean(key, !value) == value }

    /** Je otvorený dialóg s textom [res] (dialóg, ktorý otvorilo tlačidlo iného dialógu). */
    private fun dialogOpen(what: String, res: Int) = Effect.State("otvorený dialóg $what") { c ->
        ShadowDialog.getShownDialogs().any { it.isShowing && c.getString(res) in viewTexts(it.window?.decorView) }
    }

    private fun viewTexts(view: View?): List<String> = when (view) {
        is TextView -> listOf(view.text.toString())
        is ViewGroup -> (0 until view.childCount).flatMap { viewTexts(view.getChildAt(it)) }
        else -> emptyList()
    }

    private val clipboardHasText = Effect.State("adresa v schránke") { c ->
        val clip = c.getSystemService(ClipboardManager::class.java)?.primaryClip
        clip != null && clip.itemCount > 0 && !clip.getItemAt(0).text.isNullOrEmpty()
    }

    /** Nastaví súkromné pole aktivity (stav, ktorý obrazovka inak počíta na pozadí). */
    fun setField(activity: Activity, name: String, value: Any) {
        activity.javaClass.getDeclaredField(name).apply { isAccessible = true }.set(activity, value)
    }

    // e1a-1 bod 11 (A19): štartové a návratové volania ostávajú v MainActivity, nikdy v onShown karty – dialógy
    // vyskočia na každej karte. Že nie sú v súboroch kariet, stráži conventions.MainTabStartupCallsTest.
    private fun stays(audit: String, label: String, needle: String, inFunction: String) =
        Row(audit, Screen.MAIN, label,
            Trigger.Static(
                why = "beží pri štarte / návrate do appky v MainActivity na každej karte (e1a-1 bod 11)",
                file = Screen.MAIN.handlerFile,
                needles = listOf(needle),
                inFunction = inFunction,
            ),
            emptyList())

    private val startupCalls = listOf(
        stays("r. 59", "Novšie dáta – zablokovanie", "DataSafetyUi.blockIfNewerData(this)", "onCreate"),
        stays("b. 11", "Dočasný priečinok pri štarte", "removeTempFolder()", "onCreate"),
        stays("b. 11", "Kôš po 30 dňoch", "checkRecycleBinItems()", "onCreate"),
        stays("r. 62", "Rodina pri štarte", "FamilyAutoSync.onAppStarted(this)", "onCreate"),
        stays("r. 62", "Hlásenia o dátach pri štarte", "DataSafetyUi.onAppStarted(this)", "onCreate"),
        stays("r. 61", "Čo je nové", "checkWhatsNewDialog()", "onCreate"),
        stays("r. 56", "Aktualizácia", "checkForAppUpdate()", "onCreate"),
        stays("r. 62", "OCR – upratanie", "OcrCleanup.runIfNeeded(this)", "onCreate"),
        stays("r. 54", "Uvítanie (po oprávneniach)", "maybeShowIntro()", "onCreate"),
        stays("r. 57", "Dialóg z PC", "checkPcMarkedDeletions()", "onResume"),
        stays("r. 62", "Rodina pri návrate", "FamilyAutoSync.onAppResumed(this)", "onResume"),
        stays("r. 58", "Hlásenia o dátach pri návrate", "DataSafetyUi.onResume(this)", "onResume"),
        stays("b. 11", "Dočasný priečinok pri zavretí", "removeTempFolder()", "onDestroy"),
    )

    /** Nastaví pole spoločného stavu kariet (`MainActivity.mState`, trieda `MainScreenState`). */
    fun setStateField(activity: Activity, name: String, value: Any) {
        val state = activity.javaClass.getDeclaredField("mState").apply { isAccessible = true }.get(activity)
        state.javaClass.getDeclaredField(name).apply { isAccessible = true }.set(state, value)
    }

    private val processing = listOf(
        Row("r. 33a", Screen.MAIN, "Viac → Spracovanie knižnice", Trigger.Click("more_processing"),
            listOf(Effect.Dialog(START_DIALOG), Effect.Indexing(IndexingService.TASK_ALL, allowMetered = true)),
            confirm = true,
            prepareActivity = { setStateField(it, "clipModelMissing", false) },
            handlerFile = MORE_TAB,
            note = "E1a krok 3 (A5, A11): najprv jeden dialóg IndexStartFlow druhu „všetko“; Robolectric = mobilné " +
                "dáta bez modelu → „Stiahnuť a spustiť“; bývalý riadok stavu na Domove"),
        Row("r. 33b", Screen.MAIN, "Viac → Spracovanie knižnice pri „spracované, chýba model“",
            Trigger.Click("more_processing"),
            listOf(Effect.Dialog(START_DIALOG), Effect.Indexing(IndexingService.TASK_CLIP, allowMetered = true)),
            confirm = true,
            prepareActivity = { setStateField(it, "clipModelMissing", true) },
            handlerFile = MORE_TAB,
            note = "IndexStartFlow druhu „chýba len model“ (TASK_CLIP) – ako riadok v Nastaveniach (S1a)"),
        Row("r. 25", Screen.MAIN, "Viac → Podobné a duplikáty bez indexu podobných", Trigger.Click("more_similar"),
            listOf(Effect.Dialog(START_DIALOG), Effect.Indexing(IndexingService.TASK_PHASH)),
            confirm = true,
            prepare = { prefs(it).edit().putString(START_TAB, "more").commit() },
            handlerFile = MORE_TAB,
            note = "počty (HomeStats) sa rátajú až pri ukázaní karty Viac (štart na Viac); bez indexu jeden dialóg " +
                "IndexStartFlow pre TASK_PHASH; s indexom → NavigationMap r. 25"),
        Row("A34", Screen.MAIN, "Viac → podržanie Spracovania knižnice = rozpis podľa úloh",
            Trigger.LongClick("more_processing"),
            listOf(Effect.Dialog("index_detail_title"), Effect.NoIndexing),
            handlerFile = MORE_TAB,
            note = "ako podržanie riadku v Nastaveniach (S1b); ťuk počas behu → MoreTabSmokeTest"),
        Row("A34", Screen.MAIN, "Viac → Rozpis podľa úloh", Trigger.Click("more_processing_detail"),
            listOf(Effect.Dialog("index_detail_title"), Effect.NoIndexing),
            handlerFile = MORE_TAB,
            note = "spoločný IndexDetailDialog (E2a); „Spracovať všetko“ v ňom → IndexStartFlow"),
        Row("A18", Screen.MAIN, "Viac → Zastaviť spracovanie (počas behu)", Trigger.Click("more_processing_stop"),
            listOf(Effect.Dialog("e1a_more_processing_stop_confirm"), Effect.Indexing(IndexingService.TASK_STOP)),
            confirm = true,
            prepareActivity = { IndexingService.liveProgress = RUNNING_PROGRESS },
            handlerFile = MORE_TAB,
            note = "riadok je vidno len počas behu (IndexStartFlow.isProcessingRunning); po potvrdení " +
                "IndexingService.start(ctx, TASK_STOP)"),
        Row("A40", Screen.MAIN, "Viac → Skontrolovať aktualizácie", Trigger.Inspect("more_updates"),
            listOf(Effect.Clickable(true)),
            expectedInCopy = listOf(Effect.Clickable(false)),
            prepare = { prefs(it).edit().putString(START_TAB, "more").commit() },
            handlerFile = MORE_TAB,
            note = "ostrá appka: odkaz na riadok v Nastaveniach; skúšobná kópia: verzia, nedá sa ťuknúť (ako S25)"),
        Row("r. 54", Screen.MAIN, "Uvítanie → Spustiť spracovanie", Trigger.FirstStart,
            listOf(Effect.Dialog("intro_message"), Effect.Indexing(IndexingService.TASK_ALL, allowMetered = false)),
            expectedInCopy = listOf(Effect.Dialog("skuska_notice_message"), Effect.NoIndexing),
            confirm = true,
            note = "len ostrá appka; skúšobná kópia ukáže namiesto uvítania upozornenie a nič nespustí"),
        Row("–", Screen.MAIN, "Zastaviť spracovanie",
            Trigger.Static(
                why = "stráž akcie „Zastaviť“ v notifikácii spracovania (notifikácia sa v Robolectricu neťuká)",
                file = "services/IndexingService.kt",
                needles = listOf(
                    ".addAction(0, getString(R.string.nt_stop), stopIntent())",
                    ".putExtra(EXTRA_TASK, TASK_STOP)",
                    "intent?.getStringExtra(EXTRA_TASK) == TASK_STOP",
                ),
            ),
            emptyList(),
            note = "IS:837, 850-855; na hlavnej obrazovke od E1a kroku 3 riadok Viac → Zastaviť spracovanie (A18)"),
        Row("r. 62", Screen.MAIN, "Automatické spracovanie pri štarte (startAutoOnce)",
            Trigger.Static(
                why = "musí ostať v MainActivity.onCreate, nie v karte (beží aj pri výbere pre inú appku)",
                file = Screen.MAIN.handlerFile,
                needles = listOf("IndexingService.startAutoOnce(this)"),
                inFunction = "onCreate",
            ),
            emptyList()),
        Row("X12", Screen.MAIN, "Pokračovanie po dennom limite a dosken (autoScanIfStale)",
            Trigger.Static(
                why = "musí ostať v MainActivity.onResume – ťuk na notifikáciu limitu otvorí appku a tá pokračuje",
                file = Screen.MAIN.handlerFile,
                needles = listOf("IndexingService.autoScanIfStale(this)"),
                inFunction = "onResume",
            ),
            emptyList()),
    ) + startupCalls

    private fun configFlag(what: String, check: (Context) -> Boolean) = Effect.State(what, check)

    private val mainMenu = listOf(
        Row("r. 5", Screen.MAIN, "⋮ Zoradiť", Trigger.Menu("sort"), listOf(Effect.Dialog())),
        Row("r. 6", Screen.MAIN, "⋮ Filter médií", Trigger.Menu("filter"), listOf(Effect.Dialog())),
        Row("r. 7", Screen.MAIN, "⋮ Zmeniť typ zobrazenia", Trigger.Menu("change_view_type"), listOf(Effect.Dialog())),
        Row("r. 8", Screen.MAIN, "⋮ Počet stĺpcov", Trigger.Menu("column_count"), listOf(Effect.Dialog())),
        Row("r. 9", Screen.MAIN, "⋮ Vytvoriť nový priečinok", Trigger.Menu("create_new_folder"),
            listOf(Effect.Dialog())),
        Row("r. 11", Screen.MAIN, "⋮ Dočasne zobraziť skryté", Trigger.Menu("temporarily_show_hidden"),
            listOf(configFlag("temporarilyShowHidden = true") { it.config.temporarilyShowHidden }),
            note = "bez hesla skrytých a s prístupom ku všetkým súborom hneď; inak heslo / GrantAllFilesDialog"),
        Row("r. 12", Screen.MAIN, "⋮ Ukončiť zobrazovanie skrytých", Trigger.Menu("stop_showing_hidden"),
            listOf(configFlag("temporarilyShowHidden = false") { !it.config.temporarilyShowHidden }),
            prepareActivity = { it.config.temporarilyShowHidden = true }),
        Row("r. 13", Screen.MAIN, "⋮ Dočasne zobraziť vylúčené", Trigger.Menu("temporarily_show_excluded"),
            listOf(configFlag("temporarilyShowExcluded = true") { it.config.temporarilyShowExcluded })),
        Row("r. 14", Screen.MAIN, "⋮ Ukončiť zobrazovanie vylúčených", Trigger.Menu("stop_showing_excluded"),
            listOf(configFlag("temporarilyShowExcluded = false") { !it.config.temporarilyShowExcluded }),
            prepareActivity = { it.config.temporarilyShowExcluded = true }),
        Row("r. 15", Screen.MAIN, "⋮ „Nastaviť ako predvolený priečinok“ (ruší predvolený)",
            Trigger.Menu("set_as_default_folder"),
            listOf(configFlag("defaultFolder = \"\"") { it.config.defaultFolder.isEmpty() }),
            prepareActivity = { it.config.defaultFolder = it.cacheDir.absolutePath },
            note = "viditeľné len pri nastavenom predvolenom priečinku"),
    )

    // gestá hlavnej obrazovky bez novej obrazovky
    private val gestures = listOf(
        Row("r. 22", Screen.MAIN, "Potiahnutie na riadku Zbierky kartu neprepne (A2)",
            Trigger.Static(
                why = "gesto overuje dymový test CollectionsSmokeTest (ťahom cez Robolectric); tu len kľúčové miesto",
                file = "views/CollectionsScrollView.kt",
                needles = listOf("MotionEvent.ACTION_DOWN", "parent?.requestDisallowInterceptTouchEvent(true)"),
                inFunction = "dispatchTouchEvent",
            ),
            emptyList(),
            note = "mimo riadku potiahnutie medzi kartami funguje ďalej"),
    )

    private val settingsIndexing = listOf(
        Row("S1a", Screen.SETTINGS, "Spracovanie knižnice – chýba len model", Trigger.Click(INDEX_OVERVIEW),
            listOf(Effect.Dialog(START_DIALOG), Effect.Indexing(IndexingService.TASK_CLIP, allowMetered = true)),
            confirm = true,
            prepareActivity = { setField(it, "overviewClipModelOnly", true) },
            note = "IndexStartFlow „chýba len model“ (TASK_CLIP); bez modelu na mobilných dátach (Robolectric) " +
                "len „Stiahnuť a spustiť“ / Zrušiť"),
        Row("S1b", Screen.SETTINGS, "Spracovanie knižnice – spustiť všetko", Trigger.Click(INDEX_OVERVIEW),
            listOf(
                Effect.Dialog(START_DIALOG),
                Effect.Indexing(IndexingService.TASK_ALL, allowMetered = true),
            ),
            confirm = true,
            prepareActivity = { setField(it, "overviewClipModelOnly", false) },
            note = "IndexStartFlow „všetko“; bez modelu na mobilných dátach (Robolectric) „Stiahnuť a spustiť“ = " +
                "allowMetered true; „Spustiť“ vždy false; počas behu ťuk otvorí rozpis (IndexStartSmokeTest)"),
        Row("S2", Screen.SETTINGS, "Spracovanie knižnice – podržanie (rozpis)",
            Trigger.LongClick(INDEX_OVERVIEW), listOf(Effect.Dialog())),
        Row("S2b", Screen.SETTINGS, "Rozpis – „Spracovať všetko“", Trigger.LongClick(INDEX_OVERVIEW),
            listOf(
                Effect.Dialog("index_detail_title"),
                dialogOpen("IndexStartFlow", R.string.e2a_index_start_title),
                Effect.NoIndexing,
            ),
            confirm = true,
            note = "tlačidlo rozpisu otvorí dialóg IndexStartFlow druhu „všetko“ (služba až po jeho potvrdení)"),
        Row("S3", Screen.SETTINGS, "Pokročilé nástroje", Trigger.Click("settings_adv_toggle_holder"),
            listOf(Effect.Visible("settings_face_indexing_holder"), prefFlag("adv_tools_open", true)),
            prepare = { prefs(it).edit().putBoolean("adv_tools_open", false).commit() }),
        Row("S4", Screen.SETTINGS, "Rozpoznávanie tvárí", Trigger.Click("settings_face_indexing_holder"),
            listOf(Effect.Dialog(START_DIALOG), Effect.Indexing(IndexingService.TASK_FACES)),
            confirm = true, advanced = true),
        Row("S5", Screen.SETTINGS, "Odhad presnosti", Trigger.Click("settings_face_accuracy_holder"),
            listOf(Effect.Quiet("prepočet beží na pozadí, výsledok je len v súhrne riadku", listOf(FACE_ACCURACY))),
            advanced = true),
        Row("S6", Screen.SETTINGS, "Import tvárí z Picasy", Trigger.Click("settings_picasa_import_holder"),
            listOf(Effect.Screen(Intent.ACTION_OPEN_DOCUMENT)), advanced = true),
        Row("S7", Screen.SETTINGS, "Prepracovať tváre", Trigger.Click("settings_reembed_holder"),
            listOf(Effect.Dialog("reembed_confirm"), Effect.Indexing(IndexingService.TASK_REEMBED)),
            confirm = true, advanced = true),
        Row("S8", Screen.SETTINGS, "Nová verzia rozpoznávania tvárí", Trigger.Click("settings_face_v2_holder"),
            listOf(Effect.Dialog()), advanced = true,
            hiddenInTest = "riadok je len keď čaká prepracovanie tvárí alebo import Picasy (SA:1243)",
            hiddenNeedles = listOf("settingsFaceV2Holder.setOnClickListener", "IndexingService.TASK_FACE_V2")),
        Row("S9", Screen.SETTINGS, "Rozpoznávanie textu", Trigger.Click("settings_ocr_holder"),
            listOf(Effect.Dialog(START_DIALOG), Effect.Indexing(IndexingService.TASK_OCR)),
            confirm = true, advanced = true),
        Row("S10", Screen.SETTINGS, "Rozpoznávanie textu automaticky", Trigger.Click("settings_auto_ocr_holder"),
            listOf(prefFlag("auto_ocr", true), Effect.Indexing(IndexingService.TASK_OCR)), advanced = true,
            prepare = { prefs(it).edit().putBoolean("auto_ocr", false).commit() },
            note = "voľba; pri zapnutí rovno spustí rozpoznávanie textu"),
        Row("S11", Screen.SETTINGS, "QR a čiarové kódy", Trigger.Click("settings_qr_holder"),
            listOf(Effect.Dialog(START_DIALOG), Effect.Indexing(IndexingService.TASK_QR)),
            confirm = true, advanced = true),
        Row("S12", Screen.SETTINGS, "Podobné a duplikáty", Trigger.Click("settings_phash_holder"),
            listOf(Effect.Dialog(START_DIALOG), Effect.Indexing(IndexingService.TASK_PHASH)),
            confirm = true, advanced = true),
        Row("S13", Screen.SETTINGS, "Hľadanie predmetov", Trigger.Click("settings_clip_holder"),
            listOf(Effect.Dialog(START_DIALOG), Effect.Indexing(IndexingService.TASK_CLIP)),
            confirm = true, advanced = true, note = "IndexStartFlow (jedna úloha); bez modelu povie veľkosť"),
        Row("S14", Screen.SETTINGS, "Hľadanie po slovensky (AI model)", Trigger.Click("settings_clip_ml_holder"),
            listOf(
                Effect.Dialog(START_DIALOG),
                prefFlag("clip_ml", true),
                Effect.Indexing(IndexingService.TASK_CLIP_ML),
            ),
            confirm = true, advanced = true,
            note = "bez modelu: IndexStartFlow, potom stiahnuť a zapnúť; s modelom len prepína clip_ml (bez dialógu)"),
        Row("S15", Screen.SETTINGS, "Automatické spracovanie", Trigger.Click("settings_auto_index_holder"),
            listOf(prefFlag("auto_index", true), Effect.Indexing(IndexingService.TASK_AUTO)),
            note = "voľba; zapnutie rozbehne automatický beh hneď (startAutoNow)"),
    )

    private val settingsTools = listOf(
        Row("S16", Screen.SETTINGS, "Server pre PC – ťuk", Trigger.Click("settings_pc_server_holder"),
            listOf(Effect.Service("HttpSyncService")),
            note = "beží: zastaví; po štarte skopíruje odkaz, bez Wi-Fi návod na kábel"),
        Row("S17", Screen.SETTINGS, "Server pre PC – podržanie", Trigger.LongClick("settings_pc_server_holder"),
            listOf(Effect.Quiet("odkaz sa kopíruje len keď server beží (v teste nebeží)",
                listOf("settingsPcServerHolder.setOnLongClickListener", "copyServerLink(silent = false)")))),
        Row("S17b", Screen.SETTINGS, "Server pre PC – Kopírovať adresu",
            Trigger.Click("settings_pc_server_copy_holder"),
            listOf(clipboardHasText),
            hiddenInTest = "riadok len keď server beží a má adresu (v teste nebeží)",
            hiddenNeedles = listOf(
                "settingsPcServerCopyHolder.setOnClickListener { copyServerLink(silent = false) }",
                "sync.isRunning && sync.shareUrl() != null",
            )),
        Row("S18", Screen.SETTINGS, "Fotoaparát pre PC", Trigger.Click("settings_pc_camera_holder"),
            listOf(Effect.Screen("PcCameraActivity")),
            prepare = { shadowOf(it.packageManager).setSystemFeature(PackageManager.FEATURE_CAMERA_ANY, true) },
            note = "riadok len pri telefóne s kamerou"),
        Row("S19", Screen.SETTINGS, "Beh bez obmedzení batérie", Trigger.Click("settings_pc_server_battery_holder"),
            listOf(Effect.Screen(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)),
            hiddenInTest = "riadok len pri obmedzení batérie",
            hiddenNeedles = listOf("settingsPcServerBatteryHolder.setOnClickListener { openBatterySettings() }")),
        Row("S20", Screen.SETTINGS, "Prepojený telefón", Trigger.Click("settings_family_pairing_holder"),
            listOf(Effect.Screen("PairingActivity"))),
        Row("S21", Screen.SETTINGS, "Zálohovať osoby", Trigger.Click("settings_people_backup_holder"),
            listOf(Effect.Screen(Intent.ACTION_CREATE_DOCUMENT))),
        Row("S22", Screen.SETTINGS, "Obnoviť osoby", Trigger.Click("settings_people_restore_holder"),
            listOf(Effect.Screen(Intent.ACTION_OPEN_DOCUMENT))),
        Row("S23", Screen.SETTINGS, "Automatická záloha osôb", Trigger.Click("settings_auto_backup_holder"),
            listOf(Effect.Dialog()), note = "obsluha v safety/AutoBackupSettings.kt"),
        Row("S24", Screen.SETTINGS, "Obnoviť zo zálohy", Trigger.Click("settings_auto_restore_holder"),
            listOf(Effect.Screen(Intent.ACTION_OPEN_DOCUMENT)), note = "obsluha v safety/AutoBackupSettings.kt"),
        Row("S25", Screen.SETTINGS, "Skontrolovať aktualizácie", Trigger.Inspect("settings_check_updates_holder"),
            listOf(Effect.Clickable(true)),
            expectedInCopy = listOf(Effect.Clickable(false)),
            note = "ostrá appka: ťuk → AppUpdater (v teste bez siete); skúšobná kópia: nedá sa ťuknúť (SA:840-846)"),
        Row("S26", Screen.SETTINGS, "Čo je nové", Trigger.Click("settings_changelog_holder"),
            listOf(Effect.Screen("ChangelogActivity"))),
        Row("S27", Screen.SETTINGS, "Vysypať Kôš (prázdny)", Trigger.Click("settings_empty_recycle_bin_holder"),
            listOf(Effect.Toast("recycle_bin_empty")),
            prepare = { it.config.useRecycleBin = true },
            hiddenInTest = "riadok len pri zapnutom Koši",
            hiddenNeedles = listOf("showRecycleBinEmptyingDialog"),
            note = "s obsahom: potvrdenie vysypania → emptyTheRecycleBin"),
        Row("S28", Screen.SETTINGS, "Vymazať cache", Trigger.Click("settings_clear_cache_holder"),
            listOf(
                Effect.Dialog("e2a_clear_cache_message"),
                Effect.State("cache je prázdna") { !File(it.cacheDir, CACHE_PROBE).exists() },
            ),
            confirm = true,
            prepare = { File(it.cacheDir, CACHE_PROBE).writeText("x") },
            note = "najprv potvrdenie s nadpisom „Vymazať cache“; pred potvrdením nič (IndexStartSmokeTest)"),
        Row("S29a", Screen.SETTINGS, "Exportovať obľúbené", Trigger.Click("settings_export_favorites_holder"),
            listOf(Effect.Dialog())),
        Row("S29b", Screen.SETTINGS, "Importovať obľúbené", Trigger.Click("settings_import_favorites_holder"),
            listOf(Effect.Screen(Intent.ACTION_GET_CONTENT))),
        Row("S30a", Screen.SETTINGS, "Exportovať nastavenia", Trigger.Click("settings_export_holder"),
            listOf(Effect.Dialog())),
        Row("S30b", Screen.SETTINGS, "Importovať nastavenia", Trigger.Click("settings_import_holder"),
            listOf(Effect.Screen(Intent.ACTION_GET_CONTENT))),
    )

    val rows: List<Row> = processing + mainMenu + gestures + settingsIndexing + settingsTools
}
