package foodietime

/**
 * The watch's requests since the user switched the app on, its restarts included: whether the transport holds through a day, which
 * wkusnierczyk/garmin-foodie-time#7 asks. Times are epoch seconds.
 *
 * @property longestGap seconds between two requests, at most; a watch that asks every 5 minutes makes it 300
 */
data class Served(val count: Int = 0, val first: Long? = null, val last: Long? = null, val longestGap: Long = 0) {
    /** The longest gap with the one still open, so that a watch that no longer asks is seen. */
    fun gap(now: Long): Long = maxOf(longestGap, last?.let { now - it } ?: 0)

    fun at(now: Long): Served =
        Served(count + 1, first ?: now, now, gap(now))
}
