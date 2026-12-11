package io.github.wkusnierczyk.foodietime

import foodietime.Served
import foodietime.Tracker
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * What the service is doing, for the screen.
 *
 * @property view null while the service is not running
 * @property portError why the watch cannot be answered, or null
 */
data class Status(
    val view: Tracker.View? = null,
    val served: Served = Served(),
    val portError: String? = null,
    val locationOn: Boolean = true,
) {
    companion object {
        /** One for the process: the service writes it and the screen reads it. */
        val now = MutableStateFlow(Status())
    }
}
