package foodietime

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlinx.serialization.json.add
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import kotlin.math.roundToInt

/**
 * Google's Nearby Search (New). One question brings the 20 most popular venues, its most, and there
 * is no next page: in a dense street more may match than are counted.
 *
 * The key goes into a header and nowhere else: not into the address, a message or a log.
 *
 * @param app what a key restricted to one Android app asks for, or null
 */
class GooglePlaces(private val key: String, private val app: App? = null, private val address: String = ADDRESS) : VenueSource {
    /** @property certificate the signing certificate's SHA-1, in hexadecimal without colons */
    data class App(val packageName: String, val certificate: String)

    override val billed = true

    override fun venues(query: Query): List<Venue> {
        val connection = URI(address).toURL().openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = TIMEOUT
            connection.readTimeout = TIMEOUT
            connection.doOutput = true
            // A redirect would take the key elsewhere.
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("X-Goog-FieldMask", FIELDS)
            try {
                connection.setRequestProperty("X-Goog-Api-Key", key)
            } catch (_: IllegalArgumentException) {
                // Its message quotes the value.
                throw IOException("The key has characters no key has. Paste it again.")
            }
            app?.let {
                connection.setRequestProperty("X-Android-Package", it.packageName)
                connection.setRequestProperty("X-Android-Cert", it.certificate)
            }
            connection.outputStream.use { it.write(body(query).encodeToByteArray()) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.use(::read).orEmpty()
            if (code != 200) throw IOException(refusal(code, text))
            return parse(text)
        } finally {
            connection.disconnect()
        }
    }

    /** Not `readNBytes`, which Android has only from 13 on. */
    private fun read(stream: InputStream): String {
        val read = ByteArrayOutputStream()
        val piece = ByteArray(8192)
        while (true) {
            val size = stream.read(piece)
            if (size < 0) return read.toByteArray().decodeToString()
            read.write(piece, 0, size)
            if (read.size() > LONGEST) throw IOException("Google's answer is too long.")
        }
    }

    companion object {
        const val ADDRESS = "https://places.googleapis.com/v1/places:searchNearby"
        private const val TIMEOUT = 15_000
        private const val LONGEST = 1_000_000

        /** Only what is used. The rating makes it an Enterprise question, whatever else is asked. */
        const val FIELDS =
            "places.id,places.displayName,places.location,places.types,places.primaryType," +
                "places.businessStatus,places.rating,places.userRatingCount"

        /** Places with a bar or a bakery in them, whose rating is not the bar's or the bakery's. */
        private val NOT_VENUES = listOf("hotel", "lodging", "gas_station", "supermarket", "convenience_store")

        private val json = Json { ignoreUnknownKeys = true }

        fun body(query: Query): String =
            buildJsonObject {
                putJsonArray("includedTypes") { query.kinds.sorted().flatMap { it.types }.forEach { add(it) } }
                putJsonArray("excludedPrimaryTypes") { NOT_VENUES.forEach { add(it) } }
                put("maxResultCount", 20)
                put("rankPreference", "POPULARITY")
                putJsonObject("locationRestriction") {
                    putJsonObject("circle") {
                        putJsonObject("center") {
                            put("latitude", query.position.latitude)
                            put("longitude", query.position.longitude)
                        }
                        put("radius", query.radius.toDouble())
                    }
                }
            }.toString()

        /** The venues in an answer. One that lacks something, a rating most often, is left out. */
        fun parse(text: String): List<Venue> {
            val root =
                try {
                    json.parseToJsonElement(text) as? JsonObject
                } catch (_: SerializationException) {
                    null
                } ?: throw IOException("Google's answer could not be read.")
            return (root["places"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.let(::venue) }
        }

        private fun venue(place: JsonObject): Venue? {
            val status = place["businessStatus"].text()
            if (status != null && status != "OPERATIONAL") return null
            val location = place["location"] as? JsonObject
            return Venue(
                id = place["id"].text() ?: return null,
                name = (place["displayName"] as? JsonObject)?.get("text").text()?.takeIf { it.isNotBlank() } ?: return null,
                kinds = kinds(place).ifEmpty { return null },
                position =
                    Position(
                        location?.get("latitude").number() ?: return null,
                        location?.get("longitude").number() ?: return null,
                    ),
                rating = ((place["rating"].number() ?: return null) * 10).roundToInt().coerceIn(0, 50),
                reviews = place["userRatingCount"].number()?.toInt()?.coerceAtLeast(0) ?: 0,
            )
        }

        /** Its main type's kind first. `ramen_restaurant` and its like are restaurants. */
        private fun kinds(place: JsonObject): List<Kind> {
            val types = (place["types"] as? JsonArray).orEmpty().mapNotNull { it.text() }
            return (listOfNotNull(place["primaryType"].text()) + types)
                .mapNotNull { type ->
                    Kind.entries.firstOrNull { type in it.types } ?: Kind.RESTAURANT.takeIf { type.endsWith("_restaurant") }
                }.distinct()
        }

        /** What to tell the user about an answer that is not one: the status and Google's own words. */
        fun refusal(code: Int, text: String): String {
            val said =
                try {
                    ((json.parseToJsonElement(text) as? JsonObject)?.get("error") as? JsonObject)?.get("message").text()
                } catch (_: SerializationException) {
                    null
                }
            return "Google answered $code" + (said?.let { ": ${it.take(200)}" } ?: ".")
        }

        private fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

        private fun JsonElement?.number(): Double? = (this as? JsonPrimitive)?.doubleOrNull
    }
}
