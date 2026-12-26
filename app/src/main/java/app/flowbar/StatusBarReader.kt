package app.flowbar

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

/** Where the group of icons that holds Wi-Fi and battery starts, in the window [windowId]. */
data class IconGroup(val windowId: Int, val left: Int, val bar: Rect)

/** Looks at Android's own status bar and at no other window. */
class StatusBarReader(private val service: AccessibilityService) {

    /** Null when the status bar is hidden, or covered by the lock screen or the notification panel. */
    fun iconGroup(screen: Rect, barHeight: Int): IconGroup? {
        // Otherwise Android repeats what it saw last time, before icons came or went.
        if (Build.VERSION.SDK_INT >= 33) service.clearCache()
        var found: IconGroup? = null
        val bounds = Rect()
        for (window in service.windows) {
            if (window.type != AccessibilityWindowInfo.TYPE_SYSTEM) continue
            window.getBoundsInScreen(bounds)
            if (bounds.top > 0 || bounds.width() < screen.width() * 9 / 10) continue
            if (bounds.height() > barHeight * 3) {
                if (window.root?.packageName == SYSTEM_UI) return null
                continue
            }
            val root = window.root
            if (root != null && root.packageName != SYSTEM_UI) continue
            val icons = mutableListOf<Rect>()
            root?.let { collect(it, icons) }
            found = IconGroup(window.id, groupStart(icons, screen.width()), Rect(bounds))
        }
        return found
    }

    private fun collect(node: AccessibilityNodeInfo, into: MutableList<Rect>) {
        if (Build.VERSION.SDK_INT < 33) node.refresh()
        if (!node.isVisibleToUser) return
        if (node.childCount == 0) into += Rect().also(node::getBoundsInScreen)
        for (i in 0 until node.childCount) node.getChild(i)?.let { collect(it, into) }
    }

    /** Asks for the colour Android draws its icons in now. [onColor] is not called if that fails. */
    fun iconColor(group: IconGroup, onColor: (Int) -> Unit) {
        if (Build.VERSION.SDK_INT < 34) return
        service.takeScreenshotOfWindow(group.windowId, service.mainExecutor,
            object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                    result.hardwareBuffer.use { buffer ->
                        val bitmap = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                            ?.copy(Bitmap.Config.ARGB_8888, false) ?: return
                        val left = group.left.coerceIn(0, bitmap.width - 1)
                        val pixels = IntArray((bitmap.width - left) * bitmap.height)
                        bitmap.getPixels(pixels, 0, bitmap.width - left, left, 0, bitmap.width - left, bitmap.height)
                        iconColor(pixels)?.let(onColor)
                    }
                }

                override fun onFailure(errorCode: Int) = Unit
            })
    }

    companion object {
        private const val SYSTEM_UI = "com.android.systemui"

        /** The left edge of the leftmost icon in the right half, or a guess if no icon can be read. */
        fun groupStart(icons: List<Rect>, screenWidth: Int): Int =
            icons.filter { it.width() > 0 && it.left >= screenWidth / 2 }.minOfOrNull { it.left }
                ?: (screenWidth * 3 / 4)

        /**
         * The bar's own background is clear, and icons have a faint part and a strong part.
         * The strong part has the icon colour, which is itself partly see-through when dark.
         */
        fun iconColor(pixels: IntArray): Int? {
            val strongest = pixels.maxOfOrNull(Color::alpha) ?: 0
            if (strongest < 100) return null
            return pixels.filter { Color.alpha(it) >= strongest - 8 }
                .groupingBy { it }.eachCount().maxBy { it.value }.key
        }
    }
}
