package org.fossify.gallery.dialogs

import android.app.Activity
import android.widget.TextView
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.gallery.R
import org.fossify.gallery.helpers.IndexStartFlow
import org.fossify.gallery.helpers.IndexStatus

/**
 * Rozpis spracovania knižnice podľa úloh – JEDEN spoločný dialóg pre riadok Spracovanie knižnice v Nastaveniach
 * aj vo Viac (A34). Popri „OK" má tlačidlo „Spracovať všetko": ide cez [IndexStartFlow] druhu „všetko" so všetkými
 * jeho vetvami (model, mobilné dáta, ľahký profil). Tlačidlo je tam vždy – `TASK_ALL` spustí len to, čo ešte
 * nebeží, a čo čaká vo fronte služby, zvonka nevidno. [onStarted] sa zavolá po spustení služby.
 *
 * Volanie: `IndexDetailDialog.show(activity) { refreshStatus() }`
 */
object IndexDetailDialog {

    fun show(activity: Activity, onStarted: () -> Unit = {}) {
        ensureBackgroundThread {
            val total = IndexStatus.photoCount(activity)
            val items = IndexStatus.all(activity, total)
            val detail = items.joinToString("\n") {
                val line = activity.getString(
                    R.string.index_detail_line, activity.getString(it.titleRes), it.percent, it.done, it.total,
                )
                if (it.modelMissing) line + activity.getString(R.string.a3_index_detail_model_missing) else line
            }
            activity.runOnUiThread {
                if (activity.isDestroyed || activity.isFinishing) return@runOnUiThread
                val pad = (activity.resources.displayMetrics.density * DIALOG_PADDING_DP).toInt()
                val tv = TextView(activity).apply {
                    text = detail
                    setTextColor(activity.getProperTextColor())
                    setPadding(pad, pad, pad, 0)
                }
                activity.getAlertDialogBuilder()
                    .setPositiveButton(R.string.e2a_index_detail_process_all) { _, _ ->
                        IndexStartFlow.start(activity, IndexStartFlow.Request.all(), onStarted)
                    }
                    .setNegativeButton(org.fossify.commons.R.string.ok, null)
                    .apply {
                        activity.setupDialogStuff(tv, this, R.string.index_detail_title)
                    }
            }
        }
    }

    private const val DIALOG_PADDING_DP = 20
}
