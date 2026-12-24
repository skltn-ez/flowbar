package app.flowbar

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeedCalculatorTest {
    private val calculator = SpeedCalculator()

    private fun at(ms: Long, vararg counters: Pair<String, Counters>) =
        calculator.update(ms, mapOf(*counters))

    @Test fun firstReadingIsZero() {
        assertEquals(Speed.ZERO, at(5000, "wlan0" to Counters(9_000_000, 1_000_000)))
    }

    @Test fun dividesByElapsedTime() {
        at(1000, "wlan0" to Counters(0, 0))
        assertEquals(Speed(500_000, 50_000), at(3000, "wlan0" to Counters(1_000_000, 100_000)))
    }

    @Test fun addsInterfacesTogether() {
        at(1000, "wlan0" to Counters(0, 0), "rmnet0" to Counters(0, 0))
        assertEquals(Speed(300, 30), at(2000, "wlan0" to Counters(100, 10), "rmnet0" to Counters(200, 20)))
    }

    @Test fun newInterfaceDoesNotSpike() {
        at(1000, "wlan0" to Counters(0, 0))
        assertEquals(Speed.ZERO, at(2000, "rmnet0" to Counters(5_000_000_000, 1_000_000_000)))
    }

    @Test fun counterResetIsZero() {
        at(1000, "wlan0" to Counters(1_000_000, 1_000_000))
        assertEquals(Speed(0, 0), at(2000, "wlan0" to Counters(10, 10)))
    }

    @Test fun resetForgetsEarlierReadings() {
        at(1000, "wlan0" to Counters(0, 0))
        calculator.reset()
        assertEquals(Speed.ZERO, at(60_000, "wlan0" to Counters(50_000_000, 50_000_000)))
    }

    @Test fun sameInstantDoesNotDivideByZero() {
        at(1000, "wlan0" to Counters(0, 0))
        assertEquals(Speed.ZERO, at(1000, "wlan0" to Counters(100, 100)))
    }
}
