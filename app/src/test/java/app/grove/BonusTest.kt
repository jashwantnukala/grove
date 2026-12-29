package app.grove

import app.grove.rules.Bonus
import org.junit.Assert.*
import org.junit.Test

class BonusTest {
    private fun earned(setOn: Long, used: Long, safe: Boolean = true) =
        Bonus.earned(5, mapOf("a" to 30), mapOf("a" to setOn), 0, mapOf("a" to used), safe)
    @Test fun kept() = assertTrue(earned(4, 60_000))
    @Test fun setSameDay() = assertFalse(earned(5, 0))
    @Test fun exceeded() = assertFalse(earned(4, 40 * 60_000L))
    @Test fun noGraceBeyondLimit() = assertFalse(earned(4, 31 * 60_000L))
    @Test fun unprotected() = assertFalse(earned(4, 0, false))
}
