package foodietime

/** Fictional venues and an arbitrary place for the tests. */
internal val HERE = Position(47.0, 8.0)
internal const val NOW = 1_796_940_000L

/** [uptime] goes with [time] unless the test is about a clock that was set. */
internal fun fix(position: Position = HERE, time: Long = NOW, accuracy: Double = 20.0, speed: Double? = null, uptime: Long = time) =
    Fix(position, time, uptime, accuracy, speed)

internal fun venue(
    name: String,
    north: Double = 100.0,
    east: Double = 0.0,
    rating: Int = 45,
    reviews: Int = 200,
    kinds: List<Kind> = listOf(Kind.RESTAURANT),
) = Venue("id:$name", name, kinds, HERE.offset(east, north), rating, reviews)
