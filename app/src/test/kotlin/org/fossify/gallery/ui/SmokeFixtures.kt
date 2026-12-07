package org.fossify.gallery.ui

import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** Pár skutočných JPEG súborov pre obrazovky, ktoré potrebujú fotku (prehliadač, Sféra, úpravy…). */
class SmokeFixtures(root: File) {

    val dir: File = File(root, "Fotky").apply { mkdirs() }
    val photos: List<File> = PHOTO_COLORS.mapIndexed { i, color -> jpeg(File(dir, "foto_${i + 1}.jpg"), 64, 48, color) }

    // guľová fotka má pomer strán 2 : 1 (equirektangulárna)
    val sphere: File = jpeg(File(dir, "sfera.jpg"), 128, 64, Color.CYAN)

    val photo: File get() = photos.first()

    private fun jpeg(file: File, width: Int, height: Int, color: Color): File {
        System.setProperty("java.awt.headless", "true")
        val img = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.color = color
        g.fillRect(0, 0, width, height)
        g.dispose()
        check(ImageIO.write(img, "jpg", file)) { "ImageIO nevie zapísať JPEG" }
        return file
    }

    private companion object {
        val PHOTO_COLORS = listOf(Color.RED, Color.GREEN, Color.BLUE)
    }
}
