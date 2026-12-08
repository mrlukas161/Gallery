package org.fossify.gallery.helpers

import androidx.annotation.StringRes
import org.fossify.gallery.R

/**
 * Stavový text na spodku Miest (titulok je vždy „Miesta“). Prázdna mapa má prednosť; inak text povie,
 * že mapa ukazuje len výsledky hľadania (body z Hľadania osôb) alebo má zapnutý filter. Bez obmedzenia nič.
 */
object MapStatus {
    @StringRes
    fun textRes(empty: Boolean, results: Boolean, filtered: Boolean): Int? = when {
        empty -> R.string.c4_map_empty
        results && filtered -> R.string.e2a_map_status_results_filter
        results -> R.string.e2a_map_status_results
        filtered -> R.string.e2a_map_status_filter
        else -> null
    }
}
