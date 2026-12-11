package foodietime

import kotlin.test.Test
import kotlin.test.assertEquals

class RankingTest {
    private fun names(venues: List<Venue>, settings: Settings) = Ranking.rank(venues, settings, HERE).map { it.venue.name }

    @Test
    fun `few reviews pull a rating toward 4`() {
        assertEquals(4.0, Ranking.bayes(49, 0))
        assertEquals((4.9 * 38 + 400) / 138, Ranking.bayes(49, 38), 1e-9)
    }

    @Test
    fun `the three orders`() {
        val venues =
            listOf(
                venue("few reviews", north = 100.0, rating = 49, reviews = 60),
                venue("well proven", north = 100.0, rating = 47, reviews = 900),
                venue("at the door", north = 10.0, rating = 43, reviews = 60),
            )
        assertEquals(listOf("well proven", "few reviews", "at the door"), names(venues, Settings(rankBy = RankBy.BALANCED)))
        assertEquals(listOf("few reviews", "well proven", "at the door"), names(venues, Settings(rankBy = RankBy.BEST_RATED)))
        assertEquals("at the door", names(venues, Settings(rankBy = RankBy.NEAREST)).first())
    }

    @Test
    fun `each filter keeps its limit and drops what is below`() {
        val settings = Settings(minRating = 43, minReviews = 50, radius = 400)
        val venues =
            listOf(
                venue("rated 4.3", rating = 43),
                venue("rated 4.2", rating = 42),
                venue("50 reviews", reviews = 50),
                venue("49 reviews", reviews = 49),
                venue("399 m", north = 399.0),
                venue("401 m", north = 401.0),
            )
        assertEquals(setOf("rated 4.3", "50 reviews", "399 m"), names(venues, settings).toSet())
    }

    @Test
    fun `a venue of several kinds counts as the first one asked for`() {
        val both = venue("both", kinds = listOf(Kind.CAFE, Kind.BAKERY))
        fun kind(vararg chosen: Kind) = Ranking.rank(listOf(both), Settings(kinds = chosen.toSet()), HERE).map { it.kind }
        assertEquals(listOf(Kind.CAFE), kind(Kind.BAKERY, Kind.CAFE))
        assertEquals(listOf(Kind.BAKERY), kind(Kind.BAKERY, Kind.BAR))
        assertEquals(emptyList(), kind(Kind.BAR))
    }

    @Test
    fun `stored settings are brought back to what the screen offers`() {
        val odd = Settings(minRating = 12, minReviews = 60, radius = 433, alertRating = 50, alertDistance = 9999)
        assertEquals(Settings(minRating = 30, minReviews = 50, radius = 450, alertRating = 49, alertDistance = 200), odd.valid())
        assertEquals(Settings(), Settings().valid())
    }
}
