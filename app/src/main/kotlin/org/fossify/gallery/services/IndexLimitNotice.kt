package org.fossify.gallery.services

import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.fossify.gallery.R
import org.fossify.gallery.helpers.ProcessingPolicy.Interruption.LimitResume

// Spracovanie knižnice prerušené denným limitom Androidu (onTimeout služby typu dataSync: 6 h za 24 h).
// Príznak s časom v SharedPreferences (pri ďalšom otvorení appky sa pokračuje hneď, maže sa pri štarte behu)
// a bežné oznámenie, ktoré sa zruší ťuknutím a otvorí appku (otvorenie limit vynuluje). Nie je to chyba.
internal object IndexLimitNotice {
    private const val PREFS = "galeria_faces"
    private const val KEY_PAUSED_AT = "index_limit_paused_at"
    private const val NOTIF_ID = 49241

    fun mark(context: Context) {
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong(KEY_PAUSED_AT, System.currentTimeMillis())
                .apply()
        } catch (ignored: RuntimeException) {
        }
    }

    // prerušené limitom a ešte nepokračovalo (pri vypnutom automatickom spracovaní sa samo nepokračuje)
    fun isPaused(context: Context): Boolean = try {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getBoolean("auto_index", true) && prefs.getLong(KEY_PAUSED_AT, 0L) > 0L
    } catch (ignored: RuntimeException) {
        false
    }

    // beh sa znova spustil — príznak aj prípadné oznámenie už neplatia
    fun clear(context: Context) {
        try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (!prefs.contains(KEY_PAUSED_AT)) return
            prefs.edit().remove(KEY_PAUSED_AT).apply()
            NotificationManagerCompat.from(context).cancel(NOTIF_ID)
        } catch (ignored: RuntimeException) {
        }
    }

    // len ak sú oznámenia povolené; nie trvalé, ťuknutie ho zruší. resume = čo sa po otvorení appky naozaj
    // stane (ProcessingPolicy.Interruption.limitResume): pokračuje sa hneď, pri nabíjaní, alebo text radí
    // spustiť spracovanie znova
    fun show(context: Context, channelId: String, open: PendingIntent?, resume: LimitResume) {
        try {
            val nm = NotificationManagerCompat.from(context)
            if (!nm.areNotificationsEnabled()) return
            val text = context.getString(
                when (resume) {
                    LimitResume.RESUMES -> R.string.spr_limit_notif_text
                    LimitResume.AT_CHARGING -> R.string.spr_limit_notif_text_charging
                    LimitResume.MANUAL -> R.string.spr_limit_notif_text_manual
                },
            )
            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.stat_notify_sync)
                .setContentTitle(context.getString(R.string.spr_limit_notif_title))
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setContentIntent(open)
                .build()
            nm.notify(NOTIF_ID, notification)
        } catch (ignored: SecurityException) {
            // bez povolenia na oznámenia (Android 13+)
        } catch (ignored: RuntimeException) {
        }
    }
}
