package foodietime

import kotlin.test.Test
import kotlin.test.assertEquals

class AlertsTest {
    private val top = venue("Top", north = 0.0, rating = 47)
    private val settings = Settings()

    private fun Alerts.at(metres: Double, venues: List<Venue> = listOf(top), with: Settings = settings, accuracy: Double = 20.0) =
        check(venues, with, fix(HERE.offset(0.0, metres), accuracy = accuracy)).map { it.venue.name }

    @Test
    fun `once, and again only after being well away`() {
        val alerts = Alerts()
        assertEquals(emptyList(), alerts.at(76.0))
        assertEquals(listOf("Top"), alerts.at(74.0))
        assertEquals(emptyList(), alerts.at(10.0))
        assertEquals(emptyList(), alerts.at(180.0))
        assertEquals(emptyList(), alerts.at(10.0))
        assertEquals(emptyList(), alerts.at(190.0))
        assertEquals(listOf("Top"), alerts.at(10.0))
    }

    @Test
    fun `an answer without the venue does not make it new`() {
        val alerts = Alerts()
        alerts.at(10.0)
        alerts.at(10.0, venues = emptyList())
        assertEquals(emptyList(), alerts.at(10.0))
    }

    @Test
    fun `only venues good enough, proven and of a chosen kind`() {
        val venues =
            listOf(
                venue("4.6", north = 10.0, rating = 46),
                venue("two reviews", north = 10.0, rating = 50, reviews = 2),
                venue("a bar", north = 10.0, rating = 49, kinds = listOf(Kind.BAR)),
                venue("farther", north = 50.0, rating = 48),
                venue("nearer", north = 20.0, rating = 47),
            )
        assertEquals(listOf("nearer", "farther"), Alerts().at(0.0, venues, settings.copy(kinds = setOf(Kind.RESTAURANT))))
    }

    @Test
    fun `the alert's rating counts and not the list's`() {
        assertEquals(listOf("Top"), Alerts().at(0.0, with = settings.copy(minRating = 49)))
    }

    @Test
    fun `none when switched off or when the position is vague`() {
        assertEquals(emptyList(), Alerts().at(0.0, with = settings.copy(alerts = false)))
        assertEquals(emptyList(), Alerts().at(0.0, accuracy = 101.0))
    }
}
