package io.github.wkusnierczyk.foodietime

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import foodietime.Kind
import foodietime.Match
import foodietime.compassPoint
import foodietime.distanceText

/** The app's notifications. Garmin Connect forwards the alerts to the watch (design/DESIGN.md section 8). */
class Notices(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    init {
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(FOLLOW, context.getString(R.string.channel_follow), NotificationManager.IMPORTANCE_LOW),
                NotificationChannel(ALERTS, context.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_HIGH),
            ),
        )
    }

    /** The one Android asks for while the app follows the position. It never changes, so it never buzzes. */
    fun following(): Notification {
        val stop =
            PendingIntent.getService(
                context,
                0,
                Intent(context, FollowService::class.java).setAction(FollowService.STOP),
                PendingIntent.FLAG_IMMUTABLE,
            )
        return notice(FOLLOW, context.getString(R.string.following))
            .setOngoing(true)
            .setLocalOnly(true)
            .addAction(Notification.Action.Builder(null as Icon?, context.getString(R.string.stop), stop).build())
            .build()
    }

    /** One buzz for all of [matches], about the first. */
    fun alert(matches: List<Match>) {
        val match = matches.firstOrNull() ?: return
        val title = context.getString(R.string.alert_title, ratingText(match.venue.rating), match.venue.name)
        val place = context.getString(R.string.alert_text, context.getString(name(match.kind)), distanceText(match.distance), compassPoint(match.bearing))
        val more = matches.size - 1
        val text = if (more > 0) "$place ${context.resources.getQuantityString(R.plurals.alert_more, more, more)}" else place
        // A tag for each venue, so that one alert does not replace another unread; gone before it is of no use.
        manager.notify(match.venue.id, ALERT, notice(ALERTS, title).setContentText(text).setAutoCancel(true).setTimeoutAfter(HALF_AN_HOUR).build())
    }

    /** The system ended the service, or the phone or the app was restarted: only the open app may start it. */
    fun stopped() {
        manager.notify(
            STOPPED,
            notice(FOLLOW, context.getString(R.string.stopped)).setContentText(context.getString(R.string.stopped_tap)).setAutoCancel(true).build(),
        )
    }

    fun clearStopped() = manager.cancel(STOPPED)

    private fun notice(channel: String, title: String): Notification.Builder =
        Notification
            .Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notice)
            .setContentTitle(title)
            .setContentIntent(
                PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE),
            )

    companion object {
        const val FOLLOWING = 1
        private const val STOPPED = 2
        private const val ALERT = 3
        private const val FOLLOW = "follow"
        private const val ALERTS = "alerts"
        private const val HALF_AN_HOUR = 30 * 60 * 1000L

        fun name(kind: Kind): Int =
            when (kind) {
                Kind.RESTAURANT -> R.string.restaurant
                Kind.CAFE -> R.string.cafe
                Kind.BAR -> R.string.bar
                Kind.BAKERY -> R.string.bakery
            }

        fun ratingText(rating: Int): String = "${rating / 10}.${rating % 10}"
    }
}
