package app.flowbar

/** Total bytes an interface has moved, as reported by Android's traffic counters. */
data class Counters(val rx: Long, val tx: Long)

data class Speed(val down: Long, val up: Long) {
    companion object { val ZERO = Speed(0, 0) }
}

/**
 * Turns successive per-interface counter readings into bytes per second.
 *
 * Interfaces are compared one by one, so connecting to a network never shows its
 * whole history as a spike, and a counter that resets counts as zero.
 */
class SpeedCalculator {
    private var last: Map<String, Counters> = emptyMap()
    private var lastMillis = 0L

    fun reset() {
        last = emptyMap()
        lastMillis = 0L
    }

    fun update(nowMillis: Long, current: Map<String, Counters>): Speed {
        val elapsed = nowMillis - lastMillis
        var down = 0L
        var up = 0L
        if (elapsed > 0) {
            for ((name, now) in current) {
                val before = last[name] ?: continue
                down += (now.rx - before.rx).coerceAtLeast(0)
                up += (now.tx - before.tx).coerceAtLeast(0)
            }
            down = down * 1000 / elapsed
            up = up * 1000 / elapsed
        }
        last = current
        lastMillis = nowMillis
        return Speed(down, up)
    }
}
