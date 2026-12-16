package org.churchpresenter.bibletab

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import org.churchpresenter.settings.PanelLayout
import org.churchpresenter.settings.PanelLayoutStyle
import org.churchpresenter.sharedui.composables.DockPanel
import org.churchpresenter.sharedui.composables.DockPlacement
import org.churchpresenter.sharedui.composables.DockPanels
import org.churchpresenter.strings.generated.resources.bible_list_title
import org.churchpresenter.strings.generated.resources.bible_history
import org.churchpresenter.strings.generated.resources.bible_web_search
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondary
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.add_to_schedule
import org.churchpresenter.strings.generated.resources.book
import org.churchpresenter.strings.generated.resources.chapter
import org.churchpresenter.strings.generated.resources.verse
import org.churchpresenter.strings.generated.resources.copy_verse
import org.churchpresenter.strings.generated.resources.go_live
import org.churchpresenter.icons.generated.resources.ic_copy
import org.churchpresenter.icons.generated.resources.ic_go_live
import org.churchpresenter.icons.generated.resources.ic_link
import org.churchpresenter.strings.generated.resources.bible_cross_references
import org.churchpresenter.sharedui.composables.ContextMenu
import org.churchpresenter.sharedui.composables.ContextMenuHeader
import org.churchpresenter.sharedui.composables.ContextMenuItem
import org.churchpresenter.sharedui.composables.contextMenuShortcut
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.icons.generated.resources.ic_playlist_add
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.sharedui.composables.DragHandle
import org.churchpresenter.sharedui.composables.bibleListCard
import org.churchpresenter.theme.AppTheme

/**
 * The three-column browser: books, chapters, verses, and whatever is docked beside them.
 *
 * The verse pane is a Row of optional neighbours — the cross-reference column and the live-chapter
 * panel — each of which costs width only when it is on, and each with a drag handle of its own. The
 * width arithmetic is the reason they share a parent: the verse list keeps a 100dp floor, so what
 * the live panel may claim has to come out of what the cross-reference column already took.
 *
 * Takes values and typed callbacks throughout; the cross-reference state arrives as one object.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
internal fun ColumnScope.BibleBrowserPane(
    books: List<String>,
    filteredBooks: List<String>,
    filteredChapters: List<String>,
    filteredVerses: List<String>,
    selectedBookIndex: Int,
    selectedChapter: Int,
    selectedVerseIndices: Set<Int>?,
    selectedVerseInFiltered: Int,
    bookWidthPx: Float,
    chapterWidthPx: Float,
    crossRefWidthPx: Float,
    splitWidthPx: Float,
    /**
     * The width callbacks take an update rather than a value: a drag delivers several moves between
     * two frames, and each has to build on the last one, not on the width this pane last saw.
     */
    onBookWidthChange: (update: (Float) -> Float) -> Unit,
    onChapterWidthChange: (update: (Float) -> Float) -> Unit,
    onCrossRefWidthChange: (update: (Float) -> Float) -> Unit,
    onSplitWidthChange: (update: (Float) -> Float) -> Unit,
    onSaveColumnWidths: () -> Unit,
    onSaveCrossRefWidth: () -> Unit,
    onSaveSplitWidth: () -> Unit,
    crossRefs: BibleCrossReferenceState,
    crossRefsDocked: Boolean,
    crossRefCountLabel: (Int) -> String,
    crossRefPopoverTitle: (String, Int) -> String,
    onOpenCrossRef: (CrossRefRow) -> Unit,
    onGoLiveCrossRef: (CrossRefRow) -> Unit,
    onScheduleCrossRef: (CrossRefRow) -> Unit,
    onDockCrossRefs: () -> Unit,
    onUndockCrossRefs: () -> Unit,
    onDismissPopover: () -> Unit,
    onRefsChipClicked: (Int) -> Unit,
    onBookSelected: (Int) -> Unit,
    onChapterSelected: (Int) -> Unit,
    onVerseSelected: (Int) -> Unit,
    onVerseCtrlClicked: (Int) -> Unit,
    onVerseShiftClicked: (Int) -> Unit,
    onVerseRightClicked: (Int) -> Unit,
    onVerseDoubleClicked: () -> Unit,
    onCopyVerse: () -> Unit,
    onAddToSchedule: () -> Unit,
    translationTitle: String,
    isSplitActive: Boolean,
    liveChapterVerses: List<String>,
    liveVerseNumbers: Set<Int>,
    onLiveVerseClicked: (Int) -> Unit,
    /**
     * A double-click in the live panel: on screen, even with the display taken off. Null while the
     * display is on, where a single click already goes out and must not wait to rule a double out.
     */
    onLiveVerseDoubleClicked: ((Int) -> Unit)? = null,
    /** The verse card's header: its label (when [showLabel]) and the actions beside it. */
    verseHeader: @Composable (showLabel: Boolean) -> Unit,
    /** Whether picking a verse near the bottom scrolls the next ones into view (Settings → Bible). */
    verseScrollAhead: Boolean = true,
    /** The live panel's heading in split mode -- the book and chapter that is live. */
    liveHeading: String = "",
    /** Drawn left of the books, with its own drag handle -- the Bibles list, when it is on. */
    leadingColumn: (@Composable () -> Unit)? = null,
    /** Where the columns sit and which are popped out, and where a change to that goes. */
    dockLayout: PanelLayout = PanelLayout(),
    dockStyle: PanelLayoutStyle = PanelLayoutStyle.SIMPLE,
    onDockLayoutChange: (PanelLayout) -> Unit = {},
    /** The Web search and History panels, each a dock panel of its own -- under the verses at first. */
    webSearchPanel: @Composable (Modifier) -> Unit = {},
    historyPanel: @Composable (Modifier) -> Unit = {},
    /** The schedule row a drag of a listed verse carries; null where verses cannot be dragged. */
    verseDragRow: ((Int) -> ScheduleItem?)? = null,
) {
    val density = LocalDensity.current
        Row(modifier = Modifier.fillMaxWidth().weight(1f).padding(start = 4.dp, end = 4.dp, bottom = 4.dp)) {
            val chapterCard: @Composable () -> Unit = {
                ChapterCard(
                    filteredChapters = filteredChapters,
                    selectedChapter = selectedChapter,
                    chapterWidthPx = chapterWidthPx,
                    onChapterWidthChange = onChapterWidthChange,
                    onSaveColumnWidths = onSaveColumnWidths,
                    onChapterSelected = onChapterSelected,
                )
            }
            val verseArea: @Composable ColumnScope.() -> Unit = {
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val crossRefReserve = if (crossRefsDocked) crossRefWidthPx + with(density) { 8.dp.toPx() } else 0f
                // The most the live pane can take, leaving the verse card its minimum. It depends only on
                // the space around the pane, so it holds still while the pane itself is dragged.
                val verseCardMinPx = with(density) { (100.dp + 6.dp).toPx() }
                val maxSplitWidth = (constraints.maxWidth - crossRefReserve - verseCardMinPx).coerceAtLeast(0f)
                val effectiveSplitWidth = if (isSplitActive) splitWidthPx.coerceAtMost(maxSplitWidth) else 0f
                Row(modifier = Modifier.fillMaxSize()) {
                    VerseCard(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        filteredVerses = filteredVerses,
                        selectedVerseInFiltered = selectedVerseInFiltered,
                        selectedVerseIndices = selectedVerseIndices,
                        crossRefs = crossRefs,
                        crossRefsDocked = crossRefsDocked,
                        crossRefCountLabel = crossRefCountLabel,
                        crossRefPopoverTitle = crossRefPopoverTitle,
                        onOpenCrossRef = onOpenCrossRef,
                        onGoLiveCrossRef = onGoLiveCrossRef,
                        onScheduleCrossRef = onScheduleCrossRef,
                        onDockCrossRefs = onDockCrossRefs,
                        onDismissPopover = onDismissPopover,
                        onRefsChipClicked = onRefsChipClicked,
                        onVerseSelected = onVerseSelected,
                        onVerseCtrlClicked = onVerseCtrlClicked,
                        onVerseShiftClicked = onVerseShiftClicked,
                        onVerseRightClicked = onVerseRightClicked,
                        onVerseDoubleClicked = onVerseDoubleClicked,
                        onCopyVerse = onCopyVerse,
                        onAddToSchedule = onAddToSchedule,
                        menuHeading = VerseMenuHeading(
                            books.getOrNull(selectedBookIndex).orEmpty(), selectedChapter, translationTitle,
                        ),
                        // Split mode moves the actions to a row of their own above; the card keeps its heading.
                        header = { if (isSplitActive) VerseHeading() else verseHeader(true) },
                        verseScrollAhead = verseScrollAhead, verseDragRow = verseDragRow,
                    )

                    if (crossRefsDocked) {
                        DockedCrossRefs(
                            crossRefs, crossRefWidthPx, onCrossRefWidthChange, onSaveCrossRefWidth,
                            onOpenCrossRef, onGoLiveCrossRef, onScheduleCrossRef, onUndockCrossRefs,
                        )
                    }

                    if (isSplitActive) {
                        DragHandle(onDragEnd = onSaveSplitWidth) { amount ->
                            // Held to the room there is, going in and coming out, so the stored width
                            // never runs ahead of the one drawn: past it, a drag would first have to
                            // wind the difference back before anything moved. Capped by that room
                            // rather than by the width last drawn, which is stale between frames.
                            onSplitWidthChange { width ->
                                (width.coerceAtMost(maxSplitWidth) - amount)
                                    .coerceIn(with(density) { 150.dp.toPx() }, with(density) { 600.dp.toPx() })
                                    .coerceAtMost(maxSplitWidth)
                            }
                        }
                        LiveChapterPanel(
                            verses = liveChapterVerses,
                            liveVerseNumbers = liveVerseNumbers, heading = liveHeading,
                            onVerseClicked = onLiveVerseClicked, onVerseDoubleClicked = onLiveVerseDoubleClicked,
                            modifier = Modifier.width(with(density) { effectiveSplitWidth.toDp() }).fillMaxHeight(),
                        )
                    }
                }
                }
            }

            DockPanels(
                panels = bibleDockPanels(
                    leadingColumn = leadingColumn,
                    bookCard = {
                    BookCard(
                        books, filteredBooks, selectedBookIndex, bookWidthPx,
                        onBookWidthChange, onSaveColumnWidths, onBookSelected,
                    )
                    },
                    chapterCard = chapterCard,
                    verseArea = verseArea,
                    isSplitActive = isSplitActive,
                    verseHeader = verseHeader,
                    webSearchPanel = webSearchPanel,
                    historyPanel = historyPanel,
                ).filterNot { it.id in dockLayout.hidden },
                layout = dockLayout,
                style = dockStyle,
                onLayoutChange = onDockLayoutChange,
                modifier = Modifier.fillMaxSize(),
            )
        }
}

/** The Bible tab's columns as dock panels: the Bibles list when it is on, books, chapters, verses. */
@Composable
private fun bibleDockPanels(
    leadingColumn: (@Composable () -> Unit)?,
    bookCard: @Composable () -> Unit,
    chapterCard: @Composable () -> Unit,
    verseArea: @Composable ColumnScope.() -> Unit,
    isSplitActive: Boolean,
    verseHeader: @Composable (showLabel: Boolean) -> Unit,
    webSearchPanel: @Composable (Modifier) -> Unit,
    historyPanel: @Composable (Modifier) -> Unit,
): List<DockPanel> = listOfNotNull(
    leadingColumn?.let { list -> DockPanel(BIBLE_DOCK_BIBLES, stringResource(Res.string.bible_list_title)) { list() } },
    DockPanel(BIBLE_DOCK_BOOKS, stringResource(Res.string.book)) { bookCard() },
    DockPanel(BIBLE_DOCK_CHAPTERS, stringResource(Res.string.chapter)) { chapterCard() },
    DockPanel(BIBLE_DOCK_VERSES, stringResource(Res.string.verse), fill = true) {
        // Split mode leaves the verse card narrow, so the header gets a row of its own above the
        // verses and the live pane, without the Verse label.
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            if (isSplitActive) {
                Box(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).bibleListCard()) {
                    verseHeader(false)
                }
            }
            verseArea()
        }
    },
    // Under the verses the first time a saved layout meets them, as the one card there used to be.
    DockPanel(
        BIBLE_DOCK_WEB_SEARCH,
        stringResource(Res.string.bible_web_search),
        fill = true,
        placement = DockPlacement(under = BIBLE_DOCK_VERSES, height = WEB_SEARCH_SHARE),
    ) {
        webSearchPanel(Modifier.weight(1f).fillMaxHeight())
    },
    DockPanel(
        BIBLE_DOCK_HISTORY,
        stringResource(Res.string.bible_history),
        fill = true,
        placement = DockPlacement(under = BIBLE_DOCK_WEB_SEARCH, height = HISTORY_SHARE),
    ) {
        historyPanel(Modifier.weight(1f).fillMaxHeight())
    },
)

/** The Web search and History panels' first shares of the verses' column, the verses taking 1. */
private const val WEB_SEARCH_SHARE = 0.55f
private const val HISTORY_SHARE = 0.3f

/** The Bible tab's dockable columns, by the ids their layout is saved under. */
const val BIBLE_DOCK_BIBLES = "bibles"
const val BIBLE_DOCK_BOOKS = "books"
const val BIBLE_DOCK_CHAPTERS = "chapters"
const val BIBLE_DOCK_VERSES = "verses"
const val BIBLE_DOCK_WEB_SEARCH = "web_search"
const val BIBLE_DOCK_HISTORY = "history"

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun VerseCard(
    modifier: Modifier,
    filteredVerses: List<String>,
    selectedVerseInFiltered: Int,
    selectedVerseIndices: Set<Int>?,
    crossRefs: BibleCrossReferenceState,
    crossRefsDocked: Boolean,
    crossRefCountLabel: (Int) -> String,
    crossRefPopoverTitle: (String, Int) -> String,
    onOpenCrossRef: (CrossRefRow) -> Unit,
    onGoLiveCrossRef: (CrossRefRow) -> Unit,
    onScheduleCrossRef: (CrossRefRow) -> Unit,
    onDockCrossRefs: () -> Unit,
    onDismissPopover: () -> Unit,
    onRefsChipClicked: (Int) -> Unit,
    onVerseSelected: (Int) -> Unit,
    onVerseCtrlClicked: (Int) -> Unit,
    onVerseShiftClicked: (Int) -> Unit,
    onVerseRightClicked: (Int) -> Unit,
    onVerseDoubleClicked: () -> Unit,
    onCopyVerse: () -> Unit,
    onAddToSchedule: () -> Unit,
    menuHeading: VerseMenuHeading,
    header: @Composable () -> Unit,
    verseScrollAhead: Boolean = true,
    verseDragRow: ((Int) -> ScheduleItem?)? = null,
) {
    val density = LocalDensity.current
    Column(modifier = modifier.bibleListCard()) {
        header()
        var showVerseContextMenu by remember { mutableStateOf(false) }
        var verseContextMenuOffset by remember { mutableStateOf(DpOffset.Zero) }
        var verseContextMenuIndex by remember { mutableStateOf(-1) }

        Box(modifier = Modifier.fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        if (event.type == PointerEventType.Press && event.button?.isSecondary == true) {
                            val pos = event.changes.first().position
                            verseContextMenuOffset = with(density) { DpOffset(pos.x.toDp(), pos.y.toDp()) }
                        }
                    }
                }
            }
        ) {
            BibleVerseColumn(
                verses = filteredVerses,
                selectedIndex = selectedVerseInFiltered,
                selectedIndices = selectedVerseIndices,
                onItemSelected = onVerseSelected,
                scrollAhead = verseScrollAhead,
                dragRow = verseDragRow,
                refCountFor = { index ->
                    filteredVerses.getOrNull(index)
                        ?.let(::verseNumberOf)
                        ?.let { crossRefs.counts[it] } ?: 0
                },
                refCountTooltip = crossRefCountLabel,
                openRefIndex = if (crossRefsDocked) -1 else crossRefs.popoverIndex,
                onRefsClicked = onRefsChipClicked,
                refPopover = {
                    CrossReferencePopover(
                        title = crossRefPopoverTitle(crossRefs.popoverLabel, crossRefs.popoverRows.size),
                        rows = crossRefs.popoverRows,
                        onDismiss = onDismissPopover,
                        onDock = onDockCrossRefs,
                        onOpen = onOpenCrossRef,
                        onGoLive = onGoLiveCrossRef,
                        onAddToSchedule = onScheduleCrossRef,
                    )
                },
                onItemDoubleClicked = { _ -> onVerseDoubleClicked() },
                onItemCtrlClicked = onVerseCtrlClicked,
                onItemShiftClicked = onVerseShiftClicked,
                onRightClicked = { index ->
                    onVerseRightClicked(index)
                    verseContextMenuIndex = index
                    showVerseContextMenu = true
                }
            )

            VerseContextMenu(
                expanded = showVerseContextMenu,
                onDismissRequest = { showVerseContextMenu = false },
                offset = verseContextMenuOffset,
                index = verseContextMenuIndex,
                verseLine = filteredVerses.getOrNull(verseContextMenuIndex),
                heading = menuHeading,
                refCountFor = { crossRefs.counts[it] ?: 0 },
                showCrossRefs = !crossRefsDocked,
                onGoLive = onVerseDoubleClicked,
                onAddToSchedule = onAddToSchedule,
                onCopyVerse = onCopyVerse,
                onCrossRefs = onRefsChipClicked,
            )
        }
    }
}

/** What the verse menu's header names: the book and chapter on screen and the translation. */
internal data class VerseMenuHeading(val book: String, val chapter: Int, val translation: String)

/** Go Live, Add to Schedule, Copy and Cross References for the right-clicked verse. */
@Composable
private fun VerseContextMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    offset: DpOffset,
    index: Int,
    verseLine: String?,
    heading: VerseMenuHeading,
    refCountFor: (Int) -> Int,
    showCrossRefs: Boolean,
    onGoLive: () -> Unit,
    onAddToSchedule: () -> Unit,
    onCopyVerse: () -> Unit,
    onCrossRefs: (Int) -> Unit,
) {
    val menuVerse = verseLine?.let(::verseNumberOf)
    ContextMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        offset = offset,
        header = menuVerse?.let { verse ->
            {
                ContextMenuHeader(
                    badge = verse.toString(),
                    title = "${heading.book} ${heading.chapter}:$verse",
                    subtitle = heading.translation,
                    accent = AppTheme.colors.bible,
                )
            }
        },
    ) {
        ContextMenuItem(
            label = stringResource(Res.string.go_live),
            icon = painterResource(IconRes.drawable.ic_go_live),
            accent = AppTheme.colors.primary,
            shortcut = contextMenuShortcut(ShortcutAction.GO_LIVE),
            emphasized = true,
            onClick = { onGoLive(); onDismissRequest() },
        )
        ContextMenuItem(
            label = stringResource(Res.string.add_to_schedule),
            icon = painterResource(IconRes.drawable.ic_playlist_add),
            accent = AppTheme.colors.success,
            shortcut = contextMenuShortcut(ShortcutAction.ADD_TO_SCHEDULE),
            onClick = { onAddToSchedule(); onDismissRequest() },
        )
        ContextMenuItem(
            label = stringResource(Res.string.copy_verse),
            icon = painterResource(IconRes.drawable.ic_copy),
            accent = AppTheme.colors.info,
            onClick = { onCopyVerse(); onDismissRequest() },
        )
        if (showCrossRefs && menuVerse != null && refCountFor(menuVerse) > 0) {
            ContextMenuItem(
                label = stringResource(Res.string.bible_cross_references),
                icon = painterResource(IconRes.drawable.ic_link),
                accent = AppTheme.colors.warning,
                onClick = { onCrossRefs(index); onDismissRequest() },
            )
        }
    }
}

@Composable
private fun BookCard(
    books: List<String>,
    filteredBooks: List<String>,
    selectedBookIndex: Int,
    bookWidthPx: Float,
    onBookWidthChange: (update: (Float) -> Float) -> Unit,
    onSaveColumnWidths: () -> Unit,
    onBookSelected: (Int) -> Unit,
) {
    val density = LocalDensity.current
    Column(modifier = Modifier.width(with(density) { bookWidthPx.toDp() }).fillMaxHeight().bibleListCard()) {
        Box(
            Modifier.fillMaxWidth().height(BIBLE_HEADER_HEIGHT).padding(start = 16.dp, end = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BibleListHeaderLabel(stringResource(Res.string.book))
        }
        BibleBrowserColumn(
            items = filteredBooks,
            selectedIndex = filteredBooks.indexOf(books.getOrNull(selectedBookIndex) ?: "").coerceAtLeast(0),
            singleLine = true,
            onItemSelected = onBookSelected
        )
    }

    DragHandle(onDragEnd = onSaveColumnWidths) { amount ->
        onBookWidthChange { width ->
            (width + amount).coerceIn(with(density) { 80.dp.toPx() }, with(density) { 400.dp.toPx() })
        }
    }
}

@Composable
private fun ChapterCard(
    filteredChapters: List<String>,
    selectedChapter: Int,
    chapterWidthPx: Float,
    onChapterWidthChange: (update: (Float) -> Float) -> Unit,
    onSaveColumnWidths: () -> Unit,
    onChapterSelected: (Int) -> Unit,
) {
    val density = LocalDensity.current
    Column(
        modifier = Modifier.width(with(density) { chapterWidthPx.toDp() }).fillMaxHeight().bibleListCard(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Headed in every layout, as the Bibles and Book cards are -- under split mode's action row
        // too, where it lines up with the Verse heading beside it.
        Box(Modifier.fillMaxWidth().height(BIBLE_HEADER_HEIGHT), contentAlignment = Alignment.Center) {
            BibleListHeaderLabel(stringResource(Res.string.chapter))
        }
        BibleBrowserColumn(
            items = filteredChapters,
            selectedIndex = filteredChapters.indexOf(selectedChapter.toString()).coerceAtLeast(0),
            centerText = true,
            onItemSelected = onChapterSelected
        )
    }

    DragHandle(onDragEnd = onSaveColumnWidths) { amount ->
        onChapterWidthChange { width ->
            (width + amount).coerceIn(with(density) { 60.dp.toPx() }, with(density) { 300.dp.toPx() })
        }
    }
}

@Composable
private fun DockedCrossRefs(
    crossRefs: BibleCrossReferenceState,
    crossRefWidthPx: Float,
    onCrossRefWidthChange: (update: (Float) -> Float) -> Unit,
    onSaveCrossRefWidth: () -> Unit,
    onOpenCrossRef: (CrossRefRow) -> Unit,
    onGoLiveCrossRef: (CrossRefRow) -> Unit,
    onScheduleCrossRef: (CrossRefRow) -> Unit,
    onUndockCrossRefs: () -> Unit,
) {
    val density = LocalDensity.current
    DragHandle(onDragEnd = onSaveCrossRefWidth) { amount ->
        onCrossRefWidthChange { width ->
            (width - amount).coerceIn(
                with(density) { CROSS_REF_MIN_WIDTH.toPx() },
                with(density) { CROSS_REF_MAX_WIDTH.toPx() },
            )
        }
    }
    CrossReferencePanel(
        rows = crossRefs.rows,
        selectedIndex = crossRefs.selectedIndex,
        onClick = { idx ->
            crossRefs.selectedIndex = idx
            crossRefs.rows.getOrNull(idx)?.let(onOpenCrossRef)
        },
        onDoubleClick = { idx ->
            crossRefs.selectedIndex = idx
            crossRefs.rows.getOrNull(idx)?.let(onGoLiveCrossRef)
        },
        onAddToSchedule = { idx -> crossRefs.rows.getOrNull(idx)?.let(onScheduleCrossRef) },
        onClose = onUndockCrossRefs,
        passageSpan = crossRefs.passageSpan,
        modifier = Modifier.width(with(density) { crossRefWidthPx.toDp() }).fillMaxHeight(),
    )
}

/** The verse card's heading alone, level with the Chapter heading, for when its actions sit above. */
@Composable
private fun VerseHeading() {
    Box(
        Modifier.fillMaxWidth().height(BIBLE_HEADER_HEIGHT).padding(start = 16.dp, end = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BibleListHeaderLabel(stringResource(Res.string.verse))
    }
}
