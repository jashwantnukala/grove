package app.grove.rules

data class Done(val day: Long, val minutes: Int, val completed: Boolean)
data class Streak(val current: Int, val best: Int, val freezes: Int)
enum class Species(val cost: Int) { Oak(0), Pine(300), Blossom(1000), Maple(2500) }
/** species is null for a wilted sapling. */
data class Grown(val day: Long, val minutes: Int, val species: Species?)

object Forest {
    /** Weeks start on Monday. Misses use a rest day first, then a freeze. Today cannot break a streak yet. */
    fun streak(met: Set<Long>, today: Long): Streak {
        var current = 0; var best = 0; var freezes = 0; var counted = 0; var rests = 0
        var week = Long.MIN_VALUE
        for (d in (met.minOrNull() ?: return Streak(0, 0, 0))..today) {
            val w = Math.floorDiv(d + 3, 7L)
            if (w != week) { week = w; rests = 0 }
            if (d in met) {
                current++; counted++
                if (counted % 7 == 0) freezes = minOf(2, freezes + 1)
                best = maxOf(best, current)
            } else if (d < today && current > 0) {
                if (rests < 2) rests++
                else if (freezes > 0) freezes--
                else { current = 0; counted = 0 }
            }
        }
        return Streak(current, best, freezes)
    }

    fun streakOf(all: List<Done>, today: Long, goal: (Long) -> Int = { Rules.GOAL }) = streak(
        all.groupBy { it.day }.filter { (d, day) -> day.sumOf { it.minutes } >= goal(d) }.keys, today)

    fun totalLeaves(all: List<Done>) = all.groupBy { it.day }.values
        .sumOf { day -> Rules.leaves(day.filter { it.completed }.map { it.minutes }) }

    /** Oldest first. A tree keeps the best species unlocked when it was planted. */
    fun trees(oldestFirst: List<Done>): List<Grown> = oldestFirst.mapIndexedNotNull { i, s ->
        if (!s.completed) Grown(s.day, s.minutes, null)
        else if (s.minutes < Rules.MIN_COUNTED) null
        else {
            val leaves = totalLeaves(oldestFirst.take(i + 1))
            Grown(s.day, s.minutes, Species.entries.last { it.cost <= leaves })
        }
    }

    fun achievements(all: List<Done>, today: Long, goal: (Long) -> Int = { Rules.GOAL }): List<Pair<String, Boolean>> {
        val planted = trees(all).count { it.species != null }
        return listOf(
            "Plant your first tree" to (planted >= 1),
            "Plant 10 trees" to (planted >= 10),
            "Focus for 10 hours" to (all.sumOf { it.minutes } >= 600),
            "Reach a 7-day streak" to (streakOf(all, today, goal).best >= 7))
    }
}
