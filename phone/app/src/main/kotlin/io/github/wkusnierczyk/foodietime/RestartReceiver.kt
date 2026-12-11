package io.github.wkusnierczyk.foodietime

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * The phone was restarted or the app updated, and the service is gone. Starting it from here would
 * take the permission to read the position in the background, so this only says so.
 */
class RestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in EVENTS) return
        if (Store.of(context).following.value) Notices(context).stopped()
    }

    private companion object {
        val EVENTS = setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED)
    }
}
