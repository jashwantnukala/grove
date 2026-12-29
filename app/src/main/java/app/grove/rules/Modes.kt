package app.grove.rules

/** Declared from least to most strict. */
enum class Mode { Gentle, Firm, Locked }

object Windows {
    fun parseTime(value: String): Int? {
        val parts = value.trim().split(':')
        if (parts.size != 2 || parts.any { part ->
                part.length != 2 || part.any { it !in '0'..'9' }
            }) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    fun contains(now: Int, start: Int, end: Int) =
        if (start <= end) now >= start && now < end else now >= start || now < end
    /** day: 0 is Monday. An overnight window belongs to the day it starts. */
    fun active(day: Int, now: Int, start: Int, end: Int, days: Int): Boolean {
        val startDay = if (start > end && now < end) (day + 6) % 7 else day
        return contains(now, start, end) && days and (1 shl startDay) != 0
    }
    fun minutesLeft(now: Int, end: Int) = (end - now + 1440) % 1440
}
