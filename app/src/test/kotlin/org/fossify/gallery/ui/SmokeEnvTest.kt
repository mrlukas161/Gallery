package org.fossify.gallery.ui

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

// Poistka sama: SmokeEnv.settle musí počkať na obyčajné vlákno (ako ensureBackgroundThread) aj na jeho
// runOnUiThread a neskorá výnimka na pozadí sa nesmie stratiť – ani keď vlákno prežije koniec testu.
@RunWith(RobolectricTestRunner::class)
class SmokeEnvTest {

    private lateinit var app: Application
    private val release = CountDownLatch(1)

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        SmokeEnv.setUp(app)
    }

    @After
    fun tearDown() {
        release.countDown()
        SmokeEnv.tearDown()
    }

    @Test
    fun settlePockaNaVlaknoAJehoCallbackNaHlavnomVlakne() {
        val ran = AtomicBoolean(false)
        Thread {
            Thread.sleep(LATE_MS)
            Handler(Looper.getMainLooper()).post { ran.set(true) }
        }.start()
        SmokeEnv.idle()
        assertEquals(emptyList<String>(), SmokeEnv.settle())
        assertTrue("callback z vlákna na pozadí sa nespustil", ran.get())
    }

    @Test
    fun neskoraVynimkaNaPozadiZhodiTest() {
        Thread {
            Thread.sleep(LATE_MS)
            error("pád na pozadí")
        }.start()
        val failure = assertThrows(AssertionError::class.java) { SmokeEnv.assertNoBackgroundCrash("skúška") }
        assertTrue(failure.message.orEmpty(), "pád na pozadí" in failure.message.orEmpty())
    }

    @Test
    fun vynimkaVCallbackuNaHlavnomVlakneSaPrejavi() {
        Thread {
            Thread.sleep(LATE_MS)
            Handler(Looper.getMainLooper()).post { error("pád v runOnUiThread") }
        }.start()
        val failure = assertThrows(RuntimeException::class.java) { SmokeEnv.settle() }
        val messages = generateSequence<Throwable>(failure) { it.cause }.map { it.message }.toList()
        assertTrue(messages.toString(), "pád v runOnUiThread" in messages)
    }

    @Test
    fun vlaknoPoLimiteSaVypiseAJehoVynimkaSaNestrati() {
        val worker = Thread({
            release.await(TimeUnit.SECONDS.toMillis(WAIT_S), TimeUnit.MILLISECONDS)
            error("pád po limite")
        }, "poistka-dlhe-vlakno")
        worker.start()
        assertEquals(listOf("poistka-dlhe-vlakno"), SmokeEnv.settle(timeoutMs = SHORT_TIMEOUT_MS))
        release.countDown()
        worker.join()
        // ďalší test (setUp) výnimku nahlási, nezahodí ju
        val failure = assertThrows(AssertionError::class.java) { SmokeEnv.setUp(app) }
        assertTrue(failure.message.orEmpty(), "predošlého testu" in failure.message.orEmpty())
        assertTrue(failure.message.orEmpty(), "pád po limite" in failure.message.orEmpty())
    }

    private companion object {
        const val LATE_MS = 400L
        const val SHORT_TIMEOUT_MS = 300L
        const val WAIT_S = 10L
    }
}
