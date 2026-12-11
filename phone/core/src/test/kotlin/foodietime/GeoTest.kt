package foodietime

import kotlin.test.Test
import kotlin.test.assertEquals

class GeoTest {
    @Test
    fun `a degree of latitude is 111 kilometres`() {
        assertEquals(111_195.0, HERE.distanceTo(Position(48.0, 8.0)), 1.0)
    }

    @Test
    fun `an offset is as far and in the direction it says`() {
        listOf(
            Triple(0.0, 100.0, 0),
            Triple(100.0, 0.0, 90),
            Triple(0.0, -100.0, 180),
            Triple(-100.0, 0.0, 270),
            Triple(-100.0, 100.0, 315),
        ).forEach { (east, north, bearing) ->
            val there = HERE.offset(east, north)
            assertEquals(kotlin.math.hypot(east, north), HERE.distanceTo(there), 0.1)
            assertEquals(bearing, HERE.bearingTo(there))
        }
    }

    @Test
    fun `a bearing just short of north is 0 and not 360`() {
        assertEquals(0, HERE.bearingTo(HERE.offset(-0.1, 100.0)))
    }

    @Test
    fun `distances are measured across the date line`() {
        val west = Position(0.0, 179.999)
        val east = Position(0.0, -179.999)
        assertEquals(222.4, west.distanceTo(east), 0.1)
        assertEquals(90, west.bearingTo(east))
    }

    @Test
    fun `compass points and distances as text`() {
        assertEquals(listOf("N", "N", "NE", "SW", "N"), listOf(0, 22, 23, 225, 359).map(::compassPoint))
        assertEquals(listOf("0 m", "80 m", "990 m", "1.0 km", "1.0 km", "1.3 km"), listOf(4, 75, 994, 995, 1000, 1250).map(::distanceText))
    }
}
