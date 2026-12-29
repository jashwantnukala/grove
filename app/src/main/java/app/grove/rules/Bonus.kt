package app.grove.rules

object Bonus {
    const val LEAVES = 20

    /** Limits must predate the day, none may be raised during it, and protection must have held. */
    fun earned(day: Long, limits: Map<String, Int>, setOn: Map<String, Long>, raisedOn: Long,
               usedMs: Map<String, Long>, protectedAllDay: Boolean) =
        protectedAllDay && limits.isNotEmpty() && raisedOn < day && limits.all { (pkg, min) ->
            (setOn[pkg] ?: day) < day && (usedMs[pkg] ?: 0L) <= min * 60_000L
        }
}
