package app.flowbar

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import kotlin.math.log10

/** A tall bar with a pointed leading edge: download fills down from the top, upload rises. */
class FlowBarView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var rising = false
    private var fill = 0f
    private var target = 0f
    private var animator: ValueAnimator? = null

    init {
        setBackgroundColor(context.getColor(R.color.track))
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) =
                outline.setRoundRect(0, 0, view.width, view.height, 14 * density)
        }
    }

    fun setUp(color: Int, rising: Boolean) {
        paint.color = color
        this.rising = rising
    }

    fun setSpeed(bytesPerSecond: Long) {
        val next = level(bytesPerSecond)
        if (next == target) return
        target = next
        animator?.cancel()
        animator = ValueAnimator.ofFloat(fill, next).apply {
            duration = 300
            addUpdateListener {
                fill = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        if (fill <= 0f) return
        val w = width.toFloat()
        val h = height.toFloat()
        val tip = h * fill
        val shoulder = tip - 44 * density // Can start above the bar, which clips it.
        path.rewind()
        path.moveTo(0f, minOf(0f, shoulder))
        path.lineTo(w, minOf(0f, shoulder))
        path.lineTo(w, shoulder)
        path.lineTo(w / 2, tip)
        path.lineTo(0f, shoulder)
        path.close()
        if (rising) canvas.scale(1f, -1f, 0f, h / 2)
        canvas.drawPath(path, paint)
    }

    companion object {
        /** Logarithmic, so slow and fast connections both move the bar: 1 KB/s is empty, 100 MB/s full. */
        fun level(bytesPerSecond: Long): Float =
            if (bytesPerSecond <= 1000) 0f
            else (log10(bytesPerSecond / 1000f) / 5f).coerceAtMost(1f)
    }
}
