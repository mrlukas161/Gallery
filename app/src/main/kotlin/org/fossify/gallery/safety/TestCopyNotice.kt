package org.fossify.gallery.safety

import android.app.Activity
import android.content.Context
import android.widget.ScrollView
import android.widget.TextView
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.gallery.R

// Jednorazové upozornenie „Skúšobná kópia“ (TestCopy). MainActivity ho volá pred uvítaním pri prvom
// spustení: v ostrej appke sa hneď pokračuje (`then`), v skúšobnej kópii sa najprv ukáže dialóg a uvítanie
// príde až po „Rozumiem“. Zapamätá sa až po potvrdení — keď sa aktivita medzitým zavrie, ukáže sa znova.
object TestCopyNotice {
    private const val PREFS = "galeria_test_copy"
    private const val KEY_SHOWN = "notice_shown"
    private const val DIALOG_PADDING_DP = 20

    fun showThen(activity: Activity, then: () -> Unit) {
        val prefs = lazy { activity.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
        if (!TestCopy.shouldShowNotice(activity.packageName) { prefs.value.getBoolean(KEY_SHOWN, false) }) {
            then()
            return
        }
        if (activity.isDestroyed || activity.isFinishing) return
        val padding = (activity.resources.displayMetrics.density * DIALOG_PADDING_DP).toInt()
        val view = TextView(activity).apply {
            setText(R.string.skuska_notice_message)
            setTextColor(activity.getProperTextColor())
            setPadding(padding, padding, padding, 0)
        }
        val scroll = ScrollView(activity).apply { addView(view) }
        val builder = activity.getAlertDialogBuilder()
            .setCancelable(false)
            .setPositiveButton(R.string.skuska_notice_ok) { _, _ ->
                prefs.value.edit().putBoolean(KEY_SHOWN, true).apply()
                then()
            }
        activity.setupDialogStuff(scroll, builder, R.string.skuska_notice_title, cancelOnTouchOutside = false)
    }
}
