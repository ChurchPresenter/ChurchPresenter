package org.churchpresenter.slides.tabs

import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.icons.generated.resources.ic_playlist_add
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.BookmarkAdd
import org.churchpresenter.hosanna.composables.model.ProgressSpinnerSize
import org.churchpresenter.hosanna.composables.progress.ProgressSpinner
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.slides.viewmodel.PresentationViewModel
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyItems
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.add_to_schedule
import org.churchpresenter.strings.generated.resources.save_preset
import org.churchpresenter.icons.generated.resources.ic_folder
import org.churchpresenter.icons.generated.resources.ic_stop
import org.churchpresenter.strings.generated.resources.tooltip_presentation_remote
import org.churchpresenter.strings.generated.resources.clear
import org.churchpresenter.strings.generated.resources.clear_recents
import org.churchpresenter.strings.generated.resources.go_live
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.strings.generated.resources.no_file_selected_presentation
import org.churchpresenter.strings.generated.resources.presentation_clear
import org.churchpresenter.strings.generated.resources.presentation_freeze_output
import org.churchpresenter.strings.generated.resources.presentation_unfreeze_output
import org.churchpresenter.strings.generated.resources.recent
import org.churchpresenter.strings.generated.resources.select_presentation_file_button
import org.churchpresenter.strings.generated.resources.loading_slides_progress
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import org.churchpresenter.sharedui.composables.SplitBrowseChip
import org.churchpresenter.slides.data.RecentPresentationFiles
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.slides.SlidesOutput
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.io.File
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.io.path.Path
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.sharedui.composables.RecentChip
import org.churchpresenter.sharedui.composables.topBarCard
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.theme.AppTheme

/* The Presentation tab's top bar: the file bar, the recent files, and the playback controls. */

@Composable
internal fun PresentationTabScope.PresentationTopBar(viewModel: PresentationViewModel) {
    Column(modifier = Modifier.fillMaxWidth().topBarCard()) {
        PresentationFileBar(viewModel)
        PresentationRecentFiles(viewModel)
        PresentationControlsBar(viewModel)
    }
}

/** Open, the file's name and loading progress, remote, blank, clear, Save preset, Add to schedule and Go live. */
@Composable
private fun PresentationTabScope.PresentationFileBar(viewModel: PresentationViewModel) {
    // ── File bar ──────────────────────────────────────────────────
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OpenPresentationButton(viewModel)
        Text(
            text = viewModel.selectedPresentationDisplayName
                ?: stringResource(Res.string.no_file_selected_presentation),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurface.copy(alpha = 0.55f),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (viewModel.isLoading) {
            ProgressSpinner(size = ProgressSpinnerSize.Small)
        }
        if (viewModel.isLoading && viewModel.totalSlides > 0) {
            Text(
                text = stringResource(
                    Res.string.loading_slides_progress,
                    viewModel.slideFiles.size,
                    viewModel.totalSlides,
                ),
                style = AppTheme.typography.captionStrong.copy(fontWeight = FontWeight.SemiBold),
                color = AppTheme.colors.primary
            )
        }
        PresentationOutputButtons(viewModel)
        if (onSavePreset != null) {
            val savePresetStr = stringResource(Res.string.save_preset)
            Tooltip(text = savePresetStr) {
                IconButton(
                    icon = Icons.Filled.BookmarkAdd,
                    contentDescription = savePresetStr,
                    onClick = {
                        val f = viewModel.selectedPresentation ?: return@IconButton
                        onSavePreset(
                            f.absolutePath,
                            f.nameWithoutExtension,
                            viewModel.slideFiles.size,
                            f.extension.lowercase(),
                        )
                    },
                    enabled = viewModel.selectedPresentation != null,
                    hierarchy = ButtonHierarchy.Primary,
                    intent = ButtonIntent.Warning,
                )
            }
        }
        if (onAddToSchedule != null) {
            val addScheduleStr = stringResource(Res.string.add_to_schedule)
            Tooltip(text = addScheduleStr) {
                IconButton(
                    icon = painterResource(IconRes.drawable.ic_playlist_add),
                    contentDescription = stringResource(Res.string.add_to_schedule),
                    onClick = {
                        val f = viewModel.selectedPresentation ?: return@IconButton
                        onAddToSchedule(
                            f.absolutePath,
                            f.nameWithoutExtension,
                            viewModel.slideFiles.size,
                            f.extension.lowercase(),
                        )
                    },
                    modifier = Modifier.guideTarget(GuideTargets.PRESENTATION_ADD_TO_SCHEDULE),
                    enabled = viewModel.selectedPresentation != null,
                    hierarchy = ButtonHierarchy.Primary,
                    intent = ButtonIntent.Neutral,
                )
            }
        }
        if (presenterManager != null) {
            SplitBrowseChip(appSettings.presentationSplitBrowse) {
                onSettingsChange { s -> s.copy(presentationSplitBrowse = !s.presentationSplitBrowse) }
            }
            PresentationGoLiveButton(viewModel, presenterManager)
        }
    }
}

@Composable
private fun PresentationTabScope.OpenPresentationButton(viewModel: PresentationViewModel) {
    StandardButton(
        text = stringResource(Res.string.select_presentation_file_button),
        onClick = { openPresentationChooser(viewModel) },
        modifier = Modifier.guideTarget(GuideTargets.PRESENTATION_SELECT_FILE),
        icon = painterResource(IconRes.drawable.ic_folder),
    )
}

@Composable
private fun PresentationTabScope.PresentationGoLiveButton(
    viewModel: PresentationViewModel,
    presenterManager: SlidesOutput,
) {
    val goLiveStr = stringResource(Res.string.go_live)
    val goLiveKey = LocalShortcuts.current.label(ShortcutAction.GO_LIVE).ifEmpty { null }
    Tooltip(text = goLiveStr, shortcut = goLiveKey) {
        IconButton(
            icon = Icons.Default.Tv,
            contentDescription = stringResource(Res.string.go_live),
            onClick = { goLive(viewModel, presenterManager) },
            modifier = Modifier.guideTarget(GuideTargets.PRESENTATION_GO_LIVE),
            enabled = viewModel.slideFiles.isNotEmpty(),
            hierarchy = ButtonHierarchy.Primary,
        )
    }
}

/** Puts the selected slide of the selected presentation on screen. */
internal fun PresentationTabScope.goLive(viewModel: PresentationViewModel, presenterManager: SlidesOutput) {
    val idx = viewModel.selectedSlideIndex
    scope.launch {
        val bitmap = viewModel.slideFiles.getOrNull(idx)?.let { f ->
            withContext(Dispatchers.IO) {
                try {
                    org.jetbrains.skia.Image.makeFromEncoded(f.readBytes()).toComposeImageBitmap()
                } catch (_: Exception) {
                    null
                }
            }
        }
        val nextFile = viewModel.nextShownSlideIndex(idx)
            ?.let { viewModel.slideFiles.getOrNull(it) }
        val nextBitmap = nextFile?.let { f ->
            withContext(Dispatchers.IO) {
                try {
                    org.jetbrains.skia.Image.makeFromEncoded(f.readBytes()).toComposeImageBitmap()
                } catch (_: Exception) {
                    null
                }
            }
        }
        presenterManager.setSelectedSlide(bitmap)
        presenterManager.setLiveSlide(viewModel.selectedPresentation?.name, idx)
        presenterManager.setNextSlide(nextBitmap)
        presenterManager.setPresenterNotes(viewModel.slideNotes.getOrElse(idx) { "" })
    }
    presenterManager.setPresentingMode(Presenting.PRESENTATION)
    viewModel.deck?.let { presenterManager.presentationShowSlide(it, idx) }
    presenterManager.setShowPresenterWindow(true)
    viewModel.selectedPresentation?.let { f ->
        wentLive(presentationRow(f, viewModel.slideFiles.size))
    }
    viewModel.selectedPresentation?.let { f ->
        onInstanceLinkSendProject?.invoke(
            ScheduleItem.PresentationItem(
                id = java.util.UUID.randomUUID().toString(),
                filePath = f.absolutePath,
                fileName = f.nameWithoutExtension,
                slideCount = viewModel.slideFiles.size,
                fileType = f.extension.lowercase()
            )
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PresentationTabScope.PresentationRecentFiles(viewModel: PresentationViewModel) {
    // ── Recent files bar ──────────────────────────────────────────
    val recentOrdered =
        RecentPresentationFiles.pinned + RecentPresentationFiles.files.filter { it !in RecentPresentationFiles.pinned }
    if (recentOrdered.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(Res.string.recent),
                style = AppTheme.typography.captionSmall.copy(fontWeight = FontWeight.Medium),
                color = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.6f)
            )
            Tooltip(text = stringResource(Res.string.clear_recents)) {
                IconButton(
                    icon = painterResource(IconRes.drawable.ic_close),
                    contentDescription = stringResource(Res.string.clear),
                    onClick = { RecentPresentationFiles.clear() },
                    size = IconButtonSize.Compact,
                    hierarchy = ButtonHierarchy.Tertiary,
                )
            }
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                lazyItems(recentOrdered) { path ->
                    val isPinned = path in RecentPresentationFiles.pinned
                    val isActive = viewModel.selectedPresentationDisplayPath == path
                    RecentChip(
                        name = File(path).name,
                        isActive = isActive,
                        isPinned = isPinned,
                        onOpen = {
                            val f = File(path)
                            // A recent file on a share can take seconds to answer: ask off the event thread.
                            scope.launch {
                                if (!withContext(Dispatchers.IO) { f.exists() }) return@launch
                                viewModel.addPresentation(f)
                                RecentPresentationFiles.add(path)
                            }
                        },
                        onTogglePin = { RecentPresentationFiles.togglePin(path) },
                    )
                }
            }
        }
    }
}

/** Remote, blank and clear. */
@Composable
private fun PresentationTabScope.PresentationOutputButtons(viewModel: PresentationViewModel) {
    val remoteStr = stringResource(Res.string.tooltip_presentation_remote)
    Tooltip(text = remoteStr) {
        IconButton(
            icon = Icons.Default.SettingsRemote,
            contentDescription = remoteStr,
            onClick = { showRemoteDialog = true },
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )
    }
    if (presenterManager != null) {
        val freezeStr = stringResource(
            if (presentationFrozen) Res.string.presentation_unfreeze_output else Res.string.presentation_freeze_output,
        )
        Tooltip(text = freezeStr) {
            IconButton(
                icon = if (presentationFrozen) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = freezeStr,
                onClick = onFreezeToggle,
                enabled = viewModel.slideFiles.isNotEmpty(),
                hierarchy = ButtonHierarchy.Secondary,
                // Red while the output is blanked, so it reads as the state it is in.
                intent = if (presentationFrozen) ButtonIntent.Critical else ButtonIntent.Neutral,
            )
        }
    }
    val clearStr = stringResource(Res.string.presentation_clear)
    Tooltip(text = clearStr) {
        IconButton(
            icon = painterResource(IconRes.drawable.ic_stop),
            contentDescription = clearStr,
            onClick = { viewModel.clearPresentations(); onClearPresentation() },
            enabled = viewModel.slideFiles.isNotEmpty(),
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Critical,
        )
    }
}

/** Opens the file chooser; each file chosen there is opened and kept as a recent one. */
internal fun PresentationTabScope.openPresentationChooser(viewModel: PresentationViewModel) {
        scope.launch {
            // The forms PresentationLoader reads: templates and slideshows open like presentations.
            val allFilter = FileNameExtensionFilter(
                "All Presentation Files",
                "pptx", "pptm", "potx", "potm", "ppsx", "ppsm", "ppt", "pps", "pot", "key", "pdf",
            )
            val pptFilter = FileNameExtensionFilter(
                "PowerPoint Files (*.pptx, *.ppt, *.ppsx, *.potx, *.pptm)",
                "pptx", "pptm", "potx", "potm", "ppsx", "ppsm", "ppt", "pps", "pot",
            )
            val keynoteFilter = FileNameExtensionFilter("Keynote Files (*.key)", "key")
            val pdfFilter = FileNameExtensionFilter("PDF Files (*.pdf)", "pdf")
            val files = FileChooser.platformInstance.chooseMultiple(
                path = Path(appSettings.presentationStorageDirectory),
                filters = listOf(allFilter, pptFilter, keynoteFilter, pdfFilter),
                title = presentationFileDialogTitle,
                selectDirectory = false
            )
            files?.forEach { file ->
                viewModel.addPresentation(file.toFile())
                RecentPresentationFiles.add(file.toFile().absolutePath)
            }
        }
}
