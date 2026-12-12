package org.fossify.gallery.sphere

import org.fossify.gallery.spherecore.Mat3
import org.fossify.gallery.spherecore.PanoFrame
import org.fossify.gallery.spherecore.SphereGeo
import org.fossify.gallery.spherecore.Target
import org.fossify.gallery.spherecore.TargetLayout
import org.fossify.gallery.spherecore.Vec
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * Rada pod krúžkom. `LEVEL` a `MOVE_TO_TARGET` sa už nevydávajú (ostali kvôli spätnej zlučiteľnosti).
 * ROLL_LEFT = pootoč mobil proti smeru hodinových ručičiek (pri pohľade na displej), ROLL_RIGHT = v smere.
 */
enum class GuideHint {
    NONE, SLOWER, LEVEL, HOLD, MOVE_TO_TARGET, AIM_HORIZON,
    TURN_RIGHT, TURN_LEFT, AIM_UP, AIM_DOWN, ROLL_LEFT, ROLL_RIGHT, PORTRAIT,
}

/** Výsledok jedného kroku navádzania. `nearest` = index najbližšieho nenasnímaného cieľa, −1 = žiadny. */
data class GuideState(
    val hasFirstFrame: Boolean,
    val nearest: Int,
    val distanceDeg: Double,
    val aligned: Boolean,
    val holdProgress: Float,
    val shouldCapture: Boolean,
    val hint: GuideHint,
    /** Pred prvým záberom: mobil mieri približne na horizont a stojí. */
    val firstFrameReady: Boolean,
    val pitchDeg: Double,
    /** Záber (alebo odpočet) sa spúšťa poistkou „mierim blízko“, nie presným zarovnaním. */
    val assisted: Boolean = false,
    /** Aktuálny náklon okolo optickej osi ([SphereGeo.rollDeg]). */
    val rollDeg: Double = 0.0,
    val rollOk: Boolean = true,
    /** Náklon sa pri tomto cieli rieši (nie pri póloch ani keď už nie je čo snímať). */
    val rollMatters: Boolean = false,
)

/**
 * Stavový automat navádzania (čistý Kotlin, bez Androidu). Pred prvým záberom nie sú ciele;
 * po ňom sa z prvého záberu určí rám panorámy a ciele sa dajú nasnímať v ľubovoľnom poradí.
 */
class CaptureGuide(
    hFovDeg: Double,
    vFovDeg: Double,
    initialTargets: List<Target> = TargetCache.get(hFovDeg, vFovDeg),
) {
    var hFov = hFovDeg
        private set
    var vFov = vFovDeg
        private set
    var targets: List<Target> = initialTargets
        private set
    var panoFrame: PanoFrame? = null
        private set

    private var captured = BooleanArray(targets.size)
    private var dirs: List<DoubleArray> = emptyList()
    private val stack = ArrayList<Int>() // poradie záberov: index cieľa alebo −1 (ručný záber)
    private var capturing = false
    private var startR: Mat3? = null

    // vyhladenie rýchlosti a odpočet
    private var lastMs = -1L
    private var smoothSpeed = 0.0
    private var holdMs = 0.0 // nahromadený odpočet 0..HOLD_MS
    private var engaged = false // odpočet beží: platia voľnejšie prahy (hysteréza)
    private var lastNearest = -1
    private var nearStartMs = -1L // od kedy nepretržite platí „mierim blízko“

    val hasFirstFrame: Boolean get() = panoFrame != null
    val capturedCount: Int get() = stack.size
    val total: Int get() = targets.size
    val remaining: List<Int> get() = targets.indices.filter { !captured[it] }
    val isComplete: Boolean get() = panoFrame != null && captured.all { it }
    val isCapturing: Boolean get() = capturing

    /** Vodorovný rad (horizont) je celý nasnímaný. */
    val horizonComplete: Boolean
        get() = panoFrame != null && targets.indices.all { targets[it].ring != 0 || captured[it] }

    fun isCaptured(i: Int) = captured[i]

    /** Svetový smer cieľa (až po prvom zábere). */
    fun targetDir(i: Int): DoubleArray = dirs[i]

    /** Zmena zorného poľa (objektív) je možná len pred prvým záberom. */
    fun setFov(hFovDeg: Double, vFovDeg: Double, newTargets: List<Target> = TargetCache.get(hFovDeg, vFovDeg)) {
        if (panoFrame != null) return
        hFov = hFovDeg
        vFov = vFovDeg
        targets = newTargets
        captured = BooleanArray(targets.size)
    }

    /** Prvý záber: určí stred panorámy a označí cieľ 0. */
    fun setFirstFrame(rCw: Mat3) {
        val pf = PanoFrame.fromFirstFrame(rCw)
        panoFrame = pf
        dirs = targets.map { pf.dir(it.yawDeg, it.pitchDeg) }
        captured = BooleanArray(targets.size)
        captured[0] = true
        stack.clear()
        stack.add(0)
        resetHold()
        lastNearest = -1
        capturing = false
    }

    private fun resetHold() {
        holdMs = 0.0
        engaged = false
        nearStartMs = -1L
    }

    /** Najbližší nenasnímaný cieľ k optickej osi (−1 = žiadny). */
    private fun nearestTarget(axis: DoubleArray): Int {
        var nearest = -1
        var bestDot = -2.0
        for (i in targets.indices) {
            if (captured[i]) continue
            val d = Vec.dot(axis, dirs[i])
            if (d > bestDot) {
                bestDot = d
                nearest = i
            }
        }
        return nearest
    }

    /** Ručný záber po prvom zábere: najbližší nenasnímaný cieľ, ak je optická os do 10° od neho, inak −1. */
    fun targetForManualShot(rCw: Mat3): Int {
        if (panoFrame == null) return -1
        val axis = SphereGeo.opticalAxis(rCw)
        val n = nearestTarget(axis)
        if (n < 0) return -1
        return if (Vec.angleDeg(axis, dirs[n]) <= MANUAL_TARGET_DEG) n else -1
    }

    fun update(rCw: Mat3, angularSpeedRadS: Double, nowMs: Long): GuideState {
        val axis = SphereGeo.opticalAxis(rCw)
        val pitch = Math.toDegrees(asin(axis[2].coerceIn(-1.0, 1.0)))
        val roll = SphereGeo.rollDeg(rCw)
        val absRoll = abs(roll)

        // vyhladená rýchlosť (exponenciálny priemer); pri medzere začíname odznova
        val gap = if (lastMs < 0) -1L else nowMs - lastMs
        val dt: Double
        if (gap < 0 || gap > GAP_MS) {
            smoothSpeed = angularSpeedRadS
            resetHold()
            dt = 0.0
        } else {
            dt = gap.toDouble()
            smoothSpeed += (1.0 - exp(-dt / SMOOTH_TAU_MS)) * (angularSpeedRadS - smoothSpeed)
        }
        lastMs = nowMs

        if (panoFrame == null) {
            val level = abs(pitch) < MAX_FIRST_PITCH_DEG
            val still = smoothSpeed < STILL_START_RAD_S
            val hint = when {
                !level -> GuideHint.AIM_HORIZON
                !still -> GuideHint.SLOWER
                else -> GuideHint.NONE
            }
            return GuideState(
                false, -1, 0.0, false, 0f, false, hint, level && still, pitch,
                rollDeg = roll, rollOk = absRoll <= ROLL_ENTER_DEG, rollMatters = true,
            )
        }
        val nearest = nearestTarget(axis)
        if (nearest < 0) return GuideState(true, -1, 0.0, false, 0f, false, GuideHint.NONE, false, pitch, rollDeg = roll)

        if (nearest != lastNearest) { // nový cieľ: hysteréza aj odpočet začínajú odznova
            lastNearest = nearest
            resetHold()
        }
        val t = targets[nearest]
        val pole = t.isPole
        val steep = abs(t.pitchDeg) > STEEP_PITCH_DEG
        val dist = Vec.angleDeg(axis, dirs[nearest])

        val alignLim = if (engaged) ALIGN_HOLD_DEG else ALIGN_ENTER_DEG
        val rollLim = when {
            steep -> if (engaged) ROLL_STEEP_HOLD_DEG else ROLL_STEEP_ENTER_DEG
            else -> if (engaged) ROLL_HOLD_DEG else ROLL_ENTER_DEG
        }
        val posOk = dist <= alignLim
        val rollOk = pole || absRoll <= rollLim
        val aligned = posOk && rollOk
        val stillOk = smoothSpeed < (if (engaged) STILL_HOLD_RAD_S else STILL_START_RAD_S)

        var trigger = false
        var viaAssist = false
        var assistProgress = 0f
        if (capturing) {
            resetHold()
        } else {
            if (aligned && stillOk) {
                engaged = true
                holdMs = min(HOLD_MS.toDouble(), holdMs + dt)
            } else {
                holdMs = max(0.0, holdMs - dt * HOLD_MS / DECAY_MS)
                if (holdMs <= 0.0) engaged = false
            }
            if (holdMs >= HOLD_MS) trigger = true

            // poistka „mierim blízko“: nepretržite blízko cieľa, v pokoji, bez presného zarovnania
            val nearOk = dist <= NEAR_DEG && (pole || absRoll <= NEAR_ROLL_DEG) && smoothSpeed < NEAR_STILL_RAD_S
            if (nearOk) {
                if (nearStartMs < 0) nearStartMs = nowMs
                val held = nowMs - nearStartMs
                assistProgress = min(1f, held.toFloat() / NEAR_HOLD_MS)
                if (!trigger && held >= NEAR_HOLD_MS) {
                    trigger = true
                    viaAssist = true
                }
            } else {
                nearStartMs = -1L
            }
        }
        val normalProgress = if (trigger && !viaAssist) 1f else (holdMs / HOLD_MS).toFloat()
        val progress = if (viaAssist) 1f else max(normalProgress, assistProgress)
        val assisted = viaAssist || (assistProgress > normalProgress && assistProgress > 0f)
        val running = holdMs > 0.0
        if (trigger) {
            capturing = true
            resetHold()
        }

        val hint = when {
            capturing -> GuideHint.HOLD
            !pole && absRoll > PORTRAIT_ROLL_DEG -> GuideHint.PORTRAIT
            posOk && !rollOk -> if (roll > 0) GuideHint.ROLL_LEFT else GuideHint.ROLL_RIGHT
            aligned && !stillOk -> GuideHint.SLOWER
            aligned && running -> GuideHint.HOLD
            aligned -> GuideHint.HOLD
            dist <= NEAR_SLOWER_DEG && !stillOk -> GuideHint.SLOWER
            else -> directionHint(axis, t, pole)
        }
        return GuideState(
            true, nearest, dist, aligned, progress, trigger, hint, false, pitch,
            assisted = assisted, rollDeg = roll, rollOk = rollOk, rollMatters = !pole,
        )
    }

    /** Smer k cieľu z rozdielu azimutu a výšky v ráme panorámy. */
    private fun directionHint(axis: DoubleArray, t: Target, pole: Boolean): GuideHint {
        val pf = panoFrame ?: return GuideHint.NONE
        val yp = pf.yawPitch(axis)
        var dyaw = (t.yawDeg - yp[0]) % 360.0
        if (dyaw > 180.0) dyaw -= 360.0 else if (dyaw < -180.0) dyaw += 360.0
        val dpitch = t.pitchDeg - yp[1]
        val midPitch = Math.toRadians((yp[1] + t.pitchDeg) / 2)
        val vertical = pole || abs(dpitch) >= abs(dyaw) * cos(midPitch)
        return if (vertical) {
            if (dpitch >= 0) GuideHint.AIM_UP else GuideHint.AIM_DOWN
        } else {
            if (dyaw >= 0) GuideHint.TURN_RIGHT else GuideHint.TURN_LEFT
        }
    }

    /** Začiatok expozície (aj pri ručnom zábere): zapamätá natočenie a blokuje ďalšiu automatickú spúšť. */
    fun onCaptureStarted(rCw: Mat3) {
        startR = rCw
        capturing = true
    }

    /** Koniec expozície: vráti, o koľko stupňov sa mobil pohol; nad [MAX_MOVE_DEG] treba záber zahodiť. */
    fun onCaptureFinished(rCw: Mat3): Double {
        val s = startR
        capturing = false
        startR = null
        return if (s == null) 0.0 else (rCw * s.transpose()).angleDeg()
    }

    /** Záber sa nekonal (chyba, zahodený). */
    fun abortCapture() {
        capturing = false
        startR = null
        resetHold()
    }

    /** Označí cieľ ako nasnímaný; −1 = ručný záber mimo cieľov. */
    fun markCaptured(index: Int) {
        if (index >= 0) captured[index] = true
        stack.add(index)
        capturing = false
        resetHold()
    }

    /** Vráti späť posledný záber a vráti jeho cieľ (−1 = ručný), null ak nie je čo. Po prvom zábere zruší aj rám. */
    fun undoLast(): Int? {
        if (stack.isEmpty()) return null
        val e = stack.removeAt(stack.size - 1)
        if (e >= 0) captured[e] = false
        if (stack.isEmpty()) {
            panoFrame = null
            dirs = emptyList()
            captured = BooleanArray(targets.size)
        }
        abortCapture()
        return e
    }

    companion object {
        const val ALIGN_ENTER_DEG = 3.5
        const val ALIGN_HOLD_DEG = 5.5
        const val ROLL_ENTER_DEG = 12.0
        const val ROLL_HOLD_DEG = 16.0
        const val ROLL_STEEP_ENTER_DEG = 20.0
        const val ROLL_STEEP_HOLD_DEG = 25.0
        const val STEEP_PITCH_DEG = 60.0
        const val PORTRAIT_ROLL_DEG = 45.0
        const val STILL_START_RAD_S = 0.22
        const val STILL_HOLD_RAD_S = 0.35
        const val SMOOTH_TAU_MS = 120.0
        const val GAP_MS = 500L
        const val HOLD_MS = 350f
        const val DECAY_MS = 250f
        const val NEAR_DEG = 7.0
        const val NEAR_ROLL_DEG = 25.0
        const val NEAR_STILL_RAD_S = 0.30
        const val NEAR_HOLD_MS = 1200f
        const val MANUAL_TARGET_DEG = 10.0
        const val MAX_MOVE_DEG = 3.0
        const val MAX_FIRST_PITCH_DEG = 25.0
        const val NEAR_SLOWER_DEG = 10.0
    }
}

/**
 * Plynulé presúvanie natočenia k cieľu (rýchlosť ~45 °/s so spomalením pred cieľom).
 * Používa ho ukážkový režim [DemoOrientationSource] aj testy.
 */
class DemoSlewer(start: Mat3, private val rateDegPerS: Double = 45.0) {
    var r: Mat3 = start
        private set

    /** Posun o `dtS` sekúnd k cieľu (null = stáť); vráti uhlovú rýchlosť v rad/s. */
    fun step(target: Mat3?, dtS: Double): Double {
        if (target == null || dtS <= 0) return 0.0
        val delta = target * r.transpose()
        val w = delta.log()
        val angle = Vec.norm(w)
        if (angle < 1e-6) {
            r = target
            return 0.0
        }
        val rate = Math.toRadians(rateDegPerS)
        val maxStep = min(rate, max(angle * 4.0, 0.2)) * dtS
        if (angle <= maxStep) {
            r = target
            return angle / dtS
        }
        r = Mat3.exp(Vec.scale(w, maxStep / angle)) * r
        return maxStep / dtS
    }
}

/**
 * Rozloženie cieľov sa hľadá podľa pokrytia, čo na pomalšom zariadení trvá aj sekundy — výsledok sa
 * pamätá a aktivita ho počíta mimo hlavného vlákna.
 */
object TargetCache {
    private val map = java.util.concurrent.ConcurrentHashMap<Long, List<Target>>()

    private fun key(h: Double, v: Double) = Math.round(h * 100) * 1_000_000L + Math.round(v * 100)

    fun cached(h: Double, v: Double): List<Target>? = map[key(h, v)]

    fun get(h: Double, v: Double): List<Target> = map.getOrPut(key(h, v)) { TargetLayout.generate(h, v) }
}
