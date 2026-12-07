package org.fossify.gallery.helpers

import java.util.concurrent.CopyOnWriteArraySet

// Používateľ vypol „Automatické spracovanie" (Nastavenia → predvoľba auto_index) → poslucháči (bežiaca
// IndexingService zastaví automaticky spustené úlohy). Bez Android tried; keď služba nebeží, nie je
// zaregistrovaný nikto a notifyOff() nerobí nič (službu kvôli tomu nespúšťa).
object AutoIndexSwitch {
    private val off = CopyOnWriteArraySet<() -> Unit>()

    fun addOffListener(listener: () -> Unit) {
        off.add(listener)
    }

    fun removeOffListener(listener: () -> Unit) {
        off.remove(listener)
    }

    @Suppress("TooGenericExceptionCaught") // jeden poslucháč nesmie zablokovať ostatných
    fun notifyOff() {
        for (listener in off) {
            try {
                listener()
            } catch (ignored: RuntimeException) {
            }
        }
    }
}
