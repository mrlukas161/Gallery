package org.fossify.gallery.spherecore

import java.util.Locale

/**
 * Krátke technické zhrnutie skladania. Zapisuje sa do XMP výslednej fotky (vlastný menný priestor Galérie+,
 * pozri [XmpGPano]) a čitateľne do stitch_log.txt – jediný spôsob, ako z hotovej gule spätne zistiť, čo sa dialo.
 * Prehliadače tretích strán ho ignorujú (iný menný priestor, polia GPano sa nemenia).
 */
data class StitchDiagnostics(
    /** Verzia appky, ktorá guľu zložila (prázdne = neznáma, napr. skladanie na PC). */
    val appVersion: String = "",
    /** Pomer priblíženia CameraX pri snímaní (1 = hlavný objektív, < 1 = ultraširoký). */
    val zoomRatio: Double = 1.0,
    /** Odkiaľ je zadané zorné pole: "characteristics" | "exif" | "assumed". */
    val fovSource: String = "",
    /** Zadané zorné pole záberu na výšku (z relácie), stupne. */
    val hFovDeg: Double = 0.0,
    val vFovDeg: Double = 0.0,
    /** Zorné pole po doladení ohniska, stupne. */
    val refinedHFovDeg: Double = 0.0,
    val refinedVFovDeg: Double = 0.0,
    /** Radiálne skreslenie k1 (model v Distortion.kt) a z neho posun v rohu záberu v percentách. */
    val k1: Double = 0.0,
    val distortionCornerPct: Double = 0.0,
    /** Záberov v relácii, použitých a z použitých ostalo len podľa senzorov (bez zhôd). */
    val framesTotal: Int = 0,
    val framesUsed: Int = 0,
    val framesSensorOnly: Int = 0,
    /** Zvyšková chyba zhôd po doladení (stupne), NaN = nedolaďovalo sa. */
    val rmsDeg: Double = Double.NaN,
    /** Počet prijatých dvojíc záberov so zhodami. */
    val pairs: Int = 0,
    /** Šírka plnej panorámy (px). */
    val outWidth: Int = 0,
    /** Časy fáz v sekundách v poradí behu (kľúče: load, features, matching, refine, lowres, seams, blend, save). */
    val phaseSeconds: Map<String, Double> = emptyMap(),
) {
    /** Druh objektívu podľa priblíženia. */
    val lensName: String
        get() = when {
            zoomRatio < 0.95 -> "ultraširoký"
            zoomRatio > 1.05 -> "priblížený"
            else -> "hlavný"
        }

    /** Čitateľné zhrnutie pre stitch_log.txt. */
    fun toLogText(): String {
        val sb = StringBuilder("ZHRNUTIE SKLADANIA\n")
        fun line(k: String, v: String) = sb.append("  ").append(k).append(": ").append(v).append('\n')
        line("verzia appky", appVersion.ifEmpty { "neznáma" })
        line("objektív", "$lensName, zoom ${fmt(zoomRatio, 2)}× (zorné pole: $fovSource)")
        line("zorné pole zadané", "${fmt(hFovDeg, 2)}° × ${fmt(vFovDeg, 2)}°")
        line("zorné pole doladené", "${fmt(refinedHFovDeg, 2)}° × ${fmt(refinedVFovDeg, 2)}°")
        line("skreslenie", "k1 = ${fmt(k1, 5)}, v rohu ${fmt(distortionCornerPct, 2)} %")
        line("zábery", "$framesUsed použitých z $framesTotal, len podľa senzorov $framesSensorOnly")
        line("zvyšková chyba", if (rmsDeg.isNaN()) "nedolaďovalo sa" else "${fmt(rmsDeg, 3)}°")
        line("dvojíc so zhodami", pairs.toString())
        line("šírka výstupu", "$outWidth px")
        line("časy fáz", phaseText())
        return sb.toString()
    }

    /** Časy fáz ako "load=1.2;features=6.3;…" (zápis do XMP, desatinná bodka). */
    fun phaseText(): String = phaseSeconds.entries.joinToString(";") { "${it.key}=${fmt(it.value, 1)}" }

    companion object {
        internal fun fmt(v: Double, decimals: Int): String = String.format(Locale.ROOT, "%.${decimals}f", v)

        /** Opak [phaseText]; neplatné položky preskočí. */
        fun parsePhases(s: String): Map<String, Double> {
            val out = LinkedHashMap<String, Double>()
            for (part in s.split(';')) {
                val k = part.substringBefore('=', "").trim()
                val v = part.substringAfter('=', "").trim().toDoubleOrNull()
                if (k.isNotEmpty() && v != null) out[k] = v
            }
            return out
        }
    }
}
