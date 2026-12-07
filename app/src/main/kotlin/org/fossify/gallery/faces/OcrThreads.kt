package org.fossify.gallery.faces

import android.system.ErrnoException
import android.system.Os

// Tesseract (tesseract4android-openmp) na JEDNOM vlákne: zmerané je, že viac vlákien OpenMP nič nezrýchli
// a pri súbehu s ostatnými úlohami spomalí rozpoznávanie 4–10×. Premenné prostredia sa musia nastaviť
// PRED prvým načítaním natívnej knižnice Tesseractu (TessBaseAPI) — volá sa z OcrEngine.
object OcrThreads {
    // OMP_THREAD_LIMIT obmedzí aj miesta, kde si Tesseract počet vlákien určuje sám (num_threads)
    val ENV = mapOf("OMP_THREAD_LIMIT" to "1", "OMP_NUM_THREADS" to "1")

    @Volatile
    private var applied = false

    @Synchronized
    fun limit() {
        if (applied) return
        applied = true
        setAll { name, value ->
            try {
                Os.setenv(name, value, true)
            } catch (ignored: ErrnoException) {
            }
        }
    }

    // nastaví každú premennú (setenv dodá volajúci — v appke Os.setenv, v teste záznam volaní)
    internal fun setAll(setenv: (name: String, value: String) -> Unit) {
        for ((name, value) in ENV) setenv(name, value)
    }
}
