package foodietime

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** One question to the provider: the venues of [kinds] within [radius] metres of [position]. */
data class Query(val position: Position, val radius: Int, val kinds: Set<Kind>, val time: Long)

/**
 * When to ask the provider, design/DESIGN.md section 10. Each question is billed, so it is asked only when the
 * answer held no longer covers what the settings ask for.
 */
object Queries {
    /** Metres walked before the next question. Each asks this much further than the radius, so nothing is missed. */
    const val MOVED = 150

    /** Seconds between two questions, so that a hand on the settings does not ask one a second. */
    const val APART = 60L

    /** Seconds an answer is good for, for someone who stays where they are. */
    const val OLD = 12 * 3600L

    /** Metres a second above which the user is being driven past the venues, not walking to them. */
    const val DRIVEN = 7.0

    private const val LONGEST_WAIT = 1800L

    /**
     * The question to ask at [now], or null.
     *
     * @param answered the last question that brought an answer
     * @param asked when the last question was asked, whatever came of it
     * @param failures how many have failed since the last answer: each doubles the wait
     */
    fun next(fix: Fix, settings: Settings, answered: Query?, asked: Long?, failures: Int, now: Long): Query? {
        if (settings.kinds.isEmpty() || (fix.speed ?: 0.0) > DRIVEN) return null
        val wait = minOf(LONGEST_WAIT, APART shl failures.coerceIn(0, 10))
        // A clock set back must not stop the questions: only a wait between now and the last one counts.
        if (asked != null && now - asked in 0 until wait) return null
        val covered =
            answered != null &&
                now - answered.time in 0 until OLD &&
                answered.kinds.containsAll(settings.kinds) &&
                answered.position.distanceTo(fix.position) + settings.radius <= answered.radius
        return if (covered) null else Query(fix.position, settings.radius + MOVED, settings.kinds, now)
    }
}

/**
 * A ceiling on the questions asked in a calendar month, so that a fault costs questions and not money.
 * Months are Google's, which start at midnight Pacific time.
 */
data class Budget(val month: String = "", val used: Int = 0, val limit: Int = DEFAULT_LIMIT) {
    fun left(now: Long): Int = (limit - if (month == monthOf(now)) used else 0).coerceAtLeast(0)

    fun spend(now: Long): Budget = monthOf(now).let { copy(month = it, used = if (it == month) used + 1 else 1) }

    companion object {
        /** Below the 1,000 a month that are free (read 2026-12-10, wkusnierczyk/garmin-foodie-time#10). */
        const val DEFAULT_LIMIT = 900

        private fun monthOf(time: Long): String =
            YearMonth.from(Instant.ofEpochSecond(time).atZone(ZoneId.of("America/Los_Angeles"))).toString()
    }
}
