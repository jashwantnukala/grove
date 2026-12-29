package app.grove.rules

object ProfileRules {
    fun shouldBlock(
        isBlockable: Boolean,
        selected: Boolean,
        allowList: Boolean,
        isPaymentApp: Boolean
    ): Boolean {
        if (!isBlockable) return false
        return if (allowList) !selected && !isPaymentApp else selected
    }
}
