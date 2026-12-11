package foodietime

/**
 * When to buzz, design/DESIGN.md section 8: near a venue of a chosen kind rated highly enough, once, and
 * again only after the user has been well away from it.
 *
 * It asks for the minimum number of reviews too, which section 8 does not say: without it, every place with
 * two five-star reviews would buzz.
 */
class Alerts {
    /** The venues alerted and not left since, with where they are: a later query may not return them. */
    private val alerted = mutableMapOf<String, Position>()

    /** The venues to alert now, nearest first. */
    fun check(venues: List<Venue>, settings: Settings, fix: Fix): List<Match> {
        if (fix.accuracy > WORST_ACCURACY) return emptyList()
        alerted.values.removeAll { fix.position.distanceTo(it) > REARM * settings.alertDistance }
        if (!settings.alerts) return emptyList()
        val wanted = settings.copy(minRating = settings.alertRating, radius = settings.alertDistance, rankBy = RankBy.NEAREST)
        return Ranking.rank(venues, wanted, fix.position).filter { it.venue.id !in alerted }.onEach {
            alerted[it.venue.id] = it.venue.position
        }
    }

    companion object {
        const val REARM = 2.5

        /** A position no better than this, in metres, does not say that a venue is close. */
        const val WORST_ACCURACY = 100.0
    }
}
