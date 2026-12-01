package org.churchpresenter.songs

import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.sharedui.composables.OrderEntry
import org.churchpresenter.sharedui.composables.OrderRename
import org.churchpresenter.sharedui.composables.OrderSelector
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.settings.languageDisplayOrder
import org.churchpresenter.sharedui.utils.defaultSongLanguageName
import org.churchpresenter.settings.languageLabel
import org.churchpresenter.settings.panelLanguageSlots
import org.churchpresenter.sharedui.composables.OrderShown
import org.churchpresenter.strings.generated.resources.song_search_not_found
import org.churchpresenter.strings.generated.resources.song_language_panel_hint
import org.churchpresenter.strings.generated.resources.song_language_panel_shown
import org.churchpresenter.strings.generated.resources.profile_box_languages
import org.churchpresenter.strings.generated.resources.song_language_places_subtitle
import org.churchpresenter.strings.generated.resources.move_language_up
import org.churchpresenter.strings.generated.resources.move_language_down
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import org.churchpresenter.theme.AppShape
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import org.churchpresenter.theme.components.RaisedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import org.churchpresenter.sharedui.composables.SectionLabelRow
import org.churchpresenter.sharedui.composables.ActionIconButton
import org.churchpresenter.sharedui.composables.SplitBrowseChip
import org.churchpresenter.theme.liveColor
import org.churchpresenter.theme.onLiveColor
import org.churchpresenter.sharedui.composables.AddToScheduleButton
import org.churchpresenter.sharedui.composables.FocusHintBanner
import org.churchpresenter.sharedui.composables.SearchKeyboardBanner
import org.churchpresenter.sharedui.composables.SearchNotFoundBanner
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.labelOrUnbound
import org.churchpresenter.sharedui.utils.sectionLabelOf
import org.churchpresenter.sharedui.composables.FocusLostBanner
import org.churchpresenter.sharedui.composables.GoLiveButton
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import org.churchpresenter.strings.generated.resources.songs_no_db_title
import org.churchpresenter.strings.generated.resources.songs_no_db_hint
import org.churchpresenter.strings.generated.resources.songs_no_db_step
import androidx.compose.ui.unit.dp
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.add_to_schedule
import org.churchpresenter.strings.generated.resources.edit_song
import org.churchpresenter.strings.generated.resources.go_live
import org.churchpresenter.icons.generated.resources.ic_add
import org.churchpresenter.icons.generated.resources.ic_note
import org.churchpresenter.icons.generated.resources.ic_edit
import org.churchpresenter.strings.generated.resources.no_lyrics_available
import org.churchpresenter.strings.generated.resources.songs_browse_paused_hint
import org.churchpresenter.strings.generated.resources.tab_focus_lost
import org.churchpresenter.strings.generated.resources.song_title_slide
import org.churchpresenter.strings.generated.resources.title
import org.churchpresenter.strings.generated.resources.song_language_name_hint
import org.churchpresenter.strings.generated.resources.song_translation_label
import org.churchpresenter.sharedui.composables.initialPassCombinedClickable
import org.churchpresenter.sharedui.composables.finalPassCombinedClickable
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.operatorSongSettings
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.core.models.songs.LyricSection
import androidx.compose.ui.draw.alpha
import org.churchpresenter.sharedui.models.Presenting
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.sharedui.composables.FocusLostRescueState
import androidx.compose.foundation.layout.RowScope
import org.churchpresenter.sharedui.composables.bibleListCard
import org.churchpresenter.sharedui.composables.bibleRowColors
import org.churchpresenter.sharedui.composables.rememberRowHover
import org.churchpresenter.sharedui.composables.rowPad
import org.churchpresenter.strings.generated.resources.song_add_translation
import org.churchpresenter.core.models.songs.MAX_SONG_TRANSLATIONS
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf

/**
 * The lyrics panel down the right of the Songs tab.
 *
 * The actions for the selected song, then its sections and — in per-line mode — the lines within
 * them, each clickable to stage or to go live. Reads its state from the two holders and reports
 * everything else through callbacks; it owns nothing.
 */
@Composable
internal fun RowScope.SongLyricsPanel(
    lyricsPanelPx: Float,
    appSettings: AppSettings,
    filteredSongs: List<SongItem>,
    selectedSongIndex: Int,
    selectedSectionIndex: Int,
    selectedLineIndex: Int,
    searchQuery: String,
    /** True while the caret is in the song search box, which is what the hint banner below says. */
    searchFieldFocused: Boolean,
    /** True while [searchQuery] matches no song: the banner says so in yellow. */
    searchNotFound: Boolean,
    isPresenting: Boolean,
    live: SongLiveState,
    dialogs: SongDialogRequests,
    backToLiveStr: String,
    lineNavHintStr: String,
    newSongStr: String,
    focusRescue: FocusLostRescueState,
    tabFocusRequester: FocusRequester,
    lyricSections: () -> List<LyricSection>,
    onSectionSelected: (Int) -> Unit,
    onLineSelected: (Int) -> Unit,
    /** Selects the live song again, on what is up. */
    onBackToLiveSong: () -> Unit,
    /** True after a step key was held back because the selected song is not the live one. */
    browsePausedHint: Boolean,
    /** The search banner's click: the same as the search ⇄ live key. */
    onSearchBannerClick: () -> Unit,
    onAddToSchedule: ((Int, String, String, String) -> Unit)?,
    onPresenting: (Presenting) -> Unit,
    sendToPresenter: (goLive: Boolean) -> Unit,
    followSelection: () -> Unit,
    /** Moves one of the selected song's [available] languages in the install's Display order. */
    onMoveLanguage: (available: Int, index: Int, offset: Int) -> Unit = { _, _, _ -> },
    /** Names language [slot] install-wide -- blank goes back to "Language N". */
    onRenameLanguage: (slot: Int, name: String) -> Unit = { _, _ -> },
    /** Shows language [slot] in this panel, or hides it; the outputs are not affected. */
    onShowLanguageInPanel: (slot: Int, shown: Boolean) -> Unit = { _, _ -> },
    /** Turns split browse on or off -- the live song in a column of its own. Null leaves the chip out. */
    onToggleSplit: (() -> Unit)? = null,
) {
    val density = LocalDensity.current
    // Right panel — Lyrics display (fixed width, resizable via drag handle)
    Column(
        modifier = Modifier
            .width(with(density) { lyricsPanelPx.toDp() })
            .fillMaxHeight()
            .padding(top = 4.dp, end = 4.dp, bottom = 4.dp)
            .bibleListCard()
    ) {
        val currentSong = filteredSongs.getOrNull(selectedSongIndex)
        LyricsActionBar(
            currentSong = currentSong,
            hasSongSelected = currentSong != null && selectedSectionIndex >= 0,
            dialogs = dialogs,
            newSongStr = newSongStr,
            tabFocusRequester = tabFocusRequester,
            onAddToSchedule = onAddToSchedule,
            onPresenting = onPresenting,
            sendToPresenter = sendToPresenter,
            songSettings = appSettings.operatorSongSettings(),
            panelHiddenLanguages = appSettings.songPanelHiddenLanguages,
            onMoveLanguage = onMoveLanguage,
            onRenameLanguage = onRenameLanguage,
            onShowLanguageInPanel = onShowLanguageInPanel,
            splitBrowse = appSettings.songSplitBrowse,
            onToggleSplit = onToggleSplit,
        )
        // "Back to Live" button — live when browsing a different song than what's live.
        // Compares songId, not index/position, so this stays correct even when the live
        // song has been filtered out of the visible list by a search.
        //
        // Always drawn, greyed out when there is nothing to go back to: a button that came and
        // went pushed the lyrics below it down and up again each time, under the operator's eye.
        //
        // Greyed out too while the Edit Song dialog (or new/delete) is open: that dialog is a
        // separate top-level window in front of this panel, so the button's effect -- updating
        // this panel's own selection -- would happen where the user cannot see it.
        val dialogOpen = dialogs.editing != null || dialogs.creatingNew || dialogs.deleting != null
        val backToLiveEnabled =
            isPresenting && live.songId != null && currentSong?.songId != live.songId && !dialogOpen
        RaisedButton(
            shape = AppShape(6.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            onClick = onBackToLiveSong,
            enabled = backToLiveEnabled,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.liveColor)
        ) {
            Text(
                backToLiveStr,
                style = MaterialTheme.typography.labelMedium,
                color = if (backToLiveEnabled) MaterialTheme.onLiveColor else Color.Unspecified,
                maxLines = 1
            )
        }

        // Navigation hint — only in line mode, and drawn from the live bindings so a rebind is
        // reflected here. Hidden when both pairs are unbound: a sentence naming keys that do
        // nothing is worse than no hint.
        val isLineModeHint = isSongLineMode(appSettings.operatorSongSettings())
        if (isLineModeHint && lineNavHintStr.isNotEmpty()) {
            Text(
                text = lineNavHintStr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 4.dp)
            )
        }

        // Where the keyboard is, when it is not on the list: in the search box, where the arrow keys
        // browse and nothing reaches the screen until Go Live; or held back from stepping a song that
        // is not the live one. Clicking either does what the search ⇄ live key does.
        //
        // Sits here, directly above the words, rather than up with the rescue banner: it comes and
        // goes on every search, and higher up it would shove the Back to Live button down the panel
        // mid-service, which is the one control that must not move while something is live.
        // One slot, always filled: the search banner, greyed out when the caret is elsewhere, or the
        // paused-browse hint in its place -- so neither coming nor going moves the words below.
        if (focusRescue.bannerVisible) {
            FocusLostBanner(focusRescue, stringResource(Res.string.tab_focus_lost))
        } else if (!searchFieldFocused && browsePausedHint && backToLiveEnabled) {
            val shortcuts = LocalShortcuts.current
            FocusHintBanner(
                text = stringResource(
                    Res.string.songs_browse_paused_hint,
                    shortcuts.labelOrUnbound(ShortcutAction.GO_LIVE),
                    shortcuts.labelOrUnbound(ShortcutAction.SWITCH_SEARCH_LIVE),
                ),
                onClick = onBackToLiveSong,
            )
        } else if (searchNotFound) {
            SearchNotFoundBanner(stringResource(Res.string.song_search_not_found, searchQuery.trim()))
        } else {
            SearchKeyboardBanner(
                somethingLive = isPresenting,
                onClick = onSearchBannerClick,
                active = searchFieldFocused,
            )
        }

        // Lyrics content
        val noSongsLoaded = filteredSongs.isEmpty() && searchQuery.isBlank()
        if (noSongsLoaded) {
            NoSongDatabaseCard()
        } else {
            currentSong?.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                SongNotesCard(notes, onEdit = { dialogs.edit(currentSong); tabFocusRequester.requestFocus() })
            }
            LyricsList(
                appSettings = appSettings,
                currentSong = currentSong,
                selectedSectionIndex = selectedSectionIndex,
                selectedLineIndex = selectedLineIndex,
                live = live,
                tabFocusRequester = tabFocusRequester,
                lyricSections = lyricSections,
                onSectionSelected = onSectionSelected,
                onLineSelected = onLineSelected,
                onPresenting = onPresenting,
                sendToPresenter = sendToPresenter,
                followSelection = followSelection,
            )
        }
    }
}

/** Header row with action buttons — switches to icon-only when width is tight. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LyricsActionBar(
    currentSong: SongItem?,
    hasSongSelected: Boolean,
    dialogs: SongDialogRequests,
    newSongStr: String,
    tabFocusRequester: FocusRequester,
    onAddToSchedule: ((Int, String, String, String) -> Unit)?,
    onPresenting: (Presenting) -> Unit,
    sendToPresenter: (goLive: Boolean) -> Unit,
    songSettings: SongSettings,
    panelHiddenLanguages: List<Int>,
    onMoveLanguage: (available: Int, index: Int, offset: Int) -> Unit,
    onRenameLanguage: (slot: Int, name: String) -> Unit,
    onShowLanguageInPanel: (slot: Int, shown: Boolean) -> Unit,
    splitBrowse: Boolean = false,
    onToggleSplit: (() -> Unit)? = null,
) {
    val editSongStr    = stringResource(Res.string.edit_song)
    val goLiveStr      = stringResource(Res.string.go_live)
    val addScheduleStr = stringResource(Res.string.add_to_schedule)

    FlowRow(
        // Same inset and the same minimum height as the search row opposite it, so the two top
        // bars end level and the divider beneath them runs straight across both panes.
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = SongsTopBarMinHeight)
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        // The install's song languages: their names and the order every output showing more than one
        // follows. Always here, so a language can be added and named before any song is written in
        // it -- the selected song's languages, every named one, and any just added to be named.
        val songLanguages = currentSong?.let { 1 + it.extraTranslations().size } ?: 1
        val named = songSettings.languageNames.indexOfLast { it.isNotBlank() } + 1
        var added by remember { mutableIntStateOf(0) }
        val languages = maxOf(songLanguages, named, added).coerceIn(1, MAX_SONG_TRANSLATIONS)
        OrderSelector(
            label = stringResource(Res.string.profile_box_languages),
            entries = songSettings.languageDisplayOrder()
                .filter { it < languages }
                .map { slot ->
                    OrderEntry(
                        key = slot.toString(),
                        name = songSettings.languageLabel(slot),
                        placeholder = defaultSongLanguageName(slot),
                        shown = slot !in panelHiddenLanguages,
                    )
                },
            subtitle = stringResource(Res.string.song_language_places_subtitle),
            moveUpLabel = stringResource(Res.string.move_language_up),
            moveDownLabel = stringResource(Res.string.move_language_down),
            onMove = { index, offset -> onMoveLanguage(languages, index, offset) },
            rename = OrderRename(
                label = stringResource(Res.string.song_translation_label),
                hint = stringResource(Res.string.song_language_name_hint),
                onRename = { key, name -> onRenameLanguage(key.toInt(), name) },
                addLabel = stringResource(Res.string.song_add_translation),
                onAdd = { added = languages + 1 }.takeIf { languages < MAX_SONG_TRANSLATIONS },
            ),
            shown = OrderShown(
                label = stringResource(Res.string.song_language_panel_shown),
                hint = stringResource(Res.string.song_language_panel_hint),
                onToggle = { key, shown -> onShowLanguageInPanel(key.toInt(), shown) },
            ),
            modifier = Modifier.widthIn(min = 127.dp, max = 174.dp),
        )

        if (onToggleSplit != null) SplitBrowseChip(splitBrowse) { onToggleSplit(); tabFocusRequester.requestFocus() }

        if (currentSong != null) {
            ActionIconButton(
                onClick = { dialogs.edit(currentSong); tabFocusRequester.requestFocus() },
                tooltipText = editSongStr,
                painter = painterResource(IconRes.drawable.ic_edit),
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary,
                modifier = Modifier.guideTarget(GuideTargets.EDIT_SONG),
            )
        }

        // New Song button
        ActionIconButton(
            onClick = { dialogs.createNew(); tabFocusRequester.requestFocus() },
            tooltipText = newSongStr,
            painter = painterResource(IconRes.drawable.ic_add),
            containerColor = MaterialTheme.colorScheme.tertiary,
            contentColor = MaterialTheme.colorScheme.onTertiary,
            modifier = Modifier.guideTarget(GuideTargets.NEW_SONG),
        )

        if (onAddToSchedule != null && currentSong != null) {
            AddToScheduleButton(
                onClick = {
                    onAddToSchedule(
                        currentSong.number.toIntOrNull() ?: 0,
                        currentSong.title,
                        currentSong.songbook,
                        currentSong.songId,
                    )
                    tabFocusRequester.requestFocus()
                },
                tooltipText = addScheduleStr,
                // Tagged because "Add to Schedule" is the right name for several controls
                // here — this one, the per-row buttons and the favourites panel's — and only
                // this one adds the *selected* song. The name is shared on purpose; the tag
                // is how a test says which of them it means.
                modifier = Modifier.testTag(SONGS_ADD_SELECTED_TAG)
                    .guideTarget(GuideTargets.SONGS_ADD_TO_SCHEDULE)
            )
        }

        GoLiveButton(
            onClick = { sendToPresenter(true); onPresenting(Presenting.LYRICS); tabFocusRequester.requestFocus() },
            enabled = hasSongSelected,
            tooltipText = goLiveStr,
            showsShortcut = true,
        )
    }
}

/** Empty state: no song database configured. */
@Composable
private fun NoSongDatabaseCard() {
    Box(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 320.dp),
            shape = MaterialTheme.shapes.large,
            tonalElevation = 3.dp,
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(IconRes.drawable.ic_note),
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                )
                Text(
                    text = stringResource(Res.string.songs_no_db_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = stringResource(Res.string.songs_no_db_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(Res.string.songs_no_db_step),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/** The normal lyrics view: the optional title slide entry, then one entry per section. */
@Composable
private fun LyricsList(
    appSettings: AppSettings,
    currentSong: SongItem?,
    selectedSectionIndex: Int,
    selectedLineIndex: Int,
    live: SongLiveState,
    tabFocusRequester: FocusRequester,
    lyricSections: () -> List<LyricSection>,
    onSectionSelected: (Int) -> Unit,
    onLineSelected: (Int) -> Unit,
    onPresenting: (Presenting) -> Unit,
    sendToPresenter: (goLive: Boolean) -> Unit,
    /** A click's send: the selection while it follows the screen, nothing in split browse. */
    followSelection: () -> Unit,
) {
    Box {
        val lyricsListState = rememberLazyListState()
        val titleSlideEnabled = appSettings.operatorSongSettings().titleSlideEnabled

        LaunchedEffect(selectedSectionIndex, live.titleSlideSelected) {
            // Only as far as it takes to show the selection: a row that is already on screen stays put,
            // so a double-click's second press lands where the first did.
            if (live.titleSlideSelected) {
                lyricsListState.followLyricsEntry(0)
            } else if (selectedSectionIndex >= 0) {
                val offset = if (titleSlideEnabled && currentSong != null) 1 else 0
                lyricsListState.followLyricsEntry(selectedSectionIndex + offset)
            }
        }

        // Get lyric sections from ViewModel — no parsing in UI
        val sections = if (currentSong != null) lyricSections() else emptyList()
        // The languages the operator keeps in this panel, less any the song never fills.
        val columns = panelColumnSlots(
            sections,
            appSettings.panelLanguageSlots(currentSong?.translationCount ?: 1),
        )

        LazyColumn(
            state = lyricsListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 8.dp, end = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(rowPad(4.dp)),
        ) {
            // ── Title slide entry ────────────────────────────────────
            if (titleSlideEnabled && currentSong != null && sections.isNotEmpty()) {
                item {
                    TitleSlideEntry(
                        currentSong = currentSong,
                        showSongNumber = appSettings.operatorSongSettings().titleSlideShowSongNumber,
                        live = live,
                        tabFocusRequester = tabFocusRequester,
                        onPresenting = onPresenting,
                        sendToPresenter = sendToPresenter,
                        followSelection = followSelection,
                    )
                }
            }

            // ── Regular lyric sections ───────────────────────────────
            if (sections.isNotEmpty()) {
                itemsIndexed(sections) { sectionIndex, section ->
                    LyricSectionEntry(
                        section = section,
                        cue = currentSong?.sectionNotes?.get(section.sectionKey)
                            ?.takeIf { section.slideIndex == 0 }.orEmpty(),
                        sectionIndex = sectionIndex,
                        columns = columns,
                        isPerLineMode = isSongLineMode(appSettings.operatorSongSettings()),
                        selectedSectionIndex = selectedSectionIndex,
                        selectedLineIndex = selectedLineIndex,
                        live = live,
                        tabFocusRequester = tabFocusRequester,
                        onSectionSelected = onSectionSelected,
                        onLineSelected = onLineSelected,
                        onPresenting = onPresenting,
                        sendToPresenter = sendToPresenter,
                        followSelection = followSelection,
                    )
                    // No separator between sections: each one opens with its own labelled
                    // chip and rule, which is what divides them now.
                }
            } else {
                item {
                    Text(
                        text = stringResource(Res.string.no_lyrics_available),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        VerticalScrollbar(
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            adapter = rememberScrollbarAdapter(scrollState = lyricsListState)
        )
    }
}

/** The title slide, listed above the sections and styled as one more of them. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TitleSlideEntry(
    currentSong: SongItem,
    showSongNumber: Boolean,
    live: SongLiveState,
    tabFocusRequester: FocusRequester,
    onPresenting: (Presenting) -> Unit,
    sendToPresenter: (goLive: Boolean) -> Unit,
    /** A click's send: the selection while it follows the screen, nothing in split browse. */
    followSelection: () -> Unit,
) {
    val titleLine = songTitleLine(currentSong, showSongNumber)
    val creditLine = songCreditLine(currentSong)

    // Selecting it, then the same push every section takes -- so Go Live and
    // the arrow keys afterwards see the title slide, not verse 1.
    fun sendTitleSlide(goLive: Boolean) {
        live.titleSlideSelected = true
        sendToPresenter(goLive)
    }

    val (hover, hovered) = rememberRowHover()
    val colors = bibleRowColors(live.titleSlideSelected, hovered)
    val contentColor = if (live.titleSlideSelected) colors.ink else MaterialTheme.colorScheme.onSurface

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(LyricSectionShape)
            .background(colors.background)
            .hoverable(hover)
            .initialPassCombinedClickable(
                // Clicking in this pane also takes the keyboard back: it is
                // the operator saying "I am working here now", and a caret left
                // in the search box means the verse keys still do nothing.
                onClick = { live.titleSlideSelected = true; followSelection(); tabFocusRequester.requestFocus() },
                onDoubleClick = {
                    sendTitleSlide(true)
                    onPresenting(Presenting.LYRICS)
                    tabFocusRequester.requestFocus()
                }
            )
            .padding(start = rowPad(14.dp), top = rowPad(10.dp), end = rowPad(14.dp), bottom = rowPad(12.dp))
    ) {
        // Same chip the lyric sections use, so the title slide reads as
        // one more entry in the list rather than a differently-styled one.
        SectionLabelRow(
            label = stringResource(Res.string.song_title_slide),
            modifier = Modifier.padding(vertical = 4.dp),
        )
        Text(
            text = titleLine,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = contentColor
        )
        if (creditLine.isNotBlank()) {
            Text(
                text = creditLine,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.7f),
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

/** One lyric section: its label chip, then its lines — clickable per line in per-line mode. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LyricSectionEntry(
    section: LyricSection,
    cue: String,
    sectionIndex: Int,
    columns: List<Int>,
    isPerLineMode: Boolean,
    selectedSectionIndex: Int,
    selectedLineIndex: Int,
    live: SongLiveState,
    tabFocusRequester: FocusRequester,
    onSectionSelected: (Int) -> Unit,
    onLineSelected: (Int) -> Unit,
    onPresenting: (Presenting) -> Unit,
    sendToPresenter: (goLive: Boolean) -> Unit,
    /** A click's send: the selection while it follows the screen, nothing in split browse. */
    followSelection: () -> Unit,
) {
    val isSelected = !live.titleSlideSelected && sectionIndex == selectedSectionIndex
    val (hover, hovered) = rememberRowHover()
    val colors = bibleRowColors(isSelected, hovered)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(LyricSectionShape)
            .background(colors.background)
            .hoverable(hover)
            .finalPassCombinedClickable(
                onClick = {
                    onSectionSelected(sectionIndex)
                    live.titleSlideSelected = false
                    followSelection()
                    tabFocusRequester.requestFocus()
                },
                onDoubleClick = {
                    onSectionSelected(sectionIndex)
                    live.titleSlideSelected = false
                    sendToPresenter(true)
                    onPresenting(Presenting.LYRICS)
                    tabFocusRequester.requestFocus()
                }
            )
            .padding(start = rowPad(14.dp), top = rowPad(10.dp), end = rowPad(14.dp), bottom = rowPad(12.dp))
    ) {
        // A section the song's order leaves out stays in the list, faded, so it can still be
        // clicked onto the screen when the pastor calls for it after all.
        val baseColor = if (isSelected) colors.ink else MaterialTheme.colorScheme.onSurface
        val textColor = when {
            !section.skipped -> baseColor
            isSelected -> baseColor.copy(alpha = SKIPPED_SELECTED_ALPHA)
            else -> baseColor.copy(alpha = SKIPPED_ALPHA)
        }

        val activeLineIndex = if (isPerLineMode && sectionIndex == selectedSectionIndex)
            selectedLineIndex else -1

        // Render section header if present — the same chip the editor's
        // preview uses, so a verse is recognised the same way in both.
        section.header?.let { header ->
            Row(
                modifier = Modifier.padding(vertical = 4.dp)
                    .alpha(if (section.skipped && !isSelected) SKIPPED_ALPHA else 1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SectionLabelRow(
                    label = sectionLabelOf(header),
                    modifier = Modifier.weight(1f),
                    slideIndex = section.slideIndex,
                    slideCount = section.slideCount,
                )
                if (cue.isNotBlank()) SectionCueChip(section.sectionKey, cue)
            }
        }

        // The languages the operator keeps in this panel -- every one unless some are hidden from
        // its Languages menu. What an output shows is that output's business, not this list's.
        val panelLanguages = panelColumnLines(section, columns)

        val lineClickHandler: ((Int) -> Unit)? = if (isPerLineMode) { lineIdx ->
            onSectionSelected(sectionIndex)
            onLineSelected(lineIdx)
            live.titleSlideSelected = false
            followSelection()
            tabFocusRequester.requestFocus()
        } else null
        // Double-click on the words goes live too — at the clicked LINE,
        // so per-line display mode stays line-accurate (the section's own
        // double-click below the text still covers the background).
        val lineDoubleClickHandler: ((Int) -> Unit)? = if (isPerLineMode) { lineIdx ->
            onSectionSelected(sectionIndex)
            onLineSelected(lineIdx)
            live.titleSlideSelected = false
            sendToPresenter(true)
            onPresenting(Presenting.LYRICS)
            tabFocusRequester.requestFocus()
        } else null

        if (panelLanguages.size > 1) {
            Row(modifier = Modifier.fillMaxWidth()) {
                panelLanguages.forEach { languageLines ->
                    Column(modifier = Modifier.weight(1f)) {
                        LyricLines(
                            languageLines, textColor, activeLineIndex,
                            lineClickHandler, lineDoubleClickHandler,
                        )
                    }
                }
            }
        } else {
            LyricLines(
                panelLanguages.first(),
                textColor, activeLineIndex, lineClickHandler, lineDoubleClickHandler,
            )
        }
    }
}

private val LyricSectionShape = AppShape(11.dp)
