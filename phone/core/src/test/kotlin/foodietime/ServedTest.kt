package foodietime

import kotlin.test.Test
import kotlin.test.assertEquals

class ServedTest {
    @Test
    fun `the longest gap is kept`() {
        val served = listOf(0L, 300L, 1500L, 1800L).fold(Served()) { all, t -> all.at(NOW + t) }
        assertEquals(Served(4, NOW, NOW + 1800, 1200), served)
        assertEquals(0, Served().at(NOW).longestGap)
        assertEquals(1200, served.gap(NOW + 1900))
        assertEquals(5000, served.gap(NOW + 6800), "the gap still open counts")
    }
}
