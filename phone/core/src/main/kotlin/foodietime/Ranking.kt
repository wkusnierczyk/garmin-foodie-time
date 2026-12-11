package foodietime

import kotlin.math.roundToInt

/** Filter and order, design/DESIGN.md section 7. */
object Ranking {
    private const val PRIOR = 4.0
    private const val WEIGHT = 100
    private const val DISTANCE_COST = 0.6

    /** The venues that match from [position], best first. */
    fun rank(venues: List<Venue>, settings: Settings, position: Position): List<Match> =
        venues
            .mapNotNull { venue ->
                val kind = venue.kinds.firstOrNull { it in settings.kinds } ?: return@mapNotNull null
                val distance = position.distanceTo(venue.position)
                if (venue.rating < settings.minRating || venue.reviews < settings.minReviews || distance > settings.radius) {
                    return@mapNotNull null
                }
                Match(venue, kind, distance.roundToInt(), position.bearingTo(venue.position))
            }.sortedWith(order(settings))

    /** The rating, pulled toward 4.0 the fewer the reviews. */
    fun bayes(rating: Int, reviews: Int): Double = (rating / 10.0 * reviews + PRIOR * WEIGHT) / (reviews + WEIGHT)

    private fun order(settings: Settings): Comparator<Match> {
        val first: Comparator<Match> =
            when (settings.rankBy) {
                RankBy.BALANCED ->
                    compareByDescending {
                        bayes(it.venue.rating, it.venue.reviews) - DISTANCE_COST * it.distance / settings.radius
                    }
                RankBy.BEST_RATED -> compareByDescending { it.venue.rating }
                RankBy.NEAREST -> compareBy { it.distance }
            }
        // The id last, so that two equal venues do not change places from one fix to the next.
        return first.thenBy { it.distance }.thenBy { it.venue.id }
    }
}
