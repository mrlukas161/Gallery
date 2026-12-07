package org.fossify.gallery.ui

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Point
import android.graphics.Rect
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import java.io.File
import java.io.FileOutputStream

/**
 * Snímka obrazovky v Robolectricu (len s -Pui -Psnimky, `@GraphicsMode(NATIVE)`): všetky okná appky
 * (aktivita, dialóg, rozbalené menu) sa nakreslia cez View.draw do jedného Bitmapu veľkosti displeja a uložia
 * ako PNG do priečinka zo systémovej vlastnosti `snimky.dir` (app/build/snimky, do gitu sa nedostane).
 * Vlastné zachytenie namiesto Roborazzi: bez novej knižnice, stačí PNG pre vedúceho (snímky nie sú brána).
 */
object ScreenCapture {

    private const val DIR_PROPERTY = "snimky.dir"
    private const val PNG_QUALITY = 100
    private const val MAX_ALPHA = 255

    val dir: File? get() = System.getProperty(DIR_PROPERTY)?.let(::File)

    fun save(activity: Activity, name: String): File {
        val out = checkNotNull(dir) { "chýba -Psnimky (systémová vlastnosť $DIR_PROPERTY)" }.apply { mkdirs() }
        val metrics = activity.resources.displayMetrics
        val bitmap = Bitmap.createBitmap(metrics.widthPixels, metrics.heightPixels, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.BLACK)
        val drawn = windows().map { (view, params) -> drawWindow(canvas, view, params) }
        val file = File(out, "$name.png")
        FileOutputStream(file).use { check(bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)) }
        bitmap.recycle()
        println("SNÍMKA ${file.name}: okná ${drawn.joinToString()}")
        return file
    }

    // Okná appky zoradené podľa typu ako na telefóne (aktivita → dialóg → vyskakovacie menu); poradie pridania
    // nestačí – dialóg otvorený v onCreate sa pridá skôr než okno aktivity. Skryté API, preto reflexia.
    private fun windows(): List<Pair<View, WindowManager.LayoutParams>> {
        val cls = Class.forName("android.view.WindowManagerGlobal")
        val global = cls.getMethod("getInstance").invoke(null)
        fun list(field: String): List<*> =
            (cls.getDeclaredField(field).apply { isAccessible = true }.get(global) as List<*>).toList()
        val all = list("mViews").zip(list("mParams"))
            .map { (view, params) -> view as View to params as WindowManager.LayoutParams }
        val (shown, skipped) = all.partition { (view, _) ->
            view.visibility == View.VISIBLE && view.width > 0 && view.height > 0
        }
        skipped.forEach { (view, params) ->
            println("SNÍMKA: vynechané okno ${params.title} (${view.width}×${view.height}, ${view.visibility})")
        }
        return shown.sortedBy { (_, params) -> params.type }
    }

    // vráti popis okna do výpisu (trieda, veľkosť, poloha) – podľa neho sa dá overiť, čo snímka obsahuje
    private fun drawWindow(canvas: Canvas, view: View, params: WindowManager.LayoutParams): String {
        if (params.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0) {
            canvas.drawColor(Color.argb((params.dimAmount * MAX_ALPHA).toInt(), 0, 0, 0))
        }
        val at = position(view, params, canvas.width, canvas.height)
        canvas.save()
        canvas.translate(at.x.toFloat(), at.y.toFloat())
        view.draw(canvas)
        canvas.restore()
        return "${params.title} ${view.width}×${view.height} @${at.x},${at.y}"
    }

    // Robolectric nie vždy dopočíta polohu okna na displeji – vtedy ju určí gravitácia okna ako na telefóne
    // (dialóg v strede, menu na súradniciach x/y od PopupWindow).
    private fun position(view: View, params: WindowManager.LayoutParams, width: Int, height: Int): Point {
        val location = IntArray(2)
        view.getLocationOnScreen(location)
        if (location[0] != 0 || location[1] != 0) return Point(location[0], location[1])
        val frame = Rect()
        val gravity = if (params.gravity == Gravity.NO_GRAVITY) Gravity.CENTER else params.gravity
        Gravity.apply(gravity, view.width, view.height, Rect(0, 0, width, height), params.x, params.y, frame,
            View.LAYOUT_DIRECTION_LTR)
        return Point(frame.left, frame.top)
    }
}
