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
 * Karta Hľadať: z bývalého Preskúmať karty Ľudia a Miesta. Dokumenty, Špeciálne fotky a Obľúbené sú od E1a
 * kroku 2 čipy v riadku Zbierky na Priečinkoch.
 *
 * Číslo má len karta Ľudia a len cez FaceVisibility (pravidlo 2, A16) – Miesta sa počítajú mimo spoločného
 * filtra viditeľnosti, preto sú bez čísla. Počet sa počíta len v [onShown] s brzdou (nie v [bind], B9).
 */
class SearchTab(
    private val activity: SimpleActivity,
    private val page: PageSearchBinding,
    private val state: MainScreenState,
) : MainTabPage {
    override val tab = MainTab.SEARCH
    override val root: View get() = page.root

    override fun bind() {
        page.searchPeople.setOnClickListener { activity.startActivity(Destinations.people(activity)) }
        page.searchPlaces.setOnClickListener { activity.startActivity(Destinations.places(activity)) }
    }

    override fun onShown(first: Boolean) {
        val showHidden = activity.config.shouldShowHidden
        state.syncShowHidden(showHidden)
        val cache = state.searchCounts
        if (cache.running || !cache.needsRefresh(System.currentTimeMillis(), showHidden)) {
            return
        }

        val generation = cache.start()
        ensureBackgroundThread {
            // pojmenované osoby s aspoň jednou viditeľnou tvárou (FaceVisibility skryje zamknuté aj vylúčené)
            val people = try {
                FaceVisibility(activity).filterPersons(PeopleActivity.loadPersons(activity))
                    .count { !it.name.isNullOrBlank() && !it.photosMissing }
            } catch (ignored: Throwable) {
                -1
            }

            activity.runOnUiThread {
                // počet zo stavu pred zmenou viditeľnosti sa neukáže, karta na obrazovke ho vypočíta znova
                val now = System.currentTimeMillis()
                val current = state.finish(cache, generation, showHidden, activity.config.shouldShowHidden, now)
                if (current && !activity.isDestroyed && !activity.isFinishing) {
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
        listOf(page.searchPeople, page.searchPlaces).forEach { it.setCardBackgroundColor(cardColor) }
        listOf(page.searchPeopleIcon, page.searchPlacesIcon).forEach { it.applyColorFilter(textColor) }
    }

    override fun paddedScrollViews(): List<ViewGroup> = listOf(page.root)
}
