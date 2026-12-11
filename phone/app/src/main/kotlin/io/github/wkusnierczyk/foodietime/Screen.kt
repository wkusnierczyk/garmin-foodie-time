package io.github.wkusnierczyk.foodietime

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import foodietime.Budget
import foodietime.Kind
import foodietime.ListServer
import foodietime.Match
import foodietime.Payload
import foodietime.RankBy
import foodietime.Settings
import foodietime.compassPoint
import foodietime.distanceText
import kotlin.math.roundToInt

/**
 * Everything the screen shows.
 *
 * @property following the user's wish; the service's doings are [status]
 * @property now epoch seconds, for the ages
 */
data class State(val config: Config, val status: Status, val following: Boolean, val refused: Boolean, val now: Long)

private val GOLD = Color(0xFFF5C542)
private val DARK_GOLD = Color(0xFF7A5900)

@Composable
fun FoodieTheme(content: @Composable () -> Unit) {
    val colours =
        if (isSystemInDarkTheme()) {
            darkColorScheme(primary = GOLD, onPrimary = Color.Black, secondaryContainer = Color(0xFF4A3A10), onSecondaryContainer = GOLD)
        } else {
            lightColorScheme(primary = DARK_GOLD, secondaryContainer = Color(0xFFFFE9A8), onSecondaryContainer = Color(0xFF3A2A00))
        }
    MaterialTheme(colours, content = content)
}

@Composable
fun Screen(state: State, onFollow: (Boolean) -> Unit, onConfig: (Config) -> Unit, onPermissions: () -> Unit) {
    Scaffold { edges ->
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(edges).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.app_name), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
            Following(state, onFollow, onPermissions)
            if (state.following) Nearby(state)
            fun change(settings: Settings) = onConfig(state.config.copy(settings = settings))
            WhatCounts(state.config.settings, ::change)
            AlertSettings(state.config.settings, ::change)
            Source(state.config, onConfig)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun Toggle(title: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = change),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Switch(on, null)
    }
}

@Composable
private fun Trouble(text: String) = Text(text, color = MaterialTheme.colorScheme.error)

@Composable
private fun Following(state: State, onFollow: (Boolean) -> Unit, onPermissions: () -> Unit) {
    val view = state.status.view
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Toggle(stringResource(R.string.follow), state.following, onFollow)
            if (state.refused) {
                Trouble(stringResource(R.string.needs_location))
                TextButton(onPermissions) { Text(stringResource(R.string.open_settings)) }
            }
            if (!state.following) {
                Text(stringResource(R.string.follow_off))
                return@Column
            }
            if (!state.status.locationOn) Trouble(stringResource(R.string.location_off))
            val fix = view?.fix
            Text(
                if (fix == null) {
                    stringResource(R.string.follow_waiting)
                } else {
                    stringResource(R.string.follow_position, ago(fix.time, state.now), fix.accuracy.roundToInt())
                },
            )
            state.status.portError?.let { Trouble(stringResource(R.string.port_taken, ListServer.PORT, it)) }
            val served = state.status.served
            val last = served.last
            Text(
                if (last == null) {
                    stringResource(R.string.watch_never)
                } else {
                    stringResource(R.string.watch_asked, ago(last, state.now), served.count, (served.longestGap / 60).toInt())
                },
            )
            view?.failure?.let { Trouble(it) }
            if (view != null && state.config.google) {
                Text(stringResource(R.string.google_used, view.budget.limit - view.budget.left(state.now), view.budget.limit))
            }
        }
    }
}

@Composable
private fun ago(time: Long, now: Long): String {
    val minutes = ((now - time) / 60).toInt()
    return when {
        minutes < 1 -> stringResource(R.string.now)
        minutes < 60 -> stringResource(R.string.minutes_ago, minutes)
        else -> stringResource(R.string.hours_ago, minutes / 60)
    }
}

@Composable
private fun Nearby(state: State) {
    val matches = state.status.view?.matches
    Section(stringResource(R.string.nearby)) {
        when {
            matches == null -> Text(stringResource(R.string.nearby_waiting))
            matches.isEmpty() -> Text(stringResource(R.string.nearby_none, distanceText(state.config.settings.radius)))
            else -> {
                // What the watch gets, so that the two can be compared.
                matches.take(Payload.MOST).forEach { Venue(it) }
                val more = matches.size - Payload.MOST
                if (more > 0) Text(pluralStringResource(R.plurals.nearby_more, more, more))
            }
        }
        // Google asks for its name beside what it gives.
        val real = state.config.google && state.config.key.isNotEmpty()
        Text(stringResource(if (real) R.string.source_google else R.string.source_made_up), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Venue(match: Match) {
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text("★ ${Notices.ratingText(match.venue.rating)}  ${match.venue.name}", fontWeight = FontWeight.Medium)
        Text(
            pluralStringResource(
                R.plurals.venue_detail,
                match.venue.reviews,
                stringResource(Notices.name(match.kind)),
                distanceText(match.distance),
                compassPoint(match.bearing),
                match.venue.reviews,
            ),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/**
 * A slider over [values], with [label] saying the one under the thumb. Only where the thumb is let go
 * is saved: each change may ask the provider, and is sent to the watch.
 */
@Composable
private fun Steps(value: Int, values: IntProgression, label: @Composable (Int) -> String, save: (Int) -> Unit) {
    var held by remember(value) { mutableIntStateOf(value) }
    val text = label(held)
    Text(text)
    Slider(
        value = held.toFloat(),
        onValueChange = { held = values.minBy { v -> kotlin.math.abs(v - it) } },
        onValueChangeFinished = { save(held) },
        valueRange = values.first.toFloat()..values.last.toFloat(),
        steps = values.count() - 2,
        modifier = Modifier.semantics { contentDescription = text },
    )
}

@Composable
private fun WhatCounts(settings: Settings, change: (Settings) -> Unit) {
    Section(stringResource(R.string.which)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Kind.entries.forEach { kind ->
                val on = kind in settings.kinds
                FilterChip(
                    on,
                    { change(settings.copy(kinds = if (on) settings.kinds - kind else settings.kinds + kind)) },
                    { Text(stringResource(Notices.name(kind))) },
                )
            }
        }
        Steps(settings.minRating, Settings.MIN_RATINGS, { stringResource(R.string.min_rating, Notices.ratingText(it)) }) {
            change(settings.copy(minRating = it))
        }
        Text(stringResource(R.string.min_reviews))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Settings.MIN_REVIEWS.forEach { least ->
                FilterChip(
                    least == settings.minReviews,
                    { change(settings.copy(minReviews = least)) },
                    { Text(if (least == 0) stringResource(R.string.any) else "$least") },
                )
            }
        }
        Steps(settings.radius, Settings.RADII, { stringResource(R.string.radius, distanceText(it)) }) { change(settings.copy(radius = it)) }
        Text(stringResource(R.string.rank_by))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RankBy.entries.forEach { order ->
                val name =
                    when (order) {
                        RankBy.BALANCED -> R.string.balanced
                        RankBy.BEST_RATED -> R.string.best_rated
                        RankBy.NEAREST -> R.string.nearest
                    }
                FilterChip(order == settings.rankBy, { change(settings.copy(rankBy = order)) }, { Text(stringResource(name)) })
            }
        }
    }
}

@Composable
private fun AlertSettings(settings: Settings, change: (Settings) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Toggle(stringResource(R.string.alerts), settings.alerts) { change(settings.copy(alerts = it)) }
            if (!settings.alerts) return@Column
            Text(stringResource(R.string.alerts_note), style = MaterialTheme.typography.bodySmall)
            Steps(settings.alertRating, Settings.ALERT_RATINGS, { stringResource(R.string.alert_rating, Notices.ratingText(it)) }) {
                change(settings.copy(alertRating = it))
            }
            Steps(settings.alertDistance, Settings.ALERT_DISTANCES, { stringResource(R.string.alert_distance, it) }) {
                change(settings.copy(alertDistance = it))
            }
        }
    }
}

@Composable
private fun Source(config: Config, onConfig: (Config) -> Unit) {
    Section(stringResource(R.string.source)) {
        listOf(false to R.string.use_made_up, true to R.string.use_google).forEach { (google, name) ->
            Row(
                Modifier.fillMaxWidth().selectable(config.google == google, role = Role.RadioButton) { onConfig(config.copy(google = google)) }.padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(config.google == google, null)
                Text(stringResource(name))
            }
        }
        if (!config.google) return@Section
        // Not rememberSaveable: the key would go into the saved state, outside the app's own files.
        var typed by remember(config.key) { mutableStateOf("") }
        if (config.key.isNotEmpty()) Text(stringResource(R.string.key_saved))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                typed,
                { typed = it.trim() },
                Modifier.weight(1f),
                label = { Text(stringResource(R.string.key)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            )
            TextButton({ onConfig(config.copy(key = typed)) }, enabled = typed.isNotEmpty()) { Text(stringResource(R.string.save)) }
        }
        Text(stringResource(R.string.key_note, Budget.DEFAULT_LIMIT), style = MaterialTheme.typography.bodySmall)
    }
}
