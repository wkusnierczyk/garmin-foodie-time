package foodietime

/**
 * The kinds of venue (design/DESIGN.md section 5).
 *
 * @property code the payload's
 * @property types Google's types that count as this kind
 */
enum class Kind(val code: Int, val types: List<String>) {
    RESTAURANT(1, listOf("restaurant")),
    CAFE(2, listOf("cafe", "coffee_shop")),
    BAR(3, listOf("bar", "pub", "wine_bar")),
    BAKERY(4, listOf("bakery")),
}

/**
 * A venue as the provider gave it.
 *
 * @property id the provider's, the same from query to query
 * @property kinds what it is, the main kind first; never empty
 * @property rating times 10, as everywhere: 47 is 4.7
 */
data class Venue(
    val id: String,
    val name: String,
    val kinds: List<Kind>,
    val position: Position,
    val rating: Int,
    val reviews: Int,
)

/** A venue as seen from the user: the kind they asked for, [distance] in metres, [bearing] in degrees. */
data class Match(val venue: Venue, val kind: Kind, val distance: Int, val bearing: Int)
