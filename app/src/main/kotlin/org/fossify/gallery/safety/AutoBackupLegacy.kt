package org.fossify.gallery.safety

import android.content.Context
import android.util.Log
import org.fossify.gallery.family.PeopleBackupFormat
import java.io.IOException

// Zálohy bez metadát (z 0.67.x, ešte pred ich zavedením, 0.68): počty sa prečítajú z ich F6 a zdravie sa
// odvodí (AutoBackupGuard.derive), aby po vymazaní dát appky malo východisko aj prvé týždne na 0.68.
// Odvodené sa uložia do preferencií (AutoBackupMeta), takže sa F6 číta len raz. Nečitateľná F6 ostane
// bez metadát (AutoBackupGuard.isUnverified). Blokuje → len z pozadia.
object AutoBackupLegacy {
    private const val TAG = "AutoBackupLegacy"

    @Suppress("TooGenericExceptionCaught")
    fun withDerived(
        context: Context,
        backups: AutoBackupStore,
        items: List<AutoBackupStore.Item>,
        known: Map<String, AutoBackupHealth.Meta>,
    ): Map<String, AutoBackupHealth.Meta> {
        val counts = HashMap<String, Pair<Int, Int>>()
        items.filter { it.kind == AutoBackupNames.Kind.F6 }.forEach { item ->
            val stamp = AutoBackupNames.stampOf(item.name) ?: return@forEach
            if (known.containsKey(stamp) || counts.containsKey(stamp)) return@forEach
            try {
                backups.open(item).use { PeopleBackupFormat.read(it) }
                    ?.let { counts[stamp] = AutoBackupGuard.countsOf(it) }
            } catch (e: IOException) {
                Log.w(TAG, "zálohu ${item.name} sa nepodarilo prečítať", e)
            } catch (e: RuntimeException) {
                Log.w(TAG, "zálohu ${item.name} sa nepodarilo prečítať", e)
            }
        }
        val result = AutoBackupGuard.derive(known, counts)
        result.filterKeys { it !in known }.values.forEach { AutoBackupMeta.save(context, it) }
        return result
    }
}
