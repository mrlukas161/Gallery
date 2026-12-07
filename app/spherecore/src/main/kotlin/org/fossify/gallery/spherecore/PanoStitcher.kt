package org.fossify.gallery.spherecore

import java.io.File

/** Nastavenie skladania. */
class StitchOptions(
    /** Šírka plnej panorámy 360° v pixeloch (výška = polovica). Zaokrúhli sa na násobok 64. */
    val outWidth: Int = 8192,
    /** Doladiť orientácie zo senzorov podľa obsahu záberov (zhody príznakov). */
    val refine: Boolean = true,
    /** Vyrovnať jas/farbu medzi zábermi. */
    val gainCompensation: Boolean = true,
    /** Hľadať švy mimo rozdielov (paralaxa, pohyb); false = švy len podľa geometrie. */
    val seamOptimization: Boolean = true,
    /** Počet pásiem viacpásmového prelínania; 0 = jednoduché plynulé prelínanie. */
    val blendBands: Int = 5,
    val jpegQuality: Int = 92,
    /** Doladiť aj radiálne skreslenie objektívu (k1); false = ideálna dierková kamera. */
    val fitDistortion: Boolean = true,
    /**
     * Orezať úplne nepokryté riadky hore a dole a stĺpce po bokoch (čiastočná panoráma s GPano CroppedArea).
     * Stĺpce sa orežú, len ak nepokrytá časť obsahuje šev ±180° (výrez nikdy nepretečie cez okraj plnej panorámy).
     */
    val cropUncovered: Boolean = true,
    /** Priebeh: názov fázy (pre používateľa po slovensky rieši volajúci podľa kľúča) a podiel 0..1 celku. */
    val onProgress: (stage: String, fraction: Float) -> Unit = { _, _ -> },
    val isCancelled: () -> Boolean = { false },
    /** Kam zapísať diagnostiku (stitch_log.txt, voliteľne medzivýsledky); null = nikam. */
    val debugDir: File? = null,
    /** Verzia appky do zhrnutia skladania ([StitchDiagnostics]). */
    val appVersion: String = "",
)

class StitchResult(
    val outFile: File,
    /** Rozmery uloženého obrázka (po prípadnom orezaní). */
    val width: Int,
    val height: Int,
    /** Rozmery plnej panorámy a poloha výrezu v nej (pre XMP GPano). */
    val fullWidth: Int,
    val fullHeight: Int,
    val cropLeft: Int,
    val cropTop: Int,
    val framesUsed: Int,
    /** Koľko záberov sa podarilo doladiť podľa obsahu (ostatné ostali podľa senzorov). */
    val framesRefined: Int,
    /** Výsledné ohnisko v pixeloch plného záberu (po doladení). */
    val focalPx: Double,
    /** Stredná chyba zhôd po doladení, v stupňoch; NaN ak sa nedolaďovalo. */
    val rmsErrorDeg: Double,
    /** Podiel gule pokrytý aspoň jedným záberom (0..1). */
    val coverage: Double,
    /** Varovania ako typy (preklad pre používateľa rieši volajúci); technický detail je v stitch_log.txt. */
    val warnings: List<StitchWarning>,
    /** Doladené rotácie záberov (R_cw, kamera → svet), v poradí použitých záberov; pre testy a ladenie. */
    val refinedRotations: List<Mat3> = emptyList(),
    /** Indexy záberov v relácii, ktoré sa použili (zhodujú sa s [refinedRotations] a [gains]). */
    val usedFrameIndices: List<Int> = emptyList(),
    /**
     * Rám výslednej plnej panorámy (stred obrázka = yaw 0). Vychádza z orientácie prvého záberu zo senzora;
     * ak sa plátno otočilo, aby výrez neprechádzal cez ±180°, je otočený o [centerYawDeg].
     */
    val panoFrame: PanoFrame? = null,
    /** Azimut stredu plnej panorámy voči prvému záberu (stupne, doprava kladný); 0 = prvý záber je v strede. */
    val centerYawDeg: Double = 0.0,
    /** Zisky jasu na záber. */
    val gains: List<Double> = emptyList(),
    /** Stredný rozdiel farby (0..255) medzi susednými zábermi pozdĺž švov; NaN ak sa nemeral. */
    val seamMismatch: Double = Double.NaN,
    /** Zhrnutie skladania (to isté je v XMP výstupu a v stitch_log.txt). */
    val diagnostics: StitchDiagnostics? = null,
)

class StitchCancelledException : RuntimeException("cancelled")

/** Varovanie skladača: [kind] pre používateľa (volajúci ho preloží), [detail] je technický text pre log. */
class StitchWarning(val kind: Kind, val detail: String) {
    enum class Kind {
        /** Záber sa nepodarilo načítať, skladá sa bez neho. */
        FRAME_UNREADABLE,

        /** Zorné pole objektívu v relácii nesedí (vodorovné vs. zvislé), ohnisko sa berie z vodorovného. */
        FOV_MISMATCH,

        /** Záber sa po doladení príliš vzdialil od senzora, ostal podľa senzora. */
        FRAME_REVERTED,

        /** Časť záberov sa nepodarilo spojiť podľa obsahu (málo zhôd), ostali podľa senzorov. */
        FRAMES_UNREFINED,

        /** Žiadne dvojice zhôd: celá guľa je zložená len podľa senzorov. */
        NO_MATCHES,

        /** Záber nepadá do panorámy, vynechaný. */
        FRAME_OUTSIDE,

        /**
         * Zábery sa nekryjú ani po doladení (ohnisko ušlo o 5 % a viac a zvyšková chyba je nad 0,2°):
         * mobil sa pravdepodobne otáčal okolo ruky, nie okolo objektívu (paralaxa).
         */
        PARALLAX,
    }

    override fun toString() = "$kind: $detail"
}

/** Skladanie sa nedá dokončiť z dôvodu, ktorý volajúci vie vysvetliť používateľovi; správa je technický detail. */
class StitchFailedException(val reason: Reason, message: String) : RuntimeException(message) {
    enum class Reason {
        /** Relácia nemá žiadny použiteľný záber. */
        NO_FRAMES,

        /** Výsledný JPEG sa nepodarilo zapísať. */
        WRITE_FAILED,
    }
}

/** Fázy priebehu hlásené cez [StitchOptions.onProgress]. */
object StitchStage {
    const val LOAD = "load"
    const val MATCH = "match"
    const val OPTIMIZE = "optimize"
    const val EXPOSURE = "exposure"
    const val SEAMS = "seams"
    const val BLEND = "blend"
    const val SAVE = "save"
}

/**
 * Zloženie relácie do ekvidištančnej panorámy. Volajúci musí mať načítanú natívnu knižnicu OpenCV
 * (Android: System.loadLibrary("opencv_java4"), PC: nu.pattern.OpenCV.loadLocally()).
 * Výstupný JPEG už obsahuje XMP GPano (cez [XmpGPano]).
 */
object PanoStitcher {
    fun stitch(session: SphereSession, sessionDir: File, outFile: File, options: StitchOptions = StitchOptions()): StitchResult {
        return PanoStitcherImpl(session, sessionDir, outFile, options).run()
    }
}
