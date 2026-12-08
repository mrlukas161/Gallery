package org.fossify.gallery.activities.main

import android.view.View
import android.view.ViewGroup
import org.fossify.commons.views.MyRecyclerView
import org.fossify.commons.views.MySearchMenu
import org.fossify.gallery.adapters.DirectoryAdapter

/**
 * Karta Priečinky – tenký obal nad dnešným kódom priečinkov v MainActivity (OD-1, kód sa nepresúva). Načítanie
 * priečinkov, predvolený priečinok a „Zobraziť obsah všetkých priečinkov" rieši MainActivity v onResume
 * (`tryLoadGallery`) na každej karte ako doteraz. Pri výbere pre inú appku je to jediná karta. Nad mriežkou je
 * riadok Zbierky ([CollectionsRow], E1a krok 2).
 */
class FoldersTab(
    override val root: View,
    private val grid: MyRecyclerView,
    private val searchMenu: MySearchMenu,
    private val adapter: () -> DirectoryAdapter?,
    private val collections: CollectionsRow,
) : MainTabPage {
    override val tab = MainTab.FOLDERS

    // poslucháčov priečinkov nastavuje MainActivity (kód priečinkov ostáva tam)
    override fun bind() = Unit

    // priečinky načítava MainActivity v onResume (tryLoadGallery) na každej karte; riadok Zbierky premietne
    // posledný stav z dokončeného načítania (nič nové sa kvôli nemu nepočíta)
    override fun onShown(first: Boolean) {
        collections.refresh()
    }

    // odchod z karty ukončí výber viacerých a zavrie otvorený filter priečinkov (B4a)
    override fun onHidden() {
        adapter()?.finishActMode()
        if (searchMenu.isSearchOpen) {
            searchMenu.closeSearch()
        }
    }

    override fun onReselected() {
        grid.smoothScrollToPosition(0)
    }

    // farby mriežky priečinkov rieši MainActivity (adaptér a posuvník) ako doteraz
    override fun updateColors(textColor: Int, cardColor: Int) = Unit

    override fun paddedScrollViews(): List<ViewGroup> = listOf(grid)
}
