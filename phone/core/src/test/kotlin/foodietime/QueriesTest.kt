package foodietime

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class QueriesTest {
    private val settings = Settings()
    private val answered = Query(HERE, 600, Kind.entries.toSet(), NOW)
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
    fun `the first one asks beyond the radius for the walk to the next`() {
        assertEquals(Query(HERE, 600, Kind.entries.toSet(), NOW), next(answered = null, asked = null, now = NOW))
    }

    @Test
    fun `asked again after 150 metres and not before`() {
        assertNull(next(metres = 169.0), "150, and 20 that may be the position's error")
        assertNotNull(next(metres = 171.0))
    }

    @Test
    fun `settings that ask for less ask nothing, those that ask for more do`() {
        assertNull(next(with = settings.copy(radius = 200, kinds = setOf(Kind.BAR), minRating = 30)))
        assertNotNull(next(with = settings.copy(radius = 600)))
        assertNotNull(next(answered = answered.copy(kinds = setOf(Kind.BAR))))
        assertNull(next(answered = null, with = settings.copy(kinds = emptySet())))
    }

    @Test
    fun `alerts that reach beyond the list are asked for`() {
        val far = Settings(radius = 100, alertDistance = 200)
        val query = assertNotNull(next(with = far, answered = null))
        assertEquals(400, query.radius)
        assertNull(next(metres = 140.0, with = far, answered = query.copy(time = NOW)))
        assertNotNull(next(metres = 180.0, with = far, answered = query.copy(time = NOW)))
        assertEquals(300, next(with = far.copy(alerts = false), answered = null)?.radius)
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
    fun `a position that jumps within its own vagueness asks nothing`() {
        assertNull(Queries.next(fix(HERE.offset(0.0, 160.0), accuracy = 90.0), settings, answered, NOW, 0, later))
        assertNotNull(Queries.next(fix(HERE.offset(0.0, 250.0), accuracy = 90.0), settings, answered, NOW, 0, later))
    }

    @Test
    fun `the budget counts a month and a day, and starts again at Google's midnight`() {
        val midnight = Instant.parse("2027-01-01T08:00:00Z").epochSecond
        var budget = Budget()
        repeat(Budget.DAILY) { budget = budget.spend(midnight - 2) }
        assertEquals("Today's 100 questions to Google are used up.", budget.refusal(midnight - 1))
        assertEquals(800, budget.left(midnight - 1))
        assertNull(budget.refusal(midnight), "another day")
        assertEquals(900, budget.left(midnight), "and another month")
        assertEquals(Budget("2027-01-01", 1, 1, midnight), budget.spend(midnight))
    }

    @Test
    fun `days of one month add up to its ceiling`() {
        val first = Instant.parse("2027-01-01T12:00:00Z").epochSecond
        var budget = Budget()
        repeat(9) { day -> repeat(Budget.DAILY) { budget = budget.spend(first + day * 86_400) } }
        assertEquals("This month's 900 questions to Google are used up.", budget.refusal(first + 10 * 86_400))
        assertNull(budget.refusal(first + 31 * 86_400))
    }
}
