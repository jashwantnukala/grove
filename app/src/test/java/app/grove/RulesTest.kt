package app.grove

import app.grove.rules.Rules
import app.grove.rules.Mode
import app.grove.rules.SessionReward
import app.grove.rules.SessionRewards
import app.grove.rules.ProfileRules
import app.grove.rules.SessionVerification
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class RulesTest {
    private fun day(s: String) = Rules.day(Instant.parse(s).toEpochMilli(), ZoneOffset.UTC)
    @Test fun dayEndsAtFour() {
        assertEquals(day("2026-01-01T12:00:00Z"), day("2026-01-02T03:59:00Z"))
        assertNotEquals(day("2026-01-01T12:00:00Z"), day("2026-01-02T04:00:00Z"))
    }
    @Test fun shortSessionsEarnNothing() = assertEquals(10, Rules.leaves(listOf(9, 10)))
    @Test fun capped() = assertEquals(480, Rules.leaves(listOf(300, 300)))
    @Test fun pomodoroPhases() {
        val m = 60_000L
        assertEquals(Rules.Phase(25 * m, true, 5 * m), Rules.pomodoro(25 * m))
        assertEquals(Rules.Phase(100 * m, true, 15 * m), Rules.pomodoro(115 * m))
        assertEquals(Rules.Phase(101 * m, false, 24 * m), Rules.pomodoro(131 * m))
    }
    @Test fun focus() {
        assertEquals(15L, Rules.focused(5, 100, 110, 0))
        assertEquals(12L, Rules.focused(5, 100, 110, 12))
        assertEquals(5L, Rules.focused(5, 100, 50, 0))
    }
    @Test fun lockedModeCannotPause() {
        assertTrue(Rules.canPause(Mode.Gentle))
        assertTrue(Rules.canPause(Mode.Firm))
        assertFalse(Rules.canPause(Mode.Locked))
    }
    @Test fun sessionRewardsRespectCompletionAndDailyCap() {
        assertEquals(SessionReward(0, false, false), SessionRewards.forSession(9, true, 0))
        assertEquals(SessionReward(25, true, false), SessionRewards.forSession(25, true, 0))
        assertEquals(SessionReward(5, true, false), SessionRewards.forSession(25, true, 475))
        assertEquals(SessionReward(0, true, true), SessionRewards.forSession(25, false, 0))
    }
    @Test fun profileRulesNeverBlockProtectedPackages() {
        assertFalse(ProfileRules.shouldBlock(
            isBlockable = false, selected = true, allowList = false, isPaymentApp = false
        ))
        assertTrue(ProfileRules.shouldBlock(
            isBlockable = true, selected = true, allowList = false, isPaymentApp = false
        ))
    }
    @Test fun allowListsKeepPaymentAppsAvailable() {
        assertFalse(ProfileRules.shouldBlock(
            isBlockable = true, selected = false, allowList = true, isPaymentApp = true
        ))
        assertFalse(ProfileRules.shouldBlock(
            isBlockable = true, selected = true, allowList = true, isPaymentApp = false
        ))
        assertTrue(ProfileRules.shouldBlock(
            isBlockable = true, selected = false, allowList = true, isPaymentApp = false
        ))
    }
    @Test fun verificationRequiresConfiguredTargetsAndContinuousService() {
        assertFalse(SessionVerification.isVerified(true, false, true, 10, 20))
        assertFalse(SessionVerification.isVerified(true, true, true, 21, 20))
        assertFalse(SessionVerification.isVerified(false, true, true, 10, 20))
        assertFalse(SessionVerification.isVerified(true, true, false, 10, 20))
        assertFalse(SessionVerification.isVerified(true, true, true, 10, -1))
        assertTrue(SessionVerification.isVerified(true, true, true, 10, 20))
    }
}
