package org.fossify.gallery.activities.main

import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.gallery.R
import org.fossify.gallery.databinding.PageRecentBinding
import org.fossify.gallery.helpers.RecentPaths
import java.util.Locale

/**
 * Veta o strope Fotiek (A24, A39): „Najnovších 3 000 fotiek a videí. Staršie nájdeš v Priečinkoch." Je to
 * prekrytie na spodku oblasti mriežky (adaptér sa nemení), viditeľné len keď je strop dosiahnutý a mriežka je
 * posunutá na koniec. Mriežka dostane raz navyše spodné odsadenie rovné výške vety ([onCapReached] – rieši
 * MainActivity na tom istom mieste ako odsadenie pod lištou), takže sa pri ukázaní vety veľkosť nemení.
 */
class PhotosCap(
    private val page: PageRecentBinding,
    private val state: MainScreenState,
    private val onCapReached: () -> Unit,
) {
    fun bind() {
        page.recentCap.text = page.root.context.getString(R.string.e1a_photos_cap, formatLimit(RecentPaths.LIMIT))
        page.recentGrid.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                update()
            }
        })
    }

    /** Po načítaní Fotiek: dosiahol zoznam strop? */
    fun onLoaded(count: Int) {
        state.photosCapReached = MainScreenRules.isCapReached(count, RecentPaths.LIMIT)
        if (state.photosCapReached) {
            onCapReached()
        }
        page.recentGrid.post { update() }
    }

    /** Zoznam Fotiek je preč (zmena viditeľnosti): veta sa skryje, kým nepríde nový výsledok. */
    fun clear() {
        state.photosCapReached = false
        page.recentCap.beGone()
    }

    fun update() {
        val grid = page.recentGrid
        val show = MainScreenRules.showCapSentence(state.photosCapReached, !grid.canScrollVertically(1))
        if (show) {
            // veta sedí nad spodnou lištou: rovnaké spodné odsadenie ako mriežka bez výšky samotnej vety
            val params = page.recentCap.layoutParams as ViewGroup.MarginLayoutParams
            val bottom = (grid.paddingBottom - page.recentCap.layoutParams.height).coerceAtLeast(0)
            if (params.bottomMargin != bottom) {
                params.bottomMargin = bottom
                page.recentCap.layoutParams = params
            }
        }
        page.recentCap.beVisibleIf(show)
    }

    // „3 000" – tisíce oddelené nezlomiteľnou medzerou (slovenský zápis)
    private fun formatLimit(limit: Int): String = String.format(Locale.ROOT, "%,d", limit).replace(',', ' ')
}
