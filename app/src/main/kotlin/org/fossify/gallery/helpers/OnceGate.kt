package org.fossify.gallery.helpers

import java.util.concurrent.atomic.AtomicBoolean

// Brána „len raz“ pre drahé overenie, ktoré stačí spraviť pri prvom načítaní (napr. MapActivity: prechod
// MediaStore na zmazané fotky — ďalšie načítania po zmene filtra už nie). Bezpečná pre viac vlákien.
class OnceGate {
    private val passed = AtomicBoolean(false)

    // true len pri prvom volaní
    fun first(): Boolean = passed.compareAndSet(false, true)
}
