package app.flowbar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings.Global
import java.time.LocalDate

/**
 * Takes the readings while the screen is on and keeps the usage log.
 * The service that owns it decides how to show them. Only one may run at a time.
 */
class MeterEngine(
    private val context: Context,
    private val handler: Handler,
    private val settings: Settings,
    private val show: (Reading) -> Unit,
) {
    private val calculator = SpeedCalculator()
    private val usage = UsageLog(context)
    private val watcher = NetworkWatcher(context, handler, usage.baseline().mapValues { it.value.mobile })
    private var lastLogged = 0L

    private val tick = object : Runnable {
        override fun run() {
            handler.postDelayed(this, settings.refreshSeconds * 1000L)
            val now = SystemClock.elapsedRealtime()
            val reading = Reading(calculator.update(now, watcher.counters()), watcher.connection())
            Meter.publish(reading)
            show(reading)
            if (now - lastLogged >= LOG_EVERY_MS) logUsage()
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_ON) {
                resume()
            } else {
                pause()
                logUsage()
            }
        }
    }

    fun start() {
        watcher.start()
        context.registerReceiver(screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        })
        if (context.getSystemService(PowerManager::class.java).isInteractive) resume()
    }

    fun stop() {
        pause()
        logUsage()
        if (!settings.enabled) usage.forgetReadings()
        context.unregisterReceiver(screenReceiver)
        watcher.stop()
        Meter.publish(null)
    }

    private fun resume() {
        handler.removeCallbacks(tick)
        calculator.reset()
        handler.post(tick)
    }

    private fun pause() = handler.removeCallbacks(tick)

    private fun logUsage() {
        lastLogged = SystemClock.elapsedRealtime()
        val boots = Global.getInt(context.contentResolver, Global.BOOT_COUNT, 0)
        usage.record(LocalDate.now(), boots, watcher.samples())
    }

    private companion object { const val LOG_EVERY_MS = 30_000L }
}
