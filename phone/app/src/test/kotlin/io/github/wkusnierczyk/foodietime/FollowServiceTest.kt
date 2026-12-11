package io.github.wkusnierczyk.foodietime

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import foodietime.Position
import foodietime.RankBy
import foodietime.Settings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.shadows.ShadowSystemClock
import java.net.HttpURLConnection
import java.net.URI
import java.time.Duration

/** The whole way, from a position to the answer the watch gets, over a real socket. */
@RunWith(RobolectricTestRunner::class)
class FollowServiceTest {
    private val context: Application = RuntimeEnvironment.getApplication()
    private val notifications = shadowOf(context.getSystemService(NotificationManager::class.java))
    private val locations = context.getSystemService(LocationManager::class.java)
    private var service: ServiceController<FollowService>? = null
    private val here = Position(47.0, 8.0)

    @Before
    fun set() {
        shadowOf(context).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        shadowOf(locations).setProviderEnabled(LocationManager.FUSED_PROVIDER, true)
        Store.of(context).save(Config())
        Store.of(context).follow(true)
    }

    @After
    fun end() {
        service?.destroy()
    }

    private fun start() {
        service = Robolectric.buildService(FollowService::class.java, Intent()).create().startCommand(0, 1)
        shadowOf(Looper.getMainLooper()).idle()
    }

    /** The system hands over no two positions closer in time than the service asked for: advance the clock between. */
    private fun walk(position: Position) {
        shadowOf(locations).simulateLocation(
            Location(LocationManager.FUSED_PROVIDER).apply {
                latitude = position.latitude
                longitude = position.longitude
                accuracy = 15f
                time = System.currentTimeMillis()
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            },
        )
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun ask(): Pair<Int, String> {
        val connection = URI("http://127.0.0.1:17590/list").toURL().openConnection() as HttpURLConnection
        val code = connection.responseCode
        return code to (if (code == 200) connection.inputStream else connection.errorStream).use { it.readBytes().decodeToString() }
    }

    private fun until(what: String, done: () -> Boolean) {
        val end = System.nanoTime() + 5_000_000_000
        while (!done()) {
            assertTrue("in 5 s: $what", System.nanoTime() < end)
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    @Test
    fun `a position becomes the watch's list`() {
        start()
        assertEquals(503, ask().first)
        walk(here)
        until("a list") { ask().first == 200 }
        val list = ask().second
        assertTrue(list, "\"l\":[[1,\"Ramen Kaze\",47,902,99,210]" in list)
        until("the requests counted") { Status.now.value.served.count >= 3 }
    }

    @Test
    fun `a setting changed on the screen changes the list`() {
        start()
        walk(here)
        until("a list") { ask().first == 200 }
        Store.of(context).save(Config(Settings(rankBy = RankBy.NEAREST)))
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(ask().second, "\"l\":[[3,\"Bar Nebel\"" in ask().second)
    }

    @Test
    fun `passing a top place buzzes once`() {
        start()
        walk(here)
        until("a list") { ask().first == 200 }
        fun alerts() = notifications.allNotifications.filter { it.channelId == "alerts" }
        assertEquals(0, alerts().size)
        // Ramen Kaze is 50 m west and 85 m south of where the venues are laid out.
        ShadowSystemClock.advanceBy(Duration.ofMinutes(1))
        walk(here.offset(-50.0, -57.0))
        assertEquals(1, alerts().size)
        assertEquals("★ 4.7 Ramen Kaze", alerts().single().extras.getString("android.title"))
        assertEquals("Restaurant, 30 m S", alerts().single().extras.getString("android.text"))
        ShadowSystemClock.advanceBy(Duration.ofMinutes(1))
        context.getSystemService(NotificationManager::class.java).cancelAll()
        walk(here.offset(-50.0, -70.0))
        assertEquals(0, alerts().size)
    }

    @Test
    fun `Stop in the notification stops it and is remembered`() {
        start()
        service!!.get().onStartCommand(Intent(FollowService.STOP), 0, 2)
        assertFalse(Store.of(context).following.value)
        assertTrue(shadowOf(service!!.get()).isStoppedBySelf)
        service!!.destroy()
        service = null
        assertNull(Status.now.value.view)
        assertTrue(runCatching { ask() }.isFailure)
    }

    @Test
    fun `Google without a key asks nothing of Google`() {
        Store.of(context).save(Config(google = true))
        start()
        walk(here)
        until("a list") { ask().first == 200 }
        assertEquals(0, Store.of(context).budget.used)
    }

    @Test
    fun `after a restart it says that it has stopped, if it was on`() {
        RestartReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(1, notifications.size())
        notifications.allNotifications.clear()
        context.getSystemService(NotificationManager::class.java).cancelAll()
        Store.of(context).follow(false)
        RestartReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(0, notifications.size())
    }
}
