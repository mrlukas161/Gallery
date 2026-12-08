package org.fossify.gallery.activities.main

import android.content.Context
import android.util.Log
import android.view.View
import android.view.ViewGroup
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.gallery.R
import org.fossify.gallery.activities.SearchScreen
import org.fossify.gallery.activities.SimpleActivity
import org.fossify.gallery.databinding.PageMoreBinding
import org.fossify.gallery.extensions.config
import org.fossify.gallery.extensions.launchSettings
import org.fossify.gallery.helpers.Destinations
import org.fossify.gallery.helpers.HomeStats
import org.fossify.gallery.helpers.IndexStatus
import org.fossify.gallery.services.IndexingService

/**
 * Karta Viac (A40): riadky v štýle Nastavení. Nastavenia (prvý riadok), Spracovanie knižnice (bývalý riadok stavu
 * na Domove 1 : 1), Podobné a duplikáty (bývalá karta „Na upratanie" a karta Podobné z Preskúmať), Sféra,
 * O aplikácii a Čo je nové. Sféra, Nastavenia a O aplikácii tu nahrádzajú položky ⋮.
 */
class MoreTab(
    private val activity: SimpleActivity,
    private val page: PageMoreBinding,
    private val state: MainScreenState,
) : MainTabPage {
    override val tab = MainTab.MORE
    override val root: View get() = page.root

    override fun bind() {
        page.moreSettings.setOnClickListener { activity.launchSettings() }
        page.moreProcessing.setOnClickListener {
            if (state.clipModelMissing) {
                // všetko spracované, chýba len model hľadania predmetov: stiahni ho (na mobilných dátach s otázkou)
                SearchScreen.downloadClip(activity)
            } else {
                IndexingService.start(activity, IndexingService.TASK_ALL)
            }
            refreshStatus()
        }
        page.moreSimilar.setOnClickListener { openSimilar() }
        page.moreSphere.setOnClickListener { activity.startActivity(Destinations.Tools.sphereCapture(activity)) }
        page.moreAbout.setOnClickListener { Destinations.App.openAbout(activity) }
        page.moreWhatsNew.setOnClickListener { activity.startActivity(Destinations.App.changelog(activity)) }
    }

    override fun onShown(first: Boolean) {
        state.syncShowHidden(activity.config.shouldShowHidden)
        refreshStatus()
        refreshStats()
    }

    // napr. návrat z porovnávača: stav a počty sa premietnu (výpočet počtov má vlastnú brzdu)
    override fun onResume() {
        onShown(first = false)
    }

    override fun onReselected() {
        page.root.smoothScrollTo(0, 0)
    }

    override fun updateColors(textColor: Int, cardColor: Int) {
        listOf(
            page.moreSettingsIcon, page.moreProcessingIcon, page.moreSimilarIcon, page.moreSphereIcon,
            page.moreAboutIcon, page.moreWhatsNewIcon,
        ).forEach { it.applyColorFilter(textColor) }
    }

    override fun paddedScrollViews(): List<ViewGroup> = listOf(page.root)

    /** Riadok Spracovanie knižnice: rovnaký údaj ako prehľad spracovania v Nastaveniach, len v jednom riadku. */
    fun refreshStatus() {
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
                error = IndexingService.lastError,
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

    // kým výpočet nedobehol, otvorí sa zoznam bez záložky; bez indexu niet čo porovnávať — najprv ho dáme spočítať
    private fun openSimilar() {
        val stats = state.homeStats
        when {
            stats == null -> activity.startActivity(Destinations.similar(activity))
            stats.hasPhashIndex -> activity.startActivity(Destinations.similar(activity, stats.preferredTab))
            else -> IndexingService.start(activity, IndexingService.TASK_PHASH)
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

            // bez vety o podržaní: na tomto riadku podržanie nič nerobí
            status.summary == IndexStatus.Summary.DONE -> context.getString(R.string.e1a_more_processing_done)
            else -> context.getString(R.string.index_overview_summary, status.percent)
        }
    }
}
