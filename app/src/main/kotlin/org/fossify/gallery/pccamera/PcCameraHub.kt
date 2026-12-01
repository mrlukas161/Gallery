package org.fossify.gallery.pccamera

import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

// Spojka medzi obrazovkou „Fotoaparát pre PC“ (PcCameraActivity, kamera beží len kým je otvorená v popredí) a Serverom
// pre PC (ServerCamera, vlákna NanoHTTPD). Obe sú v tom istom procese. Bez Androidu (testy PcCameraHubTest).
// - obrazovka sa pripojí (attach) s objektom Camera a priebežne posiela náhľadové snímky (publish);
// - server čaká na novšiu snímku (awaitFrame, long-poll) a fotí (shoot, vždy len jedna fotka naraz);
// - náhľad sa kóduje len kým sa naň PC naozaj pozerá (wantsFrames: požiadavka za posledných VIEWER_TTL_MS).
class PcCameraHub(private val clock: () -> Long = { System.currentTimeMillis() }) {

    // obrazovka s fotoaparátom (volá sa z vlákna servera)
    interface Camera {
        val info: Info

        // odfotí a uloží do galérie; vráti content:// adresu uloženej fotky, chyba = Failure
        fun shoot(timeoutMs: Long): String
    }

    // frameW/H = rozmery náhľadu po otočení, photoW/H = rozlíšenie fotky (0 = zatiaľ nevedno)
    data class Info(
        val frameW: Int = 0,
        val frameH: Int = 0,
        val photoW: Int = 0,
        val photoH: Int = 0,
        val front: Boolean = false,
    )

    class Frame(val seq: Long, val jpeg: ByteArray, val at: Long)

    // code = kód chyby pre API (camera_closed, camera_busy, shot_timeout, shot_failed)
    class Failure(val code: String) : Exception(code)

    private val lock = ReentrantLock()
    private val changed = lock.newCondition()
    private var cam: Camera? = null
    private var frame: Frame? = null
    private var seq = 0L
    private var lastViewer = 0L
    private var shooting = false

    @Volatile
    var shots = 0
        private set

    val isOpen: Boolean get() = lock.withLock { cam != null }

    fun info(): Info? = lock.withLock { cam?.info }

    fun attach(c: Camera) = lock.withLock {
        cam = c
        frame = null
        changed.signalAll()
    }

    // len ak je pripojená práve táto obrazovka (stará inštancia po návrate nesmie odpojiť novú)
    fun detach(c: Camera) = lock.withLock {
        if (cam === c) {
            cam = null
            frame = null
            changed.signalAll()
        }
    }

    fun publish(jpeg: ByteArray) = lock.withLock {
        if (cam != null) {
            frame = Frame(++seq, jpeg, clock())
            changed.signalAll()
        }
    }

    // PC sa pozerá (požiadavka na snímku alebo stav) -> obrazovka kóduje náhľad
    fun noteViewer() = lock.withLock { lastViewer = clock() }

    fun wantsFrames(): Boolean = lock.withLock { lastViewer != 0L && clock() - lastViewer < VIEWER_TTL_MS }

    // snímka novšia ako `after` (číslo snímky, ktorú klient už má); null = do timeoutMs nová neprišla.
    // Zatvorená obrazovka = Failure(camera_closed).
    fun awaitFrame(after: Long, timeoutMs: Long): Frame? {
        lock.withLock {
            lastViewer = clock()
            var leftNs = TimeUnit.MILLISECONDS.toNanos(timeoutMs)
            while (true) {
                if (cam == null) throw Failure(CLOSED)
                val f = frame
                // after > seq = klient si pamätá číslo z predošlého behu appky -> hneď posledná snímka
                if (f != null && (f.seq > after || after > seq)) return f
                if (leftNs <= 0L) return null
                leftNs = changed.awaitNanos(leftNs)
            }
        }
    }

    // vždy len jedna fotka naraz (druhá požiadavka počas fotenia = camera_busy)
    fun shoot(timeoutMs: Long): String {
        val c = lock.withLock {
            val c = cam ?: throw Failure(CLOSED)
            if (shooting) throw Failure(BUSY)
            shooting = true
            lastViewer = clock()
            c
        }
        try {
            val uri = c.shoot(timeoutMs)
            shots++
            return uri
        } finally {
            lock.withLock { shooting = false }
        }
    }

    companion object {
        const val CLOSED = "camera_closed"
        const val BUSY = "camera_busy"
        const val TIMEOUT = "shot_timeout"
        const val FAILED = "shot_failed"
        const val VIEWER_TTL_MS = 4_000L

        // jediná spojka v procese (server aj obrazovka)
        val SHARED = PcCameraHub()
    }
}
