package app.flowbar

import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.Button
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
        Meter.publish(Reading(Speed(12_400_000, 860_000), Connection(Link.WIFI, -61, 3)))
        ShadowLooper.runUiThreadTasks()
        val root: View = activity.window.decorView
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        save(bitmap, "screen-$name")
        Meter.publish(null)
    }

    @Test fun iconFillsItsSquare() {
        val icon = IconRenderer()
        for ((top, bottom) in listOf("1.2M" to "300K", "0K" to "0K", "999K" to "0.4K", "12M" to "1.0M", "12" to "MB/s")) {
            val bitmap = icon.draw(top, bottom)
            save(bitmap, "icon-$top-$bottom".replace("/", ""))
            assertEquals(0, bitmap.getPixel(48, 48)) // The gap between the lines stays clear.
        }
    }
}
