package io.github.wkusnierczyk.foodietime

import android.Manifest
import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.LocationRequest
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.annotation.VisibleForTesting
import foodietime.Fix
import foodietime.GooglePlaces
import foodietime.ListServer
import foodietime.MadeUpVenues
import foodietime.Position
import foodietime.Query
import foodietime.Tracker
import foodietime.VenueSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.Executors

/**
 * Follows the position, keeps the list and answers the watch, for as long as the user wants
 * (design/DESIGN.md section 3.2). The rules are [Tracker]'s; this is its clock, its position and its threads.
 */
class FollowService : Service() {
    private lateinit var store: Store
    private lateinit var notices: Notices
    private lateinit var tracker: Tracker
    private lateinit var config: Config
    private lateinit var source: VenueSource
    private val main = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val network = Executors.newSingleThreadExecutor()
    private var server: ListServer? = null
    private var started = false

    @Volatile private var ended = false

    private val listener =
        object : LocationListener {
            override fun onLocationChanged(location: Location) = moved(location)

            override fun onProviderEnabled(provider: String) = publish()

            override fun onProviderDisabled(provider: String) = publish()
        }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        store = Store.of(this)
        notices = Notices(this)
        config = store.config.value
        source = sourceOf(config)
        tracker = Tracker(config.settings, store.budget, now().toInt())
        Status.now.update { it.copy(served = store.served) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            store.follow(false)
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            // The permission may have gone down to an approximate position, which is of no use here.
            if (!allowed(this)) throw SecurityException("no precise position")
            // At every start, the second and later ones too: the system may have taken the service out of
            // the foreground meanwhile, and ends an app that does not put it back.
            startForeground(Notices.FOLLOWING, notices.following(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            if (started) return START_STICKY
            follow()
        } catch (e: SecurityException) {
            // Or the system restarted the service with the app not open.
            Log.w(TAG, "not allowed to follow", e)
            notices.stopped()
            stopSelf()
            return START_NOT_STICKY
        }
        started = true
        notices.clearStopped()
        serve()
        main.launch { store.config.collect(::changed) }
        publish()
        return START_STICKY
    }

    override fun onDestroy() {
        ended = true
        getSystemService(LocationManager::class.java).removeUpdates(listener)
        main.cancel()
        network.shutdownNow()
        server?.stop()
        Status.now.value = Status()
        super.onDestroy()
    }

    /** Throws [SecurityException] without the permission; its caller says so to the user. */
    @SuppressLint("MissingPermission")
    private fun follow() {
        val locations = getSystemService(LocationManager::class.java)
        val provider = listOf(LocationManager.FUSED_PROVIDER, LocationManager.GPS_PROVIDER).first { it in locations.allProviders }
        val request =
            LocationRequest
                .Builder(EVERY)
                .setMinUpdateIntervalMillis(EVERY / 2)
                .setQuality(LocationRequest.QUALITY_BALANCED_POWER_ACCURACY)
                .build()
        locations.requestLocationUpdates(provider, request, mainExecutor, listener)
        // Last night's position would ask about, and buzz for, last night's venues.
        locations.getLastKnownLocation(provider)?.takeIf { uptime() - uptime(it) <= RECENT }?.let(::moved)
    }

    private fun moved(location: Location) {
        val fix =
            Fix(
                Position(location.latitude, location.longitude),
                location.time / 1000,
                uptime(location),
                // A provider that does not say how good a position is has no good one.
                if (location.hasAccuracy()) location.accuracy.toDouble() else Double.MAX_VALUE,
                if (location.hasSpeed()) location.speed.toDouble() else null,
            )
        act(tracker.onFix(fix, source.billed, now()))
        // The port may have been another app's when the service started.
        if (started && server == null) serve()
    }

    private fun changed(next: Config) {
        val last = config
        config = next
        if (next.google != last.google || next.key != last.key) {
            source = sourceOf(next)
            act(tracker.onSource(source.billed, now()))
        }
        act(tracker.onSettings(next.settings, source.billed, now()))
    }

    /** Google without a key is made-up venues still: the screen says which are shown. */
    private fun sourceOf(config: Config): VenueSource =
        if (config.google && config.key.isNotEmpty()) GooglePlaces(config.key, signature(this), google) else MadeUpVenues()

    private fun act(step: Tracker.Step) {
        // Before the question goes out, so that none is asked uncounted.
        step.budget?.let { store.budget = it }
        notices.alert(step.alerts)
        step.query?.let { query -> source.let { network.execute { ask(it, query) } } }
        publish()
    }

    /** On the network's thread; what comes of it is dealt with on the main one, if the service is still there. */
    private fun ask(source: VenueSource, query: Query) {
        val done: () -> Unit =
            try {
                val found = source.venues(query)
                ({ act(tracker.onAnswer(query, found)) })
            } catch (e: IOException) {
                ({ tracker.onFailure(query, e.message ?: e.javaClass.simpleName) })
            } catch (e: RuntimeException) {
                // A fault here must not end the service, which the system would restart to ask again.
                Log.e(TAG, "reading an answer", e)
                ({ tracker.onFailure(query, e.javaClass.simpleName) })
            }
        mainExecutor.execute {
            // Switched off meanwhile: nothing may buzz any more.
            if (ended) return@execute
            done()
            publish()
        }
    }

    private fun serve() {
        val next = ListServer(list = tracker::payload, onServed = ::served)
        try {
            next.start()
            server = next
            Status.now.update { it.copy(portError = null) }
        } catch (e: IOException) {
            Status.now.update { it.copy(portError = e.message ?: e.javaClass.simpleName) }
        }
    }

    /** A request for the list, with or without one to give; not whatever else another app may ask. */
    private fun served(status: Int) {
        if (ended || status !in setOf(200, 503)) return
        synchronized(store) { store.served = store.served.at(now()) }
        Status.now.update { it.copy(served = store.served) }
    }

    private fun publish() {
        val on = getSystemService(LocationManager::class.java).isLocationEnabled
        Status.now.update { it.copy(view = tracker.view(), locationOn = on) }
    }

    companion object {
        const val STOP = "stop"
        private const val TAG = "FoodieTime"

        /** Milliseconds between positions: at a walk, two on the way past a venue at the usual alert distance. */
        private const val EVERY = 60_000L

        /** Seconds a last known position is worth starting from. */
        private const val RECENT = 300L

        /** The tests put their own server here. */
        @VisibleForTesting internal var google = GooglePlaces.ADDRESS

        fun now(): Long = System.currentTimeMillis() / 1000

        private fun uptime(): Long = SystemClock.elapsedRealtime() / 1000

        private fun uptime(location: Location): Long = location.elapsedRealtimeNanos / 1_000_000_000

        fun allowed(context: Context): Boolean =
            context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

        /** From the open app only: Android lets no other start of it read the position. */
        fun start(context: Context) {
            context.startForegroundService(Intent(context, FollowService::class.java))
        }

        /** What a key restricted to this app is checked against (docs/phone.md). */
        fun signature(context: Context): GooglePlaces.App? {
            val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signer = info.signingInfo?.apkContentsSigners?.firstOrNull() ?: return null
            val digest = MessageDigest.getInstance("SHA-1").digest(signer.toByteArray())
            return GooglePlaces.App(context.packageName, digest.joinToString("") { "%02X".format(it) })
        }
    }
}
