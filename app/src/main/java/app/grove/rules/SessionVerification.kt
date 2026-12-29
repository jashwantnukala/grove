package app.grove.rules

object SessionVerification {
    fun isVerified(
        protectionActive: Boolean,
        hasBlockingTargets: Boolean,
        sameBoot: Boolean,
        serviceConnectedAt: Long,
        sessionStartedAt: Long
    ): Boolean = protectionActive && hasBlockingTargets && sameBoot &&
        sessionStartedAt >= 0 && serviceConnectedAt <= sessionStartedAt
}
