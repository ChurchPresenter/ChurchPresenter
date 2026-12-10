package org.churchpresenter.songs

import org.churchpresenter.core.models.songs.MAX_SONG_TRANSLATIONS
import org.churchpresenter.settings.languageDisplayOrder

/**
 * Carries out [command]: what pushes to the output is held back while another song is browsed, as the keys are.
 * [onAdvancePastEnd] is told, with the direction, when an Advance finds the song at its end.
 */
internal fun SongsTabController.run(command: SongCommand, onAdvancePastEnd: (forward: Boolean) -> Unit = {}) {
    when (command) {
        is SongCommand.Advance -> when {
            browsingAwayFromLive -> browsePausedHint = true
            advanceSection(command.forward) -> sendToPresenter(goLive = isPresenting)
            else -> onAdvancePastEnd(command.forward)
        }
        is SongCommand.Section -> when {
            browsingAwayFromLive -> browsePausedHint = true
            command.forward -> nextSectionKey()
            else -> previousSectionKey()
        }
        SongCommand.TitleSlide -> when {
            browsingAwayFromLive -> browsePausedHint = true
            live.titleSlideSelected || backToTitleSlide() -> sendToPresenter(goLive = true, source = "macro")
        }
        is SongCommand.GoTo -> if (browsingAwayFromLive) browsePausedHint = true else goTo(command.label)
        is SongCommand.Line -> if (browsingAwayFromLive) browsePausedHint = true else stepLine(command.forward)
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

/** Steps a section on or back, as the section keys do; false when the song is at that end. */
private fun SongsTabController.advanceSection(forward: Boolean): Boolean =
    if (forward) {
        leaveTitleSlide() || viewModel.navigateNextSection()
    } else {
        !live.titleSlideSelected && (viewModel.navigatePreviousSection() || backToTitleSlide())
    }

private fun SongsTabController.goTo(label: String) {
    val index = sectionLabelled(label) ?: return
    live.titleSlideSelected = false
    viewModel.selectSection(index)
    sendToPresenter(goLive = isPresenting)
}

private fun SongsTabController.stepLine(forward: Boolean) {
    when {
        !forward -> viewModel.navigatePreviousLine()
        !leaveTitleSlide() -> viewModel.navigateNextLine()
    }
    sendToPresenter(goLive = isPresenting)
}

/** The selected song's section named [label]: an exact name first, else the first starting with it. */
internal fun SongsTabController.sectionLabelled(label: String): Int? {
    val wanted = label.trim()
    if (wanted.isEmpty()) return null
    val names = viewModel.getLyricSections().map { sectionName(it.header ?: it.labelName) }
    return names.indexOfFirst { it.equals(wanted, ignoreCase = true) }.takeIf { it >= 0 }
        ?: names.indexOfFirst { it.startsWith(wanted, ignoreCase = true) }.takeIf { it >= 0 }
}

/** A section header as it is named: `[Verse 2]` or `Chorus:` reads `Verse 2` and `Chorus`. */
internal fun sectionName(header: String): String =
    header.trim().removePrefix("[").removeSuffix(":").removeSuffix("]").trim()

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
