package foodietime

/**
 * The app's state and its rules, with no clock, thread or network of its own: a fix, a change of
 * settings or an answer goes in, and what to do about it comes out.
 *
 * @param revision the first list's. It must be another than any of an earlier run's, since the watch takes
 *     two lists with the same position time and revision for one: the time the run began, in seconds, will do
 */
class Tracker(settings: Settings, private var budget: Budget, private var revision: Int) {
    private val rules = Alerts()
    private var settings = settings.valid()
    private var fix: Fix? = null
    private var venues = emptyList<Venue>()
    private var answered: Query? = null
    private var asked: Long? = null
    private var pending: Query? = null
    private var failures = 0
    private var failure: String? = null

    /** What to do: ask [query], alert [alerts], keep [budget] if it is not null. */
    data class Step(val query: Query? = null, val alerts: List<Match> = emptyList(), val budget: Budget? = null)

    /** What the screen shows. [matches] is null before the first answer. */
    data class View(val fix: Fix?, val matches: List<Match>?, val failure: String?, val budget: Budget)

    @Synchronized
    fun onFix(next: Fix, billed: Boolean, now: Long): Step {
        // The system may hand over an old position after a newer one. One as vague as a cell tower's
        // would move every venue on the watch: better the last good one, with its age.
        val last = fix
        if (next.uptime < (last?.uptime ?: 0) || next.accuracy > WORST_ACCURACY) return Step()
        fix = next.copy(speed = next.speed ?: last?.let { speed(it, next) })
        return step(billed, now)
    }

    @Synchronized
    fun onSettings(next: Settings, billed: Boolean, now: Long): Step {
        if (next.valid() != settings) {
            settings = next.valid()
            // It goes up whenever the list may change with no new fix, which the watch tells lists apart by.
            revision++
        }
        return step(billed, now)
    }

    /** Another source of venues, or another key: nothing the last one said holds. */
    @Synchronized
    fun onSource(billed: Boolean, now: Long): Step {
        venues = emptyList()
        answered = null
        asked = null
        pending = null
        failures = 0
        failure = null
        revision++
        return step(billed, now)
    }

    /** An answer to a question asked before [onSource] is another source's, and is dropped. */
    @Synchronized
    fun onAnswer(query: Query, found: List<Venue>): Step {
        if (query !== pending) return Step()
        pending = null
        failures = 0
        failure = null
        venues = found
        answered = query
        revision++
        return Step(alerts = fix?.let { rules.check(venues, settings, it) }.orEmpty())
    }

    /** The venues held stay: they are still where they were. */
    @Synchronized
    fun onFailure(query: Query, message: String) {
        if (query !== pending) return
        pending = null
        failures++
        failure = message
    }

    /** The watch's list, or null when there is none to send: the watch then keeps the one it has, with its age. */
    @Synchronized
    fun payload(): String? {
        val at = fix ?: return null
        return Payload.json(at.time, revision, settings.radius, matches(at) ?: return null)
    }

    @Synchronized
    fun view(): View = View(fix, fix?.let(::matches), failure, budget)

    /**
     * The matches around [at], or null when they are not known. Away from where the last answer was about, a venue
     * still within reach is worth showing, but none is not "no matches".
     */
    private fun matches(at: Fix): List<Match>? {
        val query = answered ?: return null
        return Ranking.rank(venues, settings, at.position).takeIf { it.isNotEmpty() || Queries.covers(query, at, settings.kinds, settings.radius) }
    }

    /** Metres a second from one fix to the next, for a provider that does not say; null when they are too far apart to tell. */
    private fun speed(from: Fix, to: Fix): Double? =
        (to.uptime - from.uptime).takeIf { it in 1..LONGEST_STEP }?.let { from.position.distanceTo(to.position) / it }

    private fun step(billed: Boolean, now: Long): Step {
        val at = fix ?: return Step()
        val alerts = rules.check(venues, settings, at)
        val query = if (pending != null) null else Queries.next(at, settings, answered, asked, failures, now)
        if (query == null) return Step(alerts = alerts)
        if (billed) {
            if (budget.soon(now)) return Step(alerts = alerts)
            budget.refusal(now)?.let {
                failure = it
                return Step(alerts = alerts)
            }
        }
        pending = query
        asked = now
        if (!billed) return Step(query, alerts)
        budget = budget.spend(now)
        return Step(query, alerts, budget)
    }

    companion object {
        /** Metres: a position vaguer than this is not used. */
        const val WORST_ACCURACY = 250.0
        private const val LONGEST_STEP = 600L
    }
}
