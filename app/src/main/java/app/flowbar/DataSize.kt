package app.flowbar

import java.util.Locale

/** An amount of data, such as "340 MB" or "1.2 GB". Units step by 1000. */
fun dataSize(bytes: Long): String {
    var value = bytes / 1e6
    var unit = "MB"
    if (value >= 999.5) {
        value /= 1000
        unit = "GB"
    }
    val digits = if (value > 0 && value < 99.95) 1 else 0
    return if (value > 0 && value < 0.1) "<0.1 MB" else String.format(Locale.US, "%.${digits}f %s", value, unit)
}
