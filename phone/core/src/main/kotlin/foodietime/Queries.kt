package foodietime

import java.time.Instant
import java.time.ZoneId

/** One question to the provider: the venues of [kinds] within [radius] metres of [position]. */
data class Query(val position: Position, val radius: Int, val kinds: Set<Kind>, val time: Long)

/**
 * When to ask the provider, design/DESIGN.md section 10. Each question is billed, so it is asked only when the
 * answer held no longer covers what the settings ask for.
 */
object Queries {
    /** Metres walked before the next question. */
    const val MOVED = 150

    /** Metres each question asks beyond what the settings reach: the walk to the next one, and a usual position's vagueness. */
    const val MARGIN = 200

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
        if (asked != null && soon(asked, now, APART shl failures.coerceIn(0, 10))) return null
        val good = answered != null && now - answered.time in 0 until OLD && covers(answered, fix, settings.kinds, settings.reach)
        return if (good) null else Query(fix.position, settings.reach + MARGIN, settings.kinds, now)
    }

    /**
     * Whether the answer to [answered] holds every venue of [kinds] within [reach] metres of [fix]. A position is
     * taken to have moved only as far as it is sure to have: one that jumps about between two cell towers
     * would otherwise ask at every jump.
     */
    fun covers(answered: Query, fix: Fix, kinds: Set<Kind>, reach: Int): Boolean {
        val moved = (answered.position.distanceTo(fix.position) - fix.accuracy).coerceAtLeast(0.0)
        return answered.kinds.containsAll(kinds) && moved + reach <= answered.radius - (MARGIN - MOVED)
    }

    /** Whether [now] is less than [wait] seconds, and at most half an hour, after [then]. A clock set back ends the wait. */
    internal fun soon(then: Long, now: Long, wait: Long): Boolean = now - then in 0 until minOf(LONGEST_WAIT, wait)
}

/**
 * The billed questions asked, held to a ceiling a month and a day, so that a fault costs questions and not
 * money, and not all of them at once. It is kept through restarts and from one source to another, and so is the
 * time between two. Months and days are Google's, which start at midnight Pacific time.
 *
 * @property last when the last one was asked, epoch seconds
 */
data class Budget(val day: String = "", val today: Int = 0, val month: Int = 0, val last: Long = 0) {
    /** Questions left this month. */
    fun left(now: Long): Int = (MONTHLY - ofMonth(now)).coerceAtLeast(0)

    /** Why none may be asked now, or null. */
    fun refusal(now: Long): String? =
        when {
            left(now) == 0 -> "This month's $MONTHLY questions to Google are used up."
            ofDay(now) >= DAILY -> "Today's $DAILY questions to Google are used up."
            else -> null
        }

    fun soon(now: Long): Boolean = Queries.soon(last, now, Queries.APART)

    fun spend(now: Long): Budget = Budget(dayOf(now), ofDay(now) + 1, ofMonth(now) + 1, now)

    private fun ofDay(now: Long) = if (dayOf(now) == day) today else 0

    private fun ofMonth(now: Long) = if (dayOf(now).dropLast(3) == day.dropLast(3)) month else 0

    companion object {
        /** Below the 1,000 a month that are free (read 2026-12-10, wkusnierczyk/garmin-foodie-time#10). */
        const val MONTHLY = 900

        /** Fifteen kilometres on foot. */
        const val DAILY = 100

        private fun dayOf(time: Long): String = Instant.ofEpochSecond(time).atZone(ZoneId.of("America/Los_Angeles")).toLocalDate().toString()
    }
}
