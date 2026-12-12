package org.churchpresenter.core.models.schedule

import kotlinx.serialization.Serializable

/** The default fade, in milliseconds, when a soundtrack starts, pauses or stops. */
const val SOUNDTRACK_DEFAULT_FADE_MS = 2000

/** The default soundtrack volume, 0 to 1. */
const val SOUNDTRACK_DEFAULT_VOLUME = 0.8f

/**
 * The audio a picture slideshow plays (#1175): one track or several in turn, and how they play.
 *
 * Kept on a picture row ([ScheduleItem.PictureItem.soundtrack]), so a saved preset, a schedule
 * file and a calendar run of show all carry it, and remembered per folder by the Pictures tab.
 *
 * @param tracks the audio files, absolute paths in memory, played in this order.
 * @param volume 0 to 1.
 * @param muted keeps playing silently, so it stays in time with the pictures.
 * @param fadeMs how long Play fades in, and Pause, Stop and another item going live fade out.
 * @param fitToAudio spreads the visible pictures across the whole audio instead of a fixed interval;
 *   pictures and audio then loop together.
 * @param loopAudio starts the list again after its last track. Only read with a fixed interval.
 */
@Serializable
data class PictureSoundtrack(
    val tracks: List<String> = emptyList(),
    val volume: Float = SOUNDTRACK_DEFAULT_VOLUME,
    val muted: Boolean = false,
    val fadeMs: Int = SOUNDTRACK_DEFAULT_FADE_MS,
    val fitToAudio: Boolean = false,
    val loopAudio: Boolean = true,
) {
    /** This soundtrack with every track path passed through [f]: the calendar store's relative paths. */
    fun mapTracks(f: (String) -> String): PictureSoundtrack = copy(tracks = tracks.map(f))
}
