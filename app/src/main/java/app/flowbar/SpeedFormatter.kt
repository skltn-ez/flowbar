package app.flowbar

import java.util.Locale

/** Formats bytes per second. Units step by 1000, as network speeds normally do. */
class SpeedFormatter(private val useBits: Boolean) {

    /** At most four characters, for the status bar icon: "0K", "1.2M", "300K". */
    fun short(bytesPerSecond: Long): String {
        val (number, unit) = scale(bytesPerSecond)
        return number + unit
    }

    /** For the notification and app screen: "1.2 MB/s" or "9.6 Mb/s". */
    fun full(bytesPerSecond: Long): String {
        val (number, unit) = parts(bytesPerSecond)
        return "$number $unit"
    }

    /** The number and its full unit, for screens that size them differently. */
    fun parts(bytesPerSecond: Long): Pair<String, String> {
        val (number, unit) = scale(bytesPerSecond)
        return number to "$unit${if (useBits) "b" else "B"}/s"
    }

    private fun scale(bytesPerSecond: Long): Pair<String, String> {
        var value = bytesPerSecond.coerceAtLeast(0) * (if (useBits) 8 else 1) / 1000.0
        var unit = 0
        // 999.5 would round up to 1000, so step to the next unit from there.
        while (value >= 999.5 && unit < UNITS.lastIndex) {
            value /= 1000
            unit++
        }
        val number = when {
            value < 0.05 -> "0"
            value < 9.95 -> String.format(Locale.US, "%.1f", value)
            else -> String.format(Locale.US, "%.0f", value)
        }
        return number to UNITS[unit]
    }

    private companion object { val UNITS = listOf("K", "M", "G") }
}
