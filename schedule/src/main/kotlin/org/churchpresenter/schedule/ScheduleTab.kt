package org.churchpresenter.schedule

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import org.churchpresenter.calendar.model.UpcomingLoad
import org.churchpresenter.calendar.ScheduleServiceLink
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.theme.DefaultAppShapes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import org.churchpresenter.hosanna.composables.surface.AlertDialog
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.jetbrains.compose.resources.getString
import org.churchpresenter.strings.generated.resources.schedule_add_files_title
import org.churchpresenter.strings.generated.resources.tooltip_open_schedule
import org.churchpresenter.strings.generated.resources.file_chooser_save_schedule
import org.churchpresenter.strings.generated.resources.file_filter_schedule
import org.churchpresenter.strings.generated.resources.autosave_restore_confirm
import org.churchpresenter.strings.generated.resources.autosave_restore_discard
import org.churchpresenter.strings.generated.resources.autosave_restore_message
import org.churchpresenter.strings.generated.resources.autosave_restore_title
import kotlinx.coroutines.launch
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.calendar.model.planDrift
import kotlinx.coroutines.delay
import org.churchpresenter.calendar.model.scheduleClocks
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.sharedui.models.Presenting
import org.jetbrains.compose.resources.stringResource
import java.nio.file.Path
import java.text.SimpleDateFormat
import java.util.Date
import org.churchpresenter.calendar.model.RowClock
import org.churchpresenter.calendar.model.PlanDrift
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent

/** How often the live row's behind/ahead badge is re-reckoned. */
private const val DRIFT_TICK_MS = 1_000L

/** Matches the app's other toasts, which clear themselves rather than wait to be dismissed. */
private const val SKIPPED_FILES_DISMISS_MS = 6_000L

/** Test handle for the message naming what a drop could not add. */
internal const val SCHEDULE_SKIPPED_FILES_TAG = "schedule_skipped_files"

private const val ZOOM_DEFAULT = 100

internal val CARD_SHAPE = DefaultAppShapes.panel

internal object ScheduleToolbarTags {
    const val UNDO = "schedule_undo"
    const val REDO = "schedule_redo"
    const val RESET_PROGRESS = "schedule_reset_progress"
    const val OPTIONS = "schedule_options"
    const val OPTIONS_LEGACY_ACTIONS = "schedule_options_legacy_actions"
    const val OPTIONS_THUMBNAILS = "schedule_options_thumbnails"
    const val OPTIONS_HIGHLIGHT_LIVE = "schedule_options_highlight_live"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleTab(
    modifier: Modifier = Modifier,

    scheduleViewModel: ScheduleViewModel? = null,
    onPresenting: (Presenting) -> Unit = { Presenting.NONE },
    onItemClick: (ScheduleItem) -> Unit = {},
    onEditLabel: (ScheduleItem.LabelItem) -> Unit = {},
    onPresentSong: ((ScheduleItem.SongItem) -> Unit)? = null,
    onPresentBible: ((ScheduleItem.BibleVerseItem) -> Unit)? = null,
    onPresentPresentation: ((ScheduleItem.PresentationItem) -> Unit)? = null,
    onPresentPictures: ((ScheduleItem.PictureItem) -> Unit)? = null,
    onPresentMedia: ((ScheduleItem.MediaItem) -> Unit)? = null,
    onPresentAnnouncement: ((ScheduleItem.AnnouncementItem) -> Unit)? = null,
    onPresentLowerThird: ((ScheduleItem.LowerThirdItem) -> Unit)? = null,
    onPresentWebsite: ((ScheduleItem.WebsiteItem) -> Unit)? = null,
    onPresentDictionary: ((ScheduleItem.DictionaryItem) -> Unit)? = null,
    onPresentScene: ((ScheduleItem.SceneItem) -> Unit)? = null,
    onPresentCue: ((ScheduleItem.CueItem) -> Unit)? = null,
    onActionsReady: (ScheduleTabActions) -> Unit = {},
    onSelectedItemChanged: (String?) -> Unit = {},
    onScheduleChanged: ((List<ScheduleItem>) -> Unit)? = null,
    onAddLabel: () -> Unit = {},
    /** The planned service the calendar will load here by itself next -- announced under Add Files. */
    upcomingServiceLoad: UpcomingLoad? = null,
    /** Loads [upcomingServiceLoad] now: into a cleared Schedule, or after what is there. */
    onLoadServiceNow: (replace: Boolean) -> Unit = {},
    /** The planned service these rows came from, offered a save when they have changed. */
    scheduleService: ScheduleServiceLink? = null,
    onSaveScheduleToCalendar: () -> Unit = {},
    /** Offers to put a Schedule built here by hand on the calendar; null where there is no calendar. */
    onAddScheduleToCalendar: (() -> Unit)? = null,
    itemZoomPercent: Int = ZOOM_DEFAULT,
    onItemZoomChange: (Int) -> Unit = {},
    legacyRowActions: Boolean = false,
    onLegacyRowActionsChange: (Boolean) -> Unit = {},
    /** Rows show a picture of what they are, where the app has one (#1050). */
    showThumbnails: Boolean = false,
    onShowThumbnailsChange: (Boolean) -> Unit = {},
    /** Whether a row is still what the outputs show -- the app knows; see `liveMark` (#1049). */
    isOnAir: (ScheduleItem) -> Boolean = { false },
    /** Mark the row that is on screen. */
    highlightLive: Boolean = false,
    onHighlightLiveChange: (Boolean) -> Unit = {},
    hiddenToolbarButtons: Set<String> = emptySet(),
    onToggleToolbarButton: (ScheduleToolbarButton) -> Unit = {},
    /** The buttons on each item the operator has turned off, and the menu's switch for each. */
    rowButtons: ScheduleRowButtons = ScheduleRowButtons(),
    toolbarIconSize: ScheduleToolbarIconSize = ScheduleToolbarIconSize.SMALL,
    onToolbarIconSizeChange: (ScheduleToolbarIconSize) -> Unit = {},
    /** The Planning Center import dialog, which the app supplies; shown while `isVisible`. */
    planningCenterImport: @Composable (isVisible: Boolean, onDismiss: () -> Unit) -> Unit = { _, _ -> },
) {
    val onScheduleChangedState = rememberUpdatedState(onScheduleChanged)

    val viewModel = scheduleViewModel ?: remember {
        ScheduleViewModel(onScheduleChanged = { items -> onScheduleChangedState.value?.invoke(items) })
    }
    // A view model the tab made is the tab's to dispose; one passed in belongs to its caller.
    DisposableEffect(viewModel) { onDispose { if (scheduleViewModel == null) viewModel.dispose() } }
    viewModel.openFailure?.let { failure -> ScheduleOpenFailedDialog(failure) { viewModel.openFailure = null } }
    ScheduleAutoRestorePrompt(viewModel)
    val files = rememberScheduleFileCommands(viewModel)

    LaunchedEffect(Unit) {
        onActionsReady(viewModel.tabActions(files))
    }

    LaunchedEffect(viewModel.selectedItemId) {
        onSelectedItemChanged(viewModel.selectedItemId)
    }

    val scheduleItems = viewModel.scheduleItems
    var showPlanningCenterImport by remember { mutableStateOf(false) }
    val density = scheduleDensityFor(itemZoomPercent)
    val fileDrop = rememberScheduleFileDrop(viewModel)

    // The item buttons the operator has turned off, read by each row and by the options menu.
    CompositionLocalProvider(LocalScheduleRowButtons provides rowButtons) {
    Column(modifier = modifier.fillMaxSize()) {
        ScheduleHeader(
            itemCount = scheduleItems.count { it !is ScheduleItem.LabelItem },
            density = density,
            onZoomOut = { onItemZoomChange(scheduleZoomOut(itemZoomPercent)) },
            onZoomIn = { onItemZoomChange(scheduleZoomIn(itemZoomPercent)) },
            canZoomOut = scheduleCanZoomOut(itemZoomPercent),
            canZoomIn = scheduleCanZoomIn(itemZoomPercent),
            onNewSchedule = { viewModel.newSchedule() },
            onOpenSchedule = files.open,
            onSaveSchedule = files.save,
            canUndo = viewModel.canUndo,
            canRedo = viewModel.canRedo,
            onUndo = { viewModel.undo() },
            onRedo = { viewModel.redo() },
            onAddLabel = onAddLabel,
            onImportPlanningCenter = { showPlanningCenterImport = true },
            onOpenCalendar = LocalOpenCalendar.current,
            onClearSchedule = { viewModel.clearSchedule() },
            canClear = scheduleItems.isNotEmpty(),
            legacyRowActions = legacyRowActions,
            onLegacyRowActionsChange = onLegacyRowActionsChange,
            showThumbnails = showThumbnails,
            onShowThumbnailsChange = onShowThumbnailsChange,
            highlightLive = highlightLive,
            onHighlightLiveChange = onHighlightLiveChange,
            canResetProgress = viewModel.progress.doneIds.isNotEmpty(),
            onResetProgress = { viewModel.resetProgress() },
            hiddenButtons = hiddenToolbarButtons,
            onToggleButton = onToggleToolbarButton,
            toolbarIconSize = toolbarIconSize,
            onToolbarIconSizeChange = onToolbarIconSizeChange
        )

        ScheduleRowList(
            viewModel = viewModel,
            look = rememberRowLook(
                viewModel, density, legacyRowActions, showThumbnails,
                liveMark = if (highlightLive) liveMark(scheduleItems, viewModel.liveRowId, isOnAir) else null,
            ),
            onRowClick = { item ->
                viewModel.selectItem(item.id)
                onItemClick(item)
            },
            onPresent = { item ->
                viewModel.presentItem(
                    item = item,
                    onPresenting = onPresenting,
                    onPresentSong = onPresentSong,
                    onPresentBible = onPresentBible,
                    onPresentPresentation = onPresentPresentation,
                    onPresentPictures = onPresentPictures,
                    onPresentMedia = onPresentMedia,
                    onPresentAnnouncement = onPresentAnnouncement,
                    onPresentLowerThird = onPresentLowerThird,
                    onPresentWebsite = onPresentWebsite,
                    onPresentDictionary = onPresentDictionary,
                    onPresentScene = onPresentScene,
                    onPresentCue = onPresentCue,
                )
            },
            onEditLabel = onEditLabel,
            fileDrop = fileDrop,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )

        ScheduleTabFooter(
            viewModel = viewModel,
            fileDrop = fileDrop,
            upcomingServiceLoad = upcomingServiceLoad,
            onLoadServiceNow = onLoadServiceNow,
            scheduleService = scheduleService,
            onSaveScheduleToCalendar = onSaveScheduleToCalendar,
            onAddScheduleToCalendar = onAddScheduleToCalendar,
        )

        planningCenterImport(showPlanningCenterImport) { showPlanningCenterImport = false }
    }
    }
}

/** Open, Save and Save As, each launched behind its dialog with the tab's own strings. */
@Composable
private fun rememberScheduleFileCommands(viewModel: ScheduleViewModel): ScheduleFileCommands {
    val scope = rememberCoroutineScope()
    val strSaveScheduleAs = rememberUpdatedState(stringResource(Res.string.file_chooser_save_schedule))
    val strOpenSchedule   = rememberUpdatedState(stringResource(Res.string.tooltip_open_schedule))
    val strFileFilter     = rememberUpdatedState(stringResource(Res.string.file_filter_schedule))
    return remember(viewModel) {
        ScheduleFileCommands(
            open = { scope.launch { viewModel.loadSchedule(strOpenSchedule.value, strFileFilter.value) } },
            save = { scope.launch { viewModel.saveSchedule(strSaveScheduleAs.value, strFileFilter.value) } },
            saveAs = { scope.launch { viewModel.saveScheduleAs(strSaveScheduleAs.value, strFileFilter.value) } },
        )
    }
}

/** Add Files, and the calendar's notices under it: the next service, and saving these rows to it. */
@Composable
private fun ScheduleTabFooter(
    viewModel: ScheduleViewModel,
    fileDrop: ScheduleFileDrop,
    upcomingServiceLoad: UpcomingLoad?,
    onLoadServiceNow: (replace: Boolean) -> Unit,
    scheduleService: ScheduleServiceLink?,
    onSaveScheduleToCalendar: () -> Unit,
    onAddScheduleToCalendar: (() -> Unit)?,
) {
    val scope = rememberCoroutineScope()
    Column(
        modifier = Modifier.fillMaxWidth()
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ScheduleAddFilesButton(
            onClick = {
                scope.launch {
                    val picked = FileChooser.platformInstance.chooseMultiple(
                        path = null,
                        title = getString(Res.string.schedule_add_files_title),
                        filters = emptyList(),
                        selectDirectory = false
                    )
                    if (picked != null) {
                        // Picked by hand or dragged in, an unusable file gets the same answer.
                        val items = withContext(Dispatchers.IO) { readDroppedFiles(picked.map(Path::toFile)) }
                        fileDrop.skippedFiles = addDroppedFiles(items, viewModel)
                    }
                }
            },
            modifier = Modifier.guideTarget(GuideTargets.SCHEDULE_ADD_FILES),
        )
        if (upcomingServiceLoad != null) {
            ScheduleLoadNowNotice(
                upcoming = upcomingServiceLoad,
                // Counted as the header counts them, so the two never disagree.
                itemCount = viewModel.scheduleItems.count { it !is ScheduleItem.LabelItem },
                scheduleIsEmpty = viewModel.scheduleItems.isEmpty(),
                onLoadServiceNow = onLoadServiceNow,
            )
        }
        if (scheduleService?.hasChanges == true) {
            ScheduleSaveToCalendarNotice(service = scheduleService, onSave = onSaveScheduleToCalendar)
        }
        // Built here by hand rather than loaded from the calendar: offer to put it there.
        if (onAddScheduleToCalendar != null && scheduleService == null && viewModel.scheduleItems.isNotEmpty()) {
            ScheduleAddToCalendarNotice(onAdd = onAddScheduleToCalendar)
        }
    }
}

/** Offers this morning's autosave back, once per session -- see `shouldPromptAutoRestore`. */
@Composable
private fun ScheduleAutoRestorePrompt(viewModel: ScheduleViewModel) {
    var showAutoRestoreDialog by remember { mutableStateOf(viewModel.shouldPromptAutoRestore()) }
    if (!showAutoRestoreDialog) return
    val savedAt = remember { viewModel.autoSaveSavedAt() }
    val timeStr = remember(savedAt) {
        SimpleDateFormat("h:mm a").format(Date(savedAt))
    }
    AlertDialog(
        onDismissRequest = { showAutoRestoreDialog = false },
        title = { Text(stringResource(Res.string.autosave_restore_title)) },
        text = { Text(stringResource(Res.string.autosave_restore_message, timeStr)) },
        confirmButton = {
            StandardButton(
                text = stringResource(Res.string.autosave_restore_confirm),
                onClick = {
                viewModel.restoreAutoSave()
                showAutoRestoreDialog = false
            },
            )
        },
        dismissButton = {
            StandardButton(
                text = stringResource(Res.string.autosave_restore_discard),
                onClick = {
                viewModel.clearAutoSave()
                showAutoRestoreDialog = false
            },
                hierarchy = ButtonHierarchy.Tertiary,
                intent = ButtonIntent.Neutral,
            )
        }
    )
}

/** The calendar's next service, with Load now -- asking first when there are rows to lose. */
@Composable
private fun ScheduleLoadNowNotice(
    upcoming: UpcomingLoad,
    itemCount: Int,
    scheduleIsEmpty: Boolean,
    onLoadServiceNow: (replace: Boolean) -> Unit,
) {
    var confirmLoadNow by remember { mutableStateOf(false) }
    ScheduleAutoLoadNotice(
        upcoming = upcoming,
        onLoadNow = {
            // Nothing to lose, nothing to ask.
            if (scheduleIsEmpty) onLoadServiceNow(true) else confirmLoadNow = true
        },
    )
    if (confirmLoadNow) {
        LoadServiceNowConfirm(
            serviceName = upcoming.serviceName,
            itemCount = itemCount,
            onChoose = { replace ->
                confirmLoadNow = false
                onLoadServiceNow(replace)
            },
            onDismiss = { confirmLoadNow = false },
        )
    }
}

/**
 * How far the service is from its plan, on the row that is live: reckoned from when it went live
 * against when the plan said, and growing once it overruns its length -- so it ticks. Null when
 * nothing is live or the plan has no time for it.
 */
@Composable
private fun rememberLiveDrift(viewModel: ScheduleViewModel, rowClocks: Map<String, RowClock>): PlanDrift? {
    val liveRowId = viewModel.liveRowId
    val liveSince = viewModel.liveSince
    var driftNow by remember { mutableStateOf(viewModel.clock()) }
    LaunchedEffect(liveRowId, liveSince) {
        while (liveRowId != null) {
            driftNow = viewModel.clock()
            delay(DRIFT_TICK_MS)
        }
    }
    return remember(liveRowId, liveSince, driftNow, rowClocks, viewModel.timing) {
        if (liveRowId == null || liveSince == null) {
            null
        } else {
            planDrift(liveRowId, liveSince, driftNow, rowClocks, viewModel.timing)
        }
    }
}

/**
 * Files dragged in from outside the app: whether one is over the panel, and the names the last
 * drop could not use, which clear themselves like the app's other toasts.
 */
@Composable
private fun rememberScheduleFileDrop(viewModel: ScheduleViewModel): ScheduleFileDrop {
    val viewModelState = rememberUpdatedState(viewModel)
    val scope = rememberCoroutineScope()
    val drop = remember { ScheduleFileDrop(scope) { viewModelState.value } }
    // A message about a drop is stale the moment the next one lands, and keying on the list
    // restarts the countdown when it does.
    LaunchedEffect(drop.skippedFiles) {
        if (drop.skippedFiles.isNotEmpty()) {
            delay(SKIPPED_FILES_DISMISS_MS)
            drop.skippedFiles = emptyList()
        }
    }
    return drop
}

internal val ACTION_BUTTON_SIZE = 30.dp
internal val ACTION_ICON_SIZE = 13.dp
internal val SECTION_ACTION_BUTTON_SIZE = 22.dp
internal val SECTION_ACTION_ICON_SIZE = 12.dp

internal val SECTION_ROW_PADDING = 3.dp

/** How every row is drawn: the density and layout chosen, when each is due, and which is live. */
@Composable
private fun rememberRowLook(
    viewModel: ScheduleViewModel,
    density: ScheduleDensity,
    legacyRowActions: Boolean,
    showThumbnails: Boolean,
    liveMark: LiveMark?,
): ScheduleRowLook {
    val items = viewModel.scheduleItems
    // When each row is expected to go live, reckoned from the first pinned row across the
    // whole schedule -- so every row shows a time, not only the ones carrying a pin.
    val rowClocks = remember(items, viewModel.timing, viewModel.serviceStartTime) {
        scheduleClocks(items, viewModel.timing, viewModel.serviceStartTime)
    }
    return ScheduleRowLook(
        density = density,
        legacyRowActions = legacyRowActions,
        rowClocks = rowClocks,
        drift = rememberLiveDrift(viewModel, rowClocks),
        showThumbnails = showThumbnails,
        liveMark = liveMark,
    )
}
