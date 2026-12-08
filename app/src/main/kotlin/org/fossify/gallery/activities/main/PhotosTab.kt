package org.fossify.gallery.activities.main

import android.content.Intent
import android.util.Log
import android.view.View
import android.view.ViewGroup
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.gallery.R
import org.fossify.gallery.activities.SimpleActivity
import org.fossify.gallery.activities.ViewPagerActivity
import org.fossify.gallery.adapters.PhotoPathsAdapter
import org.fossify.gallery.databinding.PageRecentBinding
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.PATH
import org.fossify.gallery.helpers.PathTransfer
import org.fossify.gallery.helpers.SHOW_ALL
import org.fossify.gallery.helpers.SKIP_AUTHENTICATION

/**
 * Karta Fotky = bývalá stránka Posledné 1 : 1 (chronologická mriežka najnovších fotiek A VIDEÍ celej knižnice
 * s výberom viacerých, potiahnutím nadol a štipnutím) a nad ňou pevný pás Spomienky ([MemoryStrip]).
 * Rešpektuje vylúčené, skryté (.nomedia) aj heslom zamknuté priečinky — tie sa v mriežke vôbec neobjavia.
 */
@Suppress("TooManyFunctions") // životný cyklus karty (MainTabPage) + načítanie, zobrazenie a otvorenie fotky
class PhotosTab(
    private val activity: SimpleActivity,
    private val page: PageRecentBinding,
    private val state: MainScreenState,
    onCapReached: () -> Unit,
) : MainTabPage {
    override val tab = MainTab.PHOTOS
    override val root: View get() = page.root

    private val memoryStrip = MemoryStrip(activity, page, state)
    private val cap = PhotosCap(page, state, onCapReached)

    override fun bind() {
        // potiahnutie nadol na Fotkách = zneplatnenie cache a prenačítanie mriežky
        page.recentRefreshLayout.setOnRefreshListener {
            state.photos.invalidate()
            loadPhotos()
        }
        memoryStrip.bind()
        cap.bind()
    }

    override fun onShown(first: Boolean) {
        state.syncShowHidden(activity.config.shouldShowHidden)
        loadPhotos()
        memoryStrip.refresh()
    }

    // odchod z karty ukončí výber viacerých
    override fun onHidden() {
        (page.recentGrid.adapter as? PhotoPathsAdapter)?.finishActMode()
    }

    // po ~2 minútach mimo appky sa cache zneplatní (nové fotky z fotoaparátu a pod.)
    override fun onResume() {
        val photos = state.photos
        val age = System.currentTimeMillis() - photos.computedAt
        if (state.recentPaths.isNotEmpty() && age > MainScreenState.RECENT_CACHE_MAX_AGE) {
            photos.invalidate()
        }
        onShown(first = false)
    }

    // Zmena viditeľnosti: starý zoznam preč hneď (adaptér aj state.recentPaths – ten istý objekt číta prehliadač),
    // bez prázdneho stavu a vety o strope; nový zoznam ukáže až showPhotos. Spomienka sa skryje tiež.
    override fun onVisibilityLost() {
        val adapter = page.recentGrid.adapter as? PhotoPathsAdapter
        if (adapter != null) {
            // prázdny zoznam ukončí aj výber viacerých
            adapter.updateItems(ArrayList())
        } else {
            state.recentPaths.clear()
        }
        page.recentPlaceholder.beGone()
        cap.clear()
        memoryStrip.clear()
    }

    override fun onReselected() {
        page.recentGrid.smoothScrollToPosition(0)
    }

    // prázdny stav a posuvník si farbu samy nenastavia — vo svetlej téme by boli nečitateľné
    override fun updateColors(textColor: Int, cardColor: Int) {
        page.recentFastscroller.updateColors(activity.getProperPrimaryColor())
        page.recentRefreshLayout.isEnabled = activity.config.enablePullToRefresh
        page.recentPlaceholder.setTextColor(textColor)
        page.recentCap.setTextColor(textColor)
        memoryStrip.updateColors(textColor)
    }

    // spodné odsadenie má mriežka, nie koreň s pásom Spomienky
    override fun paddedScrollViews(): List<ViewGroup> = listOf(page.recentGrid)

    private fun loadPhotos() {
        val photos = state.photos
        val showHidden = activity.config.shouldShowHidden
        val loaded = state.recentPaths.isNotEmpty() && photos.isValid(System.currentTimeMillis(), showHidden)
        if (photos.running || loaded) {
            page.recentRefreshLayout.isRefreshing = false
            return
        }

        val generation = photos.start()
        PhotosGrid.setup(activity, page)
        ensureBackgroundThread {
            // zlyhanie dopytu na vlákne na pozadí by zhodilo appku — namiesto toho sa ukáže hlásenie
            val result = runCatching { PhotosGrid.query(activity) }
            result.exceptionOrNull()?.let { Log.e("GaleriaPlus", "zlyhalo načítanie Fotiek", it) }
            activity.runOnUiThread {
                // zoznam zo stavu pred zamknutím priečinka / vypnutím skrytých sa neukáže, karta sa načíta znova
                val current = state.finish(
                    photos, generation, showHidden, activity.config.shouldShowHidden, System.currentTimeMillis(),
                )
                if (current && !activity.isDestroyed && !activity.isFinishing) {
                    showPhotos(result.getOrDefault(ArrayList()), result.isFailure)
                }
            }
        }
    }

    private fun showPhotos(list: ArrayList<String>, failed: Boolean) {
        page.recentRefreshLayout.isRefreshing = false
        page.recentPlaceholder.setText(if (failed) R.string.c4_recent_failed else R.string.a1_recent_empty)
        page.recentPlaceholder.beVisibleIf(list.isEmpty())
        val adapter = page.recentGrid.adapter as? PhotoPathsAdapter
        if (adapter != null) {
            // nový obsah do toho istého adaptéra: pri zmene ukončí výber viacerých, bez zmeny nerobí nič
            adapter.updateItems(list)
        } else {
            state.recentPaths = list
            page.recentGrid.adapter = PhotoPathsAdapter(
                activity = activity,
                paths = state.recentPaths,
                recyclerView = page.recentGrid,
                onClick = { path -> openRecentPhoto(path) },
                // po zmazaní sa Fotky prenačítajú (kôš/DB mohli zmeniť aj ďalšie údaje);
                // post() — nech sa obsah nemení uprostred odoberacej animácie
                onDeleted = { page.recentGrid.post { state.libraryChanged() } },
                // premenovanie / odkrytie / otočenie / oprava dátumu — Fotky sa načítajú nanovo
                // (zmenená cesta aj dátum môžu zmeniť poradie)
                onChanged = {
                    page.recentGrid.post {
                        state.photos.invalidate()
                        loadPhotos()
                    }
                },
            )
        }
        cap.onLoaded(list.size)
    }

    // listovanie v prehliadači ostane uzavreté v zozname Fotky
    private fun openRecentPhoto(path: String) {
        PathTransfer.forViewer = state.recentPaths
        Intent(activity, ViewPagerActivity::class.java).apply {
            putExtra(PATH, path)
            putExtra(SKIP_AUTHENTICATION, true)
            putExtra(SHOW_ALL, false)
            activity.startActivity(this)
        }
    }
}
