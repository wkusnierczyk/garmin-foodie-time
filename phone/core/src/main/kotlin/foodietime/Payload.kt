package foodietime

import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** What the watch is sent, design/DESIGN.md section 5. The watch's reading of it is source/utils/Venues.mc. */
object Payload {
    const val FORMAT = 1
    const val MOST = 8
    const val NAME_MAX = 18

    /**
     * @param time the position fix, epoch seconds
     * @param revision changes whenever the list may change without a new fix
     */
    fun json(time: Long, revision: Int, radius: Int, matches: List<Match>): String =
        buildJsonObject {
            put("v", FORMAT)
            put("t", time)
            put("s", revision)
            put("r", radius)
            put("n", matches.size)
            putJsonArray("l") {
                matches.take(MOST).forEach { match ->
                    addJsonArray {
                        add(match.kind.code)
                        add(shortName(match.venue.name))
                        add(match.venue.rating)
                        add(match.venue.reviews)
                        add(match.distance)
                        add(match.bearing)
                    }
                }
            }
        }.toString()

    /**
     * At most [NAME_MAX] characters, the last an ellipsis when cut. Counted as Java counts, so that a
     * character outside the basic plane counts as two, and is never cut in half: the watch would
     * refuse nothing, but draw half a character.
     */
    fun shortName(name: String): String {
        val clean = name.replace(Regex("[\\s\\p{Cntrl}]+"), " ").trim()
        if (clean.length <= NAME_MAX) return clean
        var end = NAME_MAX - 1
        if (Character.isHighSurrogate(clean[end - 1])) end--
        return clean.substring(0, end).trimEnd() + "…"
    }
}
