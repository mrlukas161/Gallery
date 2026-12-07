package org.fossify.gallery.safety

import android.app.Activity
import android.content.Context
import android.widget.ScrollView
import android.widget.TextView
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.gallery.R

// Jednorazové upozornenie „Skúšobná kópia“ (TestCopy). MainActivity ho volá namiesto uvítania pri prvom
// spustení: v ostrej appke sa hneď pokračuje uvítaním (`then`) bez čítania preferencií. V skúšobnej kópii sa
// ukáže len toto upozornenie a uvítanie s „Spustiť spracovanie“ sa vynechá (TestCopy.showsIntro).
// Zapamätá sa až po „Rozumiem“ — keď sa aktivita medzitým zavrie, ukáže sa znova.
object TestCopyNotice {
    private const val PREFS = "galeria_test_copy"
    private const val KEY_SHOWN = "notice_shown"
    private const val DIALOG_PADDING_DP = 20

    // preferencie automatického spracovania (IndexingService, MainActivity, Nastavenia)
    private const val INDEX_PREFS = "galeria_faces"
    private const val KEY_AUTO_INDEX = "auto_index"

    // App.onCreate (pred akoukoľvek obrazovkou): v skúšobnej kópii predvolene vypne automatické spracovanie
    fun applyDefaults(context: Context) {
        try {
            val prefs = lazy { context.getSharedPreferences(INDEX_PREFS, Context.MODE_PRIVATE) }
            if (TestCopy.shouldDisableAutoIndex(context.packageName) { prefs.value.contains(KEY_AUTO_INDEX) }) {
                prefs.value.edit().putBoolean(KEY_AUTO_INDEX, false).apply()
            }
        } catch (ignored: Throwable) {
        }
    }

    fun showThen(activity: Activity, then: () -> Unit) {
        if (TestCopy.showsIntro(activity.packageName)) {
            then()
            return
        }
        val prefs = activity.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!TestCopy.shouldShowNotice(activity.packageName) { prefs.getBoolean(KEY_SHOWN, false) }) return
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
                prefs.edit().putBoolean(KEY_SHOWN, true).apply()
            }
        activity.setupDialogStuff(scroll, builder, R.string.skuska_notice_title, cancelOnTouchOutside = false)
    }
}
