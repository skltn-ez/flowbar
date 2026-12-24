package app.flowbar

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.Typeface

/** Draws the speed as a white-on-clear square; Android tints it to suit the status bar. */
class IconRenderer {
    private val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(bitmap)
    private val bounds = Rect()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.LEFT
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }

    /** One centred line, or two when [second] is given. The same bitmap is reused on every call. */
    fun draw(first: String, second: String? = null): Bitmap {
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        if (second == null) {
            drawFitted(first, (SIZE - SINGLE) / 2, SINGLE)
        } else {
            val half = (SIZE - GAP) / 2
            drawFitted(first, 0, half)
            drawFitted(second, SIZE - half, half)
        }
        return bitmap
    }

    /** Fills the line's height, then squeezes the text sideways if it is too wide. */
    private fun drawFitted(text: String, top: Int, height: Int) {
        paint.textScaleX = 1f
        paint.textSize = 100f
        paint.getTextBounds("0", 0, 1, bounds)
        paint.textSize = 100f * height / bounds.height()
        paint.getTextBounds(text, 0, text.length, bounds)
        if (bounds.width() > SIZE) {
            paint.textScaleX = SIZE.toFloat() / bounds.width() * 0.98f
        }
        paint.getTextBounds(text, 0, text.length, bounds)
        val x = (SIZE - bounds.width()) / 2f - bounds.left
        canvas.drawText(text, x, (top + height).toFloat(), paint)
    }

    private companion object {
        const val SIZE = 96
        const val GAP = 10
        const val SINGLE = 46
    }
}
