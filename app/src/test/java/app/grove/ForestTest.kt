package app.grove

import app.grove.rules.*
import org.junit.Assert.*
import org.junit.Test

class ForestTest {
    // Epoch day 4 is a Monday.
    @Test fun twoRestDaysKeepStreak() = assertEquals(3, Forest.streak(setOf(4L, 5L, 6L), 9).current)
    @Test fun thirdMissBreaks() = assertEquals(Streak(0, 1, 0), Forest.streak(setOf(4L), 8))
    @Test fun freezeCoversThirdMiss() = assertEquals(Streak(7, 7, 0), Forest.streak((4L..10L).toSet(), 14))
    @Test fun trees() {
        val t = Forest.trees(listOf(Done(1, 9, true), Done(1, 20, false), Done(1, 300, true)))
        assertEquals(listOf(null, Species.Pine), t.map { it.species })
    }
}
