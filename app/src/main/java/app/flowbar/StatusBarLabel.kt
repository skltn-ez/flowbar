package app.flowbar

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.widget.TextView

/** The speed, drawn to look like one of Android's own status bar icons. */
class StatusBarLabel(private val context: Context) {
    private val windows = context.getSystemService(WindowManager::class.java)
    private var view: TextView? = null
    private var placed: List<Any>? = null
    private var color: Int? = null

    /** Ends just left of [group]. [widest] keeps the window from changing size with every reading. */
    fun show(text: String, widest: String, group: IconGroup) {
        val label = view ?: create()
        if (label.text.toString() != text) label.text = text
        val place = listOf(widest, group.left, group.bar)
        if (place == placed) return
        placed = place
        val width = label.paint.measureText(widest).toInt() + 1
        val gap = (GAP_DP * context.resources.displayMetrics.density).toInt()
        val params = LayoutParams(
            width, group.bar.height(),
            LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCHABLE or
                LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = group.left - gap - width
            y = group.bar.top
            fitInsetsTypes = 0
            layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            windowAnimations = 0
        }
        if (view == null) {
            windows.addView(label, params)
            view = label
        } else {
            windows.updateViewLayout(label, params)
        }
    }

    fun tint(value: Int) {
        if (value == color) return
        color = value
        view?.let(::paint)
    }

    fun hide() {
        view?.let(windows::removeView)
        view = null
        placed = null
    }

    private fun create() = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
        includeFontPadding = false
        maxLines = 1
        importantForAccessibility = TextView.IMPORTANT_FOR_ACCESSIBILITY_NO
        paint(this)
    }

    /** Until the icon colour is known, a shadow keeps white text readable on any background. */
    private fun paint(label: TextView) {
        label.setTextColor(color ?: Color.WHITE)
        if (color == null) label.setShadowLayer(4f, 0f, 0f, Color.BLACK) else label.setShadowLayer(0f, 0f, 0f, 0)
    }

    private companion object { const val GAP_DP = 4 }
}
