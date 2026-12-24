package app.flowbar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Brings the meter back after a reboot or an app update, if it was on before. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val settings = Settings(context)
        if (!settings.enabled) return
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> if (settings.startOnBoot) MeterService.start(context)
            Intent.ACTION_MY_PACKAGE_REPLACED -> MeterService.start(context)
        }
    }
}
