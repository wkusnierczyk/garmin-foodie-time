package foodietime

/** `./gradlew :core:serve`: the app's server with the app's own list of made-up venues, until it is stopped. */
fun main() {
    val tracker = Tracker(Settings(), Budget(), 1)
    val source = MadeUpVenues()

    fun renew() {
        val now = System.currentTimeMillis() / 1000
        tracker.onFix(Fix(Position(47.0, 8.0), now, now, 10.0), source.billed, now).query?.let { tracker.onAnswer(it, source.venues(it)) }
    }
    renew()
    ListServer(
        list = {
            renew()
            tracker.payload()
        },
        onServed = { println("answered $it") },
    ).start()
    println("http://${ListServer.HOST}:${ListServer.PORT}${ListServer.PATH}")
    Thread.currentThread().join()
}
