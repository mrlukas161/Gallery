package org.fossify.gallery.spherecore

/**
 * Udržanie Java obalov OpenCV (Mat, SIFT, BFMatcher…) nažive počas natívneho volania.
 *
 * Obal drží len číslo `nativeObj`; po jeho prečítaní ho JIT/ART môže považovať za mŕtvy a finalizér
 * zmaže natívny objekt, kým nad ním ešte beží natívny kód (pád SIGSEGV v SIFT.detectAndCompute pri
 * viacerých vláknach). `java.lang.ref.Reference.reachabilityFence` je na Androide až od API 28 (minSdk je 26),
 * preto zápis do volatile poľa: objekt musí byť dosiahnuteľný až do tohto bodu.
 * Pre Mat stačí zavolať `release()` až po natívnom volaní (to je tiež použitie objektu).
 */
internal object Native {
    @Volatile
    private var sink: Any? = null

    fun keepAlive(o: Any?) {
        sink = o
        sink = null
    }
}
