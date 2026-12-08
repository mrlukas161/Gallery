package org.fossify.gallery.activities.main

import android.view.View
import android.view.ViewGroup
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.gallery.R
import org.fossify.gallery.activities.PeopleActivity
import org.fossify.gallery.activities.SimpleActivity
import org.fossify.gallery.databinding.PageSearchBinding
import org.fossify.gallery.extensions.config
import org.fossify.gallery.faces.FaceVisibility
import org.fossify.gallery.helpers.Destinations

/**
 * Karta Hľadať: z bývalého Preskúmať karty Ľudia a Miesta; do kroku 2 dočasne aj Dokumenty, Špeciálne fotky
 * a Obľúbené (A36: ťuk = virtuálny priečinok ako dlaždica bývalého Domova, [openFavorites]).
 *
 * Číslo má len karta Ľudia a len cez FaceVisibility (pravidlo 2, A16) – Miesta a Dokumenty sa počítajú mimo
 * spoločného filtra viditeľnosti a počet Špeciálnych fotiek sa filtruje len v čase skenu (A31), preto sú bez
 * čísla. Počet sa počíta len v [onShown] s brzdou (nie v [bind], B9).
 */
class SearchTab(
    private val activity: SimpleActivity,
    private val page: PageSearchBinding,
    private val state: MainScreenState,
    private val openFavorites: () -> Unit,
) : MainTabPage {
    override val tab = MainTab.SEARCH
    override val root: View get() = page.root

    override fun bind() {
        page.searchPeople.setOnClickListener { activity.startActivity(Destinations.people(activity)) }
        page.searchPlaces.setOnClickListener { activity.startActivity(Destinations.places(activity)) }
        page.searchDocs.setOnClickListener { activity.startActivity(Destinations.docs(activity)) }
        page.searchSpecial.setOnClickListener { activity.startActivity(Destinations.special(activity)) }
        page.searchFavorites.setOnClickListener { openFavorites() }
    }

    override fun onShown(first: Boolean) {
        val showHidden = activity.config.shouldShowHidden
        state.syncShowHidden(showHidden)
        val cache = state.searchCounts
        if (cache.running || !cache.needsRefresh(System.currentTimeMillis(), showHidden)) {
            return
        }

        cache.running = true
        ensureBackgroundThread {
            // pojmenované osoby s aspoň jednou viditeľnou tvárou (FaceVisibility skryje zamknuté aj vylúčené)
            val people = try {
                FaceVisibility(activity).filterPersons(PeopleActivity.loadPersons(activity))
                    .count { !it.name.isNullOrBlank() && !it.photosMissing }
            } catch (ignored: Throwable) {
                -1
            }

            activity.runOnUiThread {
                cache.running = false
                cache.stamp(System.currentTimeMillis(), showHidden)
                if (!activity.isDestroyed && !activity.isFinishing) {
                    // bez viditeľnej osoby (alebo pri chybe) ostane popis karty bez čísla
                    page.searchPeopleSub.text = if (people > 0) {
                        activity.resources.getQuantityString(R.plurals.a1_explore_people_count, people, people)
                    } else {
                        activity.getString(R.string.explore_people_sub)
                    }
                }
            }
        }
    }

    // počty sa pri návrate do appky obnovia s rovnakou brzdou ako pri prepnutí karty
    override fun onResume() {
        onShown(first = false)
    }

    override fun onReselected() {
        page.root.smoothScrollTo(0, 0)
    }

    override fun updateColors(textColor: Int, cardColor: Int) {
        listOf(page.searchPeople, page.searchPlaces, page.searchDocs, page.searchSpecial, page.searchFavorites)
            .forEach { it.setCardBackgroundColor(cardColor) }
        listOf(
            page.searchPeopleIcon, page.searchPlacesIcon, page.searchDocsIcon, page.searchSpecialIcon,
            page.searchFavoritesIcon,
        ).forEach { it.applyColorFilter(textColor) }
    }

    override fun paddedScrollViews(): List<ViewGroup> = listOf(page.root)
}
