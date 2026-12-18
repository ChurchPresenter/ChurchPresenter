package org.churchpresenter.settings

import kotlinx.serialization.Serializable

/**
 * Where a panel popped out of the main window sits, in dp of the screen -- the schedule's or the live
 * preview's own window. A negative [x] has never been placed, and the system picks.
 */
@Serializable
data class FloatingWindowBounds(
    val x: Int = -1,
    val y: Int = -1,
    val width: Int = 380,
    val height: Int = 720,
)
