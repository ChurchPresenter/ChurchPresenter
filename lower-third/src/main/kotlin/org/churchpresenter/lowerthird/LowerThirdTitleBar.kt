@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package org.churchpresenter.lowerthird

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_key
import org.churchpresenter.icons.generated.resources.ic_pause
import org.churchpresenter.icons.generated.resources.ic_play
import org.churchpresenter.icons.generated.resources.ic_playlist_add
import org.churchpresenter.icons.generated.resources.ic_upload
import org.churchpresenter.lowerthird.render.LottieRenderCache
import org.churchpresenter.sharedui.composables.topBarCard
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.PreviewOutput
import org.churchpresenter.sharedui.utils.formatAspectRatio
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.add_to_schedule
import org.churchpresenter.strings.generated.resources.aspect_ratio_mismatch
import org.churchpresenter.strings.generated.resources.atem_clip_too_long
import org.churchpresenter.strings.generated.resources.atem_golive_key
import org.churchpresenter.strings.generated.resources.atem_quick_clip_tooltip
import org.churchpresenter.strings.generated.resources.atem_quick_still_tooltip
import org.churchpresenter.strings.generated.resources.atem_send_to_atem
import org.churchpresenter.strings.generated.resources.atem_unreachable
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.go_live
import org.churchpresenter.strings.generated.resources.lottie_select_preset
import org.churchpresenter.strings.generated.resources.pause
import org.churchpresenter.strings.generated.resources.play
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing16
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.hosanna.composables.feedback.Tooltip as KitTooltip
import org.churchpresenter.icons.generated.resources.Res as IconRes

/** The one bar over the preview: the preset name, then ATEM, then Play, Add to Schedule and Go Live. */
@Composable
internal fun LowerThirdTabScope.LowerThirdTitleBar(previewOutput: PreviewOutput) {
    val comp = composition
    val arMismatch = if (comp != null && comp.width > 0 && comp.height > 0) {
        val outputWidth = previewOutput.size.width
        val outputHeight = previewOutput.size.height
        val screenAR = previewOutput.size.aspectRatio
        if (kotlin.math.abs(comp.width / comp.height - screenAR) > 0.05f) {
            stringResource(
                Res.string.aspect_ratio_mismatch,
                comp.width.toInt(),
                comp.height.toInt(),
                formatAspectRatio(comp.width.toInt(), comp.height.toInt()),
                outputWidth,
                outputHeight,
                formatAspectRatio(outputWidth, outputHeight),
            )
        } else {
            null
        }
    } else {
        null
    }
    // One bar: the preset name, then ATEM, then the Play · Add to Schedule · Go Live tail.
    // There is no second controls row — everything it held now sits here, which is the
    // shape the Pictures and Presentation headers use. FlowRow so the ATEM buttons wrap
    // rather than clip on a narrow panel; heightIn because the aspect-ratio warning adds
    // a second line beneath the name.
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .topBarCard(start = 0.dp)
            .heightIn(min = 48.dp)
            .padding(horizontal = spacing16, vertical = spacing04),
        itemVerticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing06),
        verticalArrangement = Arrangement.spacedBy(spacing04, Alignment.CenterVertically),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = selectedFile?.nameWithoutExtension ?: stringResource(Res.string.lottie_select_preset),
                style = AppTheme.typography.body.copy(
                    fontWeight = if (selectedFile != null) FontWeight.Medium else FontWeight.Normal,
                ),
                color = if (selectedFile != null) {
                    AppTheme.colors.onSurface
                } else {
                    AppTheme.colors.onSurface.copy(alpha = 0.4f)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (arMismatch != null) {
                Text(
                    text = arMismatch,
                    style = AppTheme.typography.captionSmall,
                    color = AppTheme.colors.error,
                )
            }
        }

        LowerThirdAtemButtons()

        LowerThirdPlayButton()

        LowerThirdScheduleAndLive()
    }
}

/** ATEM controls, deliberately left of the primary actions so they keep the canonical rightmost tail. */
@Composable
private fun LowerThirdTabScope.LowerThirdAtemButtons() {
    if (atemConfigured && atemEverConnected) {
        val unreachableTooltip = stringResource(Res.string.atem_unreachable, appSettings.atemSettings.host)
        val goLiveKey = appSettings.atemSettings.goLiveKey
        // One string for the tooltip and the button's name, so they cannot drift apart.
        val goLiveKeyLabel = stringResource(Res.string.atem_golive_key)
        Tooltip(goLiveKeyLabel) {
            IconButton(
                icon = painterResource(IconRes.drawable.ic_key),
                contentDescription = goLiveKeyLabel,
                onClick = {
                    onSettingsChangeState.value { s ->
                        s.copy(
                            atemSettings = s.atemSettings.copy(goLiveKey = !s.atemSettings.goLiveKey),
                        )
                    }
                },
                hierarchy = ButtonHierarchy.Secondary,
            )
        }

        if (appSettings.atemSettings.quickUpload) {
            LowerThirdQuickUploadButtons(unreachableTooltip)
        } else {
            Tooltip(if (atemReachable) stringResource(Res.string.atem_send_to_atem) else unreachableTooltip) {
                IconButton(
                    icon = painterResource(IconRes.drawable.ic_upload),
                    contentDescription = stringResource(Res.string.atem_send_to_atem),
                    onClick = {
                        atemSlot = if (atemIsClip) {
                            appSettings.atemSettings.defaultClipSlot
                        } else {
                            appSettings.atemSettings.defaultStillSlot
                        }
                        atemError = null
                        atemProgress = null
                        showAtemDialog = true
                    },
                    hierarchy = ButtonHierarchy.Secondary,
                    enabled = canPlay && !atemBusy && atemReachable,
                )
            }
        }
    }
}

@Composable
private fun LowerThirdTabScope.LowerThirdQuickUploadButtons(unreachableTooltip: String) {
    val stillSlot = appSettings.atemSettings.defaultStillSlot
    val clipSlot = appSettings.atemSettings.defaultClipSlot
    val quickEnabled = canPlay && !atemBusy && atemReachable
    val quickClipVariant = if (jsonContent.isNotBlank()) atemVariant(isClip = true, useDetectedFps = false) else null
    val quickClipCapacity = appSettings.atemSettings.detectedClipMaxFrames.getOrNull(clipSlot)
    val quickClipTooLong =
        quickClipVariant != null && quickClipCapacity != null && quickClipVariant.frameCount > quickClipCapacity

    val quickStillLabel =
        if (!atemReachable) unreachableTooltip else stringResource(Res.string.atem_quick_still_tooltip, stillSlot + 1)
    Tooltip(quickStillLabel) {
        IconButton(
            icon = Icons.Filled.Image,
            contentDescription = quickStillLabel,
            onClick = {
                startAtemUpload(
                    atemVariant(isClip = false, useDetectedFps = false),
                    stillSlot,
                    closeDialogOnSuccess = false,
                )
            },
            hierarchy = ButtonHierarchy.Secondary,
            enabled = quickEnabled,
        )
    }
    val quickClipLabel = when {
        !atemReachable -> unreachableTooltip
        quickClipTooLong -> {
            val secs = String.format(java.util.Locale.US, "%.1f", quickClipCapacity / quickClipVariant.fps)
            stringResource(
                Res.string.atem_clip_too_long,
                quickClipVariant.frameCount,
                clipSlot + 1,
                quickClipCapacity,
                secs,
            )
        }
        else -> stringResource(Res.string.atem_quick_clip_tooltip, clipSlot + 1)
    }
    Tooltip(quickClipLabel) {
        IconButton(
            icon = Icons.Filled.Movie,
            contentDescription = quickClipLabel,
            onClick = {
                quickClipVariant?.let { variant ->
                    startAtemUpload(variant, clipSlot, closeDialogOnSuccess = false)
                }
            },
            hierarchy = ButtonHierarchy.Secondary,
            enabled = quickEnabled && !quickClipTooLong,
        )
    }
}

@Composable
private fun LowerThirdTabScope.LowerThirdPlayButton() {
    Tooltip(stringResource(if (isPlaying) Res.string.pause else Res.string.play)) {
        IconButton(
            icon = painterResource(if (isPlaying) IconRes.drawable.ic_pause else IconRes.drawable.ic_play),
            contentDescription = stringResource(if (isPlaying) Res.string.pause else Res.string.play),
            onClick = {
                if (canPlay) {
                    if (isPlaying) {
                        val job = animJob
                        animJob = null
                        isPlaying = false
                        job?.cancel()
                    } else if (animatedProgress.value >= 1f) {
                        scope.launch {
                            animatedProgress.snapTo(0f)
                            startPlaying()
                        }
                    } else {
                        startPlaying()
                    }
                }
            },
            hierarchy = ButtonHierarchy.Secondary,
            enabled = canPlay,
        )
    }
}

@Composable
private fun LowerThirdTabScope.LowerThirdScheduleAndLive() {
    val addScheduleStr = stringResource(Res.string.add_to_schedule)
    Tooltip(addScheduleStr) {
        IconButton(
            icon = painterResource(IconRes.drawable.ic_playlist_add),
            contentDescription = stringResource(Res.string.add_to_schedule),
            onClick = {
                val file = selectedFile ?: return@IconButton
                onAddToSchedule(file.nameWithoutExtension, file.nameWithoutExtension, false, 0L)
            },
            modifier = Modifier.guideTarget(GuideTargets.LOWER_THIRD_ADD_TO_SCHEDULE),
            enabled = selectedFile != null,
            hierarchy = ButtonHierarchy.Primary,
            intent = ButtonIntent.Neutral,
        )
    }

    val goLiveStr = stringResource(Res.string.go_live)
    val goLiveKey = LocalShortcuts.current.label(ShortcutAction.GO_LIVE).ifEmpty { null }
    KitTooltip(text = goLiveStr, shortcut = goLiveKey) {
        IconButton(
            icon = Icons.Default.Tv,
            contentDescription = stringResource(Res.string.go_live),
            onClick = ::goLive,
            modifier = Modifier.guideTarget(GuideTargets.LOWER_THIRD_GO_LIVE),
            enabled = canPlay,
            hierarchy = ButtonHierarchy.Primary,
        )
    }
}

/** Puts the selected preset on air: keyed onto the ATEM when set up to, else onto the outputs. */
internal fun LowerThirdTabScope.goLive() {
    val atemSettings = appSettings.atemSettings
    if (atemSettings.goLiveKey && atemConfigured) {
        val durationMs = LottieRenderCache.lottieDurationMs(jsonContent) ?: totalDurationMs()
        val name = selectedFile?.nameWithoutExtension ?: ""
        val useDsk = atemSettings.useDownstreamKey
        scope.launch {
            val keyError = LowerThirdSequencer.run(
                clip = LowerThirdClip(
                    name = name,
                    json = jsonContent,
                    durationMs = durationMs,
                    pauseAtFrame = false,
                    pauseDurationMs = 0L,
                ),
                key = LowerThirdKey(
                    mixEffect = if (useDsk) 0 else atemSettings.keyMixEffect,
                    keyer = if (useDsk) atemSettings.dskIndex else atemSettings.keyIndex,
                    useDownstreamKey = useDsk,
                ),
                atem = atemSettings,
            )
            if (keyError != null) atemError = keyError
        }
    } else {
        onGoLive(jsonContent, false, -1f, 0L, selectedFile?.nameWithoutExtension ?: "")
    }
}
