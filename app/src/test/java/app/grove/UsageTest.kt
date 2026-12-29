package app.grove

import app.grove.rules.*
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageTest {
    @Test fun switchingScreensCountsOnce() = assertEquals(mapOf("a" to 30L), Usage.totals(listOf(
        AppEvent("a", "1", 0, true), AppEvent("a", "2", 10, true),
        AppEvent("a", "1", 11, false), AppEvent("a", "2", 30, false)), 99))
    @Test fun stillOpen() = assertEquals(mapOf("a" to 5L), Usage.totals(listOf(AppEvent("a", "1", 10, true)), 15))
    @Test fun clipsSessionAtRequestedStart() = assertEquals(mapOf("a" to 15L), Usage.totals(
        listOf(AppEvent("a", "1", 10, true), AppEvent("a", "1", 30, false)), 40, 15))
}
