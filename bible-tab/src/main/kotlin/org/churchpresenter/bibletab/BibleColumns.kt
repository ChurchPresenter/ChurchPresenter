package org.churchpresenter.bibletab

import org.churchpresenter.hosanna.composables.interaction.rowClick
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.button.IconButton
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import org.churchpresenter.sharedui.composables.initialPassCombinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import org.churchpresenter.sharedui.composables.SearchFieldFocus
import org.churchpresenter.sharedui.composables.rememberSearchFieldValue
import org.churchpresenter.sharedui.composables.measuresTrailing
import org.churchpresenter.sharedui.composables.selectAllOnFirstClick
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_load_failed_detail
import org.churchpresenter.strings.generated.resources.bible_load_failed_partial_hint
import org.churchpresenter.strings.generated.resources.bible_load_failed_partial_title
import org.churchpresenter.strings.generated.resources.bible_load_failed_report_hint
import org.churchpresenter.strings.generated.resources.bible_load_failed_title
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.icons.generated.resources.ic_search
import org.churchpresenter.icons.generated.resources.ic_warning
import org.churchpresenter.strings.generated.resources.search_clear
import org.churchpresenter.bible.BibleLoadError
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.sharedui.composables.BibleListRowShape
import org.churchpresenter.sharedui.composables.BibleVerseRowShape
import org.churchpresenter.sharedui.composables.bibleLiveTint
import org.churchpresenter.sharedui.composables.LiveColumnHeader
import org.churchpresenter.sharedui.composables.liveColumnCard
import org.churchpresenter.strings.generated.resources.live_preview_title
import org.churchpresenter.sharedui.composables.bibleRowColors
import org.churchpresenter.sharedui.composables.rememberRowHover
import org.churchpresenter.sharedui.composables.rowPad
import org.churchpresenter.sharedui.composables.rowSpan
import org.churchpresenter.theme.AppTheme

@Composable
internal fun BibleLoadErrorBanner(errors: List<BibleLoadError>, modifier: Modifier = Modifier) {
    Panel(
        modifier = modifier,
        color = AppTheme.colors.errorContainer,
        contentColor = AppTheme.colors.onErrorContainer,
        shape = AppTheme.shapes.control,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                painter = painterResource(IconRes.drawable.ic_warning),
                contentDescription = null,
                modifier = Modifier.size(18.dp).padding(top = 1.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val anyPartial = errors.any { it.partial }
                Text(
                    text = stringResource(
                        if (anyPartial) Res.string.bible_load_failed_partial_title
                        else Res.string.bible_load_failed_title
                    ),
                    style = AppTheme.typography.body,
                    fontWeight = FontWeight.Bold,
                )
                errors.forEach { error ->
                    Text(
                        text = stringResource(Res.string.bible_load_failed_detail, error.fileName, error.reason),
                        style = AppTheme.typography.caption,
                    )
                }
                if (anyPartial) {
                    Text(
                        text = stringResource(Res.string.bible_load_failed_partial_hint),
                        style = AppTheme.typography.caption,
                    )
                }
                Text(
                    text = stringResource(Res.string.bible_load_failed_report_hint),
                    style = AppTheme.typography.caption,
                )
            }
        }
    }
}

/**
 * How far to scroll so the two verses after [anchorIndex] come into view, once the anchor has
 * reached the bottom of the list — or 0 when it has not.
 *
 * Never more than the anchor's own distance from the top: a verse taller than the panel (a narrow
 * window wraps it to a word per line) would otherwise be scrolled out of sight to make room for
 * the verses after it, leaving the operator looking at everything but what they selected.
 */
internal fun scrollAheadAmount(layoutInfo: LazyListLayoutInfo, anchorIndex: Int): Float {
    val visibleItems = layoutInfo.visibleItemsInfo
    val lastVisible = visibleItems.lastOrNull() ?: return 0f
    if (anchorIndex < lastVisible.index - 1) return 0f
    val viewportEnd = layoutInfo.viewportEndOffset
    val itemHeight = lastVisible.size.toFloat()
    val target2 = visibleItems.firstOrNull { it.index == anchorIndex + 2 }
    val target1 = visibleItems.firstOrNull { it.index == anchorIndex + 1 }
    val wanted = when {
        target2 != null -> ((target2.offset + target2.size) - viewportEnd).toFloat()
        target1 != null -> ((target1.offset + target1.size) - viewportEnd + itemHeight)
        else -> itemHeight * 2
    }
    val anchor = visibleItems.firstOrNull { it.index == anchorIndex }
    val limit = anchor?.let { (it.offset - layoutInfo.viewportStartOffset).toFloat() } ?: wanted
    return wanted.coerceAtMost(limit).coerceAtLeast(0f)
}

@Composable
internal fun LiveChapterPanel(
    verses: List<String>,
    liveVerseNumbers: Set<Int>,
    onVerseClicked: ((verseNumber: Int) -> Unit)? = null,
    modifier: Modifier = Modifier,
    /** A double-click: always puts the verse on screen, whatever the display was left as. */
    onVerseDoubleClicked: ((verseNumber: Int) -> Unit)? = null,
    /** What is live, named in the column's heading -- "John 3". */
    heading: String = "",
) {
    val listState = rememberLazyListState()

    LaunchedEffect(verses) {
        val firstLiveIndex = indexOfFirstLiveVerse(verses, liveVerseNumbers)
        if (firstLiveIndex >= 0) listState.scrollToItem(firstLiveIndex)
    }

    LaunchedEffect(liveVerseNumbers) {
        val firstLiveIndex = indexOfFirstLiveVerse(verses, liveVerseNumbers)
        if (firstLiveIndex < 0 || firstLiveIndex + 1 >= verses.size) return@LaunchedEffect
        val scrollAmount = scrollAheadAmount(listState.layoutInfo, firstLiveIndex)
        if (scrollAmount > 0f) listState.scroll { scrollBy(scrollAmount) }
    }

    Column(modifier = modifier.fillMaxWidth().fillMaxHeight().liveColumnCard()) {
        LiveColumnHeader(stringResource(Res.string.live_preview_title), heading)
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(start = 8.dp, top = 4.dp, end = 12.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(rowPad(2.dp)),
            ) {
                itemsIndexed(verses) { _, verseStr ->
                    val verseNum = verseNumberOf(verseStr)
                    val isLive = verseNum != null && verseNum in liveVerseNumbers
                    val (hover, hovered) = rememberRowHover()
                    val numberInk = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.6f)
                    Text(
                        text = styledVerseLine(verseStr, null, Color.Unspecified, numberInk),
                        style = AppTheme.typography.body.copy(
                            lineHeight = AppTheme.typography.body.fontSize * 1.55f,
                        ),
                        color = AppTheme.colors.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(BibleVerseRowShape)
                            .background(
                                when {
                                    isLive -> bibleLiveTint()
                                    hovered -> bibleRowColors(selected = false, hovered = true).background
                                    else -> Color.Transparent
                                }
                            )
                            .hoverable(hover)
                            .then(
                                if (onVerseClicked != null && verseNum != null)
                                    Modifier.initialPassCombinedClickable(
                                        onClick = { onVerseClicked(verseNum) },
                                        onDoubleClick = onVerseDoubleClicked?.let { { it(verseNum) } },
                                    )
                                else Modifier
                            )
                            .padding(
                                start = rowPad(12.dp), top = rowPad(8.dp), end = rowPad(10.dp), bottom = rowPad(8.dp),
                            )
                    )
                }
            }
            VerticalScrollbar(
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                adapter = rememberScrollbarAdapter(listState)
            )
        }
    }
}

/** The search row's height: the labeled Scope and Mode dropdowns', which the field and button match. */
internal val SEARCH_FIELD_HEIGHT = 44.dp

@Composable
internal fun BibleSearchField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    modeChip: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    /** How the tab moves the keyboard in here with the query selected. */
    focus: SearchFieldFocus = remember { SearchFieldFocus() },
) {
    var fieldValue by rememberSearchFieldValue(value, focus)
    TextField(
        value = fieldValue,
        onValueChange = {
            fieldValue = it
            if (it.text != value) onValueChange(it.text)
        },
        modifier = modifier
            .focusRequester(focus.requester)
            .onFocusChanged { onFocusChanged(it.hasFocus) }
            .onPreviewKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown && e.key == Key.Enter) {
                    onSubmit(); true
                } else false
            },
        leadingIcon = painterResource(IconRes.drawable.ic_search),
        placeholder = placeholder,
        // Matches the labeled Scope and Mode dropdowns beside it
        inputModifier = Modifier.height(SEARCH_FIELD_HEIGHT).selectAllOnFirstClick(focus),
        trailing = {
            Row(modifier = Modifier.measuresTrailing(focus), verticalAlignment = Alignment.CenterVertically) {
                if (value.isNotEmpty()) {
                    IconButton(
                        icon = painterResource(IconRes.drawable.ic_close),
                        contentDescription = stringResource(Res.string.search_clear),
                        onClick = onClear,
                        modifier = Modifier.testTag("bible_searchClear"),
                        size = IconButtonSize.Compact,
                        hierarchy = ButtonHierarchy.Tertiary,
                    )
                }
                modeChip()
            }
        },
    )
}

/** Whether row [index] lies wholly inside the list's viewport -- one cut off at an edge does not. */
internal fun LazyListLayoutInfo.showsWhole(index: Int): Boolean {
    val row = visibleItemsInfo.firstOrNull { it.index == index } ?: return false
    return row.offset >= viewportStartOffset && row.offset + row.size <= viewportEndOffset
}

@Composable
internal fun BibleBrowserColumn(
    items: List<String>,
    selectedIndex: Int,
    singleLine: Boolean = false,
    centerText: Boolean = false,
    rowHeight: Dp = 32.dp,
    onItemSelected: (Int) -> Unit
) {
    val listState = rememberLazyListState()
    // The row the operator just clicked is where they are already looking, so a click never scrolls
    var clickedIndex by remember { mutableIntStateOf(-1) }
    LaunchedEffect(selectedIndex) {
        val clicked = clickedIndex == selectedIndex
        clickedIndex = -1
        if (clicked || selectedIndex !in items.indices) return@LaunchedEffect
        // Selected from anywhere else -- a search, a typed reference, the arrow keys, a detection --
        // the row is brought into view, but only when it is not already wholly on screen
        if (!listState.layoutInfo.showsWhole(selectedIndex)) listState.animateScrollToItem(selectedIndex)
    }
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 6.dp, end = 10.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(rowPad(2.dp)),
        ) {
            itemsIndexed(items) { index, item ->
                val isSelected = index == selectedIndex
                val (hover, hovered) = rememberRowHover()
                val colors = bibleRowColors(isSelected, hovered)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = rowSpan(rowHeight))
                        .clip(BibleListRowShape)
                        .background(colors.background)
                        .hoverable(hover)
                        .rowClick(interactionSource = hover, wash = false) {
                            clickedIndex = index
                            onItemSelected(index)
                        }
                        .padding(horizontal = rowPad(10.dp)),
                    contentAlignment = if (centerText) Alignment.Center else Alignment.CenterStart
                ) {
                    Text(
                        text = item,
                        style = AppTheme.typography.body,
                        fontWeight = FontWeight.Medium,
                        color = colors.ink,
                        maxLines = if (singleLine) 1 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = if (centerText) TextAlign.Center else TextAlign.Start
                    )
                }
            }
        }
        VerticalScrollbar(
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            adapter = rememberScrollbarAdapter(listState)
        )
    }
}

/**
 * Which half of a split verse is on screen, for the verse list to mark.
 *
 * Ambient rather than a parameter: it is one display hint consumed by a single leaf row, five levels
 * below the tab that knows it, through composables that have no other interest in it -- and
 * `BibleBrowserPane` already carries 44 parameters.
 */
internal val LocalVerseSplitMark = compositionLocalOf<VerseSplitMark?> { null }

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun BibleVerseColumn(
    verses: List<String>,
    selectedIndex: Int,
    selectedIndices: Set<Int>? = null,
    onItemSelected: (Int) -> Unit,
    onItemDoubleClicked: (Int) -> Unit = {},
    onItemCtrlClicked: (Int) -> Unit = {},
    onItemShiftClicked: (Int) -> Unit = {},
    onRightClicked: (Int) -> Unit = {},

    refCountFor: (Int) -> Int = { 0 },

    refCountTooltip: (Int) -> String = { "" },

    openRefIndex: Int = -1,
    onRefsClicked: (Int) -> Unit = {},

    refPopover: @Composable () -> Unit = {},
    /** Whether picking one of the last rows scrolls the next verses into view (Settings → Bible). */
    scrollAhead: Boolean = true,
    /** The schedule row a drag of a verse carries; null where verses cannot be dragged. */
    dragRow: ((Int) -> ScheduleItem?)? = null,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(verses) {
        if (selectedIndex >= 0 && selectedIndex < verses.size) {
            listState.scrollToItem(selectedIndex.coerceAtMost(verses.size - 1))
        }
    }
    LaunchedEffect(selectedIndex) {
        if (selectedIndex !in verses.indices) return@LaunchedEffect
        // A jump (a typed reference, a search result) can land anywhere in the chapter; stepping
        // can't, so only a row that is off screen entirely needs more than the scroll-ahead below.
        jumpTargetFor(listState.layoutInfo, selectedIndex)?.let {
            listState.scrollToItem(it)
            return@LaunchedEffect
        }
        if (!scrollAhead || selectedIndex + 1 >= verses.size) return@LaunchedEffect
        val scrollAmount = scrollAheadAmount(listState.layoutInfo, selectedIndex)
        if (scrollAmount > 0f) listState.scroll { scrollBy(scrollAmount) }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 8.dp, end = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(rowPad(2.dp)),
        ) {
            itemsIndexed(verses) { index, verseStr ->
                VerseRow(
                    verseStr = verseStr,
                    isSelected = index == selectedIndex ||
                        (selectedIndices != null && index in selectedIndices),
                    refCount = refCountFor(index),
                    refCountTooltip = refCountTooltip,
                    refsOpen = index == openRefIndex,
                    onRefsClicked = { onRefsClicked(index) },
                    refPopover = refPopover,
                    dragRow = dragRow?.let { row -> { row(index) } },
                    onPointerAction = { action ->
                        when (action) {
                            VerseRowAction.RIGHT -> onRightClicked(index)
                            VerseRowAction.CTRL -> onItemCtrlClicked(index)
                            VerseRowAction.SHIFT -> onItemShiftClicked(index)
                            VerseRowAction.DOUBLE -> onItemDoubleClicked(index)
                            VerseRowAction.CLICK -> onItemSelected(index)
                        }
                    },
                )
            }
        }
        VerticalScrollbar(
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            adapter = rememberScrollbarAdapter(listState)
        )
    }
}

/** What a press on a verse row turned out to be, resolved by [verseRowGestures] and acted on by its caller. */
internal enum class VerseRowAction { CLICK, DOUBLE, CTRL, SHIFT, RIGHT }

/**
 * One verse in the browser list.
 *
 * Extracted from [BibleVerseColumn] rather than left inline: the row is where the split-verse
 * marking lands, and the column was already at the length rule's limit without it.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun VerseRow(
    verseStr: String,
    isSelected: Boolean,
    refCount: Int,
    refCountTooltip: (Int) -> String,
    refsOpen: Boolean,
    onRefsClicked: () -> Unit,
    refPopover: @Composable () -> Unit,
    dragRow: (() -> ScheduleItem?)?,
    onPointerAction: (VerseRowAction) -> Unit,
) {
    val mark = LocalVerseSplitMark.current?.takeIf { verseNumberOf(verseStr) == it.verseNumber }
    val offScreenPage = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.38f)
    val (hover, hovered) = rememberRowHover()
    val colors = bibleRowColors(isSelected, hovered)
    val numberInk = if (isSelected) colors.ink else AppTheme.colors.onSurfaceVariant.copy(alpha = 0.6f)
    // Read through state, not keyed on: a new callback must not restart the gesture between the two
    // clicks of a double-click.
    val currentOnPointerAction by rememberUpdatedState(onPointerAction)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BibleVerseRowShape)
            .background(colors.background)
            .hoverable(hover),
        verticalAlignment = Alignment.Top,
    ) {
        VerseDragSlop(Modifier.weight(1f)) {
            Text(
                text = styledVerseLine(verseStr, mark, offScreenPage, numberInk).let {
                    if (LocalItalicBrackets.current) it.withItalicBrackets() else it
                },
                style = AppTheme.typography.body.copy(
                    lineHeight = AppTheme.typography.body.fontSize * 1.55f,
                ),
                color = if (isSelected) colors.ink else AppTheme.colors.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .verseRowGestures(dragRow, AppTheme.colors.primary) { currentOnPointerAction(it) }
                    .padding(start = rowPad(12.dp), top = rowPad(8.dp), end = rowPad(10.dp), bottom = rowPad(8.dp))
            )
        }
        if (refCount > 0) {
            Box(modifier = Modifier.padding(top = 10.dp, end = 8.dp)) {
                CrossRefChip(
                    count = refCount,
                    active = refsOpen,
                    tooltipText = refCountTooltip(refCount),
                    onClick = onRefsClicked,
                )
                if (refsOpen) refPopover()
            }
        }
    }
}

/** [line] with its leading `"N."` drawn bold in [numberInk], and the off-screen pages of a split dimmed. */
private fun styledVerseLine(
    line: String,
    mark: VerseSplitMark?,
    offScreenPage: Color,
    numberInk: Color,
): AnnotatedString {
    val base = if (mark == null) AnnotatedString(line) else verseWithLivePage(line, mark, offScreenPage)
    val numberEnd = line.indexOf(". ").takeIf { it > 0 && verseNumberOf(line) != null } ?: return base
    return buildAnnotatedString {
        append(base)
        addStyle(SpanStyle(color = numberInk, fontWeight = FontWeight.Bold), 0, numberEnd + 1)
    }
}

/**
 * [line] with the pages that are not on screen drawn in [offScreenPage].
 *
 * Dimming rather than a badge: it says *where* the breaks fell as well as which page is live, which
 * is the question being asked when the same list row stays highlighted for every page.
 */
private fun verseWithLivePage(line: String, mark: VerseSplitMark, offScreenPage: Color): AnnotatedString {
    val bounds = listOf(0) + mark.breakOffsets.map { it.coerceIn(0, line.length) } + line.length
    val dimmed = SpanStyle(color = offScreenPage)
    return buildAnnotatedString {
        bounds.zipWithNext().forEachIndexed { page, (start, end) ->
            val part = line.substring(start, end.coerceAtLeast(start))
            if (page == mark.livePage) append(part) else withStyle(dimmed) { append(part) }
        }
    }
}
