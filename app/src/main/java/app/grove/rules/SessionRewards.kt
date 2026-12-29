package app.grove.rules

data class SessionReward(
    val leaves: Int,
    val growsTree: Boolean,
    val wilted: Boolean
)

object SessionRewards {
    fun forSession(minutes: Int, completed: Boolean, leavesAlreadyToday: Int): SessionReward {
        require(minutes >= 0) { "Session minutes cannot be negative." }
        require(leavesAlreadyToday >= 0) { "Existing Leaves cannot be negative." }
        val counted = completed && minutes >= Rules.MIN_COUNTED
        val remaining = (Rules.DAILY_CAP - leavesAlreadyToday).coerceAtLeast(0)
        return SessionReward(
            leaves = if (counted) minOf(minutes, remaining) else 0,
            growsTree = counted || !completed,
            wilted = !completed
        )
    }
}
