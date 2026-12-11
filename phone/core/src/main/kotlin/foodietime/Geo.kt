package foodietime

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val EARTH_RADIUS = 6_371_000.0

/** A point on the Earth, in degrees. */
data class Position(val latitude: Double, val longitude: Double) {
    /** Metres to [other], along the surface. */
    fun distanceTo(other: Position): Double {
        val a = sin(radians(other.latitude - latitude) / 2)
        val b = sin(radians(other.longitude - longitude) / 2)
        val h = a * a + cos(radians(latitude)) * cos(radians(other.latitude)) * b * b
        return 2 * EARTH_RADIUS * asin(min(1.0, sqrt(h)))
    }

    /** The direction of [other], in whole degrees from north, 0 to 359. */
    fun bearingTo(other: Position): Int {
        val east = radians(other.longitude - longitude)
        val from = radians(latitude)
        val to = radians(other.latitude)
        val angle = atan2(sin(east) * cos(to), cos(from) * sin(to) - sin(from) * cos(to) * cos(east))
        return Math.floorMod((angle * 180 / PI).roundToInt(), 360)
    }

    /** The point [east] and [north] metres away; for distances of a walk, not of a flight. */
    fun offset(east: Double, north: Double): Position =
        Position(
            latitude + north / EARTH_RADIUS * 180 / PI,
            longitude + east / (EARTH_RADIUS * cos(radians(latitude))) * 180 / PI,
        )

    private fun radians(degrees: Double) = degrees * PI / 180
}

/**
 * Where the phone was, and when.
 *
 * @property time epoch seconds, by the phone's clock, which may be set
 * @property uptime seconds since the phone started, which only go up: what orders positions and measures between them
 * @property accuracy metres: the position is this close with a chance of about two in three
 * @property speed metres a second, or null when the phone did not say
 */
data class Fix(val position: Position, val time: Long, val uptime: Long, val accuracy: Double, val speed: Double? = null)

private val POINTS = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")

/** The nearest of eight compass points to [bearing], in degrees. */
fun compassPoint(bearing: Int): String = POINTS[Math.floorMod((bearing / 45.0).roundToInt(), POINTS.size)]

/** A distance as the face writes it: to 10 m below a kilometre, then to 0.1 km. */
fun distanceText(metres: Int): String {
    val tens = (metres / 10.0).roundToInt() * 10
    return if (tens < 1000) "$tens m" else "${(metres / 100.0).roundToInt() / 10.0} km"
}
