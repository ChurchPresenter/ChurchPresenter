package org.churchpresenter.app.churchpresenter

import org.churchpresenter.theme.AppRadius
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.FlowRowScope
import org.churchpresenter.strings.generated.resources.preview_mode
import org.churchpresenter.strings.generated.resources.dev_mode_only
import androidx.compose.material.icons.outlined.Preview
import org.churchpresenter.controlin.ControlHub
import org.churchpresenter.strings.generated.resources.tooltip_macros
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import org.churchpresenter.dialogs.LiveTool
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.settings.Macro
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12

/**
 * The features that are built but not ready for production, together in one outlined box headed
 * "Dev mode only" (AGENT.md). It is drawn only in dev mode; a new unfinished feature joins it until
 * it is approved for release.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DevModeBox(content: @Composable FlowRowScope.() -> Unit) {
    val dash = AppTheme.colors.outlineVariant
    BoxWithConstraints(
        modifier = Modifier
            .drawBehind {
                drawRoundRect(
                    color = dash,
                    cornerRadius = CornerRadius(AppRadius.DevBoxOutline.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH_ON, DASH_OFF)),
                    ),
                )
            }
            .padding(start = spacing12, end = spacing12, top = spacing10, bottom = spacing12)
            .testTag(DEV_MODE_BOX_TAG),
    ) {
        val wide = maxWidth >= LABELS_MIN_WIDTH
        Column(verticalArrangement = Arrangement.spacedBy(spacing10)) {
            Text(
                stringResource(Res.string.dev_mode_only).uppercase(),
                fontSize = AppTheme.typography.overline.fontSize,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.11.em,
                color = AppTheme.colors.onSurfaceVariant,
            )
            CompositionLocalProvider(LocalLiveToolLabels provides wide) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing10),
                    verticalArrangement = Arrangement.spacedBy(spacing08),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) { content() }
            }
        }
    }
}

private const val DASH_ON = 5f
private const val DASH_OFF = 4f

/** Width the Dev mode only box needs before its tools show their names beside their chips. */
private val LABELS_MIN_WIDTH = 560.dp

/** Switches preview mode, lit while it is on: what goes live is cued on Preview and taken with Take. */
@Composable
internal fun PreviewModeToggle(on: Boolean, onChange: (Boolean) -> Unit) {
    LiveToolButton(
        tool = LiveTool.PREVIEW,
        painter = rememberVectorPainter(Icons.Outlined.Preview),
        label = stringResource(Res.string.preview_mode),
        onClick = { onChange(!on) },
        selected = on,
        modifier = Modifier.testTag(PREVIEW_MODE_TOGGLE_TAG),
    )
}

internal const val DEV_MODE_BOX_TAG = "preview_dev_mode_box"
internal const val PREVIEW_MODE_TOGGLE_TAG = "preview_mode_toggle"

/** What the sidebar's show-control buttons need: the schedule's rows, running a macro, and the macros' state. */
internal class SidebarShowControl(
    val rows: List<ScheduleItem> = emptyList(),
    val onRunMacro: (Macro) -> Unit = {},
    val controlHub: ControlHub? = null,
    /** Dev mode: the Dev mode only box, and what is in it, is drawn. */
    val devMode: Boolean = false,
    /** The macro running, the one asking, Stop and the Macro Builder -- for the deck and the button. */
    val macros: MacroHooks = MacroHooks(),
)

/** Opens the Macro Builder: the named action lists, to run or edit. */
@Composable
internal fun MacrosButton(showControl: SidebarShowControl) {
    LiveToolButton(
        tool = LiveTool.MACROS,
        painter = rememberVectorPainter(Icons.Outlined.PlayCircle),
        label = stringResource(Res.string.tooltip_macros),
        onClick = { showControl.macros.onOpenBuilder(false) },
        modifier = Modifier.testTag(MACROS_BUTTON_TAG),
        chip = false,
    )
}

internal const val MACROS_BUTTON_TAG = "preview_macros"

/** What the sidebar's show-control buttons need from the main screen, over [rows] of the schedule. */
internal fun LiveOutputCallbacks.showControlFor(rows: List<ScheduleItem>) =
    SidebarShowControl(rows, onRunMacro, controlHub, devMode, macroHooks)
