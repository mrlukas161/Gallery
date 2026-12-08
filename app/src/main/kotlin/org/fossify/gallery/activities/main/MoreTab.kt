package org.fossify.gallery.activities.main

import android.content.Context
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.launchMoreAppsFromUsIntent
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.gallery.BuildConfig
import org.fossify.gallery.R
import org.fossify.gallery.activities.SimpleActivity
import org.fossify.gallery.activities.main.MoreRows.Action
import org.fossify.gallery.activities.main.MoreRows.Item
import org.fossify.gallery.activities.main.MoreRows.Section
import org.fossify.gallery.databinding.PageMoreBinding
import org.fossify.gallery.dialogs.IndexDetailDialog
import org.fossify.gallery.extensions.config
import org.fossify.gallery.extensions.launchSettings
import org.fossify.gallery.helpers.Destinations
import org.fossify.gallery.helpers.HomeStats
import org.fossify.gallery.helpers.IndexStartFlow
import org.fossify.gallery.helpers.IndexStatus
import org.fossify.gallery.helpers.isBatteryRestricted
import org.fossify.gallery.helpers.openBatterySettings
import org.fossify.gallery.pccamera.PcCameraSupport
import org.fossify.gallery.safety.TestCopy
import org.fossify.gallery.services.IndexingService

/**
 * Karta Viac (A40, D11): rozcestník v sekciách podľa tabuľky [MoreRows] – Nastavenia navrchu, Spracovanie knižnice
 * (stav, rozpis, zastavenie), Upratovanie, Prepojenia, Fotenie, Zálohy a Aplikácia. Riadky z Nastavení sú v 0.69.0
 * len odkazy: otvoria Nastavenia posunuté na svoj riadok.
 */
class MoreTab(
    private val activity: SimpleActivity,
    private val page: PageMoreBinding,
    private val state: MainScreenState,
) : MainTabPage {
    override val tab = MainTab.MORE
    override val root: View get() = page.root

    private val views = MoreRowViews(page)
    private val actions = MoreActions(activity, state) { refreshStatus() }

    override fun bind() {
        val env = env()
        views.rows.forEach { (item, row) ->
            MoreRows.summary(item, env)?.let { row.summary.text = summaryText(activity, it) }
            if (MoreRows.isClickable(item, env)) {
                row.holder.setOnClickListener { actions.perform(item.action) }
            } else {
                // skúšobná kópia: riadok aktualizácií len ukáže verziu (ako v Nastaveniach)
                row.holder.setOnClickListener(null)
                row.holder.isClickable = false
            }
        }
        // podržanie riadku stavu = rozpis podľa úloh, rovnako ako riadok v Nastaveniach (A28, A34)
        page.moreProcessing.setOnLongClickListener {
            actions.perform(Action.ProcessingDetail)
            true
        }
        refreshRows(env)
    }

    override fun onShown(first: Boolean) {
        state.syncShowHidden(activity.config.shouldShowHidden)
        refreshStatus()
        refreshStats()
    }

    // napr. návrat z porovnávača alebo z nastavení batérie: stav, riadky a počty sa premietnu
    override fun onResume() {
        onShown(first = false)
    }

    override fun onReselected() {
        page.root.smoothScrollTo(0, 0)
    }

    override fun updateColors(textColor: Int, cardColor: Int) {
        views.rows.values.forEach { it.icon.applyColorFilter(textColor) }
        val primary = activity.getProperPrimaryColor()
        views.sections.values.forEach { it.setTextColor(primary) }
    }

    override fun paddedScrollViews(): List<ViewGroup> = listOf(page.root)

    /**
     * Riadok Spracovanie knižnice: rovnaký údaj ako prehľad spracovania v Nastaveniach, len v jednom riadku.
     * Zároveň sa podľa behu ukáže alebo skryje „Zastaviť spracovanie" (A18).
     */
    fun refreshStatus() {
        refreshRows(env())
        ensureBackgroundThread {
            // dopyty do indexov sa opakujú každé ~2 s počas behu spracovania, pád na vlákne na pozadí
            // by zhodil celú appku — pri zlyhaní (-1) sa zobrazí chyba namiesto percent
            // „Hotovo" len keď má aj hľadanie predmetov model (bez neho sa CLIP do percenta nepočíta)
            var summary = IndexStatus.Summary.PARTIAL
            val percent = try {
                val total = IndexStatus.photoCount(activity)
                val items = IndexStatus.all(activity, total)
                summary = IndexStatus.summary(items)
                IndexStatus.overallPercent(items)
            } catch (ignored: Throwable) {
                -1
            }
            val status = Status(
                live = IndexingService.liveProgress,
                paused = IndexingService.pausedByLimit(activity),
                // aj chyba uložená pred reštartom appky – ten istý údaj ako prehľad v Nastaveniach
                error = IndexingService.lastErrorPersisted(activity),
                percent = percent,
                summary = summary,
            )
            activity.runOnUiThread {
                if (!activity.isDestroyed && !activity.isFinishing) {
                    state.clipModelMissing = summary == IndexStatus.Summary.DONE_WITHOUT_CLIP_MODEL
                    page.moreProcessingSummary.text = statusText(activity, status)
                }
            }
        }
    }

    /** Viditeľnosť riadkov a nadpisov sekcií podľa tabuľky (beh spracovania, batéria, kamera, zostava). */
    private fun refreshRows(env: MoreRows.Env) {
        views.rows.forEach { (item, row) -> row.holder.beVisibleIf(MoreRows.isVisible(item, env)) }
        views.sections.forEach { (section, label) -> label.beVisibleIf(MoreRows.isSectionVisible(section, env)) }
    }

    private fun env() = MoreRows.Env(
        running = IndexStartFlow.isProcessingRunning(),
        canSelfUpdate = TestCopy.allowsSelfUpdate(activity.packageName),
        batteryRestricted = activity.isBatteryRestricted(),
        hasCamera = PcCameraSupport.hasCamera(activity),
        googleRelations = !activity.resources.getBoolean(org.fossify.commons.R.bool.hide_google_relations),
    )

    // Podobné a duplikáty — HomeStats.compute() prechádza celý pHash index a siaha na disk, preto beží
    // výhradne na pozadí a neopakuje sa častejšie ako HOME_CLEANUP_MIN_INTERVAL.
    private fun refreshStats() {
        val cache = state.stats
        val showHidden = activity.config.shouldShowHidden
        if (cache.running || !cache.needsRefresh(System.currentTimeMillis(), showHidden)) {
            return
        }

        val generation = cache.start()
        ensureBackgroundThread {
            // výpočet číta pHash index a disk, preto pri zlyhaní (pamäť, poškodená databáza...) len ohlásime chybu
            val result = runCatching { HomeStats.compute(activity) }
            result.exceptionOrNull()?.let { Log.e("GaleriaPlus", "zlyhal výpočet Podobné a duplikáty", it) }
            val stats = result.getOrNull()
            activity.runOnUiThread {
                // počty zo stavu pred zmenou viditeľnosti sa neukážu, karta na obrazovke ich vypočíta znova
                val now = System.currentTimeMillis()
                val current = state.finish(cache, generation, showHidden, activity.config.shouldShowHidden, now)
                if (current) {
                    stats?.let { state.homeStats = it }
                }
                if (current && !activity.isDestroyed && !activity.isFinishing) {
                    // čísla = počty skupín v záložkách zoznamu (bez skrytých, len v rozsahu IndexScope)
                    page.moreSimilarSummary.text = stats?.let { HomeStats.summary(activity, it) }
                        ?: activity.getString(R.string.c4_home_cleanup_failed)
                }
            }
        }
    }

    private class Status(
        val live: String,
        val paused: Boolean,
        val error: String?,
        val percent: Int,
        val summary: IndexStatus.Summary,
    )

    private companion object {
        fun statusText(context: Context, status: Status): String = when {
            status.live.isNotEmpty() -> status.live
            // denný limit Androidu nie je chyba — pokojný stav, pokračuje sa po otvorení appky
            status.paused -> context.getString(R.string.c1_indexing_timeout)
            status.error != null -> context.getString(R.string.index_overview_error, status.error)
            status.percent < 0 -> context.getString(R.string.c4_home_status_failed)
            status.summary == IndexStatus.Summary.DONE_WITHOUT_CLIP_MODEL ->
                context.getString(R.string.hladanie_home_clip_missing)

            // ten istý text ako prehľad v Nastaveniach (podržanie riadku tu tiež otvorí rozpis)
            status.summary == IndexStatus.Summary.DONE -> context.getString(R.string.index_overview_done)
            else -> context.getString(R.string.index_overview_summary, status.percent)
        }
    }
}

// riadok aktualizácií v skúšobnej kópii má v texte verziu
private fun summaryText(context: Context, res: Int): String = if (res == R.string.skuska_version_no_update) {
    context.getString(res, BuildConfig.VERSION_NAME)
} else {
    context.getString(res)
}

/** Riadky karty Viac ([Item] → views) a nadpisy sekcií ([Section] → nadpis) z rozloženia `page_more.xml`. */
private class MoreRowViews(page: PageMoreBinding) {
    class Row(val holder: View, val icon: ImageView, val summary: TextView)

    // vlastnosti ViewBinding vypísané celé (page.moreX) – statické testy máp vstupov hľadajú obsluhu podľa nich
    val rows: Map<Item, Row> = linkedMapOf(
        Item.SETTINGS to Row(page.moreSettings, page.moreSettingsIcon, page.moreSettingsSummary),
        Item.PROCESSING to Row(page.moreProcessing, page.moreProcessingIcon, page.moreProcessingSummary),
        Item.PROCESSING_DETAIL to Row(
            page.moreProcessingDetail, page.moreProcessingDetailIcon, page.moreProcessingDetailSummary,
        ),
        Item.PROCESSING_STOP to Row(
            page.moreProcessingStop, page.moreProcessingStopIcon, page.moreProcessingStopSummary,
        ),
        Item.SIMILAR to Row(page.moreSimilar, page.moreSimilarIcon, page.moreSimilarSummary),
        Item.PC_SERVER to Row(page.morePcServer, page.morePcServerIcon, page.morePcServerSummary),
        Item.PC_CAMERA to Row(page.morePcCamera, page.morePcCameraIcon, page.morePcCameraSummary),
        Item.PAIRING to Row(page.morePairing, page.morePairingIcon, page.morePairingSummary),
        Item.BATTERY to Row(page.moreBattery, page.moreBatteryIcon, page.moreBatterySummary),
        Item.SPHERE to Row(page.moreSphere, page.moreSphereIcon, page.moreSphereSummary),
        Item.PEOPLE_BACKUP to Row(page.morePeopleBackup, page.morePeopleBackupIcon, page.morePeopleBackupSummary),
        Item.PEOPLE_RESTORE to Row(page.morePeopleRestore, page.morePeopleRestoreIcon, page.morePeopleRestoreSummary),
        Item.AUTO_BACKUP to Row(page.moreAutoBackup, page.moreAutoBackupIcon, page.moreAutoBackupSummary),
        Item.AUTO_RESTORE to Row(page.moreAutoRestore, page.moreAutoRestoreIcon, page.moreAutoRestoreSummary),
        Item.PICASA_IMPORT to Row(page.morePicasaImport, page.morePicasaImportIcon, page.morePicasaImportSummary),
        Item.EXPORT_SETTINGS to Row(
            page.moreExportSettings, page.moreExportSettingsIcon, page.moreExportSettingsSummary,
        ),
        Item.UPDATES to Row(page.moreUpdates, page.moreUpdatesIcon, page.moreUpdatesSummary),
        Item.WHATS_NEW to Row(page.moreWhatsNew, page.moreWhatsNewIcon, page.moreWhatsNewSummary),
        Item.ABOUT to Row(page.moreAbout, page.moreAboutIcon, page.moreAboutSummary),
        Item.FOSSIFY_APPS to Row(page.moreFossifyApps, page.moreFossifyAppsIcon, page.moreFossifyAppsSummary),
    )

    val sections: Map<Section, TextView> = linkedMapOf(
        Section.PROCESSING to page.moreSectionProcessing,
        Section.CLEANUP to page.moreSectionCleanup,
        Section.CONNECTIONS to page.moreSectionConnections,
        Section.PHOTOGRAPHY to page.moreSectionPhotography,
        Section.BACKUPS to page.moreSectionBackups,
        Section.APP to page.moreSectionApp,
    )
}

/** Čo spraví ťuk na riadok karty Viac ([Action]); [refresh] obnoví stav karty po spustení alebo zastavení. */
private class MoreActions(
    private val activity: SimpleActivity,
    private val state: MainScreenState,
    private val refresh: () -> Unit,
) {
    fun perform(action: Action) {
        when (action) {
            Action.Settings -> activity.launchSettings()
            is Action.SettingsRow -> activity.startActivity(Destinations.App.settingsAt(activity, action.row))
            Action.ProcessingStatus -> processingTap()
            Action.ProcessingDetail -> IndexDetailDialog.show(activity) { refresh() }
            Action.StopProcessing -> confirmStop()
            Action.Similar -> openSimilar()
            Action.PcCamera -> activity.startActivity(Destinations.Tools.pcCamera(activity))
            Action.Pairing -> activity.startActivity(Destinations.Tools.pairing(activity))
            Action.BatterySettings -> activity.openBatterySettings()
            Action.Sphere -> activity.startActivity(Destinations.Tools.sphereCapture(activity))
            Action.Changelog -> activity.startActivity(Destinations.App.changelog(activity))
            Action.About -> Destinations.App.openAbout(activity)
            Action.FossifyApps -> activity.launchMoreAppsFromUsIntent()
        }
    }

    // A34: počas behu rozpis podľa úloh (nepýta sa „Spustiť?"), inak jeden dialóg IndexStartFlow (A5, A11);
    // „chýba len model" stiahne model a spracuje fotky (TASK_CLIP) – rovnako ako riadok v Nastaveniach
    private fun processingTap() {
        when (IndexStartFlow.rowTap(IndexStartFlow.isProcessingRunning(), state.clipModelMissing)) {
            IndexStartFlow.RowTap.DETAIL -> IndexDetailDialog.show(activity) { refresh() }
            IndexStartFlow.RowTap.START_MODEL_ONLY ->
                IndexStartFlow.start(activity, IndexStartFlow.Request.modelOnly()) { refresh() }

            IndexStartFlow.RowTap.START_ALL ->
                IndexStartFlow.start(activity, IndexStartFlow.Request.all()) { refresh() }
        }
    }

    // A18: len počas behu (riadok inak nie je vidno). Indexery ukladajú výsledok po každej fotke a pri ďalšom
    // spustení spracované fotky preskočia – preto veta „čo je spracované, ostane uložené".
    private fun confirmStop() {
        ConfirmationDialog(
            activity,
            activity.getString(R.string.e1a_more_processing_stop_confirm),
            positive = R.string.nt_stop,
            negative = org.fossify.commons.R.string.cancel,
        ) {
            // kým sa dialóg potvrdil, beh mohol skončiť – nebežiaca služba by sa kvôli TASK_STOP krátko spustila
            if (IndexStartFlow.isProcessingRunning()) {
                IndexingService.start(activity, IndexingService.TASK_STOP)
            }
            refresh()
        }
    }

    // kým výpočet nedobehol, otvorí sa zoznam bez záložky; bez indexu niet čo porovnávať — najprv sa opýta
    // a dá ho spočítať (IndexStartFlow, jedna úloha TASK_PHASH)
    private fun openSimilar() {
        val stats = state.homeStats
        when {
            stats == null -> activity.startActivity(Destinations.similar(activity))
            stats.hasPhashIndex -> activity.startActivity(Destinations.similar(activity, stats.preferredTab))
            else -> IndexStartFlow.start(activity, IndexStartFlow.Request.task(IndexingService.TASK_PHASH)) {
                refresh()
            }
        }
    }
}
