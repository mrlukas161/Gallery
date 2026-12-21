package org.fossify.gallery.sphere

import kotlin.math.abs
import kotlin.math.ln

/** Stav expozície z jedného výsledku snímky kamery (čistá dátová trieda, bez Androidu). */
class ExposureSnap(
    val aeState: Int?,
    /** Hodnota CONTROL_AE_LOCK z požiadavky. */
    val aeLockReq: Boolean?,
    val expNs: Long,
    val iso: Int,
    /** SystemClock.elapsedRealtime() v čase príchodu výsledku. */
    val atMs: Long,
) {
    val expSec: Double get() = expNs / 1e9
}

object ExposureWatch {
    // hodnoty CaptureResult.CONTROL_AE_STATE_*
    const val AE_CONVERGED = 2
    const val AE_LOCKED = 3
    const val AE_FLASH_REQUIRED = 4

    /** Najväčšia odchýlka expozície od prvého záberu (EV), nad ktorou zámok nepovažujeme za držaný. */
    const val MAX_EV_DIFF = 0.5

    /** Najstaršie údaje z kamery (ms), ktoré ešte uprednostníme pred EXIF. */
    const val FRESH_MS = 3000L

    fun log2(x: Double): Double = ln(x) / ln(2.0)

    /** Rozdiel expozície B oproti A v EV (kladné = B je svetlejšie). */
    fun evDiff(expSecA: Double, isoA: Int, expSecB: Double, isoB: Int): Double =
        log2((expSecB * isoB) / (expSecA * isoA))

    /** Je automatická expozícia ustálená (CONVERGED alebo FLASH_REQUIRED)? */
    fun aeSettled(aeState: Int?): Boolean = aeState == AE_CONVERGED || aeState == AE_FLASH_REQUIRED

    /**
     * Potvrdenie zámku: požiadavka niesla AE_LOCK=true a kamera hlási AE_STATE LOCKED.
     * null = nie je z čoho rozhodnúť (žiadna snímka).
     */
    fun lockConfirmed(aeLockReq: Boolean?, aeState: Int?): Boolean? {
        if (aeLockReq == null && aeState == null) return null
        return aeLockReq == true && aeState == AE_LOCKED
    }

    /** Je snímka dosť čerstvá na to, aby sa použila pre záber uložený v čase nowMs? */
    fun isFresh(snap: ExposureSnap?, nowMs: Long): Boolean = snap != null && nowMs - snap.atMs in 0..FRESH_MS

    /** Odchýlka je neprijateľná (|EV| nad hranicou)? */
    fun exceeds(ev: Double): Boolean = abs(ev) > MAX_EV_DIFF

    /**
     * switchOn = prepínač zapnutý; locked = zámok poslaný kamere (alebo sa naň čaká);
     * checked = overenie už prebehlo; confirmed = kamera hlási LOCKED (null = neznáme);
     * held = expozícia sa od zamknutia nezmenila (null = neznáme).
     */
    fun lockLabel(switchOn: Boolean, locked: Boolean, checked: Boolean, confirmed: Boolean?, held: Boolean?): LockLabel = when {
        !switchOn -> LockLabel.OFF
        !locked -> LockLabel.PENDING
        !checked -> LockLabel.LOCKING
        held == false -> LockLabel.NOT_HELD
        confirmed == false -> LockLabel.UNCONFIRMED
        else -> LockLabel.LOCKED
    }

    /** Drží náhľad expozíciu zo zamknutia? null = nie je z čoho rozhodnúť (chýba snímka alebo čas/ISO). */
    fun previewHeld(ref: ExposureSnap?, now: ExposureSnap?): Boolean? {
        if (ref == null || now == null) return null
        if (ref.expNs <= 0L || ref.iso <= 0 || now.expNs <= 0L || now.iso <= 0) return null
        return !exceeds(evDiff(ref.expSec, ref.iso, now.expSec, now.iso))
    }

    /** Spojí dva zdroje (zábery, náhľad): false ak aspoň jeden false, true ak aspoň jeden true, inak null. */
    fun mergeHeld(a: Boolean?, b: Boolean?): Boolean? = when {
        a == false || b == false -> false
        a == true || b == true -> true
        else -> null
    }
}

/** Čo má prepínač zámku expozície práve ukazovať. */
enum class LockLabel { OFF, PENDING, LOCKING, LOCKED, UNCONFIRMED, NOT_HELD }

fun evDiff(expSecA: Double, isoA: Int, expSecB: Double, isoB: Int): Double =
    ExposureWatch.evDiff(expSecA, isoA, expSecB, isoB)

fun aeSettled(aeState: Int?): Boolean = ExposureWatch.aeSettled(aeState)

fun lockConfirmed(aeLockReq: Boolean?, aeState: Int?): Boolean? = ExposureWatch.lockConfirmed(aeLockReq, aeState)
