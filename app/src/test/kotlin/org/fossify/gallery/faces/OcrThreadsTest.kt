package org.fossify.gallery.faces

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrThreadsTest {
    // L5: OpenMP Tesseractu obmedzené na jedno vlákno (aj miesta s vlastným num_threads cez OMP_THREAD_LIMIT)
    @Test
    fun openMpLimitedToSingleThread() {
        assertEquals(mapOf("OMP_THREAD_LIMIT" to "1", "OMP_NUM_THREADS" to "1"), OcrThreads.ENV)
    }
}
