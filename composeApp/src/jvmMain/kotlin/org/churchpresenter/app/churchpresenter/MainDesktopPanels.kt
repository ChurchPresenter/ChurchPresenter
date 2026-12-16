package org.churchpresenter.app.churchpresenter

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.gestures.Orientation
import org.churchpresenter.sharedui.composables.DragHandle
import org.churchpresenter.settings.utils.Constants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.icons.generated.resources.ic_arrow_left
import org.churchpresenter.icons.generated.resources.ic_arrow_right
import org.churchpresenter.strings.generated.resources.tooltip_collapse_schedule
import org.churchpresenter.strings.generated.resources.tooltip_expand_schedule
import org.churchpresenter.app.churchpresenter.composables.PanelResizeHandle
import org.churchpresenter.app.churchpresenter.composables.resizedPanelWidth
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.settings.AppSettings

private const val PANEL_COLLAPSE_ANIM_MS = 220
private val SCHEDULE_MIN_WIDTH = 160.dp
private val PREVIEW_MIN_WIDTH = 150.dp
private val HANDLE_WIDTH = 16.dp
private val MIN_MAIN_WIDTH = 200.dp
private val PANEL_ABS_MAX_WIDTH = 600.dp

/**
 * What fills the three panels, built once by the main screen's wiring: the schedule sidebar and
 * the tab area are drawn at the [Modifier] the panel sizes them to, the preview sidebar at the
 * panel's current [PreviewPanelGeometry].
 */
internal class MainDesktopPanelSlots(
    val scheduleSidebar: @Composable (Modifier) -> Unit,
    val mainTabArea: @Composable (Modifier) -> Unit,
    val previewSidebar: @Composable (PreviewPanelGeometry) -> Unit,
)

/**
 * Where the right-hand panel stands this frame: whether it is collapsed, how far its slide has got,
 * and its width and live cap in px.
 */
internal class PreviewPanelGeometry(
    val collapsed: Boolean,
    val visibleFraction: Float,
    val previewPanelPx: Float,
    val maxPreviewPx: Float,
)

/**
 * The main screen's three panels: the schedule on the left, the tabs in the middle, the preview on
 * the right, with a drag handle and a collapse toggle between each. [appSettings] holds each window
 * mode's saved widths and collapsed flags, which drags and toggles write back through
 * [onSettingsChange]; [slots] is what the panels hold.
 *
 * Every choice below is load-bearing and each carries its reason: the widths are keyed only on the
 * window mode, the width is measured with a plain Box rather than a subcomposition, the panels are
 * sized with a custom layout rather than AnimatedVisibility, and the caps are applied in a
 * SideEffect. See AGENT.md's sidebar-resize debugging notes.
 */
@Composable
internal fun MainDesktopPanels(
    appSettings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    slots: MainDesktopPanelSlots,
    /** Dresses a popped-out panel's window as the main one is; see [DetachedPanels]. */
    windowFrame: @Composable (content: @Composable () -> Unit) -> Unit = { it() },
    /** Whether popped-out panels get their windows; off in tests, which have no display to open one on. */
    opensWindows: Boolean = true,
) {
    if (opensWindows) DetachedPanels(appSettings, onSettingsChange, slots, windowFrame)
    // A panel in a window of its own leaves this one: no width, no handle, no room kept for it.
    val (scheduleAway, previewAway) = appSettings.scheduleDetached to appSettings.previewDetached
    Column(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val onSettingsChangeState = rememberUpdatedState(onSettingsChange)

        val windowState = LocalMainWindowState.current
        val isMaximized = isMaximizedPlacement(windowState?.placement)
        val currentLayout = if (isMaximized) appSettings.maximizedLayout else appSettings.windowedLayout

        // Keyed on the stored flag as well: View → Layout's Show schedule writes it from outside.
        var scheduleCollapsed by remember(isMaximized, currentLayout.schedulePanelCollapsed) {
            mutableStateOf(currentLayout.schedulePanelCollapsed)
        }

        // Schedule panel width — loaded from settings, local state for smooth dragging.
        // Keyed ONLY on isMaximized (not the persisted width, which saveScheduleWidth()
        // rewrites after every single drag gesture) — recreating this MutableState after
        // every gesture was found to correlate with every subsequent gesture's remeasure
        // freezing until an unrelated recompose forced its way through; see AGENT.md's
        // sidebar-resize debugging notes. The object should persist for the whole
        // windowed/maximized session, only reloading when that mode's saved width should
        // legitimately take over (switching between windowed and maximized).
        val schedulePanelPxState = rememberPanelWidthPx(isMaximized, currentLayout.schedulePanelWidthDp)
        var schedulePanelPx by schedulePanelPxState
        var previewCollapsed by remember(isMaximized, currentLayout.previewPanelCollapsed) {
            mutableStateOf(currentLayout.previewPanelCollapsed)
        }
        val previewPanelPxState = rememberPanelWidthPx(isMaximized, currentLayout.previewPanelWidthDp)
        var previewPanelPx by previewPanelPxState

        // Drives the collapse/expand slide manually (replaces AnimatedVisibility, which
        // was found to stop remeasuring its content after the first drag gesture settles —
        // see AGENT.md's sidebar-resize debugging notes). While settled at 0f/1f the
        // rendered width below tracks schedulePanelPx/previewPanelPx with no extra lag.
        val scheduleVisibleFraction = rememberCollapseFraction(scheduleCollapsed)
        val previewVisibleFraction = rememberCollapseFraction(previewCollapsed)

        fun saveScheduleWidth() {
            val widthDp = with(density) { schedulePanelPx.toDp().value.toInt() }
            onSettingsChangeState.value { s -> withScheduleWidth(s, isMaximized, widthDp) }
        }

        fun savePreviewWidth() {
            val widthDp = with(density) { previewPanelPx.toDp().value.toInt() }
            onSettingsChangeState.value { s -> withPreviewWidth(s, isMaximized, widthDp) }
        }

        // Plain Box + onSizeChanged (not BoxWithConstraints/SubcomposeLayout): subcomposed
        // content here was found to stop remeasuring after the first drag gesture on a
        // given handle settles, only catching up when an unrelated, larger recomposition
        // forced its way through — see AGENT.md's sidebar-resize debugging notes. Ordinary
        // composition/layout (no subcomposition boundary) doesn't exhibit that freeze.
        var availablePx by remember { mutableStateOf(0f) }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { availablePx = it.width.toFloat() }
        ) {
            // Keep the resize handles on screen at any window size (e.g. when the
            // window is snapped to a half/quadrant): cap each side panel's width so
            // both 16dp handles plus a minimum slice of main content always fit.
            // Render/drag clamp only — saved widths are untouched and restore when
            // the window grows again.
            val reservePx = with(density) { (HANDLE_WIDTH + HANDLE_WIDTH + MIN_MAIN_WIDTH).toPx() }
            val absMaxPx = with(density) { PANEL_ABS_MAX_WIDTH.toPx() }

            // availablePx is 0f until onSizeChanged fires on the first layout pass — treat
            // that as "unknown" (uncapped) rather than clamping panels to 0 in the interim,
            // since nothing here ever raises schedulePanelPx/previewPanelPx back up once the
            // SideEffect below has clamped them down.
            fun panelCapPx(otherPanelPx: Float) = computePanelCapPx(availablePx, otherPanelPx, reservePx, absMaxPx)

            val maxSchedulePx = panelCapPx(if (previewCollapsed || previewAway) 0f else previewPanelPx)
            val maxPreviewPx = panelCapPx(if (scheduleCollapsed || scheduleAway) 0f else schedulePanelPx)

            // Drag handlers below live across many separate gestures (their
            // pointerInput key no longer churns per-drag — see comment there), so
            // they must read these caps live rather than from a captured local val.
            val maxScheduleState = rememberUpdatedState(maxSchedulePx)
            val maxPreviewState = rememberUpdatedState(maxPreviewPx)

            // Keep the drag-base state in sync with the live cap — otherwise the
            // first drag after a shrink jumps/snaps instead of tracking the cursor,
            // since the drag delta would be applied to a stale, out-of-range base.
            // Uses SideEffect (not LaunchedEffect): these caps are plain vals that
            // change on nearly every recomposition during an active drag, and a
            // LaunchedEffect keyed on a value that churns that fast cancels/relaunches
            // its coroutine constantly, starving live recomposition until the drag ends.
            SideEffect {
                schedulePanelPx = clampPanelWidth(schedulePanelPx, maxSchedulePx)
                previewPanelPx = clampPanelWidth(previewPanelPx, maxPreviewPx)
            }

            val toggleSchedule = {
                scheduleCollapsed = !scheduleCollapsed
                onSettingsChangeState.value { s -> withSchedulePanelCollapsed(s, isMaximized, scheduleCollapsed) }
            }
            val togglePreview = {
                previewCollapsed = !previewCollapsed
                onSettingsChangeState.value { s -> withPreviewPanelCollapsed(s, isMaximized, previewCollapsed) }
            }
            val pieces = PanelPieces(
                schedule = { fill ->
                    if (!scheduleAway && isPanelRendered(scheduleCollapsed, scheduleVisibleFraction.value)) {
                        slots.scheduleSidebar(
                            if (fill != null) {
                                fill.fillMaxHeight()
                            } else {
                                Modifier
                                    .sidePanelWidth {
                                        val fraction = scheduleVisibleFraction.value
                                        panelRenderWidthPx(schedulePanelPx, maxScheduleState.value, fraction)
                                    }
                                    .fillMaxHeight()
                            }
                        )
                    }
                },
                scheduleHandle = { onRight ->
                    if (!scheduleAway) PanelHandle(
                        scheduleCollapsed, schedulePanelPxState, maxScheduleState, SCHEDULE_MIN_WIDTH, onRight,
                        ::saveScheduleWidth, toggleSchedule,
                    )
                },
                previewHandle = { onRight ->
                    if (!previewAway) PanelHandle(
                        previewCollapsed, previewPanelPxState, maxPreviewState, PREVIEW_MIN_WIDTH, onRight,
                        ::savePreviewWidth, togglePreview,
                    )
                },
                preview = {
                    if (!previewAway) slots.previewSidebar(
                        PreviewPanelGeometry(
                            collapsed = previewCollapsed,
                            visibleFraction = previewVisibleFraction.value,
                            previewPanelPx = previewPanelPx,
                            maxPreviewPx = maxPreviewState.value,
                        )
                    )
                },
                previewFilling = { widthPx ->
                    slots.previewSidebar(PreviewPanelGeometry(false, 1f, widthPx, widthPx))
                },
                tabs = slots.mainTabArea,
            )
            val swapped = appSettings.mainLayoutSwapped
            if (appSettings.mainLayoutMode == Constants.MAIN_LAYOUT_STACKED) {
                val hidden = (scheduleCollapsed || scheduleAway) to (previewCollapsed || previewAway)
                StackedPanels(pieces, swapped, hidden.first, hidden.second, appSettings, onSettingsChangeState)
            } else {
                ColumnPanels(pieces, swapped)
            }
        }
    }
}

/**
 * Sizes a side panel to exactly [widthPx]. The width is read in the layout pass, not in composition,
 * so a drag re-lays the panel out without recomposing it.
 */
internal fun Modifier.sidePanelWidth(widthPx: () -> Int): Modifier = layout { measurable, constraints ->
    val width = widthPx()
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(width, placeable.height) {
        placeable.placeRelative(0, 0)
    }
}

/**
 * A side panel's width in px, loaded from [widthDp] once per window mode — see [MainDesktopPanels] —
 * and again when the density changes, so the panel keeps its width in dp as the interface size does.
 */
@Composable
private fun rememberPanelWidthPx(isMaximized: Boolean, widthDp: Int): MutableState<Float> {
    val density = LocalDensity.current
    return remember(isMaximized, density) { mutableStateOf(with(density) { widthDp.dp.toPx() }) }
}

/** How far open a side panel is drawn, animated towards 0 when [collapsed] and 1 when not. */
@Composable
private fun rememberCollapseFraction(collapsed: Boolean): Animatable<Float, *> {
    val fraction = remember { Animatable(if (collapsed) 0f else 1f) }
    LaunchedEffect(collapsed) {
        fraction.animateTo(if (collapsed) 0f else 1f, animationSpec = tween(PANEL_COLLAPSE_ANIM_MS))
    }
    return fraction
}

/**
 * A side panel's drag handle and collapse toggle. Drags resize [panelPx] between [minWidth] and the
 * live [capPx]; [invert] is for the right-hand panel, which dragging left widens.
 */
@Composable
private fun SidePanelHandle(
    collapsed: Boolean,
    panelPx: MutableState<Float>,
    capPx: State<Float>,
    minWidth: Dp,
    invert: Boolean,
    onResizeEnd: () -> Unit,
    onToggleCollapsed: () -> Unit,
    collapsedIcon: DrawableResource,
    expandedIcon: DrawableResource,
) {
    val density = LocalDensity.current
    PanelResizeHandle(
        collapsed = collapsed,
        onResize = { amount ->
            val cap = capPx.value
            panelPx.value = resizedPanelWidth(
                currentPx = panelPx.value,
                dragAmount = amount,
                invert = invert,
                minPx = with(density) { minWidth.toPx() },
                maxPx = cap,
            )
        },
        onResizeEnd = onResizeEnd,
        onToggleCollapsed = onToggleCollapsed,
        icon = painterResource(if (collapsed) collapsedIcon else expandedIcon),
        contentDescription = stringResource(
            if (collapsed) Res.string.tooltip_expand_schedule
            else Res.string.tooltip_collapse_schedule
        ),
    )
}

/**
 * A side panel's handle on the [onRight] or left side of what it resizes. Inverted on the right,
 * where dragging left widens the panel; its arrows point the way the panel would move.
 */
@Suppress("LongParameterList")
@Composable
private fun PanelHandle(
    collapsed: Boolean,
    panelPx: MutableState<Float>,
    capPx: State<Float>,
    minWidth: Dp,
    onRight: Boolean,
    onResizeEnd: () -> Unit,
    onToggle: () -> Unit,
) = SidePanelHandle(
    collapsed = collapsed,
    panelPx = panelPx,
    capPx = capPx,
    minWidth = minWidth,
    invert = onRight,
    onResizeEnd = onResizeEnd,
    onToggleCollapsed = onToggle,
    collapsedIcon = if (onRight) IconRes.drawable.ic_arrow_left else IconRes.drawable.ic_arrow_right,
    expandedIcon = if (onRight) IconRes.drawable.ic_arrow_right else IconRes.drawable.ic_arrow_left,
)

/**
 * The panels' contents and handles, already wired to their widths and collapsed state, for a
 * layout to place. [schedule] takes a filling modifier, or null for its own resizable width;
 * [previewFilling] draws the live preview at a width the layout measured for it.
 */
private class PanelPieces(
    val schedule: @Composable (fill: Modifier?) -> Unit,
    val scheduleHandle: @Composable (onRight: Boolean) -> Unit,
    val previewHandle: @Composable (onRight: Boolean) -> Unit,
    val preview: @Composable () -> Unit,
    val previewFilling: @Composable (widthPx: Float) -> Unit,
    val tabs: @Composable (Modifier) -> Unit,
)

/** Side by side, as the app always laid them out: schedule, tabs, preview -- or mirrored when [swapped]. */
@Composable
private fun ColumnPanels(pieces: PanelPieces, swapped: Boolean) {
    Row(modifier = Modifier.fillMaxSize()) {
        if (!swapped) {
            pieces.schedule(null)
            pieces.scheduleHandle(false)
            pieces.tabs(Modifier.weight(1f).fillMaxHeight())
            pieces.previewHandle(true)
            pieces.preview()
        } else {
            pieces.preview()
            pieces.previewHandle(false)
            pieces.tabs(Modifier.weight(1f).fillMaxHeight())
            pieces.scheduleHandle(true)
            pieces.schedule(null)
        }
    }
}

/**
 * EasyWorship's arrangement: the schedule and the live preview side by side on top, the tabs
 * underneath, with a divider between that sets the top row's height. The schedule keeps its own
 * resizable width and the preview fills the rest; with the preview hidden the schedule fills the row,
 * and with both hidden the tabs take the whole window.
 */
@Composable
private fun StackedPanels(
    pieces: PanelPieces,
    swapped: Boolean,
    scheduleCollapsed: Boolean,
    previewCollapsed: Boolean,
    appSettings: AppSettings,
    onSettingsChange: State<((AppSettings) -> AppSettings) -> Unit>,
) {
    val density = LocalDensity.current
    var topPx by remember(density) { mutableStateOf(with(density) { appSettings.stackedTopHeightDp.dp.toPx() }) }
    var totalHeightPx by remember { mutableStateOf(0f) }
    Column(modifier = Modifier.fillMaxSize().onSizeChanged { totalHeightPx = it.height.toFloat() }) {
        if (!(scheduleCollapsed && previewCollapsed)) {
            Row(modifier = Modifier.fillMaxWidth().height(with(density) { topPx.toDp() })) {
                val previewSide: @Composable () -> Unit = {
                    var widthPx by remember { mutableStateOf(0f) }
                    Box(Modifier.weight(1f).fillMaxHeight().onSizeChanged { widthPx = it.width.toFloat() }) {
                        if (!previewCollapsed) pieces.previewFilling(widthPx)
                    }
                }
                when {
                    previewCollapsed -> pieces.schedule(Modifier.weight(1f))
                    !swapped -> { pieces.schedule(null); pieces.scheduleHandle(false); previewSide() }
                    else -> { previewSide(); pieces.scheduleHandle(true); pieces.schedule(null) }
                }
            }
            DragHandle(
                orientation = Orientation.Vertical,
                onDragEnd = {
                    val dp = with(density) { topPx.toDp().value.toInt() }
                    onSettingsChange.value { it.copy(stackedTopHeightDp = dp) }
                },
            ) { delta ->
                val maxPx = (totalHeightPx - with(density) { STACKED_MIN_TABS_HEIGHT.toPx() })
                    .coerceAtLeast(with(density) { STACKED_MIN_TOP_HEIGHT.toPx() })
                topPx = (topPx + delta).coerceIn(with(density) { STACKED_MIN_TOP_HEIGHT.toPx() }, maxPx)
            }
        }
        pieces.tabs(Modifier.weight(1f).fillMaxWidth())
    }
}

private val STACKED_MIN_TOP_HEIGHT = 160.dp
private val STACKED_MIN_TABS_HEIGHT = 240.dp
