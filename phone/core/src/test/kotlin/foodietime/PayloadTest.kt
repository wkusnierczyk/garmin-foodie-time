package foodietime

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PayloadTest {
    private fun match(name: String) = Match(venue(name, rating = 47, reviews = 902), Kind.RESTAURANT, 99, 210)

    @Test
    fun `the document's example`() {
        assertEquals(
            """{"v":1,"t":1796940000,"s":3,"r":400,"n":1,"l":[[1,"Ramen Kaze",47,902,99,210]]}""",
            Payload.json(NOW, 3, 400, listOf(match("Ramen Kaze"))),
        )
    }

    @Test
    fun `eight are sent and all are counted`() {
        val json = Payload.json(NOW, 1, 400, List(11) { match("V$it") })
        assertTrue("\"n\":11" in json)
        assertTrue("V7" in json)
        assertTrue("V8" !in json)
    }

    @Test
    fun `an empty list is a list`() {
        assertEquals("""{"v":1,"t":$NOW,"s":1,"r":400,"n":0,"l":[]}""", Payload.json(NOW, 1, 400, emptyList()))
    }

    @Test
    fun `names are cut to 18 characters`() {
        assertEquals("Zum Goldenen Kess…", Payload.shortName("Zum Goldenen Kessel"))
        assertEquals("Eighteen letters..", Payload.shortName("Eighteen letters.."))
        assertEquals("Seventeen lettrs…", Payload.shortName("Seventeen lettrs and more"))
        assertEquals("a b", Payload.shortName(" a\n\t b "))
    }

    @Test
    fun `no character is cut in half`() {
        val cut = Payload.shortName("sixteen letters.🍕 pizza")
        assertEquals("sixteen letters.…", cut)
    }
}
