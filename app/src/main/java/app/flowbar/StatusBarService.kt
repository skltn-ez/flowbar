package app.flowbar

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings.Global
import android.provider.Settings.Secure
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

/**
 * Shows the speed beside Android's own status bar icons, with no notification.
 * Android keeps an accessibility service running by itself, so none is needed.
 */
class StatusBarService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var settings: Settings
    private lateinit var reader: StatusBarReader
    private lateinit var label: StatusBarLabel
    private var engine: MeterEngine? = null
    private var group: IconGroup? = null
    private var colorChecked = 0L

    private val place = Runnable { place() }
    private val checkColor = Runnable { checkColor() }
    private val settingsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> sync() }

    override fun onServiceConnected() {
        settings = Settings(this)
        reader = StatusBarReader(this)
        label = StatusBarLabel(this)
        val boot = Global.getInt(contentResolver, Global.BOOT_COUNT, 0)
        if (settings.lastBoot != boot) {
            // Android starts this service after every reboot, whatever the user chose in the app.
            if (settings.lastBoot != 0 && !settings.startOnBoot) settings.enabled = false
            settings.lastBoot = boot
        }
        current = this
        settings.prefs.registerOnSharedPreferenceChangeListener(settingsListener)
        MeterService.stop(this)
        getSystemService(NotificationManager::class.java).cancelAll()
        sync()
    }

    /** Starts, stops or redraws the meter to match the settings. */
    fun sync() {
        val running = engine
        if (settings.enabled && running == null && !MeterService.running) {
            engine = MeterEngine(this, handler, settings) {
                place()
                if (SystemClock.elapsedRealtime() - colorChecked >= COLOR_EVERY_MS) checkColor()
            }.apply { start() }
        } else if (!settings.enabled && running != null) {
            stopMeter()
        } else {
            draw()
        }
    }

    private fun stopMeter() {
        engine?.stop()
        engine = null
        group = null
        handler.removeCallbacksAndMessages(null)
        label.hide()
    }

    /** Android's icons come and go, so the place is looked up again with each reading. */
    private fun place() {
        if (engine == null) return
        val metrics = getSystemService(WindowManager::class.java).maximumWindowMetrics
        val bar = metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
        val before = group
        group = reader.iconGroup(metrics.bounds, bar)
        if (before == null && group != null) checkColor()
        draw()
    }

    private fun draw() {
        val speed = Meter.latest?.speed
        val group = group
        if (engine == null || speed == null || group == null) return label.hide()
        val formatter = SpeedFormatter(settings.useBits)
        val down = formatter.short(speed.down)
        val up = formatter.short(speed.up)
        when (settings.iconMode) {
            IconMode.DOWN -> label.show(down, "999K", group)
            IconMode.UP -> label.show(up, "999K", group)
            IconMode.BOTH -> label.show("↓$down ↑$up", "↓999K ↑999K", group)
        }
    }

    private fun checkColor() {
        val group = group ?: return
        colorChecked = SystemClock.elapsedRealtime()
        reader.iconColor(group, label::tint)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (engine == null) return
        // The screen changed: the status bar may have hidden, or its icons may be changing colour.
        handler.removeCallbacks(checkColor)
        handler.postDelayed(checkColor, COLOR_SETTLE_MS)
        if (!handler.hasCallbacks(place)) handler.post(place)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        handler.post(place)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (current == this) {
            current = null
            settings.prefs.unregisterOnSharedPreferenceChangeListener(settingsListener)
            stopMeter()
        }
        super.onDestroy()
    }

    companion object {
        private const val COLOR_EVERY_MS = 5_000L
        private const val COLOR_SETTLE_MS = 500L

        var current: StatusBarService? = null
            private set

        /** Whether the user has turned this on in Android's settings, even if it has yet to start. */
        fun isOn(context: Context): Boolean =
            Secure.getString(context.contentResolver, Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
                .split(':')
                .any { ComponentName.unflattenFromString(it)?.packageName == context.packageName }
    }
}
