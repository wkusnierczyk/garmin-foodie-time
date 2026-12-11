package foodietime

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrackerTest {
    private val tracker = Tracker(Settings(), Budget(), 7)
    private val near = venue("Near", north = 50.0, rating = 48)

    private fun walk(metres: Double, time: Long, billed: Boolean = true) =
        tracker.onFix(fix(HERE.offset(0.0, metres), time), billed, time)

    private fun revision() = Regex("\"s\":(\\d+)").find(assertNotNull(tracker.payload()))!!.groupValues[1].toInt()

    @Test
    fun `from a fix to a list and an alert`() {
        assertNull(tracker.payload())
        val step = walk(0.0, NOW)
        val query = assertNotNull(step.query)
        assertEquals(1, step.budget?.month)
        assertNull(tracker.payload(), "a position alone is not a list")
        assertNull(walk(0.0, NOW + 60).query, "one question at a time")
        assertEquals(listOf("Near"), tracker.onAnswer(query, listOf(near)).alerts.map { it.venue.name })
        assertTrue("\"t\":${NOW + 60}" in tracker.payload()!!)
        assertTrue("Near" in tracker.payload()!!)
    }

    @Test
    fun `staying put renews the time`() {
        tracker.onAnswer(walk(0.0, NOW).query!!, listOf(near))
        walk(0.0, NOW + 600)
        assertTrue("\"t\":${NOW + 600}" in tracker.payload()!!)
    }

    @Test
    fun `every change without a new fix changes the revision`() {
        tracker.onAnswer(walk(0.0, NOW).query!!, listOf(near))
        val first = revision()
        tracker.onSettings(Settings(), true, NOW)
        assertEquals(first, revision(), "the same settings are no change")
        tracker.onSettings(Settings(minRating = 49), true, NOW)
        assertEquals(first + 1, revision())
        tracker.onAnswer(walk(200.0, NOW + 120).query!!, emptyList())
        assertEquals(first + 2, revision())
    }

    @Test
    fun `a failure keeps the list and says what it was`() {
        tracker.onAnswer(walk(0.0, NOW).query!!, listOf(near))
        val query = walk(200.0, NOW + 100).query!!
        tracker.onFailure(query, "no network")
        assertEquals("no network", tracker.view().failure)
        assertTrue("Near" in tracker.payload()!!)
        assertNull(walk(200.0, NOW + 219).query)
        assertNotNull(tracker.onSource(false, NOW + 220).query, "another source does not wait for the last one's fault")
    }

    @Test
    fun `the budget stops the questions and only the billed ones`() {
        var budget = Budget()
        repeat(Budget.DAILY - 1) { budget = budget.spend(NOW - 100) }
        val tracker = Tracker(Settings(), budget, 1)
        tracker.onAnswer(tracker.onFix(fix(), true, NOW).query!!, listOf(near))
        assertNull(tracker.onFix(fix(HERE.offset(0.0, 200.0), NOW + 200), true, NOW + 200).query)
        assertTrue("used up" in tracker.view().failure!!)
        assertTrue("Near" in tracker.payload()!!, "it is still there")
        assertNotNull(tracker.onSource(false, NOW + 300).query)
    }

    @Test
    fun `a made-up list costs nothing`() {
        val step = walk(0.0, NOW, billed = false)
        assertNotNull(step.query)
        assertNull(step.budget)
        assertEquals(Budget(), tracker.view().budget)
    }

    @Test
    fun `an answer to the last source's question is dropped`() {
        val old = walk(0.0, NOW).query!!
        val new = tracker.onSource(false, NOW + 1).query!!
        tracker.onAnswer(old, listOf(near))
        assertNull(tracker.payload())
        tracker.onFailure(old, "late")
        assertNull(tracker.view().failure)
        tracker.onAnswer(new, emptyList())
        assertNotNull(tracker.payload())
    }

    @Test
    fun `no list is sent where nothing is known`() {
        tracker.onAnswer(walk(0.0, NOW).query!!, listOf(near))
        tracker.onFailure(walk(5000.0, NOW + 3600).query!!, "no network")
        assertNull(tracker.payload())
        assertNull(tracker.view().matches)
        tracker.onAnswer(walk(5000.0, NOW + 7200).query!!, emptyList())
        assertTrue("\"n\":0" in tracker.payload()!!, "now it is known that there is none")
    }

    @Test
    fun `a kind just chosen is not said to have no matches before its answer`() {
        val bars = Settings(kinds = setOf(Kind.BAR))
        val tracker = Tracker(bars, Budget(), 1)
        tracker.onAnswer(tracker.onFix(fix(), true, NOW).query!!, emptyList())
        assertNotNull(tracker.payload())
        tracker.onSettings(bars.copy(kinds = setOf(Kind.CAFE)), true, NOW + 1)
        assertNull(tracker.payload())
    }

    @Test
    fun `being driven is told from the way when the position does not say`() {
        val asked = (0L..60L).count { walk(it * 1500.0, NOW + it * 60).query?.let { query -> tracker.onAnswer(query, emptyList()) } != null }
        assertEquals(1, asked, "at 90 km/h, only before the first minute")
        assertNotNull(walk(60 * 1500.0 + 50, NOW + 61 * 60).query, "and again on foot")
    }

    @Test
    fun `turning from one source to another does not ask faster`() {
        assertNotNull(walk(0.0, NOW).query)
        repeat(10) {
            assertNotNull(tracker.onSource(false, NOW + 1).query)
            assertNull(tracker.onSource(true, NOW + 1).query)
        }
        assertEquals(1, tracker.view().budget.month)
        assertNotNull(walk(0.0, NOW + 60).query)
    }

    @Test
    fun `a clock set back does not stop the positions`() {
        tracker.onAnswer(walk(0.0, NOW).query!!, listOf(near))
        tracker.onFix(fix(HERE, NOW - 86_400, uptime = NOW + 60), true, NOW - 86_400)
        assertTrue("\"t\":${NOW - 86_400}" in tracker.payload()!!)
    }

    @Test
    fun `the first revision is the one given`() {
        tracker.onAnswer(walk(0.0, NOW).query!!, listOf(near))
        assertEquals(8, revision())
    }

    @Test
    fun `an old or a vague position is not used`() {
        tracker.onAnswer(walk(0.0, NOW).query!!, listOf(near))
        val list = tracker.payload()
        walk(300.0, NOW - 5)
        tracker.onFix(fix(HERE.offset(0.0, 300.0), NOW + 60, accuracy = 800.0), true, NOW + 60)
        assertEquals(list, tracker.payload())
    }
}
