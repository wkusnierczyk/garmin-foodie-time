package io.github.wkusnierczyk.foodietime

import android.content.Context
import androidx.core.content.edit
import foodietime.Budget
import foodietime.Kind
import foodietime.RankBy
import foodietime.Served
import foodietime.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What the user chose.
 *
 * @property google venues from Google rather than made-up ones
 * @property key Google's, or empty; never shown again once saved
 */
data class Config(val settings: Settings = Settings(), val google: Boolean = false, val key: String = "") {
    /** Not the generated one: this ends up in logs, and the key must not. */
    override fun toString(): String = "Config($settings, google=$google, key=${if (key.isEmpty()) "none" else "set"})"
}

/** The settings, the key and the month's count, in the app's private preferences; not backed up (the manifest). */
class Store private constructor(context: Context) {
    private val kept = context.getSharedPreferences("foodie-time", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val config: StateFlow<Config> = state.asStateFlow()

    private val wanted = MutableStateFlow(kept.getBoolean("following", false))

    /** Whether the user wants to be followed, which outlives the service that does it. */
    val following: StateFlow<Boolean> = wanted.asStateFlow()

    fun follow(on: Boolean) {
        // Switched on, the count of the watch's requests begins again.
        if (on && !wanted.value) served = Served()
        kept.edit { putBoolean("following", on) }
        wanted.value = on
    }

    /** Through restarts, which are among what it is to show (#7). */
    var served: Served
        get() {
            val first = kept.getLong("servedFirst", 0).takeIf { it > 0 } ?: return Served()
            return Served(kept.getInt("served", 0), first, kept.getLong("servedLast", first), kept.getLong("servedGap", 0))
        }
        set(value) =
            kept.edit {
                putInt("served", value.count)
                putLong("servedFirst", value.first ?: 0)
                putLong("servedLast", value.last ?: 0)
                putLong("servedGap", value.longestGap)
            }

    var budget: Budget
        get() = Budget(kept.getString("day", "").orEmpty(), kept.getInt("today", 0), kept.getInt("month", 0), kept.getLong("asked", 0))
        // Written out at once: a question counted and then forgotten in a crash would be asked for free.
        set(value) =
            kept.edit(commit = true) {
                putString("day", value.day)
                putInt("today", value.today)
                putInt("month", value.month)
                putLong("asked", value.last)
            }

    fun save(config: Config) {
        val settings = config.settings.valid()
        kept.edit {
            putStringSet("kinds", settings.kinds.map { it.name }.toSet())
            putInt("minRating", settings.minRating)
            putInt("minReviews", settings.minReviews)
            putInt("radius", settings.radius)
            putString("rankBy", settings.rankBy.name)
            putBoolean("alerts", settings.alerts)
            putInt("alertRating", settings.alertRating)
            putInt("alertDistance", settings.alertDistance)
            putBoolean("google", config.google)
            putString("key", config.key)
        }
        state.value = config.copy(settings = settings)
    }

    private fun read(): Config {
        val usual = Settings()
        val settings =
            Settings(
                kinds =
                    kept.getStringSet("kinds", null)?.let { names -> Kind.entries.filter { it.name in names }.toSet() }
                        ?: usual.kinds,
                minRating = kept.getInt("minRating", usual.minRating),
                minReviews = kept.getInt("minReviews", usual.minReviews),
                radius = kept.getInt("radius", usual.radius),
                rankBy = kept.getString("rankBy", null).let { name -> RankBy.entries.firstOrNull { it.name == name } } ?: usual.rankBy,
                alerts = kept.getBoolean("alerts", usual.alerts),
                alertRating = kept.getInt("alertRating", usual.alertRating),
                alertDistance = kept.getInt("alertDistance", usual.alertDistance),
            )
        return Config(settings.valid(), kept.getBoolean("google", false), kept.getString("key", "").orEmpty())
    }

    companion object {
        @Volatile private var one: Store? = null

        /** One for the process, so that the service sees what the screen saves. */
        fun of(context: Context): Store = one ?: synchronized(this) { one ?: Store(context.applicationContext).also { one = it } }
    }
}
