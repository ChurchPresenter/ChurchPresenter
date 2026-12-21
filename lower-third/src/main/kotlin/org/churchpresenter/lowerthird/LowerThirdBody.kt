package org.churchpresenter.lowerthird

import androidx.compose.foundation.Image
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.alexzhirkevich.compottie.rememberLottiePainter
import kotlinx.coroutines.launch
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.ProgressSpinnerSize
import org.churchpresenter.hosanna.composables.progress.LinearProgress
import org.churchpresenter.hosanna.composables.progress.ProgressSpinner
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.lowerthird.render.LottieFonts
import org.churchpresenter.sharedui.composables.BibleListRowShape
import org.churchpresenter.sharedui.composables.DragHandle
import org.churchpresenter.sharedui.composables.bibleListCard
import org.churchpresenter.sharedui.composables.bibleRowColors
import org.churchpresenter.sharedui.composables.finalPassClickable
import org.churchpresenter.sharedui.composables.initialPassClickable
import org.churchpresenter.sharedui.composables.rememberRowHover
import org.churchpresenter.sharedui.composables.rowPad
import org.churchpresenter.sharedui.composables.rowSpan
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.sharedui.utils.PreviewOutput
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.atem_processing
import org.churchpresenter.strings.generated.resources.atem_upload_error
import org.churchpresenter.strings.generated.resources.atem_uploading_image
import org.churchpresenter.strings.generated.resources.atem_uploading_video
import org.churchpresenter.strings.generated.resources.confirm_delete
import org.churchpresenter.strings.generated.resources.confirm_delete_file
import org.churchpresenter.strings.generated.resources.generate_lower_third
import org.churchpresenter.strings.generated.resources.no_directory_selected
import org.churchpresenter.strings.generated.resources.no_lottie_files
import org.churchpresenter.strings.generated.resources.scanning_directory
import org.churchpresenter.strings.generated.resources.tooltip_remove
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.io.File
import org.churchpresenter.icons.generated.resources.Res as IconRes

/** The file list, its drag handle, and the preview column. */
@Composable
internal fun LowerThirdTabScope.LowerThirdBody(modifier: Modifier) {
    Row(modifier = modifier.fillMaxSize()) {
        // Left column — file list (resizable) + generate button
        LowerThirdFileList()

        LowerThirdListDragHandle()

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            // Which output this lower third stands for. A lower-third Lottie fills the whole output
            // surface -- LowerThirdPresenter draws it fillMaxSize/ContentScale.Fit and never reads
            // isLowerThirdVertical, which is a text-stacking flag -- so the preview wants the
            // output's full shape. The warning below must name the SAME screen the preview draws,
            // or it reports a mismatch against a monitor the animation never reaches.
            LowerThirdTitleBar(previewOutput)

            // Upload status and the preview share one card.
            LowerThirdPreviewCard(previewOutput, Modifier.weight(1f))
        }
    }
}

@Composable
private fun LowerThirdTabScope.LowerThirdFileList() {
    // Read once here, in composition, and handed to the list as a fixed copy: read inside the list
    // builder, a rescan landing mid-measure gave the item count and the items different lists.
    val lottieFiles = lottieFiles
    val lottieFilesOrNull = lottieFilesOrNull
    Column(
        modifier = Modifier
            .width(listWidthDp)
            .fillMaxHeight()
            .padding(start = spacing04, top = spacing04, bottom = spacing04)
            .bibleListCard(),
    ) {
        val listState = rememberLazyListState()
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = spacing06, top = spacing06, end = spacing10, bottom = spacing08),
                verticalArrangement = Arrangement.spacedBy(rowPad(spacing02)),
            ) {
                if (lottieFiles.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(spacing16),
                            contentAlignment = Alignment.Center,
                        ) {
                            // Three states, not one. A folder that was never chosen, a folder
                            // still being read and a folder with nothing in it are three
                            // different things to be told, and saying the same words for all of
                            // them leaves an operator with a mistyped path looking for files
                            // that were never going to appear.
                            Text(
                                text = when {
                                    lottieFolder.isEmpty() ->
                                        stringResource(Res.string.no_directory_selected)
                                    lottieFilesOrNull == null ->
                                        stringResource(Res.string.scanning_directory)
                                    else -> stringResource(Res.string.no_lottie_files)
                                },
                                style = AppTheme.typography.caption,
                                color = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.5f),
                            )
                        }
                    }
                } else {
                    items(lottieFiles) { file ->
                        LowerThirdFileRow(file)
                    }
                }
            }
            VerticalScrollbar(
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                adapter = rememberScrollbarAdapter(listState),
            )
        }

        StandardButton(
            text = stringResource(Res.string.generate_lower_third),
            onClick = {
                onOpenLottieGen(appSettings.streamingSettings.lowerThirdFolder) {
                    scope.launch { refreshKey++ }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing12, vertical = spacing08)
                .guideTarget(GuideTargets.LOWER_THIRD_GENERATE),
        )
    }
}

@Composable
private fun LowerThirdTabScope.LowerThirdFileRow(file: File) {
    val isSelected = selectedFile?.absolutePath == file.absolutePath
    val confirmTitle = stringResource(Res.string.confirm_delete)
    val confirmMsg = stringResource(Res.string.confirm_delete_file, file.name)
    val (rowHover, rowHovered) = rememberRowHover()
    val rowColors = bibleRowColors(isSelected, rowHovered)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = rowSpan(LOWER_THIRD_LIST_ROW_HEIGHT))
            .clip(BibleListRowShape)
            .background(rowColors.background)
            .hoverable(rowHover)
            .finalPassClickable {
                selectedFile = file
                isPlaying = false
            }
            .padding(start = spacing10, end = spacing06),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            // The full name on hover: a long one is ellipsized in the row.
            Box(modifier = Modifier.weight(1f)) {
                Tooltip(file.nameWithoutExtension) {
                    Text(
                        text = file.nameWithoutExtension,
                        style = AppTheme.typography.body,
                        fontWeight = FontWeight.Medium,
                        color = rowColors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                painter = painterResource(IconRes.drawable.ic_close),
                contentDescription = stringResource(Res.string.tooltip_remove),
                modifier = Modifier.size(14.dp).initialPassClickable {
                    confirmRemove(confirmMsg, confirmTitle) { removePreset(file) }
                },
                tint = AppTheme.colors.onSurfaceVariant.copy(alpha = 0.4f),
            )
        }
    }
}

/** The divider beside the preset list, dragged to resize it. */
internal const val LOWER_THIRD_LIST_DIVIDER_TAG = "lower_third_list_divider"

/** Resizes the list, and saves the width when the drag ends. */
@Composable
private fun LowerThirdTabScope.LowerThirdListDragHandle() {
    DragHandle(
        modifier = Modifier.testTag(LOWER_THIRD_LIST_DIVIDER_TAG),
        onDragEnd = {
            val newWidthDp = with(density) { listWidthPx.toDp().value.toInt() }
            onSettingsChangeState.value { s ->
                if (isMaximized) {
                    s.copy(maximizedLayout = s.maximizedLayout.copy(lowerThirdListWidthDp = newWidthDp))
                } else {
                    s.copy(windowedLayout = s.windowedLayout.copy(lowerThirdListWidthDp = newWidthDp))
                }
            }
        },
    ) { delta ->
        listWidthPx = (listWidthPx + delta)
            .coerceIn(
                with(density) { 100.dp.toPx() },
                with(density) { 600.dp.toPx() },
            )
    }
}

@Composable
private fun LowerThirdTabScope.LowerThirdPreviewCard(previewOutput: PreviewOutput, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxWidth()
            .padding(end = spacing04, bottom = spacing04)
            .bibleListCard(),
    ) {
        // ── ATEM upload status ────────────────────────────────────
        val upload = remoteUpload
        if (upload != null && upload.error == null) {
            val uploadingMsg = if (upload.processing) {
                stringResource(Res.string.atem_processing, upload.name)
            } else if (upload.clip) {
                stringResource(Res.string.atem_uploading_video, upload.name, upload.slot)
            } else {
                stringResource(Res.string.atem_uploading_image, upload.name, upload.slot)
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = spacing16, vertical = spacing06),
                verticalArrangement = Arrangement.spacedBy(spacing04),
            ) {
                Text(
                    uploadingMsg,
                    style = AppTheme.typography.captionSmall,
                    color = AppTheme.colors.onSurface.copy(alpha = 0.7f),
                )
                LinearProgress(progress = upload.progress, modifier = Modifier.fillMaxWidth())
            }
            HorizontalDivider(color = AppTheme.colors.outlineVariant)
        }
        val err = upload?.error
        if (err != null) {
            Text(
                stringResource(Res.string.atem_upload_error, err),
                style = AppTheme.typography.captionSmall,
                color = AppTheme.colors.error,
                modifier = Modifier.fillMaxWidth().padding(horizontal = spacing16, vertical = spacing06),
            )
            HorizontalDivider(color = AppTheme.colors.outlineVariant)
        }

        // ── Lottie preview ────────────────────────────────────────
        outputPicker(Modifier.padding(horizontal = spacing16, vertical = spacing06))
        Box(modifier = Modifier.fillMaxWidth().weight(1f).padding(spacing16), contentAlignment = Alignment.Center) {
            Box(
                // The ratio alone, against the loose area around it: it takes the largest box of
                // that shape that fits both ways. A fillMaxSize in front pins the minimum to the
                // whole area, so a portrait output kept the full width and ran off the top and
                // bottom, over the tab bar.
                modifier = Modifier
                    .aspectRatio(previewOutput.size.aspectRatio)
                    .testTag(LOWER_THIRD_PREVIEW_TAG)
                    .background(AppTheme.colors.projector, AppTheme.shapes.control)
                    .border(1.dp, AppTheme.colors.outlineVariant, AppTheme.shapes.control),
                contentAlignment = Alignment.Center,
            ) {
                if (canPlay) {
                    Image(
                        painter = rememberLottiePainter(
                            composition = composition,
                            progress = { animatedProgress.value },
                            fontManager = LottieFonts,
                        ),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (selectedFile != null && isCompositionLoading) {
                    ProgressSpinner(size = ProgressSpinnerSize.Regular)
                } else if (selectedFile != null) {
                    Icon(
                        Icons.Filled.Warning,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = AppTheme.colors.error.copy(alpha = 0.5f),
                    )
                }
            }
        }
    }
}
