package org.fossify.gallery.pccamera

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.time.LocalDateTime
import javax.imageio.ImageIO

class PcCameraLogicTest {
    private fun jpeg(w: Int = 16, h: Int = 8): ByteArray {
        val img = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        val out = ByteArrayOutputStream()
        ImageIO.write(img, "jpg", out)
        return out.toByteArray()
    }

    private fun u8(b: ByteArray, i: Int) = b[i].toInt() and 0xFF

    // hodnota EXIF Orientation zo segmentu APP1 vloženého JpegOrient (null = segment nie je)
    private fun orientationOf(b: ByteArray): Int? {
        var i = 2
        while (i + 4 <= b.size && u8(b, i) == 0xFF) {
            val marker = u8(b, i + 1)
            val len = (u8(b, i + 2) shl 8) or u8(b, i + 3)
            if (marker == 0xE1 && String(b, i + 4, 4, Charsets.US_ASCII) == "Exif") {
                val tiff = i + 10
                assertEquals('M'.code, u8(b, tiff))
                assertEquals(0x0112, (u8(b, tiff + 10) shl 8) or u8(b, tiff + 11))
                return (u8(b, tiff + 18) shl 8) or u8(b, tiff + 19)
            }
            if (marker == 0xDA) return null
            i += 2 + len
        }
        return null
    }

    @Test
    fun exifValueFromDegrees() {
        assertEquals(1, JpegOrient.exifValue(0))
        assertEquals(6, JpegOrient.exifValue(90))
        assertEquals(3, JpegOrient.exifValue(180))
        assertEquals(8, JpegOrient.exifValue(270))
        assertEquals(8, JpegOrient.exifValue(-90))
        assertEquals(6, JpegOrient.exifValue(450))
        assertEquals(1, JpegOrient.exifValue(45))
    }

    @Test
    fun noRotationOrNotJpegLeavesBytesAlone() {
        val j = jpeg()
        assertSame(j, JpegOrient.withOrientation(j, 0))
        val notJpeg = byteArrayOf(1, 2, 3, 4)
        assertSame(notJpeg, JpegOrient.withOrientation(notJpeg, 90))
        assertEquals(0, JpegOrient.withOrientation(ByteArray(0), 90).size)
    }

    @Test
    fun orientationIsInsertedAfterJfifAndJpegStaysValid() {
        val j = jpeg(16, 8)
        assertEquals(0xE0, u8(j, 3)) // ImageIO píše JFIF APP0 ako YuvImage
        for (deg in listOf(90, 180, 270)) {
            val o = JpegOrient.withOrientation(j, deg)
            assertEquals(j.size + JpegOrient.app1(deg).size, o.size)
            assertEquals(0xD8, u8(o, 1))
            assertEquals("APP0 ostáva prvý", 0xE0, u8(o, 3))
            assertEquals(JpegOrient.exifValue(deg), orientationOf(o))
            val img = ImageIO.read(ByteArrayInputStream(o))
            assertNotNull("JPEG s EXIF sa dá prečítať", img)
            assertEquals(16, img.width)
            assertEquals(8, img.height)
        }
        assertNull(orientationOf(j))
    }

    @Test
    fun app1SegmentLengthMatches() {
        val s = JpegOrient.app1(90)
        assertEquals(0xFF, u8(s, 0))
        assertEquals(0xE1, u8(s, 1))
        assertEquals(s.size - 2, (u8(s, 2) shl 8) or u8(s, 3))
    }

    @Test
    fun nv21FromPlanarAndInterleavedPlanesWithRowPadding() {
        val w = 4
        val h = 2
        // Y s rowStride 6 (výplň), U a V po riadkoch 2 hodnôt
        val y = ByteBuffer.wrap(byteArrayOf(1, 2, 3, 4, 0, 0, 5, 6, 7, 8, 0, 0))
        val planar = Nv21.from(
            w, h, y, 6, ByteBuffer.wrap(byteArrayOf(10, 11)), ByteBuffer.wrap(byteArrayOf(20, 21)), 2, 1
        )
        assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 20, 10, 21, 11), planar)
        // pixelStride 2 (U a V prekladané v jednom buffri, ako na väčšine telefónov)
        val uv = byteArrayOf(10, 20, 11, 21)
        val u = ByteBuffer.wrap(uv)
        val v = ByteBuffer.wrap(uv.copyOfRange(1, uv.size) + byteArrayOf(0))
        val inter = Nv21.from(w, h, ByteBuffer.wrap(byteArrayOf(1, 2, 3, 4, 0, 0, 5, 6, 7, 8, 0, 0)), 6, u, v, 4, 2)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 20, 10, 21, 11), inter)
    }

    @Test
    fun pacerLimitsFramesPerSecond() {
        val p = FramePacer(12)
        assertTrue(p.take(1_000))
        assertFalse(p.take(1_050))
        assertTrue(p.take(1_083))
        assertFalse(p.take(1_100))
        assertTrue(p.take(5_000))
        // nezmyselné fps sa obmedzí
        val fast = FramePacer(1000)
        assertTrue(fast.take(0))
        assertFalse(fast.take(10))
        assertTrue(fast.take(33))
    }

    @Test
    fun targetRotationFollowsHowThePhoneIsHeld() {
        assertEquals(0, PcCameraLogic.targetRotation(0))
        assertEquals(0, PcCameraLogic.targetRotation(44))
        assertEquals(3, PcCameraLogic.targetRotation(45))
        assertEquals(3, PcCameraLogic.targetRotation(90))
        assertEquals(2, PcCameraLogic.targetRotation(180))
        assertEquals(1, PcCameraLogic.targetRotation(270))
        assertEquals(0, PcCameraLogic.targetRotation(315))
        assertEquals(0, PcCameraLogic.targetRotation(359))
        assertNull(PcCameraLogic.targetRotation(-1))
    }

    @Test
    fun photoNameHasDateAndMillis() {
        assertEquals(
            "IMG_20261201_093005_042.jpg",
            PcCameraLogic.photoName(LocalDateTime.of(2026, 12, 1, 9, 30, 5, 42_000_000))
        )
    }
}
