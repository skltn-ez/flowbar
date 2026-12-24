package app.flowbar

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

class SignalBarsView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.accent) }

    var bars = 0
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        val unit = width / 11f // Four bars two units wide, with one-unit gaps.
        for (i in 0 until 4) {
            paint.alpha = if (i < bars) 255 else 60
            val left = i * 3 * unit
            val top = height * (3 - i) / 4f * 0.9f
            canvas.drawRoundRect(left, top, left + 2 * unit, height.toFloat(), unit / 2, unit / 2, paint)
        }
    }
}
