package app.flowbar

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.hardware.display.DisplayManager
import android.provider.Settings.canDrawOverlays
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.widget.TextView

/** A small label drawn over the status bar, for people who turn the notification off. */
class FloatingMeter(private val service: Context) {
    private val context = service
        .createDisplayContext(service.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY))
        .createWindowContext(LayoutParams.TYPE_APPLICATION_OVERLAY, null)
    private val windows = context.getSystemService(WindowManager::class.java)
    private var view: TextView? = null
    private var placed: Any? = null

    /** [position] runs from 0 (left edge) to 100 (right edge). [widest] keeps the label from changing width. */
    fun show(text: String, widest: String, position: Int) {
        val label = view ?: run {
            if (!canDrawOverlays(service)) return
            label()
        }
        if (label.text.toString() != text) label.text = text

        val metrics = windows.maximumWindowMetrics
        val screen = metrics.bounds.width()
        val bar = metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
        val place = listOf(widest, position, screen, bar)
        if (view != null && place == placed) return
        placed = place
        val width = label.paint.measureText(widest).toInt() + label.paddingLeft + label.paddingRight
        val height = label.lineHeight
        val params = LayoutParams(
            width, height,
            LayoutParams.TYPE_APPLICATION_OVERLAY,
            LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCHABLE or
                LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = (screen - width) * position / 100
            y = ((bar - height) / 2).coerceAtLeast(0)
            alpha = 0.8f // Android lets touches through to the app behind only up to this opacity.
            fitInsetsTypes = 0
            layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        if (view == null) {
            windows.addView(label, params)
            view = label
        } else {
            windows.updateViewLayout(label, params)
        }
    }

    fun hide() {
        view?.let(windows::removeView)
        view = null
    }

    private fun label() = TextView(context).apply {
        setBackgroundResource(R.drawable.floating)
        setTextColor(context.getColor(R.color.floating_text))
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f)
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        gravity = Gravity.CENTER
        includeFontPadding = false
        maxLines = 1
        val side = (6 * resources.displayMetrics.density).toInt()
        setPadding(side, 0, side, 0)
    }
}
