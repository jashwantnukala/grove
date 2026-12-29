package app.grove

import app.grove.rules.Windows
import org.junit.Assert.*
import org.junit.Test

class WindowsTest {
    @Test fun mondayNightRunsIntoTuesday() {
        assertTrue(Windows.active(1, 60, 1320, 420, 1))
        assertFalse(Windows.active(0, 60, 1320, 420, 1))
    }
    @Test fun overnight() {
        assertTrue(Windows.contains(60, 1320, 420))
        assertFalse(Windows.contains(720, 1320, 420))
        assertEquals(480, Windows.minutesLeft(1380, 420))
    }
    @Test fun parseScheduleTimes() {
        assertEquals(0, Windows.parseTime("00:00"))
        assertEquals(1440 - 1, Windows.parseTime("23:59"))
        assertEquals(12 * 60 + 5, Windows.parseTime("12:05"))
        assertNull(Windows.parseTime("24:00"))
        assertNull(Windows.parseTime("12:60"))
        assertNull(Windows.parseTime("1:00"))
        assertNull(Windows.parseTime("noon"))
    }
}
