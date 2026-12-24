package app.flowbar

import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.inspector.WindowInspector
import android.widget.Button
import android.widget.ListView
import android.widget.TextView
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSettings
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w384dp-h832dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppTest {
    private val app = RuntimeEnvironment.getApplication()
    private val manager = app.getSystemService(NotificationManager::class.java)

    private fun save(bitmap: Bitmap, name: String) {
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun serviceShowsOngoingNotificationAndStops() {
        val service = Robolectric.buildService(MeterService::class.java).create().startCommand(0, 1)
        ShadowLooper.runUiThreadTasks()
        val notification = shadowOf(manager).allNotifications.single()
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertEquals("↓ 0 KB/s   ↑ 0 KB/s", notification.extras.getString(Notification.EXTRA_TITLE))
        assertNotNull(Meter.latest)

        Settings(app).enabled = true
        service.withIntent(Intent("app.flowbar.STOP")).startCommand(0, 2)
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
        assertFalse(Settings(app).enabled)
        service.destroy()
        assertNull(Meter.latest)
    }

    @Test fun screenOffStopsReadings() {
        val service = Robolectric.buildService(MeterService::class.java).create()
        ShadowLooper.runUiThreadTasks()
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        ShadowLooper.runUiThreadTasks()
        val before = Meter.latest
        ShadowLooper.idleMainLooper(10, java.util.concurrent.TimeUnit.SECONDS)
        assertTrue(before === Meter.latest)
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON))
        ShadowLooper.runUiThreadTasks()
        assertFalse(before === Meter.latest)
        service.destroy()
    }

    @Test fun bootRespectsSettings() {
        val boot = Intent(Intent.ACTION_BOOT_COMPLETED)
        BootReceiver().onReceive(app, boot)
        assertNull(shadowOf(app).nextStartedService)
        Settings(app).enabled = true
        BootReceiver().onReceive(app, boot)
        assertNotNull(shadowOf(app).nextStartedService)
        Settings(app).startOnBoot = false
        BootReceiver().onReceive(app, boot)
        assertNull(shadowOf(app).nextStartedService)
    }

    @Test fun screenRendersAndToggles() = screen("light")

    @Test @Config(qualifiers = "+night") fun darkScreenRenders() = screen("dark")

    private fun screen(name: String) {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        activity.findViewById<Button>(R.id.toggle).performClick()
        assertTrue(Settings(app).enabled)
        assertNotNull(shadowOf(app).nextStartedService)
        Meter.publish(Reading(Speed(12_400_000, 860_000), Connection(Link.WIFI, -61)))
        ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS)
        assertEquals("Wi-Fi strength", activity.findViewById<TextView>(R.id.link).text.toString())
        assertEquals("78%", activity.findViewById<TextView>(R.id.strength).text.toString())
        assertEquals("Wi-Fi 78%", app.connectionText(Connection(Link.WIFI, -61)))
        assertEquals("12 MB/s", activity.findViewById<TextView>(R.id.down).text.toString())
        val root: View = activity.window.decorView
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        save(bitmap, "screen-$name")
        seedUsage()
        val log = Robolectric.buildActivity(UsageActivity::class.java).setup().get()
        ShadowLooper.runUiThreadTasks()
        val list = log.findViewById<ListView>(R.id.days)
        assertEquals(3, list.count)
        assertEquals("Today", list.getChildAt(0).findViewById<TextView>(R.id.day).text.toString())
        val page = log.window.decorView
        val shot = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
        page.draw(Canvas(shot))
        save(shot, "usage-$name")
        Meter.publish(null)
    }

    @Test fun iconFillsItsSquare() {
        val icon = IconRenderer()
        for ((top, bottom) in listOf("1.2M" to "300K", "0K" to "0K", "999K" to "0.4K", "12M" to "1.0M")) {
            val bitmap = icon.draw(top, bottom)
            save(bitmap, "icon-$top-$bottom".replace("/", ""))
            assertEquals(0, bitmap.getPixel(48, 48)) // The gap between the lines stays clear.
        }
    }

    private fun seedUsage() {
        val log = UsageLog(app)
        val today = LocalDate.now()
        fun at(day: LocalDate, wifi: Long, mobile: Long) = log.record(day, 1, mapOf(
            "wlan0" to Sample(false, Counters(wifi * 9, wifi)), "rmnet0" to Sample(true, Counters(mobile * 9, mobile))))
        at(today.minusDays(2), 0, 0)
        at(today.minusDays(2), 210_000_000, 12_000_000)
        at(today.minusDays(1), 380_000_000, 12_000_000)
        at(today, 412_000_000, 30_000_000)
    }

    @Test fun oneLineIcons() {
        val icon = IconRenderer()
        for (text in listOf("140K", "4.2M", "0K", "12M", "999K")) {
            val bitmap = icon.draw(text)
            save(bitmap, "icon-$text")
            assertEquals(0, bitmap.getPixel(48, 10))
            assertEquals(0, bitmap.getPixel(48, 86))
        }
    }

    @Test fun floatingMeterFollowsItsSettingAndPermission() {
        val settings = Settings(app)
        settings.floating = true
        val windows = {
            ShadowLooper.runUiThreadTasks() // Windows are removed on the next pass.
            WindowInspector.getGlobalWindowViews().filterIsInstance<TextView>()
        }
        val service = Robolectric.buildService(MeterService::class.java).create()
        ShadowLooper.runUiThreadTasks()
        assertTrue(windows().isEmpty())

        ShadowSettings.setCanDrawOverlays(true)
        settings.floatingPosition = 60
        ShadowLooper.runUiThreadTasks()
        assertEquals("0K", windows().single().text.toString())
        settings.iconMode = IconMode.BOTH
        assertEquals("↓0K ↑0K", windows().single().text.toString())

        settings.floating = false
        assertTrue(windows().isEmpty())
        settings.floating = true
        service.destroy()
        assertTrue(windows().isEmpty())
    }

    @Test fun iconShowsDownloadOnlyByDefault() {
        assertEquals(IconMode.DOWN, Settings(app).iconMode)
        Settings(app).iconMode = IconMode.BOTH
        assertEquals(IconMode.BOTH, Settings(app).iconMode)
    }

    @Test fun strengthPercent() {
        fun at(dbm: Int?) = Connection(Link.WIFI, dbm).percent
        assertEquals(listOf(100, 100, 84, 0, 0, null), listOf(-30, -50, -58, -100, -110, null).map(::at))
    }

    @Test fun barLevels() {
        assertEquals(0f, FlowBarView.level(0))
        assertEquals(0f, FlowBarView.level(1000))
        assertEquals(0.6f, FlowBarView.level(1_000_000), 0.001f)
        assertEquals(1f, FlowBarView.level(900_000_000))
    }
}
