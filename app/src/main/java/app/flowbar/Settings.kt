package app.flowbar

import android.content.Context

enum class IconMode { BOTH, DOWN, UP }

class Settings(context: Context) {
    val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Whether the user wants the meter on; survives reboots. */
    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(value) = prefs.edit().putBoolean("enabled", value).apply()

    var startOnBoot: Boolean
        get() = prefs.getBoolean("startOnBoot", true)
        set(value) = prefs.edit().putBoolean("startOnBoot", value).apply()

    var useBits: Boolean
        get() = prefs.getBoolean("useBits", false)
        set(value) = prefs.edit().putBoolean("useBits", value).apply()

    var refreshSeconds: Int
        get() = prefs.getInt("refreshSeconds", 1)
        set(value) = prefs.edit().putInt("refreshSeconds", value).apply()

    var iconMode: IconMode
        get() = IconMode.entries.getOrElse(prefs.getInt("iconMode", 0)) { IconMode.BOTH }
        set(value) = prefs.edit().putInt("iconMode", value.ordinal).apply()
}
