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

    /** Android's boot number when the status bar service last started; 0 if it never has. */
    var lastBoot: Int
        get() = prefs.getInt("lastBoot", 0)
        set(value) = prefs.edit().putInt("lastBoot", value).apply()

    var iconMode: IconMode
        get() = IconMode.entries.find { it.name == prefs.getString("icon", null) } ?: IconMode.DOWN
        set(value) = prefs.edit().putString("icon", value.name).apply()
}
