package org.churchpresenter.lottiegen.ui

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.surface.AlertDialog
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.lottiegen.ControlTag
import org.churchpresenter.lottiegen.LottieGenState
import org.churchpresenter.lottiegen.NoControlTag
import org.churchpresenter.lottiegen.band.BandFontPicker
import org.churchpresenter.lottiegen.ui.components.LottieTextField
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing01
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16

/** The ranges every numeric field in this panel is clamped to. */
internal const val MIN_CANVAS_PX = 100
internal const val MAX_CANVAS_W_PX = 7680
internal const val MAX_CANVAS_H_PX = 4320
internal const val MIN_BASE_SIZE = 10
internal const val MAX_BASE_SIZE = 80
internal const val MIN_TEXT_EM = 0.5f
internal const val MAX_TEXT_EM = 4f
internal const val MIN_ANIM_SECONDS = 0.5f
internal const val MAX_ANIM_SECONDS = 20f
internal const val MAX_HOLD_SECONDS = 30f
internal const val MIN_NUDGE_EM = -0.5f
internal const val MAX_NUDGE_EM = 1f

/** Two equal columns, the layout every field pair in the panel uses. */
@Composable
internal fun FieldRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing06),
    ) {
        content()
    }
}

/** The app mark in the panel header. */
@Composable
private fun PanelHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(Tokens.HeaderHeight)
            .padding(horizontal = spacing16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing10),
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(AppTheme.shapes.tile)
                .background(Tokens.LogoChipBg),
            contentAlignment = Alignment.Center,
        ) {
            // A lower third in miniature: a frame with a caption bar across its lower edge.
            Box(
                modifier = Modifier
                    .size(width = 14.dp, height = 11.dp)
                    .border(1.3.dp, Tokens.LogoIcon, AppTheme.shapes.mark),
                contentAlignment = Alignment.BottomStart,
            ) {
                Box(
                    modifier = Modifier
                        .padding(start = spacing02, bottom = spacing01)
                        .size(width = 8.dp, height = 2.6.dp)
                        .clip(AppTheme.shapes.hairline)
                        .background(Tokens.LogoIcon),
                )
            }
        }
        Text(
            Strings.appTitle,
            modifier = Modifier.weight(1f),
            style = AppTheme.typography.subtitleBold,
            color = Tokens.TitleText,
            maxLines = 1,
        )
    }
}

@Composable
fun ControlPanel(
    viewModel: LottieGenState,
    panelWidth: Dp = 436.dp,
    fontPicker: BandFontPicker? = null,
    controlTag: ControlTag = NoControlTag,
) {
    val scrollState = rememberScrollState()
    var showBatchImport by remember { mutableStateOf(false) }
    var batchImportText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(panelWidth)
            .background(Tokens.PanelBg),
    ) {
        PanelHeader()
        Box(Modifier.fillMaxWidth().height(1.dp).background(Tokens.CardBorder))

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(
                        start = spacing12,
                        end = spacing12 + PANEL_SCROLLBAR_GUTTER,
                        top = spacing10,
                        bottom = spacing16,
                    ),
                verticalArrangement = Arrangement.spacedBy(spacing06),
            ) {
                CanvasSection(viewModel)
                StyleLayoutSection(viewModel)
                TextSection(viewModel, controlTag)
                TextStyleSection(viewModel, fontPicker)
                ColorsSection(viewModel)
                ShapeSection(viewModel)
                LogoSection(viewModel)
                TimingSection(viewModel)
                PositionSection(viewModel)
                ActionsSection(viewModel, controlTag)
                LibrarySection(viewModel, onBatchImport = { showBatchImport = true })
            }
            VerticalScrollbar(
                adapter = rememberScrollbarAdapter(scrollState),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = spacing02),
            )
        }
    }

    if (showBatchImport) {
        AlertDialog(
            onDismissRequest = {
                showBatchImport = false
                batchImportText = ""
            },
            title = {
                Text(
                    Strings.batchImportTitle,
                    style = AppTheme.typography.titleBold,
                    color = Tokens.TitleText,
                )
            },
            text = {
                Column {
                    Text(
                        Strings.batchImportHint,
                        fontSize = AppTheme.typography.caption.fontSize,
                        color = Tokens.LabelText,
                    )
                    Spacer(Modifier.height(8.dp))
                    LottieTextField(
                        value = batchImportText,
                        onValueChange = { batchImportText = it },
                        modifier = Modifier.fillMaxWidth().height(200.dp),
                        singleLine = false,
                        placeholder = Strings.batchImportPlaceholder,
                    )
                }
            },
            confirmButton = {
                StandardButton(Strings.batchImportBtn, {
                    val (added, updated) = viewModel.batchImportPresets(batchImportText)
                    viewModel.updateStatusText(Strings.batchImportedStatus(added, updated))
                    showBatchImport = false
                    batchImportText = ""
                })
            },
            dismissButton = {
                StandardButton(
                    Strings.cancelBtn,
                    {
                        showBatchImport = false
                        batchImportText = ""
                    },
                    hierarchy = ButtonHierarchy.Secondary,
                    intent = ButtonIntent.Neutral,
                )
            },
        )
    }
}

/** Room at the panel's right edge for its scroll bar, so the cards never sit under it. */
private val PANEL_SCROLLBAR_GUTTER = 8.dp
