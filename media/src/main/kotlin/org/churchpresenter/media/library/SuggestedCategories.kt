package org.churchpresenter.media.library

import org.churchpresenter.settings.utils.Constants
import java.io.File

internal class SuggestedCategories(val music: String, val backgrounds: String)

internal fun suggestCategory(
    path: String,
    seconds: Int?,
    hasSound: Boolean?,
    categories: List<String>,
    names: SuggestedCategories,
): String? {
    if (isNetworkAddress(path)) return null
    val file = File(path)
    val places = listOfNotNull(file.nameWithoutExtension, file.parentFile?.name)
    val named = categories.firstOrNull { category -> places.any { it.contains(category, true) } }
    val silentLoop = hasSound == false && seconds != null && seconds <= BACKGROUND_MAX_SECONDS
    return named ?: when {
        mediaTypeOf(path) == Constants.MEDIA_TYPE_AUDIO -> names.music.takeIf { it in categories }
        silentLoop -> names.backgrounds.takeIf { it in categories }
        else -> null
    }
}

internal fun clockText(seconds: Int): String {
    val minutes = seconds / SECONDS_PER_MINUTE
    val rest = (seconds % SECONDS_PER_MINUTE).toString().padStart(2, '0')
    val hours = minutes / SECONDS_PER_MINUTE
    return if (hours > 0) {
        "$hours:${(minutes % SECONDS_PER_MINUTE).toString().padStart(2, '0')}:$rest"
    } else {
        "$minutes:$rest"
    }
}

private const val BACKGROUND_MAX_SECONDS = 60
private const val SECONDS_PER_MINUTE = 60
