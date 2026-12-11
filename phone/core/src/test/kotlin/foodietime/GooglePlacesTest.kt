package foodietime

import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.net.InetSocketAddress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class GooglePlacesTest {
    private val query = Query(HERE, 550, setOf(Kind.BAR, Kind.CAFE), NOW)

    /** A fictional place, with [extra] members after the usual ones. */
    private fun place(extra: String = "", id: String = "p1") =
        """{"id":"$id","displayName":{"text":"Café Nirgends","languageCode":"de"},"location":{"latitude":47.001,"longitude":8.0},
           "types":["bakery","cafe","food"],"primaryType":"cafe","businessStatus":"OPERATIONAL"$extra}"""

    private fun parse(vararg places: String) = GooglePlaces.parse("""{"places":[${places.joinToString()}]}""")

    @Test
    fun `the question`() {
        assertEquals(
            """{"includedTypes":["cafe","coffee_shop","bar","pub","wine_bar"],""" +
                """"excludedPrimaryTypes":["hotel","lodging","gas_station","supermarket","convenience_store"],""" +
                """"maxResultCount":20,"rankPreference":"POPULARITY",""" +
                """"locationRestriction":{"circle":{"center":{"latitude":47.0,"longitude":8.0},"radius":550.0}}}""",
            GooglePlaces.body(query),
        )
    }

    @Test
    fun `a place becomes a venue, its main kind first`() {
        assertEquals(
            listOf(Venue("p1", "Café Nirgends", listOf(Kind.CAFE, Kind.BAKERY), Position(47.001, 8.0), 47, 12)),
            parse(place(""","rating":4.7,"userRatingCount":12""")),
        )
    }

    @Test
    fun `a whole rating is read as one`() {
        assertEquals(listOf(50), parse(place(""","rating":5""")).map { it.rating })
    }

    @Test
    fun `a kind of restaurant is a restaurant`() {
        val ramen = place(""","rating":4.5""").replace("\"cafe\"", "\"ramen_restaurant\"").replace("\"bakery\",", "")
        assertEquals(listOf(listOf(Kind.RESTAURANT)), parse(ramen).map { it.kinds })
    }

    @Test
    fun `places that cannot be used are left out and the others stay`() {
        val good = place(""","rating":4.7""", "good")
        val closed = good.replace("OPERATIONAL", "CLOSED_PERMANENTLY")
        assertEquals(listOf("good"), parse(place(), closed, "null", "{}", good.replace("\"cafe\"", "\"bank\"").replace("\"bakery\",", ""), good).map { it.id })
    }

    @Test
    fun `nothing found, said either way`() {
        assertEquals(emptyList(), GooglePlaces.parse("{}"))
        assertEquals(emptyList(), GooglePlaces.parse("""{"places":[]}"""))
    }

    @Test
    fun `an answer that is no JSON is a failure and not an empty list`() {
        assertFailsWith<IOException> { GooglePlaces.parse("<html>") }
        assertFailsWith<IOException> { GooglePlaces.parse("[]") }
        assertFailsWith<IOException> { GooglePlaces.parse("") }
    }

    @Test
    fun `over the wire, with the key in its header alone`() {
        withServer(200, """{"places":[${place(""","rating":4.7""")}]}""") { address, seen ->
            val source = GooglePlaces("secret", GooglePlaces.App("a.b", "ABCD"), address)
            assertEquals(1, source.venues(query).size)
            assertEquals("secret", seen["X-goog-api-key"])
            assertEquals("a.b", seen["X-android-package"])
            assertEquals("ABCD", seen["X-android-cert"])
            assertEquals(GooglePlaces.FIELDS, seen["X-goog-fieldmask"])
            assertEquals(GooglePlaces.body(query), seen["body"])
            assertTrue("secret" !in seen.getValue("uri"))
        }
    }

    @Test
    fun `a refusal says why, and not the key`() {
        withServer(403, """{"error":{"code":403,"message":"Places API (New) is off."}}""") { address, _ ->
            val error = assertFailsWith<IOException> { GooglePlaces("secret", address = address).venues(query) }
            assertEquals("Google answered 403: Places API (New) is off.", error.message)
        }
        withServer(500, "oops") { address, _ ->
            assertEquals("Google answered 500.", assertFailsWith<IOException> { GooglePlaces("k", address = address).venues(query) }.message)
        }
        val broken = assertFailsWith<IOException> { GooglePlaces("sec\nret", address = "http://127.0.0.1:1/").venues(query) }
        assertTrue("ret" !in broken.message.orEmpty())
    }

    private fun withServer(status: Int, answer: String, test: (String, Map<String, String>) -> Unit) {
        val seen = mutableMapOf<String, String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.requestHeaders.forEach { (name, values) -> seen[name] = values.first() }
            seen["uri"] = exchange.requestURI.toString()
            seen["body"] = exchange.requestBody.readBytes().decodeToString()
            val bytes = answer.encodeToByteArray()
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            test("http://127.0.0.1:${server.address.port}/v1", seen)
        } finally {
            server.stop(0)
        }
    }
}
