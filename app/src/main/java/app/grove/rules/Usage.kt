package app.grove.rules

data class AppEvent(val pkg: String, val screen: String, val time: Long, val resumed: Boolean)

object Usage {
    /** Foreground milliseconds per app. Events must be in time order. */
    fun totals(events: List<AppEvent>, now: Long, from: Long? = null): Map<String, Long> {
        val open = HashMap<String, HashSet<String>>()
        val since = HashMap<String, Long>()
        val total = HashMap<String, Long>()
        for (e in events) {
            val screens = open.getOrPut(e.pkg) { HashSet() }
            if (e.resumed) {
                if (screens.isEmpty()) since[e.pkg] = maxOf(e.time, from ?: e.time)
                screens.add(e.screen)
            } else if (screens.remove(e.screen) && screens.isEmpty())
                total[e.pkg] = (total[e.pkg] ?: 0L) + (e.time - since.getValue(e.pkg)).coerceAtLeast(0)
        }
        open.filterValues { it.isNotEmpty() }.keys.forEach {
            total[it] = (total[it] ?: 0L) + (now - since.getValue(it)).coerceAtLeast(0)
        }
        return total
    }
}
