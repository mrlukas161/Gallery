package org.fossify.gallery.activities.main

import android.content.res.ColorStateList
import android.os.Environment
import com.google.android.material.chip.Chip
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.helpers.FAVORITES
import org.fossify.gallery.R
import org.fossify.gallery.activities.SimpleActivity
import org.fossify.gallery.databinding.ActivityMainBinding
import org.fossify.gallery.extensions.config
import org.fossify.gallery.extensions.openRecycleBin
import org.fossify.gallery.helpers.Destinations
import java.io.File

/**
 * Riadok Zbierky nad mriežkou Priečinkov (E1a krok 2). Ktoré čipy ukázať, rozhoduje [CollectionsRules]; riadok
 * stav len premieta a ťuky vedie tam, kam doteraz viedli staré vstupy:
 * Obľúbené a Sféry ako ťuk na priečinok v mriežke ([openFolder] = `MainActivity.itemClicked`, nesie kontrolu
 * zámku aj výsledok výberu), Dokumenty a Špeciálne fotky cez [Destinations], Kôš cez `openRecycleBin`.
 *
 * Čipy závislé od zoznamu priečinkov (Obľúbené, Sféry, Kôš) sa menia len po dokončenom načítaní ([showLoaded]);
 * medzi behmi ostávajú v poslednom stave a pred prvým dokončeným behom nie sú vidno. Kvôli čipom sa nič
 * neskenuje ani nečíta z databázy.
 */
class CollectionsRow(
    private val activity: SimpleActivity,
    private val binding: ActivityMainBinding,
    private val openFolder: (String) -> Unit,
) {
    private var loaded: CollectionsRules.Loaded? = null

    private val chips: Map<CollectionsRules.Chip, Chip>
        get() = mapOf(
            CollectionsRules.Chip.FAVORITES to binding.collectionsFavorites,
            CollectionsRules.Chip.DOCS to binding.collectionsDocs,
            CollectionsRules.Chip.SPECIAL to binding.collectionsSpecial,
            CollectionsRules.Chip.SPHERES to binding.collectionsSpheres,
            CollectionsRules.Chip.RECYCLE_BIN to binding.collectionsRecycleBin,
        )

    fun bind() {
        binding.collectionsFavorites.setOnClickListener { openFolder(FAVORITES) }
        binding.collectionsDocs.setOnClickListener { activity.startActivity(Destinations.docs(activity)) }
        binding.collectionsSpecial.setOnClickListener { activity.startActivity(Destinations.special(activity)) }
        // skratka na priečinok Sféry, ktorý v mriežke ostáva – rovnako ako ťuk naň
        binding.collectionsSpheres.setOnClickListener { loaded?.sphere?.let { openFolder(it.path) } }
        binding.collectionsRecycleBin.setOnClickListener { activity.openRecycleBin() }
        chips.values.forEach { it.contentDescription = it.text }
        refresh()
    }

    /** Viditeľnosť celého riadku (výber pre inú appku, otvorený filter, podpriečinok). */
    fun setRowVisible(visible: Boolean) {
        binding.collectionsRow.beVisibleIf(visible)
    }

    /** Výsledok dokončeného behu načítania priečinkov. */
    fun showLoaded(state: CollectionsRules.Loaded) {
        loaded = state
        refresh()
    }

    /** Premietne posledný vypočítaný stav (aj pri ukázaní karty). */
    fun refresh() {
        val visible = CollectionsRules.chips(loaded, activity.config.useRecycleBin)
        chips.forEach { (chip, view) -> view.beVisibleIf(chip in visible) }
        showSphereCount(loaded?.sphere)
    }

    fun updateColors(textColor: Int, backgroundColor: Int) {
        val text = ColorStateList.valueOf(textColor)
        chips.values.forEach {
            it.chipBackgroundColor = ColorStateList.valueOf(backgroundColor)
            it.chipStrokeColor = ColorStateList.valueOf(textColor.adjustAlpha(CHIP_STROKE_ALPHA))
            it.chipIconTint = text
            it.setTextColor(text)
        }
    }

    // čip Sféry má počet položiek priečinka zo zoznamu; čítačka obrazovky prečíta názov aj počet
    private fun showSphereCount(sphere: CollectionsRules.Folder?) {
        val name = activity.getString(R.string.e1a_collections_spheres)
        val view = binding.collectionsSpheres
        if (sphere == null) {
            view.text = name
            view.contentDescription = name
            return
        }

        val count = sphere.mediaCount
        view.text = activity.getString(R.string.e1a_collections_count, name, count)
        view.contentDescription =
            activity.resources.getQuantityString(R.plurals.e1a_collections_items, count, name, count)
    }

    companion object {
        private const val CHIP_STROKE_ALPHA = 0.3f

        // priečinok, do ktorého ukladá guľové fotky snímanie Sféry (sphere/SphereStitchService: Pictures/Sfera)
        private const val SPHERE_FOLDER = "Sfera"

        /** Cesta priečinka Sféry na hlavnom úložisku. */
        @Suppress("DEPRECATION")
        fun spherePath(): String =
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), SPHERE_FOLDER).path
    }
}
