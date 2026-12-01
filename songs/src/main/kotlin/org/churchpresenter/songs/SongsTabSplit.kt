package org.churchpresenter.songs

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import kotlin.math.roundToInt
import org.churchpresenter.sharedui.composables.DragHandle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.mutableFloatStateOf
import org.churchpresenter.core.models.songs.LyricSection
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.sharedui.composables.BibleListRowShape
import org.churchpresenter.sharedui.composables.LiveColumnHeader
import org.churchpresenter.sharedui.composables.bibleLiveTint
import org.churchpresenter.sharedui.composables.bibleRowColors
import org.churchpresenter.sharedui.composables.liveColumnCard
import org.churchpresenter.sharedui.composables.rememberRowHover
import org.churchpresenter.sharedui.composables.rowPad
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.utils.sectionLabelOf
import org.churchpresenter.songchords.SecondVoice
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.live_preview_title
import org.churchpresenter.strings.generated.resources.simple_editor_untitled_section
import org.jetbrains.compose.resources.stringResource

/*
 * Split browse in the Songs tab: while a song is on screen, its sections stay in a column of their
 * own, in the theme's live colour, whatever song is selected for browsing beside it. A click there
 * puts that section of the live song on screen without moving the browsing selection.
 */

/**
 * The song last put on screen, when split browse has something to show -- kept after the display is
 * cleared or hidden, so a double-click can bring it back.
 */
internal val SongsTabController.liveSong: SongItem?
    get() {
        val id = live.songId ?: return null
        return live.song?.takeIf { it.songId == id }
            ?: viewModel.allSongItemsState.value.firstOrNull { it.songId == id }
    }

/**
 * The operator has taken the song off screen -- Clear Display, or Toggle Displays off. A single
 * click in the live column then only marks a section; a double-click or Go Live puts it back.
 */
internal val SongsTabController.displayOff: Boolean
    get() = !isPresenting || !outputVisible

/**
 * Split browse: the browsing panes only preview, as the Bible's do -- a click or an arrow key moves
 * the selection there, and only a double-click, Go Live or the live column puts anything on screen.
 */
internal val SongsTabController.browsePreviewOnly: Boolean
    get() = appSettings.songSplitBrowse

/**
 * What a click or step in the browsing panes sends: the selection while it follows the screen,
 * nothing in split browse.
 */
internal fun SongsTabController.followSelection() {
    if (!browsePreviewOnly) sendToPresenter(goLive = isPresenting)
}

/** Whether the live column is drawn: split browse is on and a song has been on screen. */
internal val SongsTabController.showsLiveColumn: Boolean
    get() = appSettings.songSplitBrowse && liveSong != null

/** Puts section [index] of the live song on screen, leaving the browsing selection where it is. */
internal fun SongsTabController.showLiveSection(index: Int) {
    val song = liveSong ?: return
    val sections = viewModel.getLyricSections(song)
    val section = sections.getOrNull(index) ?: return
    val tuning = appSettings.tuningFor(song.songId)
    onAllSectionsChanged(sections)
    onSectionIndexChanged(index)
    onLineIndexChanged(0)
    onSongItemSelected(section.copy(bpm = tuning.bpm, capo = tuning.capo))
    onInstanceLinkSendSongSection?.invoke(song.number, index, 0)
    live.titleSlideSelected = false
    live.live(song.songId, index, 0)
    onPresenting(Presenting.LYRICS)
    // The browsing selection follows only when it is the live song, so its own panel agrees.
    if (selectedSong?.songId == song.songId) {
        viewModel.selectSection(index)
        viewModel.setLineIndex(0)
    }
}

/** The live song's sections, beside the lyrics panel. */
@Composable
internal fun SongsTabController.SongLiveColumn(row: RowScope) = with(row) {
    val song = liveSong ?: return@with
    val sections = remember(song, appSettings) { viewModel.getLyricSections(song) }
    // Off screen, nothing is live: the section last shown is not tinted as if it were.
    val liveIndex = if (live.titleSlideSelected || displayOff) -1 else live.sectionIndex
    var marked by remember(song.songId) { mutableIntStateOf(-1) }
    val untitled = stringResource(Res.string.simple_editor_untitled_section)
    val listState = rememberLazyListState()
    LaunchedEffect(liveIndex, song.songId) {
        if (liveIndex in sections.indices) listState.animateScrollToItem(liveIndex)
    }
    // Followed while the edge is dragged and saved when it is let go, as the Bible's Live pane is.
    val savedWidth = appSettings.songLiveColumnWidthDp
    var widthDp by remember(savedWidth) { mutableFloatStateOf(savedWidth.toFloat()) }
    val density = LocalDensity.current
    DragHandle(
        modifier = Modifier.testTag(SONG_LIVE_RESIZE_TAG),
        onDragEnd = {
            val width = widthDp.roundToInt()
            onSettingsChange { it.copy(songLiveColumnWidthDp = width) }
        },
    ) { deltaPx ->
        // The handle is the column's left edge: dragged left, the column widens -- but never so far
        // that the song list beside the lyrics is squeezed below a usable width.
        val roomDp = (rowTotalWidth - lyricsPanelPx) / density.density - SONG_LIST_MIN_DP
        val maxDp = roomDp.coerceIn(LIVE_COLUMN_MIN_DP, LIVE_COLUMN_MAX_DP)
        widthDp = (widthDp - deltaPx / density.density).coerceIn(LIVE_COLUMN_MIN_DP, maxDp)
    }
    Column(
        modifier = Modifier
            .width(widthDp.dp)
            .fillMaxHeight()
            .padding(top = 4.dp, end = 4.dp, bottom = 4.dp)
            .liveColumnCard(),
    ) {
        LiveColumnHeader(stringResource(Res.string.live_preview_title), song.title)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = 8.dp, top = 4.dp, end = 12.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(rowPad(4.dp)),
            ) {
                itemsIndexed(sections) { index, section ->
                    LiveSectionRow(
                        section, untitled,
                        isLive = index == liveIndex,
                        isMarked = index == marked,
                        onClick = { if (displayOff) marked = index else { marked = -1; showLiveSection(index) } },
                        // Only while off screen: on screen a click goes out at once, and a double
                        // handler would hold every click back to rule a double-click out first.
                        onDoubleClick = if (displayOff) { { marked = -1; showLiveSection(index) } } else null,
                    )
                }
            }
            VerticalScrollbar(
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                adapter = rememberScrollbarAdapter(listState),
            )
        }
    }
}

@Composable
private fun LiveSectionRow(
    section: LyricSection,
    untitled: String,
    isLive: Boolean,
    isMarked: Boolean,
    onClick: () -> Unit,
    onDoubleClick: (() -> Unit)?,
) {
    val (hover, hovered) = rememberRowHover()
    val name = section.header?.let(::sectionLabelOf) ?: untitled
    val label = if (section.slideCount > 1) "$name ${section.slideIndex + 1}/${section.slideCount}" else name
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BibleListRowShape)
            .background(
                when {
                    isLive -> bibleLiveTint()
                    isMarked || hovered -> bibleRowColors(selected = isMarked, hovered = hovered).background
                    else -> Color.Transparent
                },
            )
            .hoverable(hover)
            .combinedClickable(
                interactionSource = hover,
                indication = null,
                onClick = onClick,
                onDoubleClick = onDoubleClick,
            )
            .padding(horizontal = rowPad(10.dp), vertical = rowPad(6.dp)),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        section.lines.take(PREVIEW_LINES).forEach { line ->
            Text(
                SecondVoice.plain(line),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private const val LIVE_COLUMN_MIN_DP = 150f

/** Test handle for the Live column's resizing edge. */
internal const val SONG_LIVE_RESIZE_TAG = "song_live_resize"
private const val LIVE_COLUMN_MAX_DP = 600f
private const val SONG_LIST_MIN_DP = 220f
private const val PREVIEW_LINES = 2
