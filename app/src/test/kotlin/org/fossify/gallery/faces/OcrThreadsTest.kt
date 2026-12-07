package org.fossify.gallery.faces

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrThreadsTest {
    // L5: pred načítaním Tesseractu sa nastavia obe premenné OpenMP na jedno vlákno (OMP_THREAD_LIMIT
    // obmedzí aj miesta s vlastným num_threads), každá práve raz
    @Test
    fun setsBothOpenMpVariablesToOneThread() {
        val set = ArrayList<Pair<String, String>>()
        OcrThreads.setAll { name, value -> set.add(name to value) }
        assertEquals(listOf("OMP_THREAD_LIMIT" to "1", "OMP_NUM_THREADS" to "1"), set)
    }
}
