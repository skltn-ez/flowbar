package app.flowbar

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Handler
import android.os.IBinder
import android.os.Looper

/** Shows the speed as a notification icon. Used unless [StatusBarService] is turned on. */
class MeterService : Service() {
    private data class Shown(val first: String, val second: String?, val title: String, val text: String)

    private val handler = Handler(Looper.getMainLooper())
    private val icon = IconRenderer()
    private lateinit var settings: Settings
    private lateinit var notifications: NotificationManager
    private lateinit var formatter: SpeedFormatter
    private lateinit var openApp: PendingIntent
    private lateinit var stopAction: Notification.Action
    private var shown: Shown? = null
    private var engine: MeterEngine? = null

    private val settingsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        formatter = SpeedFormatter(settings.useBits)
        Meter.latest?.let(::show)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        settings = Settings(this)
        formatter = SpeedFormatter(settings.useBits)
        notifications = getSystemService(NotificationManager::class.java)
        // Low importance is silent but keeps the status bar icon; minimum would hide it.
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW)
                .apply { setShowBadge(false) }
        )
        openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        stopAction = Notification.Action.Builder(
            null, getString(R.string.stop),
            PendingIntent.getService(
                this, 1, Intent(this, MeterService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE)
        ).build()

        val first = Reading(Speed.ZERO, Connection(Link.NONE))
        try {
            startForeground(
                NOTIFICATION_ID, build(describe(first)), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } catch (e: ForegroundServiceStartNotAllowedException) {
            // Android refused to bring the meter back in the background. Opening the app restarts it.
            stopSelf()
            return
        }
        settings.prefs.registerOnSharedPreferenceChangeListener(settingsListener)
        running = true
        engine = MeterEngine(this, handler, settings, ::show).apply { start() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            settings.enabled = false
            stopSelf()
            return START_NOT_STICKY
        }
        if (engine == null) return START_NOT_STICKY
        shown = null // Post again even if nothing changed, such as after notifications are allowed.
        return START_STICKY
    }

    override fun onDestroy() {
        engine?.run {
            settings.prefs.unregisterOnSharedPreferenceChangeListener(settingsListener)
            stop()
            running = false
            // An update posted just before the service stopped can outlive it.
            notifications.cancel(NOTIFICATION_ID)
            StatusBarService.current?.sync() // It waits for this service to let go of the usage log.
        }
        super.onDestroy()
    }

    private fun show(reading: Reading) {
        val next = describe(reading)
        if (next == shown) return // An idle connection costs no notification update.
        shown = next
        notifications.notify(NOTIFICATION_ID, build(next))
    }

    private fun describe(reading: Reading): Shown {
        val (down, up) = reading.speed
        val (first, second) = when (settings.iconMode) {
            IconMode.BOTH -> formatter.short(down) to formatter.short(up)
            IconMode.DOWN -> formatter.short(down) to null
            IconMode.UP -> formatter.short(up) to null
        }
        return Shown(
            first, second,
            getString(R.string.notification_title, formatter.full(down), formatter.full(up)),
            connectionText(reading.connection),
        )
    }

    private fun build(shown: Shown): Notification =
        Notification.Builder(this, CHANNEL)
            .setSmallIcon(Icon.createWithBitmap(icon.draw(shown.first, shown.second)))
            .setContentTitle(shown.title)
            .setContentText(shown.text)
            .setContentIntent(openApp)
            .addAction(stopAction)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_STATUS)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

    companion object {
        private const val CHANNEL = "meter"
        private const val LOG_EVERY_MS = 30_000L
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "app.flowbar.STOP"

        var running = false
            private set

        /** Does nothing when the speed is shown in the status bar without a notification. */
        fun start(context: Context) {
            if (StatusBarService.isOn(context)) return
            context.startForegroundService(Intent(context, MeterService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MeterService::class.java))
        }
    }
}

fun Context.connectionText(connection: Connection): String = when (connection.link) {
    Link.WIFI -> connection.percent
        ?.let { getString(R.string.wifi_strength, it) }
        ?: getString(R.string.wifi_unknown)
    Link.MOBILE -> getString(R.string.on_mobile)
    Link.OTHER -> getString(R.string.on_other)
    Link.NONE -> getString(R.string.offline)
}
