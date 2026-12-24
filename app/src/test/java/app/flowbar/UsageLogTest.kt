package app.flowbar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UsageLogTest {
    private val log = UsageLog(RuntimeEnvironment.getApplication())
    private val today = LocalDate.of(2026, 12, 24)

    private fun wifi(rx: Long, tx: Long) = mapOf("wlan0" to Sample(false, Counters(rx, tx)))
    private fun mobile(rx: Long, tx: Long) = mapOf("rmnet0" to Sample(true, Counters(rx, tx)))

    @Test fun firstReadingLogsNothing() {
        log.record(today, 1, wifi(5_000, 500))
        assertTrue(log.days().isEmpty())
    }

    @Test fun addsDifferencesByNetworkAndDay() {
        log.record(today, 1, wifi(1_000, 100) + mobile(50, 5))
        log.record(today, 1, wifi(3_000, 200) + mobile(80, 6))
        log.record(today, 1, wifi(4_000, 200) + mobile(80, 6))
        log.record(today.plusDays(1), 1, wifi(4_500, 200))
        assertEquals(Usage(3_000, 100, 30, 1), log.on(today))
        assertEquals(listOf(today.plusDays(1), today), log.days().map { it.first })
        assertEquals(500, log.on(today.plusDays(1)).total)
    }

    @Test fun rebootCountsFromZero() {
        log.record(today, 1, wifi(1_000, 0))
        log.record(today, 2, wifi(1_500, 0)) // Higher than before the reboot, yet all of it is new.
        assertEquals(1_500, log.on(today).total)
        log.record(today, 2, mobile(700, 0)) // First seen after the reboot was handled.
        assertEquals(1_500, log.on(today).total)
    }

    @Test fun counterResetCountsFromZero() {
        log.record(today, 1, wifi(1_000, 0))
        log.record(today, 1, wifi(200, 0))
        assertEquals(200, log.on(today).total)
    }

    @Test fun nothingIsLoggedForTimeSwitchedOff() {
        log.record(today, 1, wifi(1_000, 0))
        log.forgetReadings()
        log.record(today, 1, wifi(9_000, 0))
        log.record(today, 1, wifi(9_100, 0))
        assertEquals(100, log.on(today).total)
    }

    @Test fun dropsOldDays() {
        log.record(today, 1, wifi(0, 0))
        log.record(today, 1, wifi(10, 0))
        log.record(today.plusDays(90), 1, wifi(20, 0))
        assertEquals(listOf(today.plusDays(90)), log.days().map { it.first })
    }

    @Test fun sizes() {
        assertEquals("0 MB", dataSize(0))
        assertEquals("<0.1 MB", dataSize(40_000))
        assertEquals("3.4 MB", dataSize(3_400_000))
        assertEquals("340 MB", dataSize(340_000_000))
        assertEquals("1.0 GB", dataSize(999_600_000))
        assertEquals("12.3 GB", dataSize(12_300_000_000))
    }
}
