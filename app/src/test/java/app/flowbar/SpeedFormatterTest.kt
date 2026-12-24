package app.flowbar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedFormatterTest {
    private val bytes = SpeedFormatter(useBits = false)
    private val bits = SpeedFormatter(useBits = true)

    @Test fun shortForms() {
        assertEquals("0K", bytes.short(0))
        assertEquals("0K", bytes.short(-5))
        assertEquals("0.4K", bytes.short(400))
        assertEquals("300K", bytes.short(300_000))
        assertEquals("1.2M", bytes.short(1_200_000))
        assertEquals("12M", bytes.short(12_000_000))
        assertEquals("1.0G", bytes.short(1_000_000_000))
    }

    @Test fun roundingStepsToTheNextUnit() {
        assertEquals("999K", bytes.short(999_400))
        assertEquals("1.0M", bytes.short(999_600))
        assertEquals("10M", bytes.short(9_960_000))
    }

    @Test fun fullForms() {
        assertEquals("1.2 MB/s", bytes.full(1_200_000))
        assertEquals("9.6 Mb/s", bits.full(1_200_000))
        assertEquals("0 KB/s", bytes.full(0))
    }

    @Test fun shortNeverExceedsFourCharacters() {
        var speed = 1L
        while (speed < 100_000_000_000) {
            assertTrue(bytes.short(speed), bytes.short(speed).length <= 4)
            speed = speed * 11 / 10 + 1
        }
    }
}
