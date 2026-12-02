package org.churchpresenter.showcontrol

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/**
 * A time of day as an operator types it -- `6:00`, `06:00`, `18:30:15`, `6:00 pm`, `6pm` -- or null
 * for one that is not. The hour may be one digit; a 12-hour time names am or pm.
 */
fun parseTimeOfDay(text: String): LocalTime? {
    val typed = text.trim().uppercase(Locale.ROOT).replace(Regex("\\s+"), " ")
        .replace(Regex("(\\d)(AM|PM)$"), "$1 $2")
    if (typed.isEmpty()) return null
    return TIME_FORMATS.firstNotNullOfOrNull { format ->
        try {
            LocalTime.parse(typed, format)
        } catch (_: DateTimeParseException) {
            null
        }
    }
}

private val TIME_FORMATS = listOf("H:mm", "H:mm:ss", "h:mm a", "h:mm:ss a", "h a")
    .map { DateTimeFormatter.ofPattern(it, Locale.US) }
