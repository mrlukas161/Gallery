package org.fossify.gallery.sphere

import org.fossify.gallery.spherecore.StitchFailedException
import org.fossify.gallery.spherecore.StitchWarning
import java.io.IOException

/**
 * Čo z varovaní a chýb skladača uvidí používateľ. Surový text výnimky ani technické varovania (mená súborov,
 * stupne) sa nezobrazujú; tie ostávajú len v stitch_log.txt v priečinku relácie.
 */
object SphereStitchMessages {
    /** Varovania pre používateľa (preklad: [SphereStitchService]). */
    enum class Notice {
        /** Niektoré zábery sa nedali načítať alebo umiestniť a v guli chýbajú. */
        MISSING_FRAMES,

        /** Pár záberov sa nepodarilo spojiť podľa obsahu, ostali podľa senzorov. */
        WEAK_MATCHES,

        /** Nepodarilo sa spojiť nič, celá guľa je podľa senzorov. */
        SENSORS_ONLY,

        /** Zábery sa presne nekryjú (paralaxa) – rada, ako držať mobil nabudúce. */
        PARALLAX,
    }

    /** Chyby pre používateľa. */
    enum class Failure { NO_FRAMES, NO_SESSION, MEMORY, STORAGE, START, TIMEOUT, GENERIC }

    /** Varovania bez opakovania, v poradí výskytu. Odchýlku zorného poľa skladač opraví sám, tú nehlási. */
    fun notices(warnings: List<StitchWarning>): List<Notice> =
        warnings.mapNotNull { noticeOf(it.kind) }.distinct()

    private fun noticeOf(kind: StitchWarning.Kind): Notice? = when (kind) {
        StitchWarning.Kind.FRAME_UNREADABLE, StitchWarning.Kind.FRAME_OUTSIDE -> Notice.MISSING_FRAMES
        StitchWarning.Kind.FRAME_REVERTED, StitchWarning.Kind.FRAMES_UNREFINED -> Notice.WEAK_MATCHES
        StitchWarning.Kind.NO_MATCHES -> Notice.SENSORS_ONLY
        StitchWarning.Kind.PARALLAX -> Notice.PARALLAX
        StitchWarning.Kind.FOV_MISMATCH -> null
    }

    /**
     * Obrazovka výsledku zobrazí zoznam ako „Upozornenia: a; b“. Upozornenia sú celé vety, preto sa zlúčia do
     * jednej položky: každá veta na vlastnom riadku pod nadpisom.
     */
    fun joinNotices(texts: List<String>): List<String> =
        if (texts.isEmpty()) texts else listOf(texts.joinToString("\n", prefix = "\n"))

    /** Typ chyby skladania (načítanie relácie a spustenie služby rozlišuje volajúci sám). */
    fun failureOf(e: Throwable): Failure = when (e) {
        is StitchFailedException -> when (e.reason) {
            StitchFailedException.Reason.NO_FRAMES -> Failure.NO_FRAMES
            StitchFailedException.Reason.WRITE_FAILED -> Failure.STORAGE
        }
        is OutOfMemoryError -> Failure.MEMORY
        is IOException -> Failure.STORAGE
        else -> if (isNativeOutOfMemory(e)) Failure.MEMORY else Failure.GENERIC
    }

    /**
     * Skončené skladanie na pozadí oznámi aj chybu (pamäť, časový limit Androidu, iná chyba), inak by po zavretí
     * obrazovky výsledku používateľ nevidel nič. Zrušenie používateľom sa neoznamuje.
     */
    fun notifyOnFailure(state: SphereStitchService.State): Boolean =
        state is SphereStitchService.State.Failed && !state.cancelled

    /**
     * Nedostatok natívnej pamäte v OpenCV: väzby ho hlásia ako CvException „… (-4:Insufficient memory) …"
     * (cv::Error::StsNoMem) alebo ako výnimku s textom „std::bad_alloc". Prehľadá sa aj reťaz príčin.
     */
    fun isNativeOutOfMemory(e: Throwable): Boolean = generateSequence(e) { it.cause.takeIf { c -> c !== it } }
        .take(MAX_CAUSES)
        .any { t -> t is OutOfMemoryError || NATIVE_OOM.any { t.message.orEmpty().contains(it) } }

    private const val MAX_CAUSES = 8
    private val NATIVE_OOM = listOf("Insufficient memory", "bad_alloc")
}
