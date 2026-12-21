@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package org.churchpresenter.slides.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.icons.generated.resources.ic_folder
import org.churchpresenter.icons.generated.resources.ic_playlist_add
import org.churchpresenter.sharedui.composables.RecentChip
import org.churchpresenter.sharedui.composables.topBarCard
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.sharedui.utils.pairLabel
import org.churchpresenter.slides.viewmodel.PicturesViewModel
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.add_to_schedule
import org.churchpresenter.strings.generated.resources.clear
import org.churchpresenter.strings.generated.resources.clear_recents
import org.churchpresenter.strings.generated.resources.go_live
import org.churchpresenter.strings.generated.resources.no_folder_selected
import org.churchpresenter.strings.generated.resources.pictures_arrow_key_hint
import org.churchpresenter.strings.generated.resources.pictures_audio_mute_hint
import org.churchpresenter.strings.generated.resources.pictures_audio_only_hint
import org.churchpresenter.strings.generated.resources.pictures_reorder_hint
import org.churchpresenter.strings.generated.resources.recent
import org.churchpresenter.strings.generated.resources.save_preset
import org.churchpresenter.strings.generated.resources.select_folder
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing16
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.io.File
import androidx.compose.foundation.lazy.items as lazyItems
import org.churchpresenter.icons.generated.resources.Res as IconRes

/** The top card: the folder bar, the recent folders, the playback controls and the key hints. */
@Composable
internal fun PicturesTabScope.PicturesHeader(viewModel: PicturesViewModel) {
    Column(modifier = Modifier.fillMaxWidth().topBarCard()) {
        PicturesFolderBar(viewModel)

        PicturesRecentBar(viewModel)

        PicturesControlsBar(viewModel)

        PicturesAudioPanel(viewModel)

        PicturesHintRow(withAudio = viewModel.soundtrack != null && viewModel.audioAvailable)
    }
}

@Composable
private fun PicturesTabScope.PicturesFolderBar(viewModel: PicturesViewModel) {
    // ── Folder bar ────────────────────────────────────────────────
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = spacing16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing06),
    ) {
        StandardButton(
            text = stringResource(Res.string.select_folder),
            onClick = { chooseFolder(viewModel) },
            modifier = Modifier.guideTarget(GuideTargets.PICTURES_SELECT_FOLDER),
            icon = painterResource(IconRes.drawable.ic_folder),
        )
        Text(
            text = viewModel.selectedFolderDisplayPath ?: stringResource(Res.string.no_folder_selected),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurface.copy(alpha = 0.55f),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (onSavePreset != null) {
            val savePresetStr = stringResource(Res.string.save_preset)
            Tooltip(text = savePresetStr) {
                IconButton(
                    icon = Icons.Filled.BookmarkAdd,
                    contentDescription = savePresetStr,
                    onClick = {
                        viewModel.getScheduleData()?.let { (path, name, count) ->
                            onSavePreset(path, name, count)
                        }
                    },
                    enabled = viewModel.images.isNotEmpty(),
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
                        viewModel.getScheduleData()?.let { (path, name, count) -> onAddToSchedule(path, name, count) }
                    },
                    modifier = Modifier.guideTarget(GuideTargets.PICTURES_ADD_TO_SCHEDULE),
                    enabled = viewModel.images.isNotEmpty(),
                    hierarchy = ButtonHierarchy.Primary,
                    intent = ButtonIntent.Neutral,
                )
            }
        }
        if (presenterManager != null) {
            val goLiveStr = stringResource(Res.string.go_live)
            val goLiveKey = LocalShortcuts.current.label(ShortcutAction.GO_LIVE).ifEmpty { null }
            Tooltip(text = goLiveStr, shortcut = goLiveKey) {
                IconButton(
                    icon = Icons.Default.Tv,
                    contentDescription = stringResource(Res.string.go_live),
                    onClick = { viewModel.goLive(presenterManager, onInstanceLinkSendProject, wentLive) },
                    modifier = Modifier.guideTarget(GuideTargets.PICTURES_GO_LIVE),
                    enabled = viewModel.images.isNotEmpty(),
                    hierarchy = ButtonHierarchy.Primary,
                )
            }
        }
    }
}

@Composable
private fun PicturesTabScope.PicturesRecentBar(viewModel: PicturesViewModel) {
    // ── Recent folders bar ────────────────────────────────────────
    val scope = rememberCoroutineScope()
    val recentOrdered =
        RecentPictureFolders.pinned + RecentPictureFolders.folders.filter { it !in RecentPictureFolders.pinned }
    if (recentOrdered.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(PICTURES_RECENT_BAR_HEIGHT)
                .padding(horizontal = spacing16),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            Text(
                text = stringResource(Res.string.recent),
                style = AppTheme.typography.captionSmall.copy(fontWeight = FontWeight.Medium),
                color = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.6f),
            )
            Tooltip(text = stringResource(Res.string.clear_recents)) {
                IconButton(
                    icon = painterResource(IconRes.drawable.ic_close),
                    contentDescription = stringResource(Res.string.clear),
                    onClick = { RecentPictureFolders.clear() },
                    size = IconButtonSize.Compact,
                    hierarchy = ButtonHierarchy.Tertiary,
                )
            }
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(spacing08),
                verticalAlignment = Alignment.CenterVertically,
                contentPadding = PaddingValues(vertical = spacing04, horizontal = spacing04),
            ) {
                lazyItems(recentOrdered) { path ->
                    val isPinned = path in RecentPictureFolders.pinned
                    val isActive = viewModel.selectedFolderDisplayPath == path
                    RecentChip(
                        name = File(path).name,
                        isActive = isActive,
                        isPinned = isPinned,
                        onOpen = {
                            val folder = File(path)
                            // A recent folder on a share can take seconds to answer: ask off the event thread.
                            scope.launch {
                                if (!withContext(Dispatchers.IO) { folder.isDirectory }) return@launch
                                viewModel.openFolder(folder)
                                onSettingsChange { s ->
                                    s.copy(
                                        pictureSettings = s.pictureSettings.copy(storageDirectory = path),
                                    )
                                }
                                RecentPictureFolders.add(path)
                            }
                        },
                        onTogglePin = { RecentPictureFolders.togglePin(path) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PicturesTabScope.PicturesHintRow(withAudio: Boolean) {
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing16, vertical = spacing06),
        horizontalArrangement = Arrangement.spacedBy(spacing06),
        verticalArrangement = Arrangement.spacedBy(spacing02),
    ) {
        // Drawn from the live bindings, so a rebind is reflected here rather than the hint
        // going on describing the arrow keys. Hidden entirely when the user has unbound
        // both pairs — an empty "  next/prev image" would be worse than no hint.
        val navLabel = shortcuts.pairLabel(ShortcutAction.PICTURES_PREVIOUS, ShortcutAction.PICTURES_NEXT)
        val rowLabel = shortcuts.pairLabel(ShortcutAction.PICTURES_ROW_UP, ShortcutAction.PICTURES_ROW_DOWN)
        if (navLabel.isNotEmpty() || rowLabel.isNotEmpty()) {
            Text(
                text = stringResource(Res.string.pictures_arrow_key_hint, navLabel, rowLabel),
                style = AppTheme.typography.caption.copy(
                    fontSize = AppTheme.typography.captionSmall.fontSize,
                ),
                color = AppTheme.colors.onSurface.copy(alpha = 0.38f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "·",
                style = AppTheme.typography.caption,
                color = AppTheme.colors.onSurface.copy(alpha = 0.25f),
            )
        }
        Text(
            text = stringResource(Res.string.pictures_reorder_hint),
            style = AppTheme.typography.caption.copy(
                fontSize = AppTheme.typography.captionSmall.fontSize,
            ),
            color = AppTheme.colors.onSurface.copy(alpha = 0.38f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (withAudio) PicturesAudioKeyHints()
    }
}

/** The audio's keys (#1175), from the live bindings; a key the user unbound is left out. */
@Composable
private fun PicturesTabScope.PicturesAudioKeyHints() {
    listOf(
        ShortcutAction.PICTURES_AUDIO_MUTE to Res.string.pictures_audio_mute_hint,
        ShortcutAction.PICTURES_AUDIO_PLAY_PAUSE to Res.string.pictures_audio_only_hint,
    ).forEach { (action, words) ->
        val key = shortcuts.label(action)
        if (key.isEmpty()) return@forEach
        Text(
            text = "·",
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurface.copy(alpha = 0.25f),
        )
        Text(
            text = stringResource(words, key),
            style = AppTheme.typography.caption.copy(
                fontSize = AppTheme.typography.captionSmall.fontSize,
            ),
            color = AppTheme.colors.onSurface.copy(alpha = 0.38f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
