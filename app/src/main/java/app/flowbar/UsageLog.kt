package app.flowbar

import android.content.Context
import java.time.LocalDate

/** Bytes moved in one day. */
data class Usage(
    val wifiDown: Long = 0,
    val wifiUp: Long = 0,
    val mobileDown: Long = 0,
    val mobileUp: Long = 0,
) {
    val down get() = wifiDown + mobileDown
    val up get() = wifiUp + mobileUp
    val wifi get() = wifiDown + wifiUp
    val mobile get() = mobileDown + mobileUp
    val total get() = wifi + mobile

    operator fun plus(other: Usage) = Usage(
        wifiDown + other.wifiDown, wifiUp + other.wifiUp,
        mobileDown + other.mobileDown, mobileUp + other.mobileUp)
}

data class Sample(val mobile: Boolean, val counters: Counters)

/**
 * Daily data totals, kept for [KEEP_DAYS] days in the app's private storage.
 *
 * Android's counters only say how much has moved since the phone started, so the log
 * keeps the last reading and adds the difference. That also catches up on data used
 * while the screen was off or the app was briefly not running.
 */
class UsageLog(context: Context) {
    private val prefs = context.getSharedPreferences("usage", Context.MODE_PRIVATE)

    fun record(today: LocalDate, bootCount: Int, samples: Map<String, Sample>) {
        if (samples.isEmpty()) return
        val before = baseline()
        val rebooted = prefs.contains(BOOT) && prefs.getInt(BOOT, 0) != bootCount
        var added = Usage()
        val edit = prefs.edit()
        // Readings from before a reboot mean nothing now, even for networks not seen yet.
        if (rebooted) before.keys.forEach { edit.remove(BASE + it) }
        for ((name, sample) in samples) {
            val now = sample.counters
            val last = if (rebooted) Counters(0, 0) else before[name]?.counters ?: now
            val down = if (now.rx >= last.rx) now.rx - last.rx else now.rx
            val up = if (now.tx >= last.tx) now.tx - last.tx else now.tx
            added += if (sample.mobile) Usage(mobileDown = down, mobileUp = up) else Usage(down, up)
            edit.putString(BASE + name, "${if (sample.mobile) 1 else 0},${now.rx},${now.tx}")
        }
        edit.putInt(BOOT, bootCount)
        if (added.total > 0) {
            val sum = on(today) + added
            edit.putString(DAY + today, "${sum.wifiDown},${sum.wifiUp},${sum.mobileDown},${sum.mobileUp}")
            val oldest = today.minusDays(KEEP_DAYS - 1)
            days().filter { it.first < oldest }.forEach { edit.remove(DAY + it.first) }
        }
        edit.apply()
    }

    /** Called when the user stops the meter, so data used while it is off is not logged. */
    fun forgetReadings() {
        val edit = prefs.edit().remove(BOOT)
        baseline().keys.forEach { edit.remove(BASE + it) }
        edit.apply()
    }

    fun baseline(): Map<String, Sample> = entries(BASE).associate { (name, v) ->
        name to Sample(v[0] == 1L, Counters(v[1], v[2]))
    }

    fun on(day: LocalDate): Usage =
        prefs.getString(DAY + day, null)?.let { usage(numbers(it)) } ?: Usage()

    /** Newest first. */
    fun days(): List<Pair<LocalDate, Usage>> = entries(DAY)
        .map { (day, v) -> LocalDate.parse(day) to usage(v) }
        .sortedByDescending { it.first }

    private fun entries(prefix: String) = prefs.all.entries
        .filter { it.key.startsWith(prefix) }
        .map { it.key.removePrefix(prefix) to numbers(it.value as String) }

    private fun numbers(text: String) = text.split(",").map(String::toLong)

    private fun usage(v: List<Long>) = Usage(v[0], v[1], v[2], v[3])

    companion object {
        const val KEEP_DAYS = 90L
        private const val BOOT = "boot"
        private const val BASE = "base:"
        private const val DAY = "day:"
    }
}
