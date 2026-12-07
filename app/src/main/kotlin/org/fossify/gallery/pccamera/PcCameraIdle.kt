package org.fossify.gallery.pccamera

// Čas nečinnosti obrazovky „Fotoaparát pre PC“ (bez Androidu, testy PcCameraIdleTest). Aktivita = odfotený záber,
// PC sa pozerá na živý obraz (požiadavka na snímku za posledných pár sekúnd) alebo používateľ ťukol na displej.
// Po IDLE_MS bez aktivity sa obrazovka šetrne ukončí (kamera sa uvoľní, displej smie zhasnúť).
class PcCameraIdle(private val clock: () -> Long = { System.currentTimeMillis() }) {
    companion object {
        const val IDLE_MS = 10 * 60_000L
    }

    private var lastActive = clock()
    private var lastShots = 0

    // uspatá pre nečinnosť: po návrate (odomknutí displeja) sa kamera ani displej nezapnú, kým nepríde „Pokračovať“
    @get:Synchronized
    var sleeping = false
        private set

    // nový začiatok (otvorenie obrazovky, „Pokračovať“): odpočet ide odznova a uspatie sa zruší
    @Synchronized
    fun restart(shots: Int) {
        sleeping = false
        lastActive = clock()
        lastShots = shots
    }

    @Synchronized
    fun sleep() {
        sleeping = true
    }

    @Synchronized
    fun touch() {
        lastActive = clock()
    }

    // volá sa pravidelne; true = už IDLE_MS nikto nefotil, nepozeral sa ani nič neťukol
    @Synchronized
    fun expired(viewerWatching: Boolean, shots: Int): Boolean {
        if (sleeping) return false
        if (viewerWatching || shots != lastShots) {
            lastActive = clock()
            lastShots = shots
        }
        return clock() - lastActive >= IDLE_MS
    }
}
