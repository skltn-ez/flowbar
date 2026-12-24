package app.flowbar

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock

class MeterService : Service() {
    private data class Shown(val top: String, val bottom: String, val title: String, val text: String)

    private val handler = Handler(Looper.getMainLooper())
    private val calculator = SpeedCalculator()
    private val icon = IconRenderer()
    private lateinit var settings: Settings
    private lateinit var watcher: NetworkWatcher
    private lateinit var notifications: NotificationManager
    private lateinit var formatter: SpeedFormatter
    private lateinit var openApp: PendingIntent
    private lateinit var stopAction: Notification.Action
    private var shown: Shown? = null
    private var running = false

    private val tick = object : Runnable {
        override fun run() {
            handler.postDelayed(this, settings.refreshSeconds * 1000L)
            show(Reading(
                calculator.update(SystemClock.elapsedRealtime(), watcher.counters()),
                watcher.connection(),
            ))
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_ON) resume() else pause()
        }
    }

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
        watcher = NetworkWatcher(this, handler)
        try {
            startForeground(
                NOTIFICATION_ID, build(describe(first)), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } catch (e: ForegroundServiceStartNotAllowedException) {
            // Android refused to bring the meter back in the background. Opening the app restarts it.
            stopSelf()
            return
        }
        watcher.start()
        settings.prefs.registerOnSharedPreferenceChangeListener(settingsListener)
        registerReceiver(screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        })
        running = true
        if (getSystemService(PowerManager::class.java).isInteractive) resume()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            settings.enabled = false
            stopSelf()
            return START_NOT_STICKY
        }
        if (!running) return START_NOT_STICKY
        shown = null // Post again even if nothing changed, such as after notifications are allowed.
        return START_STICKY
    }

    override fun onDestroy() {
        if (running) {
            pause()
            unregisterReceiver(screenReceiver)
            settings.prefs.unregisterOnSharedPreferenceChangeListener(settingsListener)
            watcher.stop()
            Meter.publish(null)
        }
        super.onDestroy()
    }

    private fun resume() {
        handler.removeCallbacks(tick)
        calculator.reset()
        handler.post(tick)
    }

    private fun pause() = handler.removeCallbacks(tick)

    private fun show(reading: Reading) {
        Meter.publish(reading)
        val next = describe(reading)
        if (next == shown) return // An idle connection costs no notification update.
        shown = next
        notifications.notify(NOTIFICATION_ID, build(next))
    }

    private fun describe(reading: Reading): Shown {
        val (down, up) = reading.speed
        val (top, bottom) = when (settings.iconMode) {
            IconMode.BOTH -> formatter.short(down) to formatter.short(up)
            IconMode.DOWN -> split(down)
            IconMode.UP -> split(up)
        }
        return Shown(
            top, bottom,
            getString(R.string.notification_title, formatter.full(down), formatter.full(up)),
            connectionText(reading.connection),
        )
    }

    /** One speed on its own: the number on top and its unit below. */
    private fun split(speed: Long): Pair<String, String> {
        val (number, unit) = formatter.full(speed).split(" ")
        return number to unit
    }

    private fun build(shown: Shown): Notification =
        Notification.Builder(this, CHANNEL)
            .setSmallIcon(Icon.createWithBitmap(icon.draw(shown.top, shown.bottom)))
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
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "app.flowbar.STOP"

        fun start(context: Context) {
            context.startForegroundService(Intent(context, MeterService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MeterService::class.java))
        }
    }
}

fun Context.connectionText(connection: Connection): String = when (connection.link) {
    Link.WIFI -> connection.dbm
        ?.let { getString(R.string.wifi_strength, connection.bars, it) }
        ?: getString(R.string.wifi_unknown)
    Link.MOBILE -> getString(R.string.on_mobile)
    Link.OTHER -> getString(R.string.on_other)
    Link.NONE -> getString(R.string.offline)
}
