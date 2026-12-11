package foodietime

enum class RankBy { BALANCED, BEST_RATED, NEAREST }

/** The user's settings, design/DESIGN.md section 9. Ratings are times 10, distances in metres. */
data class Settings(
    val kinds: Set<Kind> = Kind.entries.toSet(),
    val minRating: Int = 43,
    val minReviews: Int = 50,
    val radius: Int = 400,
    val rankBy: RankBy = RankBy.BALANCED,
    val alerts: Boolean = true,
    val alertRating: Int = 47,
    val alertDistance: Int = 75,
) {
    /** How far around the user venues matter, in metres: an alert may reach beyond the list. */
    val reach: Int get() = if (alerts) maxOf(radius, alertDistance) else radius

    /** These settings with every value among those the screen offers, whatever was stored. */
    fun valid(): Settings =
        copy(
            minRating = minRating.coerceIn(MIN_RATINGS),
            minReviews = MIN_REVIEWS.minBy { kotlin.math.abs(it - minReviews) },
            radius = stepped(radius, RADII),
            alertRating = alertRating.coerceIn(ALERT_RATINGS),
            alertDistance = stepped(alertDistance, ALERT_DISTANCES),
        )

    private fun stepped(value: Int, range: IntProgression): Int = range.minBy { kotlin.math.abs(it - value) }

    companion object {
        val MIN_RATINGS = 30..49
        val MIN_REVIEWS = listOf(0, 20, 50, 100, 300)
        val RADII = 100..1000 step 50
        val ALERT_RATINGS = 40..49
        val ALERT_DISTANCES = 25..200 step 25
    }
}
