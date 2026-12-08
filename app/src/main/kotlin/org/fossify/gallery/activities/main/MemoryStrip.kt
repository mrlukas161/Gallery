package org.fossify.gallery.activities.main

import android.view.View
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.gallery.R
import org.fossify.gallery.activities.SimpleActivity
import org.fossify.gallery.databinding.PageRecentBinding
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.Destinations
import org.fossify.gallery.helpers.Memories

/**
 * Pevný pás nad mriežkou Fotiek (D12, A39): kompaktná karta Spomienka s odkazom „Všetky ›", alebo – keď žiadna
 * spomienka nie je – úzky odkaz „Všetky spomienky ›". Výpočet je presunutá karta Spomienky z bývalého Domova:
 * Memories.build() prechádza celý MediaStore (a geo.db), preto beží výhradne na pozadí a výsledok sa drží
 * HOME_MEMORIES_MIN_INTERVAL (brzda je v MainScreenState).
 */
class MemoryStrip(
    private val activity: SimpleActivity,
    private val page: PageRecentBinding,
    private val state: MainScreenState,
) {
    fun bind() {
        val openMemories = View.OnClickListener { activity.startActivity(Destinations.memories(activity)) }
        page.photosMemoryCard.setOnClickListener(openMemories)
        page.photosMemoriesAll.setOnClickListener(openMemories)
        page.photosMemoriesLink.setOnClickListener(openMemories)
        show(state.memoryList)
    }

    fun refresh() {
        val cache = state.memories
        val showHidden = activity.config.shouldShowHidden
        if (cache.running || !cache.needsRefresh(System.currentTimeMillis(), showHidden)) {
            return
        }

        val generation = cache.start()
        ensureBackgroundThread {
            val memories = try {
                Memories.build(activity)
            } catch (ignored: Throwable) {
                emptyList()
            }

            activity.runOnUiThread {
                // spomienka zo stavu pred zmenou viditeľnosti sa neukáže, karta na obrazovke ju vypočíta znova
                val now = System.currentTimeMillis()
                if (state.finish(cache, generation, showHidden, activity.config.shouldShowHidden, now)) {
                    state.memoryList = memories
                    if (!activity.isDestroyed && !activity.isFinishing) {
                        show(memories)
                    }
                }
            }
        }
    }

    /** Zmena viditeľnosti: spomienka zo starého stavu preč hneď; ukáže sa až nový výsledok. */
    fun clear() {
        state.memoryList = null
        show(null)
    }

    fun updateColors(textColor: Int) {
        page.photosMemoryIcon.applyColorFilter(textColor)
    }

    // karta sa ukáže, len keď sa niečo našlo; prvá (najvyššie zoradená) spomienka — podtitulok už obsahuje počet fotiek
    private fun show(memories: List<Memories.Memory>?) {
        val first = memories?.firstOrNull()
        page.photosMemoryRow.beVisibleIf(first != null)
        page.photosMemoriesLink.beVisibleIf(first == null)
        if (first != null) {
            page.photosMemorySummary.text =
                activity.getString(R.string.b1_home_memories_summary, first.title, first.subtitle)
        }
    }
}
