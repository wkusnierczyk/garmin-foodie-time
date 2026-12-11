package foodietime

import java.io.IOException

/** Where venues come from. */
interface VenueSource {
    /** Whether each question costs money, and so counts against the [Budget]. */
    val billed: Boolean

    /** The venues [query] asks for. Blocks; throws [IOException] with a message fit for the user. */
    @Throws(IOException::class)
    fun venues(query: Query): List<Venue>
}

/**
 * The browser demo's venues (design/demo/index.html), every one of them fictional, laid out around the
 * first position asked about. They stay there while the user walks, so that distances, marks and
 * alerts change as with real ones, and move along once the user is out of their reach.
 */
class MadeUpVenues : VenueSource {
    override val billed = false
    private var centre: Position? = null

    @Synchronized
    override fun venues(query: Query): List<Venue> {
        val here = centre?.takeIf { it.distanceTo(query.position) <= REACH } ?: query.position.also { centre = it }
        return ALL
            .map { (name, kind, x, y, rating, reviews) ->
                Venue("made-up:$name", name, listOf(kind), here.offset((x - PIN_X).toDouble(), (PIN_Y - y).toDouble()), rating, reviews)
            }.filter { it.kinds.any(query.kinds::contains) && it.position.distanceTo(query.position) <= query.radius }
    }

    /** [x] and [y] are metres on the demo's map, y to the south. */
    private data class Row(val name: String, val kind: Kind, val x: Int, val y: Int, val rating: Int, val reviews: Int)

    private companion object {
        const val REACH = 1000.0
        const val PIN_X = 395
        const val PIN_Y = 330
        val ALL =
            listOf(
                Row("Zum Goldenen Kessel", Kind.RESTAURANT, 300, 250, 46, 1240),
                Row("Trattoria Ponte", Kind.RESTAURANT, 470, 395, 44, 680),
                Row("Ramen Kaze", Kind.RESTAURANT, 345, 415, 47, 902),
                Row("Kimchi House", Kind.RESTAURANT, 740, 250, 48, 156),
                Row("Tiny Thai", Kind.RESTAURANT, 420, 560, 49, 38),
                Row("Le Petit Coin", Kind.RESTAURANT, 160, 270, 44, 195),
                Row("Röstwerk", Kind.CAFE, 330, 520, 47, 640),
                Row("Café Brücke", Kind.CAFE, 695, 392, 43, 980),
                Row("Kaffeekind", Kind.CAFE, 465, 132, 45, 370),
                Row("Bar Nebel", Kind.BAR, 455, 268, 46, 410),
                Row("Hopfenhaus", Kind.BAR, 150, 410, 44, 1320),
                Row("The Quiet Owl", Kind.BAR, 720, 120, 48, 260),
                Row("Cellar 9", Kind.BAR, 330, 612, 45, 98),
                Row("Sauerteig & Co", Kind.BAKERY, 465, 470, 48, 520),
                Row("Bäckerei Frei", Kind.BAKERY, 150, 140, 43, 300),
                Row("Zopf Atelier", Kind.BAKERY, 730, 330, 45, 260),
            )
    }
}
