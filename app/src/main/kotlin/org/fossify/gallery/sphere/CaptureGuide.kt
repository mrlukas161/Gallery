package org.fossify.gallery.sphere

import org.fossify.gallery.spherecore.Mat3
import org.fossify.gallery.spherecore.PanoFrame
import org.fossify.gallery.spherecore.SphereDensity
import org.fossify.gallery.spherecore.SphereGeo
import org.fossify.gallery.spherecore.Target
import org.fossify.gallery.spherecore.TargetLayout
import org.fossify.gallery.spherecore.Vec
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.max
import kotlin.math.min

/** Rada pod krúžkom. */
enum class GuideHint { NONE, SLOWER, LEVEL, HOLD, MOVE_TO_TARGET, AIM_HORIZON }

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
    private var holdStartMs = -1L
    private var capturing = false
    private val exposure = ExposureWatch()

    /** Prah pokoja podľa expozície a času mierenia na cieľ. */
    val steadiness = Steadiness(hFovDeg)

    /** Expozičný čas snímok (s) podľa kamery, null = neznámy. Určuje prah pokoja a dĺžku merania pohybu. */
    var exposureS: Double?
        get() = steadiness.exposureS
        set(v) {
            steadiness.exposureS = v
        }

    /** Šírka záberu na výšku v pixeloch (prepočet uhlovej rýchlosti na rozmazanie). */
    var imageWidthPx: Int
        get() = steadiness.imageWidthPx
        set(v) {
            steadiness.imageWidthPx = v
        }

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
        steadiness.hFovDeg = hFovDeg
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
        holdStartMs = -1L
        steadiness.resetAim()
        capturing = false
    }

    fun update(rCw: Mat3, angularSpeedRadS: Double, nowMs: Long): GuideState {
        if (capturing) exposure.track(rCw, nowMs, exposureS)
        val axis = SphereGeo.opticalAxis(rCw)
        val pitch = Math.toDegrees(asin(axis[2].coerceIn(-1.0, 1.0)))
        if (panoFrame == null) {
            val level = abs(pitch) < MAX_FIRST_PITCH_DEG
            val still = steadiness.isStill(angularSpeedRadS, level, nowMs)
            val hint = when {
                !level -> GuideHint.AIM_HORIZON
                !still -> GuideHint.SLOWER
                else -> GuideHint.NONE
            }
            return GuideState(false, -1, 0.0, false, 0f, false, hint, level && still, pitch)
        }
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
        if (nearest < 0) return GuideState(true, -1, 0.0, false, 0f, false, GuideHint.NONE, false, pitch)

        val dist = Vec.angleDeg(axis, dirs[nearest])
        val posOk = dist <= ALIGN_DEG
        val rollOk = targets[nearest].isPole || abs(SphereGeo.rollDeg(rCw)) <= MAX_ROLL_DEG
        val aligned = posOk && rollOk
        val still = steadiness.isStill(angularSpeedRadS, aligned, nowMs)
        var progress = 0f
        var trigger = false
        if (capturing) {
            holdStartMs = -1L
        } else if (aligned && still) {
            if (holdStartMs < 0) holdStartMs = nowMs
            progress = min(1f, (nowMs - holdStartMs).toFloat() / HOLD_MS)
            if (progress >= 1f) {
                trigger = true
                capturing = true
                holdStartMs = -1L
            }
        } else {
            holdStartMs = -1L
        }
        val hint = when {
            capturing -> GuideHint.HOLD
            posOk && !rollOk -> GuideHint.LEVEL
            posOk && !still -> GuideHint.SLOWER
            aligned && still -> GuideHint.HOLD
            dist <= NEAR_SLOWER_DEG && !still -> GuideHint.SLOWER
            else -> GuideHint.MOVE_TO_TARGET
        }
        return GuideState(true, nearest, dist, aligned, progress, trigger, hint, false, pitch)
    }

    /**
     * Začiatok expozície (aj pri ručnom zábere): zapamätá natočenie a čas a blokuje ďalšiu automatickú spúšť.
     * Pohyb sa potom meria len počas expozície (expozičný čas + rezerva), nie počas kódovania a zápisu JPEG.
     */
    fun onCaptureStarted(rCw: Mat3, nowMs: Long) {
        exposure.start(rCw, nowMs)
        capturing = true
    }

    /** Záber je uložený: vráti, o koľko stupňov sa mobil pohol počas expozície; nad [MAX_MOVE_DEG] ho treba zahodiť. */
    fun onCaptureFinished(rCw: Mat3, nowMs: Long): Double {
        capturing = false
        return exposure.finish(rCw, nowMs, exposureS)
    }

    /** Záber sa nekonal (chyba, zahodený, kamera ešte nie je pripravená). */
    fun abortCapture() {
        capturing = false
        exposure.clear()
        holdStartMs = -1L
    }

    /** Označí cieľ ako nasnímaný; −1 = ručný záber mimo cieľov. */
    fun markCaptured(index: Int) {
        if (index >= 0) captured[index] = true
        stack.add(index)
        capturing = false
        holdStartMs = -1L
        steadiness.resetAim()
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
        const val ALIGN_DEG = 3.0
        const val MAX_ROLL_DEG = 10.0

        /** Najvoľnejší prah pokoja (po dlhom čakaní na cieli). */
        const val STILL_RAD_S = 0.15

        /** Prah pokoja pri neznámom expozičnom čase. */
        const val DEFAULT_STILL_RAD_S = 0.05

        /** Prísnejší prah než toto sa v ruke nedá udržať (chvenie ruky). */
        const val MIN_STILL_RAD_S = 0.02
        const val MAX_BLUR_PX = 2.0
        const val RELAX_AFTER_MS = 3000L
        const val RELAX_SPAN_MS = 3000.0
        const val DEFAULT_EXPOSURE_MS = 100.0
        const val EXPOSURE_MARGIN_MS = 30.0
        const val DEFAULT_IMAGE_WIDTH_PX = 3000
        const val HOLD_MS = 400f
        const val MAX_MOVE_DEG = 2.0
        const val MAX_FIRST_PITCH_DEG = 25.0
        const val NEAR_SLOWER_DEG = 10.0
    }
}

/**
 * Prah pokoja (rad/s, B7), aby sa záber počas expozície rozmazal najviac o [CaptureGuide.MAX_BLUR_PX]; pri neznámej
 * expozícii [CaptureGuide.DEFAULT_STILL_RAD_S]. Keď mobil mieri na cieľ dlhšie než [CaptureGuide.RELAX_AFTER_MS],
 * prah sa postupne (za [CaptureGuide.RELAX_SPAN_MS]) uvoľní až na [CaptureGuide.STILL_RAD_S], aby sa záber dal
 * spraviť aj v ruke.
 */
class Steadiness(var hFovDeg: Double) {
    var exposureS: Double? = null
    var imageWidthPx: Int = CaptureGuide.DEFAULT_IMAGE_WIDTH_PX
    private var aimSinceMs = -1L

    /** Prah pokoja po [waitedMs] nepretržitého mierenia na cieľ. */
    fun threshold(waitedMs: Long): Double {
        val t = exposureS
        val base = if (t == null || t <= 0.0) CaptureGuide.DEFAULT_STILL_RAD_S else {
            val pxPerRad = imageWidthPx / Math.toRadians(hFovDeg)
            (CaptureGuide.MAX_BLUR_PX / (t * pxPerRad)).coerceIn(CaptureGuide.MIN_STILL_RAD_S, CaptureGuide.STILL_RAD_S)
        }
        if (waitedMs <= CaptureGuide.RELAX_AFTER_MS) return base
        val k = ((waitedMs - CaptureGuide.RELAX_AFTER_MS) / CaptureGuide.RELAX_SPAN_MS).coerceAtMost(1.0)
        return base + (CaptureGuide.STILL_RAD_S - base) * k
    }

    /** Je mobil dosť v pokoji? [aiming] = mieri na cieľ (pred prvým záberom na horizont); čas mierenia sa meria. */
    fun isStill(speedRadS: Double, aiming: Boolean, nowMs: Long): Boolean {
        if (!aiming) {
            aimSinceMs = -1L
            return speedRadS < threshold(0L)
        }
        if (aimSinceMs < 0) aimSinceMs = nowMs
        return speedRadS < threshold(nowMs - aimSinceMs)
    }

    fun resetAim() {
        aimSinceMs = -1L
    }
}

/**
 * Pohyb počas expozície (B3): natočenie pri spustení a na konci expozície (expozičný čas + rezerva),
 * nie počas kódovania a zápisu JPEG.
 */
private class ExposureWatch {
    private var startR: Mat3? = null
    private var endR: Mat3? = null
    private var startMs = -1L

    fun start(r: Mat3, nowMs: Long) {
        startR = r
        endR = r
        startMs = nowMs
    }

    /** Natočenie počas expozície; po jej skončení sa ďalší pohyb nepočíta. */
    fun track(r: Mat3, nowMs: Long, exposureS: Double?) {
        val windowMs = (exposureS?.let { it * MS_PER_S } ?: CaptureGuide.DEFAULT_EXPOSURE_MS) +
            CaptureGuide.EXPOSURE_MARGIN_MS
        if (startMs >= 0 && nowMs - startMs <= windowMs) endR = r
    }

    /** O koľko stupňov sa mobil pohol počas expozície; meranie sa potom vynuluje. */
    fun finish(r: Mat3, nowMs: Long, exposureS: Double?): Double {
        track(r, nowMs, exposureS)
        val s = startR
        val e = endR
        clear()
        return if (s == null || e == null) 0.0 else (e * s.transpose()).angleDeg()
    }

    fun clear() {
        startR = null
        endR = null
        startMs = -1L
    }
}

private const val MS_PER_S = 1000.0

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

/** Rozloženie cieľov s pevnými radmi pre zorné pole a hustotu ([TargetLayout.forDensity]); výsledok sa pamätá. */
object TargetCache {
    private val map = java.util.concurrent.ConcurrentHashMap<String, List<Target>>()

    private fun key(h: Double, v: Double, d: SphereDensity) = "${d.name}/${Math.round(h * 100)}/${Math.round(v * 100)}"

    fun get(h: Double, v: Double, density: SphereDensity = SphereDensity.STANDARD): List<Target> =
        map.getOrPut(key(h, v, density)) { TargetLayout.forDensity(h, v, density) }
}
