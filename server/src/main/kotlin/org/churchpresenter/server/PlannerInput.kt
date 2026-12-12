package org.churchpresenter.server

import org.churchpresenter.calendar.sync.Sanitize
import java.time.LocalDate
import java.time.format.DateTimeParseException

/*
 * What a planner typed, checked and cleaned before an edit uses it: a date, a time, a name, a colour.
 * Each throws [PlannerEditFailure.Invalid] for something that cannot be used, as a phone's are dropped.
 */

private const val MAX_NAME_CHARS = 120
private const val DEFAULT_SECTION_COLOR = "#5B9DF5"

internal fun requireDate(text: String): LocalDate = try {
    LocalDate.parse(text)
} catch (_: DateTimeParseException) {
    throw PlannerEditFailure.Invalid()
}

/** `HH:mm` as the file stores it. */
internal fun requireTime(text: String): String {
    val time = Sanitize.storedTime(text) ?: throw PlannerEditFailure.Invalid()
    return "%02d:%02d".format(time.hour, time.minute)
}

internal fun cleanName(text: String): String = Sanitize.cleanText(text, MAX_NAME_CHARS)

/** A section colour as `#RRGGBB`, or the first swatch for anything else. */
internal fun sectionColor(text: String): String = Sanitize.hexColor(text, DEFAULT_SECTION_COLOR)
