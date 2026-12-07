package org.fossify.gallery.clip

import android.app.Activity
import android.content.Context
import android.content.Intent
import org.fossify.commons.extensions.toast
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.gallery.R
import org.fossify.gallery.activities.PhotoGridActivity
import org.fossify.gallery.helpers.PathTransfer
import org.fossify.gallery.helpers.Visibility

// „Nájsť podobné fotky" z prehliadača: vektor otvorenej fotky z clip.db (obrazový CLIP, bez prekladu dopytu)
// porovnaný s ostatnými fotkami. Výsledok (prvých TOP_N po filtri viditeľnosti, od najpodobnejšej, bez fotky
// samotnej) sa otvorí v mriežke PhotoGridActivity, ktorá drží poradie. Logika výberu: DescriptionLogic.similarTo.
object SimilarPhotos {
    const val TOP_N = 60

    // Položka v ponuke: len fotka (nie video) s vektorom v clip.db mimo zamknutého a vylúčeného priečinka.
    // Volať mimo hlavného vlákna (Room, .nomedia).
    fun available(context: Context, path: String, isVideo: Boolean): Boolean {
        if (isVideo || path.isEmpty()) return false
        val visibility = Visibility(context)
        if (!visibility.allows(path) || visibility.isLocked(path)) return false
        return try {
            ClipDatabase.getInstance(context).ClipDao().getByPath(path) != null
        } catch (ignored: Exception) {
            false
        }
    }

    // výpočet na pozadí, potom mriežka „Podobné fotky"
    fun open(activity: Activity, path: String) {
        val app = activity.applicationContext
        ensureBackgroundThread {
            val found = if (available(app, path, false)) {
                val visibility = Visibility(app)
                ClipSearch.similar(app, path, { visibility.isVisible(it) }, TOP_N)
            } else {
                emptyList()
            }
            activity.runOnUiThread {
                if (activity.isDestroyed || activity.isFinishing) return@runOnUiThread
                if (found.isEmpty()) {
                    activity.toast(R.string.hladanie_similar_none)
                    return@runOnUiThread
                }
                PathTransfer.forGrid = found
                activity.startActivity(
                    Intent(activity, PhotoGridActivity::class.java)
                        .putExtra(PhotoGridActivity.TITLE, activity.getString(R.string.hladanie_similar_title))
                )
            }
        }
    }
}
