package app.flowbar

data class Reading(val speed: Speed, val connection: Connection)

/** Hands the service's latest reading to the app screen. Main thread only. */
object Meter {
    var latest: Reading? = null
        private set
    var listener: ((Reading?) -> Unit)? = null

    fun publish(reading: Reading?) {
        latest = reading
        listener?.invoke(reading)
    }
}
