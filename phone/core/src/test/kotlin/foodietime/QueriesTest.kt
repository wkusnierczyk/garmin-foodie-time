package foodietime

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class QueriesTest {
    private val settings = Settings()
    private val answered = Query(HERE, 550, Kind.entries.toSet(), NOW)
    private val later = NOW + 3600

    private fun next(
        metres: Double = 0.0,
        with: Settings = settings,
        answered: Query? = this.answered,
        asked: Long? = NOW,
        failures: Int = 0,
        now: Long = later,
        speed: Double? = null,
    ) = Queries.next(fix(HERE.offset(0.0, metres), speed = speed), with, answered, asked, failures, now)

    @Test
    fun `the first one asks for the radius and the walk to the next`() {
        assertEquals(Query(HERE, 550, Kind.entries.toSet(), NOW), next(answered = null, asked = null, now = NOW))
    }

    @Test
    fun `asked again after 150 metres and not before`() {
        assertNull(next(metres = 149.0))
        assertNotNull(next(metres = 151.0))
    }

    @Test
    fun `settings that ask for less ask nothing, those that ask for more do`() {
        assertNull(next(with = settings.copy(radius = 200, kinds = setOf(Kind.BAR), minRating = 30)))
        assertNotNull(next(with = settings.copy(radius = 600)))
        assertNotNull(next(answered = answered.copy(kinds = setOf(Kind.BAR))))
        assertNull(next(answered = null, with = settings.copy(kinds = emptySet())))
    }

    @Test
    fun `an answer grows old`() {
        assertNull(next(now = NOW + Queries.OLD - 1))
        assertNotNull(next(now = NOW + Queries.OLD))
    }

    @Test
    fun `never in a vehicle`() {
        assertNull(next(metres = 1000.0, speed = 14.0))
        assertNotNull(next(metres = 1000.0, speed = 1.4))
    }

    @Test
    fun `each failure doubles the wait, to half an hour`() {
        fun wait(failures: Int) = (0L..4000L).first { next(answered = null, failures = failures, now = NOW + it) != null }
        assertEquals(listOf(60L, 120L, 240L, 1800L, 1800L), listOf(0, 1, 2, 5, 99).map(::wait))
    }

    @Test
    fun `a clock set back does not stop the questions`() {
        assertNotNull(next(answered = null, now = NOW - 86_400))
    }

    @Test
    fun `the budget counts a month and starts again at Google's midnight`() {
        val last = Instant.parse("2027-01-01T07:59:59Z").epochSecond
        var budget = Budget(limit = 2).spend(last - 10).spend(last)
        assertEquals(0, budget.left(last))
        assertEquals(2, budget.left(last + 1))
        budget = budget.spend(last + 1)
        assertEquals(Budget("2027-01", 1, 2), budget)
        assertEquals(0, budget.copy(limit = 0).left(last + 1))
    }
}
