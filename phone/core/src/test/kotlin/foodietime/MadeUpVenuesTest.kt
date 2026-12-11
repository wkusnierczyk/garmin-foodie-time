package foodietime

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MadeUpVenuesTest {
    private val source = MadeUpVenues()

    private fun ask(position: Position = HERE, kinds: Set<Kind> = Kind.entries.toSet()) = source.venues(Query(position, 550, kinds, NOW))

    @Test
    fun `the same list as tools serve-list gives the simulator`() {
        val ranked = Ranking.rank(ask(), Settings(), HERE)
        assertEquals("Ramen Kaze", ranked.first().venue.name)
        assertEquals(99, ranked.first().distance)
        assertEquals(210, ranked.first().bearing)
    }

    @Test
    fun `they stay while the user walks and follow a longer way`() {
        fun where(position: Position) = ask(position).associate { it.name to it.position }
        val first = where(HERE)
        val walked = where(HERE.offset(0.0, 200.0))
        assertEquals(first["Ramen Kaze"], walked["Ramen Kaze"])
        val away = HERE.offset(0.0, 5000.0)
        assertTrue(away.distanceTo(where(away).getValue("Ramen Kaze")) < 100)
    }

    @Test
    fun `only the kinds asked for`() {
        assertEquals(setOf(listOf(Kind.BAR)), ask(kinds = setOf(Kind.BAR)).map { it.kinds }.toSet())
    }
}
