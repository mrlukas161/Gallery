package org.fossify.gallery.helpers

import android.content.Context
import android.os.PowerManager
import android.os.SystemClock

// Čiastočný wake lock spracovania knižnice (IndexingService): drží sa len kým služba naozaj spracúva
// a telefón je na nabíjačke (ProcessingPolicy.keepAwake), vždy s poistným časom. Kým spracovanie postupuje,
// obnovuje sa; pri odpojení nabíjačky, dokončení, zastavení, limite systému aj zničení služby sa hneď uvoľní.
class IndexWakeLock(context: Context) {
    private val appCtx = context.applicationContext
    private var lock: PowerManager.WakeLock? = null
    private var renewedAt = 0L

    val held: Boolean
        @Synchronized get() = lock?.isHeld == true

    // vráti true, ak sa zmenilo, či je wake lock držaný (notifikácia sa potom obnoví)
    @Synchronized
    fun update(processing: Boolean, charging: Boolean): Boolean {
        val before = held
        if (ProcessingPolicy.keepAwake(processing, charging)) acquire() else release()
        return before != held
    }

    @Synchronized
    fun release() {
        try {
            lock?.takeIf { it.isHeld }?.release()
        } catch (ignored: RuntimeException) {
        }
    }

    private fun acquire() {
        val now = SystemClock.elapsedRealtime()
        if (!ProcessingPolicy.renewWakeLock(held, now - renewedAt)) return
        try {
            val wl = lock ?: newLock()?.also { lock = it } ?: return
            // bez počítania referencií: ďalšie acquire len posunie poistný čas
            wl.acquire(ProcessingPolicy.WAKE_LOCK_TIMEOUT_MS)
            renewedAt = now
        } catch (ignored: RuntimeException) {
        }
    }

    private fun newLock(): PowerManager.WakeLock? =
        (appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, TAG)
            ?.apply { setReferenceCounted(false) }

    private companion object {
        const val TAG = "galeria:indexing"
    }
}
