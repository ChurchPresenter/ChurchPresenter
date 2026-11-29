package org.churchpresenter.songs

import org.churchpresenter.core.models.songs.MAX_SONG_TRANSLATIONS
import org.churchpresenter.settings.languageDisplayOrder

/** Carries out [command]: what pushes to the output is held back while another song is browsed, as the keys are. */
internal fun SongsTabController.run(command: SongCommand) {
    when (command) {
        is SongCommand.Section -> when {
            browsingAwayFromLive -> browsePausedHint = true
            command.forward -> nextSectionKey()
            else -> previousSectionKey()
        }
        SongCommand.TitleSlide -> when {
            browsingAwayFromLive -> browsePausedHint = true
            live.titleSlideSelected || backToTitleSlide() -> sendToPresenter(goLive = true, source = "macro")
        }
        is SongCommand.Search -> viewModel.updateSearchQuery(command.query)
        is SongCommand.Songbook -> viewModel.updateSelectedSongbook(command.songbook)
        is SongCommand.CycleLanguage -> {
            val available = (selectedSong?.let { 1 + it.extraTranslations().size } ?: 1)
                .coerceAtMost(MAX_SONG_TRANSLATIONS)
            onSettingsChange { s ->
                val order = rotatedLanguages(s.songSettings.languageDisplayOrder(), available, command.forward)
                s.copy(songSettings = s.songSettings.copy(languageOrder = order))
            }
        }
    }
}

/**
 * [order] with the languages below [available] -- the ones the song has -- turned a place among
 * themselves, the others keeping their places.
 */
internal fun rotatedLanguages(order: List<Int>, available: Int, forward: Boolean): List<Int> {
    val shown = order.filter { it < available }
    if (shown.size < 2) return order
    val turned = if (forward) shown.drop(1) + shown.first() else listOf(shown.last()) + shown.dropLast(1)
    val next = turned.iterator()
    return order.map { if (it < available) next.next() else it }
}
