package org.fossify.gallery.spherecore

import java.io.File

/** Metadáta guľovej/panoramatickej fotky podľa špecifikácie Google Photo Sphere XMP (GPano). */
data class GPanoInfo(
    val projectionType: String = "equirectangular",
    val fullPanoWidth: Int,
    val fullPanoHeight: Int,
    val croppedWidth: Int,
    val croppedHeight: Int,
    val croppedLeft: Int = 0,
    val croppedTop: Int = 0,
    val usePanoramaViewer: Boolean = true,
    /** Kompasový azimut stredu panorámy, null = neznámy. */
    val poseHeadingDeg: Double? = null,
    /**
     * Kompasový azimut úvodného pohľadu; Sféra zapisuje azimut prvého záberu (stred obrázka, ak sa plátno
     * neotáčalo; pozri [poseHeadingFor]).
     */
    val initialViewHeadingDeg: Double = 0.0,
    val initialHorizontalFovDeg: Double = 75.0,
    val sourcePhotosCount: Int = 0,
    val exposureLockUsed: Boolean = false,
    /** ISO 8601 UTC, napr. 2026-11-26T08:15:00.000Z; prázdne = nezapisovať. */
    val firstPhotoDate: String = "",
    val lastPhotoDate: String = "",
    val software: String = SFERA_SOFTWARE,
    /** Zhrnutie skladania vo vlastnom mennom priestore Galérie+ (null = nezapisovať / v súbore nie je). */
    val diagnostics: StitchDiagnostics? = null,
) {
    /** Celá guľa 360° × 180° (nie výrez). */
    val isFullSphere: Boolean
        get() = croppedLeft == 0 && croppedTop == 0 && croppedWidth == fullPanoWidth && croppedHeight == fullPanoHeight &&
            fullPanoWidth == 2 * fullPanoHeight

    /**
     * Úvodný azimut pohľadu voči stredu obrázka (stupne −180..180, doprava kladný). GPano azimuty sú kompasové
     * a stred obrázka má azimut PoseHeading. Gule zo Sféry pred 0.68 mali InitialViewHeading = 0 a PoseHeading =
     * kompas, takže by sa otvorili na sever (pri nekompletnej guli často do čiernej); pri nich platí stred obrázka,
     * teda prvý záber.
     */
    fun initialViewYawDeg(): Double {
        val pose = poseHeadingDeg ?: 0.0
        // nové gule (od 0.68) nesú zhrnutie skladania; pri nich platí zápis, ako je (aj PoseHeading ≠ 0 bez kompasu)
        val legacySfera = software == SFERA_SOFTWARE && diagnostics == null &&
            initialViewHeadingDeg == 0.0 && pose != 0.0
        return if (legacySfera) 0.0 else wrap180(initialViewHeadingDeg - pose)
    }

    /** Úvodná výška pohľadu (stupne): horizont, ak ho výrez obsahuje, inak stred výrezu. */
    fun initialViewPitchDeg(): Double {
        if (fullPanoHeight <= 0) return 0.0
        val top = (0.5 - croppedTop.toDouble() / fullPanoHeight) * 180.0
        val bottom = (0.5 - (croppedTop + croppedHeight).toDouble() / fullPanoHeight) * 180.0
        return if (0.0 in bottom..top) 0.0 else (top + bottom) / 2
    }

    companion object {
        /** Podpis Sféry v StitchingSoftware/CaptureSoftware. */
        const val SFERA_SOFTWARE = "Galéria+ Sféra"

        /**
         * PoseHeading (kompasový azimut stredu plnej panorámy) pre guľu, ktorej stred leží [centerYawDeg] od prvého
         * záberu s kompasovým azimutom [firstFrameHeadingDeg]. Bez kompasu sa berie prvý záber ako 0°, aby úvodný
         * pohľad ([initialViewYawDeg]) aj tak smeroval na prvý záber; null = neznámy a nepotrebný.
         */
        fun poseHeadingFor(firstFrameHeadingDeg: Double?, centerYawDeg: Double): Double? {
            if (firstFrameHeadingDeg == null && centerYawDeg == 0.0) return null
            val a = ((firstFrameHeadingDeg ?: 0.0) + centerYawDeg) % 360.0
            return if (a < 0) a + 360.0 else a
        }

        /** InitialViewHeading: kompasový azimut prvého záberu (bez kompasu 0° ako v [poseHeadingFor]). */
        fun initialHeadingFor(firstFrameHeadingDeg: Double?): Double = firstFrameHeadingDeg ?: 0.0

        private fun wrap180(a: Double): Double {
            var x = a % 360.0
            if (x > 180) x -= 360
            if (x < -180) x += 360
            return x
        }
    }
}

/**
 * Zápis a čítanie XMP GPano v JPEG. XMP ide do segmentu APP1 s hlavičkou "http://ns.adobe.com/xap/1.0/\u0000",
 * hneď za SOI/APP0/EXIF. Čítanie rozumie atribútovému aj elementovému zápisu (staré fotky z Photo Sphere).
 * Zhrnutie skladania ([GPanoInfo.diagnostics]) ide do samostatného rdf:Description s menným priestorom
 * [DIAG_NS] (predpona GSfera), ktorý prehliadače tretích strán ignorujú.
 */
object XmpGPano {
    /** Vloží (alebo nahradí existujúci) XMP paket s GPano do JPEG súboru na mieste. */
    fun write(jpeg: File, info: GPanoInfo) = XmpGPanoImpl.write(jpeg, info)

    /** Prečíta GPano z JPEG; null, ak tam nie je alebo nie je ekvidištančné. */
    fun read(jpeg: File): GPanoInfo? = XmpGPanoImpl.read(jpeg)

    /** To isté z prvých bajtov súboru (napr. z content URI); stačí prvých ~256 kB. */
    fun read(head: ByteArray): GPanoInfo? = XmpGPanoImpl.read(head)

    fun buildPacket(info: GPanoInfo): String = XmpGPanoImpl.buildPacket(info)

    /** Menný priestor zhrnutia skladania Galérie+ (doména .invalid je vyhradená, nikdy nebude skutočná). */
    const val DIAG_NS = "http://galeria-plus.invalid/ns/sfera/1.0/"
}
