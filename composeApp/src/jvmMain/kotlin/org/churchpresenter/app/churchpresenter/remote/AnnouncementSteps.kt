package org.churchpresenter.app.churchpresenter.remote

import org.churchpresenter.settings.AnnouncementsSettings
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.showcontrol.Action

/**
 * [this] with what an announcement style [action] sets: a color, where it sits, how it moves or its
 * font. Anything else leaves it as it is.
 */
internal fun AnnouncementsSettings.styledBy(action: Action): AnnouncementsSettings = when (action) {
    is Action.AnnouncementTextColor -> copy(textColor = action.color)
    is Action.AnnouncementBackground -> copy(backgroundColor = action.color)
    is Action.AnnouncementPosition -> copy(position = action.position)
    is Action.AnnouncementAlignment -> copy(horizontalAlignment = action.alignment)
    is Action.AnnouncementAnimation -> copy(animationType = action.animation)
    is Action.AnnouncementLoops -> copy(loopCount = action.loops.coerceAtLeast(0))
    is Action.AnnouncementShowFor -> copy(showForSeconds = action.seconds.coerceAtLeast(0))
    is Action.AnnouncementSpeed ->
        copy(animationDuration = (action.seconds * MILLIS_PER_SECOND).toInt().coerceAtLeast(MIN_PASS_MS))
    is Action.AnnouncementFont -> copy(
        fontType = action.font?.takeIf { it.isNotBlank() } ?: fontType,
        fontSize = action.size?.takeIf { it > 0 } ?: fontSize,
        bold = action.bold ?: bold,
        italic = action.italic ?: italic,
        underline = action.underline ?: underline,
        shadow = action.shadow ?: shadow,
    )
    else -> this
}

/** What the announcement timer goes back to on Reset: its whole duration, or 0 counting up; null for a clock. */
internal fun AnnouncementsSettings.timerResetSeconds(): Int? = when (timerMode) {
    Constants.TIMER_MODE_COUNT_UP -> 0
    Constants.TIMER_MODE_CLOCK -> null
    else -> timerHours * SECONDS_PER_HOUR + timerMinutes * SECONDS_PER_MINUTE + timerSeconds
}

private const val MILLIS_PER_SECOND = 1000
private const val MIN_PASS_MS = 500
private const val SECONDS_PER_HOUR = 3600
private const val SECONDS_PER_MINUTE = 60
