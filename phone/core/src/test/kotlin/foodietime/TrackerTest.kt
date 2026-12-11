package foodietime

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrackerTest {
    private val tracker = Tracker(Settings(), Budget(limit = 2))
    private val near = venue("Near", north = 50.0, rating = 48)

    private fun walk(metres: Double, time: Long, billed: Boolean = true) =
        tracker.onFix(fix(HERE.offset(0.0, metres), time), billed, time)

    private fun revision() = Regex("\"s\":(\\d+)").find(assertNotNull(tracker.payload()))!!.groupValues[1].toInt()

    @Test
    fun `from a fix to a list and an alert`() {
        assertNull(tracker.payload())
        val step = walk(0.0, NOW)
        val query = assertNotNull(step.query)
        assertEquals(1, step.budget?.used)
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
        tracker.onAnswer(walk(0.0, NOW).query!!, listOf(near))
        tracker.onAnswer(walk(200.0, NOW + 100).query!!, listOf(near))
        assertNull(walk(400.0, NOW + 200).query)
        assertTrue("used up" in tracker.view().failure!!)
        assertNotNull(tracker.payload())
        assertNotNull(tracker.onSource(false, NOW + 300).query)
    }

    @Test
    fun `a made-up list costs nothing`() {
        val step = walk(0.0, NOW, billed = false)
        assertNotNull(step.query)
        assertNull(step.budget)
        assertEquals(0, tracker.view().budget.used)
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
    fun `an old or a vague position is not used`() {
        tracker.onAnswer(walk(0.0, NOW).query!!, listOf(near))
        val list = tracker.payload()
        walk(300.0, NOW - 5)
        tracker.onFix(fix(HERE.offset(0.0, 300.0), NOW + 60, accuracy = 800.0), true, NOW + 60)
        assertEquals(list, tracker.payload())
    }
}
