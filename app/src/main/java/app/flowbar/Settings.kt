package app.flowbar

import android.content.Context

/** In the order the app screen lists them. */
enum class IconMode { DOWN, UP, BOTH }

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

    var floating: Boolean
        get() = prefs.getBoolean("floating", false)
        set(value) = prefs.edit().putBoolean("floating", value).apply()

    /** 0 is the left edge of the screen, 100 the right. */
    var floatingPosition: Int
        get() = prefs.getInt("floatingPosition", 30)
        set(value) = prefs.edit().putInt("floatingPosition", value).apply()

    var iconMode: IconMode
        get() = IconMode.entries.find { it.name == prefs.getString("icon", null) } ?: IconMode.DOWN
        set(value) = prefs.edit().putString("icon", value.name).apply()
}
