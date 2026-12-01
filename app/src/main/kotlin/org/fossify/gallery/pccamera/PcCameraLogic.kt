package org.fossify.gallery.pccamera

import java.nio.ByteBuffer
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

// Čistá logika „Fotoaparátu pre PC“ (bez Androidu, testy PcCameraLogicTest): otočenie náhľadovej snímky cez EXIF,
// prevod YUV_420_888 -> NV21 pre YuvImage, tempo snímok pre PC, natočenie telefónu a názov fotky.

// Náhľadová snímka pre PC je JPEG v orientácii senzora (YuvImage). Namiesto prepočtu pixelov (dekódovanie, otočenie,
// nové kódovanie pri každej snímke) dostane EXIF značku Orientation — prehliadač ju pri <img> rešpektuje sám.
object JpegOrient {
    private const val SOI_1 = 0xFF
    private const val SOI_2 = 0xD8
    private const val MARKER = 0xFF
    private const val APP0 = 0xE0
    private const val APP1 = 0xE1
    private const val SEG_HEADER = 4
    private const val BYTE = 0xFF
    private const val SHIFT = 8
    private const val TAG_ORIENTATION = 0x0112
    private const val TIFF_MAGIC: Byte = 42
    private const val IFD0_OFFSET: Byte = 8
    private const val LEN_HI = 2
    private const val LEN_LO = 3
    private const val TYPE_SHORT = 3
    private const val DEG_90 = 90
    private const val DEG_180 = 180
    private const val DEG_270 = 270
    private const val FULL = 360
    private const val EXIF_NORMAL = 1
    private const val EXIF_90 = 6
    private const val EXIF_180 = 3
    private const val EXIF_270 = 8

    // stupne v smere hodinových ručičiek, o ktoré treba obraz otočiť -> hodnota EXIF Orientation
    fun exifValue(degrees: Int): Int = when (((degrees % FULL) + FULL) % FULL) {
        DEG_90 -> EXIF_90
        DEG_180 -> EXIF_180
        DEG_270 -> EXIF_270
        else -> EXIF_NORMAL
    }

    // segment APP1 "Exif" s jedinou značkou Orientation (TIFF big-endian, jedno IFD)
    fun app1(degrees: Int): ByteArray {
        val v = exifValue(degrees)
        val body = byteArrayOf(
            'E'.code.toByte(), 'x'.code.toByte(), 'i'.code.toByte(), 'f'.code.toByte(), 0, 0,
            // TIFF hlavička (big-endian), IFD0 na offsete 8
            'M'.code.toByte(), 'M'.code.toByte(), 0, TIFF_MAGIC, 0, 0, 0, IFD0_OFFSET,
            0, 1, // 1 záznam
            (TAG_ORIENTATION shr SHIFT).toByte(), (TAG_ORIENTATION and BYTE).toByte(), 0, TYPE_SHORT.toByte(),
            0, 0, 0, 1, 0, v.toByte(), 0, 0, // počet 1, hodnota (SHORT zarovnaný vľavo)
            0, 0, 0, 0, // ďalšie IFD: žiadne
        )
        val len = body.size + 2
        return byteArrayOf(MARKER.toByte(), APP1.toByte(), (len shr SHIFT).toByte(), (len and BYTE).toByte()) + body
    }

    // JPEG s vloženým EXIF otočením (za SOI a prípadný JFIF APP0). 0° alebo niečo, čo nie je JPEG -> bez zmeny.
    fun withOrientation(jpeg: ByteArray, degrees: Int): ByteArray {
        if (exifValue(degrees) == EXIF_NORMAL || !isJpeg(jpeg)) return jpeg
        var at = 2
        if (jpeg.size > at + SEG_HEADER && u8(jpeg, at) == MARKER && u8(jpeg, at + 1) == APP0) {
            val segLen = (u8(jpeg, at + LEN_HI) shl SHIFT) or u8(jpeg, at + LEN_LO)
            if (at + 2 + segLen <= jpeg.size) at += 2 + segLen
        }
        val seg = app1(degrees)
        val out = ByteArray(jpeg.size + seg.size)
        System.arraycopy(jpeg, 0, out, 0, at)
        System.arraycopy(seg, 0, out, at, seg.size)
        System.arraycopy(jpeg, at, out, at + seg.size, jpeg.size - at)
        return out
    }

    fun isJpeg(b: ByteArray) = b.size > 2 && u8(b, 0) == SOI_1 && u8(b, 1) == SOI_2

    private fun u8(b: ByteArray, i: Int) = b[i].toInt() and BYTE
}

// YUV_420_888 (roviny s ľubovoľným rowStride / pixelStride) -> NV21 (Y, potom striedavo V a U) pre YuvImage.
object Nv21 {
    @Suppress("LongParameterList")
    fun from(
        width: Int,
        height: Int,
        y: ByteBuffer,
        yRowStride: Int,
        u: ByteBuffer,
        v: ByteBuffer,
        uvRowStride: Int,
        uvPixelStride: Int,
    ): ByteArray {
        val out = ByteArray(width * height + 2 * (width / 2) * (height / 2))
        var o = 0
        for (row in 0 until height) {
            y.position(row * yRowStride)
            y.get(out, o, width)
            o += width
        }
        val cw = width / 2
        val ch = height / 2
        for (row in 0 until ch) {
            val base = row * uvRowStride
            for (col in 0 until cw) {
                val i = base + col * uvPixelStride
                out[o++] = v.get(i)
                out[o++] = u.get(i)
            }
        }
        return out
    }
}

// Najviac `fps` snímok za sekundu pre PC (kamera dáva 30; kódovanie JPEG a Wi-Fi by inak zbytočne pálili batériu).
class FramePacer(fps: Int) {
    private val intervalMs = MS_PER_S / fps.coerceIn(1, MAX_FPS)
    private var last = Long.MIN_VALUE

    fun take(nowMs: Long): Boolean {
        if (last != Long.MIN_VALUE && nowMs - last < intervalMs) return false
        last = nowMs
        return true
    }

    private companion object {
        const val MS_PER_S = 1000L
        const val MAX_FPS = 30
    }
}

object PcCameraLogic {
    // tempo a kvalita náhľadu pre PC; náhľad ~1280 × 960 (4 : 3), na Wi-Fi ~1 MB/s
    const val FPS = 12
    const val PREVIEW_QUALITY = 70
    const val PREVIEW_W = 1280
    const val PREVIEW_H = 960
    const val PHOTO_QUALITY = 95

    // kam sa fotky ukladajú (DCIM/Camera = ako systémový fotoaparát: rovnaký album, zálohy, rovnaké pravidlá)
    const val SUBDIR = "Camera"

    private val NAME = DateTimeFormatter.ofPattern("'IMG_'yyyyMMdd_HHmmss_SSS'.jpg'")

    fun photoName(now: LocalDateTime): String = NAME.format(now)

    private const val ROT_0 = 0
    private const val ROT_90 = 1
    private const val ROT_180 = 2
    private const val ROT_270 = 3
    private const val A_45 = 45
    private const val A_135 = 135
    private const val A_225 = 225
    private const val A_315 = 315

    // OrientationEventListener (0–359°, -1 = nevedno) -> Surface.ROTATION_* pre cieľové otočenie záberu (podľa
    // dokumentácie CameraX: telefón otočený doprava = ROTATION_270). null = ponechať doterajšie.
    fun targetRotation(orientationDeg: Int): Int? = when (orientationDeg) {
        in A_45 until A_135 -> ROT_270
        in A_135 until A_225 -> ROT_180
        in A_225 until A_315 -> ROT_90
        in 0 until A_45, in A_315 until FULL_CIRCLE -> ROT_0
        else -> null
    }

    private const val FULL_CIRCLE = 360
}
