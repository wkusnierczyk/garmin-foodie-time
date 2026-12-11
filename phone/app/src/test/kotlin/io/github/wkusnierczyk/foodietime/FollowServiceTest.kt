package io.github.wkusnierczyk.foodietime

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import foodietime.Budget
import foodietime.GooglePlaces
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
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URI
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger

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
        Store.of(context).run {
            save(Config())
            budget = Budget()
            follow(false)
            follow(true)
        }
    }

    @After
    fun end() {
        service?.destroy()
        FollowService.google = GooglePlaces.ADDRESS
    }

    private fun start() {
        service = Robolectric.buildService(FollowService::class.java, Intent()).create().startCommand(0, 1)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun location(position: Position) =
        Location(LocationManager.FUSED_PROVIDER).apply {
            latitude = position.latitude
            longitude = position.longitude
            accuracy = 15f
            time = System.currentTimeMillis()
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        }

    /** The system hands over no two positions closer in time than the service asked for: advance the clock between. */
    private fun walk(position: Position) {
        shadowOf(locations).simulateLocation(location(position))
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
        assertEquals(Budget(), Store.of(context).budget)
    }

    /** A stand-in for Google that gives [answer] once [wait] is over, until [test] ends. */
    private fun withGoogle(answer: String, wait: CountDownLatch = CountDownLatch(0), test: (asked: AtomicInteger) -> Unit) {
        val asked = AtomicInteger()
        val google = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
        Thread {
            runCatching {
                while (true) {
                    google.accept().use {
                        val head = StringBuilder()
                        while (!head.endsWith("\r\n\r\n")) head.append(it.getInputStream().read().toChar())
                        repeat(Regex("(?i)content-length: (\\d+)").find(head)!!.groupValues[1].toInt()) { _ -> it.getInputStream().read() }
                        asked.incrementAndGet()
                        wait.await()
                        it.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: ${answer.length}\r\nConnection: close\r\n\r\n$answer".toByteArray())
                    }
                }
            }
        }.start()
        FollowService.google = "http://127.0.0.1:${google.localPort}/"
        google.use { test(asked) }
    }

    @Test
    fun `a question to Google is counted, and the count kept`() {
        val place =
            """{"id":"p","displayName":{"text":"Nirgends"},"location":{"latitude":47.001,"longitude":8.0},"primaryType":"cafe","rating":4.5,"userRatingCount":90}"""
        withGoogle("""{"places":[$place]}""") { asked ->
            Store.of(context).save(Config(google = true, key = "k"))
            start()
            walk(here)
            until("a list") { ask().first == 200 }
            assertTrue("Nirgends" in ask().second)
            assertEquals(1, asked.get())
            assertEquals(1, Store.of(context).budget.month)
            // As after the system ended the service: what was asked is not forgotten.
            service!!.destroy()
            start()
            walk(here)
            Thread.sleep(200)
            assertEquals(1, asked.get())
        }
    }

    @Test
    fun `an answer after it is switched off buzzes nothing`() {
        val place =
            """{"id":"p","displayName":{"text":"Nirgends"},"location":{"latitude":47.0001,"longitude":8.0},"primaryType":"cafe","rating":4.9,"userRatingCount":90}"""
        fun alerts() = notifications.allNotifications.count { it.channelId == "alerts" }
        for (stopped in listOf(false, true)) {
            val wait = CountDownLatch(1)
            Store.of(context).budget = Budget()
            withGoogle("""{"places":[$place]}""", wait) { asked ->
                Store.of(context).save(Config(google = true, key = "k$stopped"))
                start()
                ShadowSystemClock.advanceBy(Duration.ofMinutes(1))
                walk(here)
                until("the question") { asked.get() == 1 }
                if (stopped) service!!.destroy()
                wait.countDown()
                if (stopped) Thread.sleep(300) else until("the alert") { alerts() == 1 }
                shadowOf(Looper.getMainLooper()).idle()
                assertEquals(if (stopped) 0 else 1, alerts())
                if (!stopped) service!!.destroy()
                service = null
                context.getSystemService(NotificationManager::class.java).cancelAll()
            }
        }
    }

    @Test
    fun `a position of hours ago starts nothing`() {
        shadowOf(locations).simulateLocation(location(here))
        ShadowSystemClock.advanceBy(Duration.ofHours(10))
        start()
        assertNull(Status.now.value.view!!.fix)
        service!!.destroy()
        shadowOf(locations).simulateLocation(location(here))
        start()
        assertEquals(here, Status.now.value.view!!.fix?.position)
    }

    @Test
    fun `an approximate position stops it, and says so`() {
        shadowOf(context).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        start()
        assertTrue(shadowOf(service!!.get()).isStoppedBySelf)
        assertEquals(context.getString(R.string.stopped), notifications.allNotifications.single().extras.getString("android.title"))
    }

    @Test
    fun `every start puts it in the foreground again`() {
        start()
        service!!.get().stopForeground(Service.STOP_FOREGROUND_REMOVE)
        assertNull(shadowOf(service!!.get()).lastForegroundNotification.takeIf { !shadowOf(service!!.get()).isForegroundStopped })
        service!!.get().onStartCommand(Intent(), 0, 2)
        assertFalse(shadowOf(service!!.get()).isForegroundStopped)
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
