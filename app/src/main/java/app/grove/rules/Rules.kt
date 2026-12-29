package app.grove.rules

import java.time.Instant
import java.time.ZoneId

object Rules {
    const val MIN_COUNTED = 10
    const val DAILY_CAP = 480
    const val GOAL = 60
    private const val DAY_ENDS_HOUR = 4L

    fun day(wall: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(wall).atZone(zone).toLocalDateTime().minusHours(DAY_ENDS_HOUR).toLocalDate().toEpochDay()

    /** Leaves for one day's completed sessions (minutes each). */
    fun leaves(completed: List<Int>) = completed.filter { it >= MIN_COUNTED }.sum().coerceAtMost(DAILY_CAP)

    /** planned = 0 means stopwatch. */
    fun focused(before: Long, start: Long, now: Long, planned: Long): Long {
        val total = before + (now - start).coerceAtLeast(0)
        return if (planned > 0) total.coerceAtMost(planned) else total
    }

    const val PAUSE_ALLOWANCE = 5 * 60_000L

    data class Phase(val focus: Long, val onBreak: Boolean, val left: Long)

    /** 25/5, with a 15-minute break after four rounds. */
    fun pomodoro(elapsed: Long): Phase {
        val m = 60_000L
        val cycle = 130 * m
        var t = elapsed % cycle
        var focus = elapsed / cycle * 100 * m
        for (round in 1..4) {
            if (t < 25 * m) return Phase(focus + t, false, 25 * m - t)
            t -= 25 * m
            focus += 25 * m
            val rest = if (round == 4) 15 * m else 5 * m
            if (t < rest) return Phase(focus, true, rest - t)
            t -= rest
        }
        error("unreachable")
    }

    fun canBlock(pkg: String, protected: Set<String>) = pkg !in protected

    fun canPause(mode: Mode) = mode != Mode.Locked
}
