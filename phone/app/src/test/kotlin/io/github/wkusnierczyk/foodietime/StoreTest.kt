package io.github.wkusnierczyk.foodietime

import android.app.Application
import foodietime.Budget
import foodietime.Kind
import foodietime.RankBy
import foodietime.Served
import foodietime.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class StoreTest {
    private val context: Application = RuntimeEnvironment.getApplication()

    /** A new one each time, as in a new process. */
    private fun store() =
        Store::class.java
            .getDeclaredConstructor(android.content.Context::class.java)
            .apply { isAccessible = true }
            .newInstance(context)

    @Test
    fun `a first start has the usual settings`() {
        assertEquals(Config(), store().config.value)
        assertFalse(store().following.value)
    }

    @Test
    fun `everything comes back after a restart`() {
        val config = Config(Settings(setOf(Kind.BAR), 40, 100, 250, RankBy.NEAREST, false, 45, 100), google = true, key = "k")
        store().run {
            save(config)
            follow(true)
            budget = Budget("2026-12-11", 3, 7, 99)
            served = Served(4, 10, 40, 20)
        }
        assertEquals(config, store().config.value)
        assertTrue(store().following.value)
        assertEquals(Budget("2026-12-11", 3, 7, 99), store().budget)
        assertEquals(Served(4, 10, 40, 20), store().served)
    }

    @Test
    fun `switching on starts the count of requests again, and a restart does not`() {
        val store = store()
        store.follow(true)
        store.served = Served().at(5)
        store.follow(true)
        assertEquals(1, store.served.count)
        store.follow(false)
        store.follow(true)
        assertEquals(Served(), store.served)
    }

    @Test
    fun `no kind chosen stays none`() {
        store().save(Config(Settings(kinds = emptySet())))
        assertEquals(emptySet<Kind>(), store().config.value.settings.kinds)
    }

    @Test
    fun `the key is not in the text of a config`() {
        assertFalse("secret" in Config(key = "secret").toString())
    }
}
