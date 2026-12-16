package org.churchpresenter.bibletab

import org.churchpresenter.settings.BracketMarkupFeature
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_cross_references_count
import org.churchpresenter.strings.generated.resources.bible_cross_references_popover_title
import org.churchpresenter.strings.generated.resources.bible_smart_search_hint
import org.churchpresenter.strings.generated.resources.chapter
import org.churchpresenter.strings.generated.resources.contains_phrase
import org.churchpresenter.strings.generated.resources.current_book
import org.churchpresenter.strings.generated.resources.entire_bible
import org.churchpresenter.strings.generated.resources.exact_match
import org.churchpresenter.strings.generated.resources.tab_focus_lost
import org.churchpresenter.sharedui.composables.FocusLostBanner
import org.churchpresenter.sharedui.composables.SearchKeyboardBanner
import org.churchpresenter.settings.moveBibleTranslation
import org.churchpresenter.settings.swapBibleTranslations
import org.churchpresenter.stt.STTManager
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.ColumnScope
import org.churchpresenter.sharedui.composables.FocusLostRescueState
import org.churchpresenter.sharedui.composables.bibleListCard

/** The tab's body under its key handler: the search row, detections, and the browser or a notice. */
@Composable
internal fun ColumnScope.BibleTabContent(
    viewModel: BibleViewModel,
    tab: BibleTabScope,
    focusRescue: FocusLostRescueState,
    showBibleList: Boolean = false,
) {
    with(tab) {
        if (loadErrors.isNotEmpty()) {
            BibleLoadErrorBanner(
                errors = loadErrors,
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp),
            )
        }

        BibleRowWarnings(viewModel)

        val scopeOptions = listOf(
            stringResource(Res.string.entire_bible),
            stringResource(Res.string.current_book),
        )
        val selectedScope = scopeOptions.getOrElse(selectedScopeIndex) { scopeOptions.first() }

        val modeOptions = listOf(
            stringResource(Res.string.contains_phrase),
            stringResource(Res.string.exact_match),
        )
        val selectedMode = modeOptions.getOrElse(selectedModeIndex) { modeOptions.first() }

        val searchInOptions = rememberSearchInOptions(appSettings.bibleSettings)
        val scopeBookName = if (selectedScopeIndex == SCOPE_CURRENT_BOOK) books.getOrNull(selectedBookIndex) else null
        val searchFile = appSettings.bibleSettings.searchTranslationFile
        val scopeBook = searchScopeLabel(scopeBookName, searchInOptions, searchFile)

        val searchPlaceholder = stringResource(Res.string.bible_smart_search_hint)
        BibleSearchRow(
            searchQuery = searchQuery,
            searchPlaceholder = searchPlaceholder,
            searchMode = searchMode,
            scopeOptions = scopeOptions,
            selectedScope = selectedScope,
            modeOptions = modeOptions,
            selectedMode = selectedMode,
            onQueryChange = { searchQueryChanged(viewModel, it) },
            onClear = { viewModel.clearSearch(); focusRequester.requestFocus() },
            onSubmit = { viewModel.submitSmartQuery(); focusRequester.requestFocus() },
            onFocusChanged = { searchFieldFocused = it },
            onCycleSearchMode = { viewModel.cycleSearchMode(); focusRequester.requestFocus() },
            onScopeSelected = viewModel::updateSelectedScopeIndex,
            onModeSelected = viewModel::updateSelectedModeIndex,
            searchFocus = searchFocus,
            searchIn = searchInSlot(searchInOptions),
        )

        if (engineSettings.enabled && sttConnected) {
            sttManager?.let { BibleTabDetection(viewModel, it) }
        }

        if (appSettings.bibleSettings.primaryBible.isBlank() && viewModel.primaryBible.value == null) {
            BibleNoPrimaryHint(onOpenBibleSettings)
        } else if (isSearchMode && searchResults.isNotEmpty()) {
            LaunchedEffect(searchResults) { ui.highlightedResult = -1 }
            BibleSearchResults(
                results = searchResults,
                query = searchQuery,
                scopeBook = scopeBook,
                highlightedIndex = ui.highlightedResult,
                italicBrackets = appSettings.bibleSettings.italicBrackets && BracketMarkupFeature.italic,
                showMatchOnly = appSettings.bibleSettings.searchResultsShowMatchOnly,
                onResultChosen = { result ->
                    viewModel.selectSearchResult(result)
                    viewModel.clearSearch()
                    focusRequester.requestFocus()
                },
            )
        } else if (isSearchMode && searchQuery.isNotEmpty()) {
            BibleNoMatch(
                query = searchQuery,
                scopeBook = scopeBook,
                bookScoped = scopeBookName != null,
                wholeWords = selectedModeIndex == MODE_EXACT_MATCH,
                onMatchInsideWords = { viewModel.updateSelectedModeIndex(0); viewModel.performSearch() },
                onClear = { viewModel.clearSearch(); focusRequester.requestFocus() },
            )
        } else {
            BibleBrowser(viewModel, tab, focusRescue, showBibleList)
        }
    }
}

@Composable
private fun BibleTabScope.BibleTabDetection(viewModel: BibleViewModel, sttManager: STTManager) {
    val engineStartFailed = engineStatus?.startFailed?.value == true

    val engineSttDown = engineStatus?.engineSttConnected?.value == false
    val sttConnectError = sttManager.connectError.value == true
    val noBibleSelected = appSettings.bibleSettings.primaryBible.isBlank() &&
        appSettings.bibleSettings.secondaryBible.isBlank() &&
        viewModel.primaryBible.value == null
    BibleDetectionPanel(
        status = bibleSttStatus(BibleSttSignals(
            engineStartFailed = engineStartFailed,
            noBibleSelected = noBibleSelected,
            sttConnected = sttConnected,
            engineConnected = engineStatus?.connected?.value == true,
            engineSttDown = engineSttDown,
            sttReceiving = sttManager.inProgressText.value.isNotBlank() || sttManager.segments.isNotEmpty(),
            hasDetectedReferences = detectedReferences.isNotEmpty(),
            sttReconnecting = sttManager.reconnecting.value == true,
            sttConnectError = sttConnectError,
            sttConnecting = sttManager.connecting.value == true,
        )),
        statusIsError = engineStartFailed || noBibleSelected || sttConnectError || engineSttDown,
        autoFollowEnabled = autoFollowEnabled,
        textMatchLevel = textMatchLevel,
        continuationSpeed = continuationSpeed,
        detections = detectedReferences,
        selectedIndex = selectedDetectionIdx,
        showFlagButtons = engineSettings.helpDevMode,
        canFlagLive = displayedVerses.isNotEmpty(),
        onAutoFollowChange = { next ->
            viewModel.setAutoFollow(next)
            onSettingsChange { it.copy(bibleEngineSettings = it.bibleEngineSettings.copy(autoFollow = next)) }
        },
        onTextMatchLevelChange = { next ->
            viewModel.setTextMatchLevel(next)
            onSettingsChange { it.copy(
                bibleEngineSettings = it.bibleEngineSettings.copy(textMatchLevel = next.name.lowercase()),
            ) }
        },
        onContinuationSpeedChange = { next ->
            viewModel.setContinuationSpeed(next)
            onSettingsChange { it.copy(
                bibleEngineSettings = it.bibleEngineSettings.copy(continuationSpeed = next.name.lowercase()),
            ) }
        },
        onFlag = { kind ->
            val live = displayedVerses
            if (kind == "missed_passage") viewModel.logOperatorFlag(kind = kind)
            else if (live.isNotEmpty()) viewModel.logOperatorFlag(
                kind = kind,
                bookName = live.first().bookName,
                chapter = live.first().chapter,
                verseStart = live.minOf { it.verseNumber },
                verseEnd = live.maxOf { it.verseNumber }.takeIf { live.size > 1 },
                matchType = viewModel.autoFollowLiveMatchType.value,
            )
        },
        onClearDetections = { viewModel.clearDetectedReferences() },
        onDetectionClick = { idx ->
            selectedDetectionIdx = idx
            detectedReferences.getOrNull(idx)?.let { viewModel.applyDetectedReference(it) }
            focusRequester.requestFocus()
        },
        onDetectionDoubleClick = { idx ->
            selectedDetectionIdx = idx
            detectedReferences.getOrNull(idx)
                ?.let { viewModel.applyDetectedReference(it, goLiveSource = "detection") }
            focusRequester.requestFocus()
        },
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp).bibleListCard(),
    )
}

/** The banners' side inset: the same 4dp the search card and the browser columns sit in by. */
private val BANNER_SIDE_PADDING = 4.dp

/** The banners that say why the step keys are not driving the live verse. */
@Composable
private fun BibleKeyboardBanners(
    focusRescue: FocusLostRescueState,
    searchFieldFocused: Boolean,
    somethingLive: Boolean,
    onSearchBannerClick: () -> Unit,
) {
    // No top gap of their own: the search card above already ends in an 8dp margin, which
    // matches the banner's 8dp below. The side inset matches the cards above and below.
    FocusLostBanner(
        focusRescue,
        stringResource(Res.string.tab_focus_lost),
        topPadding = 0.dp,
        sidePadding = BANNER_SIDE_PADDING,
    )
    // The other way the step keys stand down: the caret is in the search box, browsing.
    if (searchFieldFocused) {
        SearchKeyboardBanner(
            somethingLive = somethingLive,
            onClick = onSearchBannerClick,
            topPadding = 0.dp,
            sidePadding = BANNER_SIDE_PADDING,
        )
    }
}

/** The book, chapter and verse browser, with the history panel under it. */
@Composable
private fun ColumnScope.BibleBrowser(
    viewModel: BibleViewModel,
    tab: BibleTabScope,
    focusRescue: FocusLostRescueState,
    showBibleList: Boolean,
) {
    with(tab) {
        val crossRefCountStr = stringResource(Res.string.bible_cross_references_count)
        val crossRefPopoverTitleStr = stringResource(Res.string.bible_cross_references_popover_title)

        BibleKeyboardBanners(
            focusRescue = focusRescue,
            searchFieldFocused = searchFieldFocused,
            somethingLive = currentIsPresenting,
            onSearchBannerClick = { switchSearchLive(viewModel) },
        )

        // Provided rather than passed: the verse row that draws it is five levels down.
        CompositionLocalProvider(
            LocalVerseSplitMark provides viewModel.liveVerseSplitMark(displayedVerses.firstOrNull()),
            // The setting is read too, so turning it on or off recomposes the list.
            LocalItalicBrackets provides (appSettings.bibleSettings.italicBrackets && BracketMarkupFeature.italic),
        ) {
            BibleBrowserPane(
                books = books,
                filteredBooks = filteredBooks,
                filteredChapters = filteredChapters,
                filteredVerses = filteredVerses,
                selectedBookIndex = selectedBookIndex,
                selectedChapter = selectedChapter,
                selectedVerseIndices = filteredSelectionIndices(
                    viewModel.selectedVerseIndices, verses, filteredVerses,
                ),
                selectedVerseInFiltered = if (filteredVerses.isEmpty()) -1 else
                    filteredVerses.indexOf(verses.getOrNull(selectedVerseIndex)).coerceAtLeast(0),
                verseScrollAhead = appSettings.bibleSettings.verseAutoScroll,
                verseDragRow = verseDragRow(viewModel),
                bookWidthPx = colWBook,
                chapterWidthPx = colWChapter,
                crossRefWidthPx = colWCrossRef,
                splitWidthPx = colWSplit,
                onBookWidthChange = { update -> colWBook = update(colWBook) },
                onChapterWidthChange = { update -> colWChapter = update(colWChapter) },
                onCrossRefWidthChange = { update -> colWCrossRef = update(colWCrossRef) },
                onSplitWidthChange = { update -> colWSplit = update(colWSplit) },
                onSaveColumnWidths = ::saveColWidths,
                onSaveCrossRefWidth = ::saveColWCrossRef,
                onSaveSplitWidth = ::saveColWSplit,
                crossRefs = crossRefs,
                crossRefsDocked = crossRefsDocked,
                crossRefCountLabel = { count -> crossRefCountStr.format(count) },
                crossRefPopoverTitle = { label, size -> crossRefPopoverTitleStr.format(label, size) },
                onOpenCrossRef = { row -> openCrossRef(viewModel, row) },
                onGoLiveCrossRef = { row -> goLiveCrossRef(viewModel, row) },
                onScheduleCrossRef = { row -> scheduleCrossRef(viewModel, row) },
                onDockCrossRefs = {
                    onSettingsChange { s -> withBibleCrossReferencePanel(s, true) }
                    crossRefs.closePopover()
                    focusRequester.requestFocus()
                },
                onUndockCrossRefs = {
                    onSettingsChange { s -> withBibleCrossReferencePanel(s, false) }
                    focusRequester.requestFocus()
                },
                onDismissPopover = { crossRefs.closePopover(); focusRequester.requestFocus() },
                onRefsChipClicked = { index -> refsChipClicked(viewModel, index) },
                onBookSelected = { index -> selectFilteredBook(viewModel, index) },
                onChapterSelected = { index ->
                    filteredChapters.getOrNull(index)?.toIntOrNull()?.let(viewModel::selectChapter)
                },
                onVerseSelected = { index -> clickFilteredVerse(viewModel, index) },
                onVerseCtrlClicked = { index -> withVerseIndex(index, viewModel::ctrlClickVerse) },
                onVerseShiftClicked = { index -> withVerseIndex(index, viewModel::shiftClickVerse) },
                onVerseRightClicked = { index -> withVerseIndex(index, viewModel::selectVerse) },
                onVerseDoubleClicked = { goLiveWithHistory(viewModel); focusRequester.requestFocus() },
                onCopyVerse = { copySelectedVerse() },
                onAddToSchedule = { scheduleCurrentVerse(viewModel) },
                translationTitle = viewModel.primaryBible.value?.getBibleTitle().orEmpty(),
                isSplitActive = isSplitActive,
                liveChapterVerses = liveChapterVerses,
                liveVerseNumbers = liveVerseNumbers,
                liveHeading = if (liveBookName.isBlank()) "" else "$liveBookName $liveChapterNum",
                onLiveVerseClicked = { verseNum -> liveVerseClicked(viewModel, verseNum) },
                onLiveVerseDoubleClicked = liveDoubleClick(viewModel),
                verseHeader = { showLabel -> BibleTabVerseHeader(viewModel, showLabel) },
                leadingColumn = bibleListColumn(viewModel, showBibleList),
                dockLayout = appSettings.bibleLayout,
                dockStyle = appSettings.panelLayoutStyle,
                onDockLayoutChange = { saveBibleDockLayout(it) },
                webSearchPanel = { modifier -> BibleTabWebSearch(viewModel, modifier) },
                historyPanel = { modifier -> BibleTabHistory(viewModel, modifier) },
            )
        }
    }
}

@Composable
private fun BibleTabScope.BibleTabVerseHeader(viewModel: BibleViewModel, showLabel: Boolean) {
    BibleVerseHeader(
        showLabel = showLabel,
        leftOff = leftOffNote(),
        crossRefsVisible = crossRefsAvailable,
        crossRefsDocked = crossRefsDocked,
        holdAvailable = bibleOutput != null && !splitBrowseMode,
        holdLive = bibleOutput?.bibleHold?.value ?: false,
        sttToggleVisible = appSettings.sttSettings.lastConnectedUrl.isNotBlank() &&
            appSettings.sttSettings.lastConnectedUrl == appSettings.sttSettings.serverUrl &&
            sttManager != null,
        sttConnected = sttConnected,
        translations = appSettings.bibleSettings.translationList(),
        storageDirectory = appSettings.bibleSettings.storageDirectory,
        translationSelectionKey = translationSelectionKey,
        onCrossReferencesToggle = { toggleCrossReferences() },
        onHoldLiveToggle = { toggleHoldLive() },
        onSttToggle = { toggleStt() },
        onSwapTranslations = {
            onSettingsChange { s -> s.swapBibleTranslations() }
            focusRequester.requestFocus()
        },
        onMoveTranslation = { index, offset ->
            onSettingsChange { app -> app.moveBibleTranslation(index, offset) }
            focusRequester.requestFocus()
        },
        onAddToSchedule = { scheduleCurrentVerse(viewModel) },
        onGoLive = { goLiveWithHistory(viewModel); focusRequester.requestFocus() },
    )
}

/** The search mode that matches whole words only; 0 is Contains phrase. */
private const val MODE_EXACT_MATCH = 1
