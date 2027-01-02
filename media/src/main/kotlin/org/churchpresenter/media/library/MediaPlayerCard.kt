@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package org.churchpresenter.media.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.selection.SeekBar
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_playlist_add
import org.churchpresenter.media.MediaOutput
import org.churchpresenter.media.tabs.MediaLoopControls
import org.churchpresenter.media.tabs.MediaScaleButton
import org.churchpresenter.media.tabs.MediaSubtitlesButton
import org.churchpresenter.media.tabs.MediaTabScope
import org.churchpresenter.media.tabs.MediaTransport
import org.churchpresenter.media.tabs.MediaVolume
import org.churchpresenter.media.tabs.SetAsBackgroundButton
import org.churchpresenter.media.tabs.goLive
import org.churchpresenter.media.viewmodel.MediaViewModel
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.composables.topBarCard
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_media_seek
import org.churchpresenter.strings.generated.resources.add_to_schedule
import org.churchpresenter.strings.generated.resources.go_live
import org.churchpresenter.strings.generated.resources.media_library_other_live
import org.churchpresenter.strings.generated.resources.media_library_take_off
import org.churchpresenter.strings.generated.resources.media_library_type_audio
import org.churchpresenter.strings.generated.resources.media_library_type_stream
import org.churchpresenter.strings.generated.resources.media_library_type_video
import org.churchpresenter.strings.generated.resources.media_no_source
import org.churchpresenter.strings.generated.resources.save_preset
import org.churchpresenter.theme.AppTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

@Composable
internal fun MediaTabScope.MediaPlayerCard(
    viewModel: MediaViewModel,
    item: LibraryItem?,
    onScreen: String?,
    sharedPreview: @Composable AnimatedVisibilityScope.() -> Modifier,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().topBarCard().padding(AppTheme.spacing.l)) {
        val controls: @Composable (Modifier) -> Unit = { PlayerControls(viewModel, item, onScreen, it) }
        val small = !state.previewExpanded
        val preview: @Composable AnimatedVisibilityScope.(Modifier) -> Unit = { gap ->
            Box(gap) { SmallPreview(viewModel, item, sharedPreview()) { state.previewExpanded = true } }
        }
        if (maxWidth < STACKED_BELOW) {
            Column {
                AnimatedVisibility(
                    visible = small,
                    enter = expandVertically(previewTween()) + fadeIn(previewTween()),
                    exit = shrinkVertically(previewTween()) + fadeOut(previewTween()),
                ) { preview(Modifier.padding(bottom = AppTheme.spacing.m)) }
                controls(Modifier.fillMaxWidth())
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedVisibility(
                    visible = small,
                    enter = expandHorizontally(previewTween()) + fadeIn(previewTween()),
                    exit = shrinkHorizontally(previewTween()) + fadeOut(previewTween()),
                ) { preview(Modifier.padding(end = AppTheme.spacing.l)) }
                controls(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MediaTabScope.PlayerControls(
    viewModel: MediaViewModel,
    item: LibraryItem?,
    onScreen: String?,
    modifier: Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.m),
        ) {
            Row(
                Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.m),
            ) {
                Text(
                    text = item?.name ?: stringResource(Res.string.media_no_source),
                    style = AppTheme.typography.bodyBold,
                    color = AppTheme.colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item != null) {
                    Text(
                        text = mediaTypeLabel(item.type),
                        style = AppTheme.typography.caption,
                        color = AppTheme.colors.onSurfaceVariant,
                    )
                }
            }
            PlayerActions(viewModel, item, onScreen)
        }
        val otherLive = onScreen != null && item != null && onScreen != item.path
        if (otherLive) {
            Text(
                text = stringResource(Res.string.media_library_other_live, libraryItemOf(onScreen).name),
                style = AppTheme.typography.caption,
                color = AppTheme.colors.onSurfaceVariant,
            )
        } else {
            SeekBar(
                position = viewModel.currentPosition / MILLIS,
                duration = viewModel.duration / MILLIS,
                onSeek = { viewModel.position.seekTo((it * MILLIS).toLong()) },
                contentDescription = stringResource(Res.string.action_media_seek),
                modifier = Modifier.fillMaxWidth(),
                enabled = viewModel.duration > 0,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.m),
                verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                MediaTransport(viewModel)
                MediaLoopControls(viewModel)
                MediaScaleButton(viewModel)
                MediaSubtitlesButton(viewModel)
                MediaVolume(viewModel)
            }
        }
    }
}

@Composable
private fun MediaTabScope.PlayerActions(viewModel: MediaViewModel, item: LibraryItem?, onScreen: String?) {
    Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s)) {
        if (onSavePreset != null) {
            val text = stringResource(Res.string.save_preset)
            Tooltip(text = text) {
                IconButton(
                    icon = Icons.Filled.BookmarkAdd,
                    contentDescription = text,
                    onClick = { item?.let { onSavePreset(it.path, it.name, it.type) } },
                    enabled = item != null,
                    hierarchy = ButtonHierarchy.Primary,
                    intent = ButtonIntent.Warning,
                )
            }
        }
        onSetAsBackground?.let { set ->
            SetAsBackgroundButton(
                path = item?.path.orEmpty(),
                type = item?.type.orEmpty(),
                enabled = item != null,
                set = set,
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Default,
            )
        }
        if (onAddToSchedule != null) {
            val text = stringResource(Res.string.add_to_schedule)
            Tooltip(text = text) {
                IconButton(
                    icon = painterResource(IconRes.drawable.ic_playlist_add),
                    contentDescription = text,
                    onClick = {
                        item?.let {
                            val subtitle = if (it.path == viewModel.mediaUrl) viewModel.subtitleUrl else ""
                            onAddToSchedule(it.path, it.name, it.type, subtitle)
                        }
                    },
                    modifier = Modifier.guideTarget(GuideTargets.MEDIA_ADD_TO_SCHEDULE),
                    enabled = item != null,
                    hierarchy = ButtonHierarchy.Primary,
                    intent = ButtonIntent.Neutral,
                )
            }
        }
        GoLiveToggle(viewModel, item, onScreen)
    }
}

@Composable
private fun MediaTabScope.GoLiveToggle(viewModel: MediaViewModel, item: LibraryItem?, onScreen: String?) {
    val output = presenterManager ?: return
    val isLive = item != null && onScreen == item.path
    val text = stringResource(if (isLive) Res.string.media_library_take_off else Res.string.go_live)
    val key = LocalShortcuts.current.label(ShortcutAction.GO_LIVE).ifEmpty { null }
    Tooltip(text = text, shortcut = key.takeIf { !isLive }) {
        IconButton(
            icon = Icons.Default.Tv,
            contentDescription = text,
            onClick = {
                when {
                    item == null -> Unit
                    isLive -> {
                        viewModel.pause()
                        output.requestClearDisplay()
                    }
                    else -> goLiveWith(item.path, viewModel, output)
                }
            },
            modifier = Modifier.guideTarget(GuideTargets.MEDIA_GO_LIVE),
            enabled = item != null,
            hierarchy = ButtonHierarchy.Primary,
            intent = if (isLive) ButtonIntent.Critical else ButtonIntent.Default,
        )
    }
}

internal fun MediaTabScope.goLiveWith(path: String, viewModel: MediaViewModel, output: MediaOutput) {
    if (viewModel.mediaUrl != path) viewModel.loadMedia(path, mediaTypeOf(path))
    goLive(viewModel, output)
}

@Composable
internal fun mediaTypeLabel(type: String): String = stringResource(
    when (type) {
        Constants.MEDIA_TYPE_AUDIO -> Res.string.media_library_type_audio
        Constants.MEDIA_TYPE_URL -> Res.string.media_library_type_stream
        else -> Res.string.media_library_type_video
    },
)

internal fun <T> previewTween() = tween<T>(PREVIEW_MILLIS, easing = FastOutSlowInEasing)

private const val PREVIEW_MILLIS = 350
private val STACKED_BELOW = 560.dp
private const val MILLIS = 1000.0
