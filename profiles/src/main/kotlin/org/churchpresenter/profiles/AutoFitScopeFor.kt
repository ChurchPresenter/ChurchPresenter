package org.churchpresenter.profiles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.churchpresenter.settings.SongSettings

/** The choice of fitting every slide on its own, or all of a song's alike. */
internal fun autoFitScopeFor(
    song: SongSettings,
    lowerThird: Boolean,
    updateSong: ((SongSettings) -> SongSettings) -> Unit,
): @Composable () -> Unit = {
    AutoFitScopeControl(
        eachSlide = song.autoFitEachSlide(lowerThird),
        onEachSlideChange = { v -> updateSong { it.withAutoFitEachSlide(lowerThird, v) } },
    )
}
