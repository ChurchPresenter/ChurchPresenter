package org.churchpresenter.songs

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.churchpresenter.core.models.songs.LyricSection
import org.churchpresenter.core.models.songs.MAX_SONG_TRANSLATIONS
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_add
import org.churchpresenter.icons.generated.resources.ic_edit
import org.churchpresenter.icons.generated.resources.ic_folder
import org.churchpresenter.icons.generated.resources.ic_playlist_add
import org.churchpresenter.icons.generated.resources.ic_settings
import org.churchpresenter.icons.generated.resources.ic_storage_songs
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.settings.languageDisplayOrder
import org.churchpresenter.settings.languageLabel
import org.churchpresenter.settings.operatorSongSettings
import org.churchpresenter.settings.panelLanguageSlots
import org.churchpresenter.sharedui.composables.EmptyStateButton
import org.churchpresenter.sharedui.composables.EmptyStateContent
import org.churchpresenter.sharedui.composables.EmptyStateSecondaryButton
import org.churchpresenter.sharedui.composables.FocusHintBanner
import org.churchpresenter.sharedui.composables.FocusLostBanner
import org.churchpresenter.sharedui.composables.FocusLostRescueState
import org.churchpresenter.sharedui.composables.OrderEntry
import org.churchpresenter.sharedui.composables.OrderRename
import org.churchpresenter.sharedui.composables.OrderSelector
import org.churchpresenter.sharedui.composables.OrderShown
import org.churchpresenter.sharedui.composables.SearchKeyboardBanner
import org.churchpresenter.sharedui.composables.SectionLabelRow
import org.churchpresenter.sharedui.composables.bibleListCard
import org.churchpresenter.sharedui.composables.bibleRowColors
import org.churchpresenter.sharedui.composables.finalPassCombinedClickable
import org.churchpresenter.sharedui.composables.initialPassCombinedClickable
import org.churchpresenter.sharedui.composables.rememberRowHover
import org.churchpresenter.sharedui.composables.rowPad
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.defaultSongLanguageName
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.sharedui.utils.labelOrUnbound
import org.churchpresenter.sharedui.utils.sectionLabelOf
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.add_to_schedule
import org.churchpresenter.strings.generated.resources.edit_song
import org.churchpresenter.strings.generated.resources.go_live
import org.churchpresenter.strings.generated.resources.move_language_down
import org.churchpresenter.strings.generated.resources.move_language_up
import org.churchpresenter.strings.generated.resources.no_lyrics_available
import org.churchpresenter.strings.generated.resources.profile_box_languages
import org.churchpresenter.strings.generated.resources.song_add_translation
import org.churchpresenter.strings.generated.resources.song_language_name_hint
import org.churchpresenter.strings.generated.resources.song_language_panel_hint
import org.churchpresenter.strings.generated.resources.song_language_panel_shown
import org.churchpresenter.strings.generated.resources.song_language_places_subtitle
import org.churchpresenter.strings.generated.resources.song_title_slide
import org.churchpresenter.strings.generated.resources.song_translation_label
import org.churchpresenter.strings.generated.resources.songs_browse_paused_hint
import org.churchpresenter.strings.generated.resources.songs_empty_body
import org.churchpresenter.strings.generated.resources.songs_empty_choose_folder
import org.churchpresenter.strings.generated.resources.songs_empty_folder_dialog
import org.churchpresenter.strings.generated.resources.songs_empty_open_settings
import org.churchpresenter.strings.generated.resources.songs_empty_title
import org.churchpresenter.strings.generated.resources.tab_focus_lost
import org.churchpresenter.strings.generated.resources.title
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.DefaultAppShapes
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.io.path.absolutePathString
import org.churchpresenter.icons.generated.resources.Res as IconRes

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
    /** Moves one of the selected song's [available] languages in the install's Display order. */
    onMoveLanguage: (available: Int, index: Int, offset: Int) -> Unit = { _, _, _ -> },
    /** Names language [slot] install-wide -- blank goes back to "Language N". */
    onRenameLanguage: (slot: Int, name: String) -> Unit = { _, _ -> },
    /** Shows language [slot] in this panel, or hides it; the outputs are not affected. */
    onShowLanguageInPanel: (slot: Int, shown: Boolean) -> Unit = { _, _ -> },
    /** What the empty library's buttons do. */
    library: SongLibraryActions = SongLibraryActions(),
    /** How many songs a folder chosen from the empty library loaded; 0 once a song is picked. */
    justLoadedSongs: Int = 0,
) {
    val density = LocalDensity.current
    // Right panel — Lyrics display (fixed width, resizable via drag handle)
    Column(
        modifier = Modifier
            .width(with(density) { lyricsPanelPx.toDp() })
            .fillMaxHeight()
            .padding(top = spacing04, end = spacing04, bottom = spacing04)
            .bibleListCard(),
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
        )
        FocusLostBanner(
            focusRescue,
            stringResource(Res.string.tab_focus_lost),
            sidePadding = LYRICS_BANNER_SIDE_PADDING,
        )

        // "Back to Live" button — shown when browsing a different song than what's live.
        // Compares songId, not index/position, so this stays correct even when the live
        // song has been filtered out of the visible list by a search.
        //
        // Hidden while the Edit Song dialog (or new/delete) is open: that dialog is a separate
        // top-level window sitting in front of this panel, so the button's effect -- updating this
        // panel's own selection -- happens somewhere the user looking at the dialog cannot see,
        // and looks like it did nothing. There is nothing useful to "go back to" here until that
        // dialog closes and this panel is visible again.
        val dialogOpen = dialogs.editing != null || dialogs.creatingNew || dialogs.deleting != null
        val showBackToLive = isPresenting && live.songId != null && currentSong?.songId != live.songId
        if (showBackToLive && !dialogOpen) {
            StandardButton(
                text = backToLiveStr,
                onClick = onBackToLiveSong,
                modifier = Modifier.fillMaxWidth().padding(horizontal = spacing08, vertical = spacing04),
                intent = ButtonIntent.Critical,
            )
        }

        // Navigation hint — only in line mode, and drawn from the live bindings so a rebind is
        // reflected here. Hidden when both pairs are unbound: a sentence naming keys that do
        // nothing is worse than no hint.
        val isLineModeHint = isSongLineMode(appSettings.operatorSongSettings())
        if (isLineModeHint && lineNavHintStr.isNotEmpty()) {
            Text(
                text = lineNavHintStr,
                style = AppTheme.typography.caption,
                color = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.padding(start = spacing08, end = spacing08, bottom = spacing04),
            )
        }

        // Where the keyboard is, when it is not on the list: in the search box, where the arrow keys
        // browse and nothing reaches the screen until Go Live; or held back from stepping a song that
        // is not the live one. Clicking either does what the search ⇄ live key does.
        //
        // Sits here, directly above the words, rather than up with the rescue banner: it comes and
        // goes on every search, and higher up it would shove the Back to Live button down the panel
        // mid-service, which is the one control that must not move while something is live.
        // Only with a song to send: with none, Go Live has nothing to put up.
        if (searchFieldFocused && currentSong != null) {
            SearchKeyboardBanner(
                somethingLive = isPresenting,
                onClick = onSearchBannerClick,
                sidePadding = LYRICS_BANNER_SIDE_PADDING,
            )
        } else if (browsePausedHint && showBackToLive && !dialogOpen) {
            val shortcuts = LocalShortcuts.current
            FocusHintBanner(
                text = stringResource(
                    Res.string.songs_browse_paused_hint,
                    shortcuts.labelOrUnbound(ShortcutAction.GO_LIVE),
                    shortcuts.labelOrUnbound(ShortcutAction.SWITCH_SEARCH_LIVE),
                ),
                onClick = onBackToLiveSong,
                sidePadding = LYRICS_BANNER_SIDE_PADDING,
            )
        }

        // Lyrics content
        val noSongsLoaded = filteredSongs.isEmpty() && searchQuery.isBlank()
        if (noSongsLoaded) {
            NoSongLibrary(library)
        } else if (justLoadedSongs > 0) {
            SongsLoaded(justLoadedSongs)
        } else {
            currentSong?.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                SongNotesCard(notes, onEdit = {
                    dialogs.edit(currentSong)
                    tabFocusRequester.requestFocus()
                })
            }
            LyricsList(
                appSettings = appSettings,
                currentSong = currentSong,
                selectedSectionIndex = selectedSectionIndex,
                selectedLineIndex = selectedLineIndex,
                isPresenting = isPresenting,
                live = live,
                tabFocusRequester = tabFocusRequester,
                lyricSections = lyricSections,
                onSectionSelected = onSectionSelected,
                onLineSelected = onLineSelected,
                onPresenting = onPresenting,
                sendToPresenter = sendToPresenter,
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
) {
    val editSongStr = stringResource(Res.string.edit_song)
    val goLiveStr = stringResource(Res.string.go_live)
    val addScheduleStr = stringResource(Res.string.add_to_schedule)

    FlowRow(
        // Same inset and the same minimum height as the search row opposite it, so the two top
        // bars end level and the divider beneath them runs straight across both panes.
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = SongsTopBarMinHeight)
            .padding(start = spacing16, end = spacing16, top = spacing10, bottom = spacing08),
        horizontalArrangement = Arrangement.spacedBy(spacing06, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(spacing04, Alignment.CenterVertically),
    ) {
        SongLanguageOrder(
            currentSong,
            songSettings,
            panelHiddenLanguages,
            onMoveLanguage,
            onRenameLanguage,
            onShowLanguageInPanel,
        )

        if (currentSong != null) {
            Tooltip(text = editSongStr) {
                IconButton(
                    icon = painterResource(IconRes.drawable.ic_edit),
                    contentDescription = editSongStr,
                    onClick = {
                        dialogs.edit(currentSong)
                        tabFocusRequester.requestFocus()
                    },
                    modifier = Modifier.guideTarget(GuideTargets.EDIT_SONG),
                    hierarchy = ButtonHierarchy.Primary,
                    intent = ButtonIntent.Warning,
                )
            }
        }

        // New Song button
        Tooltip(text = newSongStr) {
            IconButton(
                icon = painterResource(IconRes.drawable.ic_add),
                contentDescription = newSongStr,
                onClick = {
                    dialogs.createNew()
                    tabFocusRequester.requestFocus()
                },
                modifier = Modifier.guideTarget(GuideTargets.NEW_SONG),
                hierarchy = ButtonHierarchy.Primary,
                intent = ButtonIntent.Warning,
            )
        }

        if (onAddToSchedule != null && currentSong != null) {
            Tooltip(text = addScheduleStr) {
                IconButton(
                    icon = painterResource(IconRes.drawable.ic_playlist_add),
                    contentDescription = addScheduleStr,
                    onClick = {
                        onAddToSchedule(
                            currentSong.number.toIntOrNull() ?: 0,
                            currentSong.title,
                            currentSong.songbook,
                            currentSong.songId,
                        )
                        tabFocusRequester.requestFocus()
                    },
                    // Tagged because "Add to Schedule" is the right name for several controls
                    // here — this one, the per-row buttons and the favourites panel's — and only
                    // this one adds the *selected* song. The name is shared on purpose; the tag
                    // is how a test says which of them it means.
                    modifier = Modifier.testTag(SONGS_ADD_SELECTED_TAG)
                        .guideTarget(GuideTargets.SONGS_ADD_TO_SCHEDULE),
                    hierarchy = ButtonHierarchy.Primary,
                    intent = ButtonIntent.Neutral,
                )
            }
        }

        Tooltip(text = goLiveStr, shortcut = LocalShortcuts.current.label(ShortcutAction.GO_LIVE).ifEmpty { null }) {
            IconButton(
                icon = Icons.Default.Tv,
                contentDescription = goLiveStr,
                onClick = {
                    sendToPresenter(true)
                    onPresenting(Presenting.LYRICS)
                    tabFocusRequester.requestFocus()
                },
                enabled = hasSongSelected,
                hierarchy = ButtonHierarchy.Primary,
            )
        }
    }
}

/** What the empty library's buttons do: save a chosen song folder, and open Settings. */
internal class SongLibraryActions(
    val onChooseFolder: (folder: String) -> Unit = {},
    val onOpenSettings: () -> Unit = {},
)

/** Empty state: no song library yet, with the folder one click away. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoSongLibrary(library: SongLibraryActions) {
    val scope = rememberCoroutineScope()
    val dialogTitle = stringResource(Res.string.songs_empty_folder_dialog)
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        EmptyStateContent(
            icon = IconRes.drawable.ic_storage_songs,
            neutral = false,
            title = stringResource(Res.string.songs_empty_title),
            body = stringResource(Res.string.songs_empty_body),
        ) {
            // Side by side where they fit; one under the other in a narrow panel.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing08, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(spacing08),
            ) {
                EmptyStateButton(stringResource(Res.string.songs_empty_choose_folder), IconRes.drawable.ic_folder) {
                    scope.launch {
                        val dir = FileChooser.platformInstance.chooseSingle(
                            path = null,
                            title = dialogTitle,
                            selectDirectory = true,
                            filters = emptyList(),
                        )
                        dir?.let { library.onChooseFolder(it.absolutePathString()) }
                    }
                }
                EmptyStateSecondaryButton(
                    stringResource(Res.string.songs_empty_open_settings),
                    IconRes.drawable.ic_settings,
                    library.onOpenSettings,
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
    isPresenting: Boolean,
    live: SongLiveState,
    tabFocusRequester: FocusRequester,
    lyricSections: () -> List<LyricSection>,
    onSectionSelected: (Int) -> Unit,
    onLineSelected: (Int) -> Unit,
    onPresenting: (Presenting) -> Unit,
    sendToPresenter: (goLive: Boolean) -> Unit,
) {
    if (currentSong == null) {
        NoSongSelected()
        return
    }
    Box {
        val lyricsListState = rememberLazyListState()
        val titleSlideEnabled = appSettings.operatorSongSettings().titleSlideEnabled

        LaunchedEffect(selectedSectionIndex, live.titleSlideSelected) {
            // Only as far as it takes to show the selection: a row that is already on screen stays put,
            // so a double-click's second press lands where the first did.
            if (live.titleSlideSelected) {
                lyricsListState.followLyricsEntry(0)
            } else if (selectedSectionIndex >= 0) {
                val offset = if (titleSlideEnabled) 1 else 0
                lyricsListState.followLyricsEntry(selectedSectionIndex + offset)
            }
        }

        // Get lyric sections from ViewModel — no parsing in UI
        val sections = lyricSections()
        // The languages the operator keeps in this panel, less any the song never fills.
        val columns = panelColumnSlots(
            sections,
            appSettings.panelLanguageSlots(currentSong.translationCount),
        )

        LazyColumn(
            state = lyricsListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = spacing08, end = spacing12, bottom = spacing10),
            verticalArrangement = Arrangement.spacedBy(rowPad(spacing04)),
        ) {
            // ── Title slide entry ────────────────────────────────────
            if (titleSlideEnabled && sections.isNotEmpty()) {
                item {
                    TitleSlideEntry(
                        currentSong = currentSong,
                        showSongNumber = appSettings.operatorSongSettings().titleSlideShowSongNumber,
                        isPresenting = isPresenting,
                        live = live,
                        tabFocusRequester = tabFocusRequester,
                        onPresenting = onPresenting,
                        sendToPresenter = sendToPresenter,
                    )
                }
            }

            // ── Regular lyric sections ───────────────────────────────
            if (sections.isNotEmpty()) {
                itemsIndexed(sections) { sectionIndex, section ->
                    LyricSectionEntry(
                        section = section,
                        cue = currentSong.sectionNotes.get(section.sectionKey)
                            ?.takeIf { section.slideIndex == 0 }.orEmpty(),
                        sectionIndex = sectionIndex,
                        columns = columns,
                        isPerLineMode = isSongLineMode(appSettings.operatorSongSettings()),
                        selectedSectionIndex = selectedSectionIndex,
                        selectedLineIndex = selectedLineIndex,
                        isPresenting = isPresenting,
                        live = live,
                        tabFocusRequester = tabFocusRequester,
                        onSectionSelected = onSectionSelected,
                        onLineSelected = onLineSelected,
                        onPresenting = onPresenting,
                        sendToPresenter = sendToPresenter,
                    )
                    // No separator between sections: each one opens with its own labelled
                    // chip and rule, which is what divides them now.
                }
            } else {
                item {
                    Text(
                        text = stringResource(Res.string.no_lyrics_available),
                        style = AppTheme.typography.body,
                        color = AppTheme.colors.onSurfaceVariant,
                    )
                }
            }
        }
        VerticalScrollbar(
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            adapter = rememberScrollbarAdapter(scrollState = lyricsListState),
        )
    }
}

/** The title slide, listed above the sections and styled as one more of them. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TitleSlideEntry(
    currentSong: SongItem,
    showSongNumber: Boolean,
    isPresenting: Boolean,
    live: SongLiveState,
    tabFocusRequester: FocusRequester,
    onPresenting: (Presenting) -> Unit,
    sendToPresenter: (goLive: Boolean) -> Unit,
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
    val contentColor = if (live.titleSlideSelected) colors.ink else AppTheme.colors.onSurface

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
                onClick = {
                    sendTitleSlide(isPresenting)
                    tabFocusRequester.requestFocus()
                },
                onDoubleClick = {
                    sendTitleSlide(true)
                    onPresenting(Presenting.LYRICS)
                    tabFocusRequester.requestFocus()
                },
            )
            .padding(
                start = rowPad(spacing12),
                top = rowPad(spacing10),
                end = rowPad(spacing12),
                bottom = rowPad(spacing12),
            ),
    ) {
        // Same chip the lyric sections use, so the title slide reads as
        // one more entry in the list rather than a differently-styled one.
        SectionLabelRow(
            label = stringResource(Res.string.song_title_slide),
            modifier = Modifier.padding(vertical = spacing04),
        )
        Text(
            text = titleLine,
            style = AppTheme.typography.bodyBold,
            color = contentColor,
        )
        if (creditLine.isNotBlank()) {
            Text(
                text = creditLine,
                style = AppTheme.typography.caption,
                color = contentColor.copy(alpha = 0.7f),
                modifier = Modifier.padding(top = spacing02),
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
    isPresenting: Boolean,
    live: SongLiveState,
    tabFocusRequester: FocusRequester,
    onSectionSelected: (Int) -> Unit,
    onLineSelected: (Int) -> Unit,
    onPresenting: (Presenting) -> Unit,
    sendToPresenter: (goLive: Boolean) -> Unit,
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
                    sendToPresenter(isPresenting)
                    tabFocusRequester.requestFocus()
                },
                onDoubleClick = {
                    onSectionSelected(sectionIndex)
                    live.titleSlideSelected = false
                    sendToPresenter(true)
                    onPresenting(Presenting.LYRICS)
                    tabFocusRequester.requestFocus()
                },
            )
            .padding(
                start = rowPad(spacing12),
                top = rowPad(spacing10),
                end = rowPad(spacing12),
                bottom = rowPad(spacing12),
            ),
    ) {
        // A section the song's order leaves out stays in the list, faded, so it can still be
        // clicked onto the screen when the pastor calls for it after all.
        val baseColor = if (isSelected) colors.ink else AppTheme.colors.onSurface
        val textColor = when {
            !section.skipped -> baseColor
            isSelected -> baseColor.copy(alpha = SKIPPED_SELECTED_ALPHA)
            else -> baseColor.copy(alpha = SKIPPED_ALPHA)
        }

        val activeLineIndex = if (isPerLineMode && sectionIndex == selectedSectionIndex) {
            selectedLineIndex
        } else {
            -1
        }

        // Render section header if present — the same chip the editor's
        // preview uses, so a verse is recognised the same way in both.
        section.header?.let { header ->
            Row(
                modifier = Modifier.padding(vertical = spacing04)
                    .alpha(if (section.skipped && !isSelected) SKIPPED_ALPHA else 1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing08),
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

        val lineClickHandler: ((Int) -> Unit)? = if (isPerLineMode) {
            { lineIdx ->
                onSectionSelected(sectionIndex)
                onLineSelected(lineIdx)
                live.titleSlideSelected = false
                sendToPresenter(isPresenting)
                tabFocusRequester.requestFocus()
            }
        } else {
            null
        }
        // Double-click on the words goes live too — at the clicked LINE,
        // so per-line display mode stays line-accurate (the section's own
        // double-click below the text still covers the background).
        val lineDoubleClickHandler: ((Int) -> Unit)? = if (isPerLineMode) {
            { lineIdx ->
                onSectionSelected(sectionIndex)
                onLineSelected(lineIdx)
                live.titleSlideSelected = false
                sendToPresenter(true)
                onPresenting(Presenting.LYRICS)
                tabFocusRequester.requestFocus()
            }
        } else {
            null
        }

        LyricColumns(panelLanguages, textColor, activeLineIndex, lineClickHandler, lineDoubleClickHandler)
    }
}

private val LyricSectionShape = DefaultAppShapes.section

/** The banners' side inset: the 8dp Back to Live and the lyrics sit in by. */
private val LYRICS_BANNER_SIDE_PADDING = spacing08

/**
 * The install's song languages: their names and the order every output showing more than one
 * follows. Always here, so a language can be added and named before any song is written in it --
 * the selected song's languages, every named one, and any just added to be named.
 */
@Composable
private fun SongLanguageOrder(
    currentSong: SongItem?,
    songSettings: SongSettings,
    panelHiddenLanguages: List<Int>,
    onMoveLanguage: (available: Int, index: Int, offset: Int) -> Unit,
    onRenameLanguage: (slot: Int, name: String) -> Unit,
    onShowLanguageInPanel: (slot: Int, shown: Boolean) -> Unit,
) {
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
        // As tall as the 34dp buttons beside it.
        modifier = Modifier.widthIn(min = 127.dp, max = 174.dp).height(34.dp),
    )
}

/** A section's words: one column for each language the panel keeps. */
@Composable
private fun LyricColumns(
    panelLanguages: List<List<String>>,
    textColor: Color,
    activeLineIndex: Int,
    lineClickHandler: ((Int) -> Unit)?,
    lineDoubleClickHandler: ((Int) -> Unit)?,
) {
    if (panelLanguages.size > 1) {
        Row(modifier = Modifier.fillMaxWidth()) {
            panelLanguages.forEach { languageLines ->
                Column(modifier = Modifier.weight(1f)) {
                    LyricLines(
                        languageLines,
                        textColor,
                        activeLineIndex,
                        lineClickHandler,
                        lineDoubleClickHandler,
                    )
                }
            }
        }
    } else {
        LyricLines(
            panelLanguages.first(),
            textColor,
            activeLineIndex,
            lineClickHandler,
            lineDoubleClickHandler,
        )
    }
}
