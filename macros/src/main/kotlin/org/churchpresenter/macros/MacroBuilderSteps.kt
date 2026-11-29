package org.churchpresenter.macros

import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.schedule.actionDetail
import org.churchpresenter.schedule.kind
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_unknown
import org.churchpresenter.strings.generated.resources.macro_builder_delete_step
import org.churchpresenter.strings.generated.resources.macro_builder_drag_step
import org.churchpresenter.strings.generated.resources.macro_builder_no_steps
import org.churchpresenter.strings.generated.resources.macro_builder_step_removed
import org.churchpresenter.strings.generated.resources.macro_builder_steps
import org.churchpresenter.strings.generated.resources.macro_builder_steps_hint
import org.churchpresenter.strings.generated.resources.macro_builder_undo
import org.churchpresenter.theme.AppShape
import org.churchpresenter.theme.components.GhostButton
import org.churchpresenter.theme.keyboardFocusRing
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** The macro's steps, top to bottom: picked to edit, dragged to reorder, removed with an Undo. */
@Composable
internal fun MacroBuilderSteps(model: MacroBuilderModel, rows: List<ScheduleItem>, modifier: Modifier = Modifier) {
    val macro = model.selected ?: return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.macro_builder_steps), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(
                stringResource(Res.string.macro_builder_steps_hint),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(STEP_GAP),
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
        ) {
            if (macro.actions.isEmpty()) {
                Text(
                    stringResource(Res.string.macro_builder_no_steps),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
            macro.actions.forEachIndexed { index, action ->
                StepRow(model, index, action, rows)
            }
        }
        model.removed?.takeIf { it.macroId == macro.id }?.let { removed ->
            UndoBar(stringResource(Res.string.macro_builder_step_removed, removed.index + 1), model::undoRemove)
        }
    }
}

@Composable
private fun StepRow(model: MacroBuilderModel, index: Int, action: Action, rows: List<ScheduleItem>) {
    val shape = RoundedCornerShape(8.dp)
    val selected = index == model.step
    val group = MacroActionGroup.of(action.kind)
    val title = stringResource(action.kind?.label ?: Res.string.action_unknown)
    val detail = actionDetail(action, rows)
    var drag by remember { mutableFloatStateOf(0f) }
    val stepPx = with(LocalDensity.current) { (STEP_HEIGHT + STEP_GAP).toPx() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().graphicsLayer { translationY = drag },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .height(STEP_HEIGHT)
                .keyboardFocusRing(shape)
                .clip(shape)
                .background(
                    if (selected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = SELECTED_ALPHA)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                )
                .border(
                    1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape,
                )
                .clickable(role = Role.Button) { model.step = index }
                .onKeyEvent { event ->
                    val by = altArrowStep(event)
                    if (by != 0) model.moveStep(index, index + by)
                    by != 0
                }
                .padding(horizontal = 10.dp),
        ) {
            val handle = stringResource(Res.string.macro_builder_drag_step, index + 1)
            Icon(
                Icons.Outlined.DragIndicator,
                contentDescription = handle,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp).pointerInput(index) {
                    detectDragGestures(
                        onDragEnd = {
                            model.moveStep(index, index + (drag / stepPx).roundToInt())
                            drag = 0f
                        },
                        onDragCancel = { drag = 0f },
                    ) { change, amount ->
                        change.consume()
                        drag += amount.y
                    }
                },
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(22.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) { Text((index + 1).toString(), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            GroupBadge(group)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (detail.isNotBlank()) {
                    Text(
                        detail,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        val delete = stringResource(Res.string.macro_builder_delete_step, index + 1, title)
        DeleteStepButton(delete) { model.removeStep(index) }
    }
}

/** A step's group, as a small colored tag. */
@Composable
internal fun GroupBadge(group: MacroActionGroup) {
    Text(
        stringResource(group.title),
        fontSize = 10.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.6.sp,
        maxLines = 1,
        color = group.color,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(min = BADGE_MIN_WIDTH).clip(RoundedCornerShape(4.dp))
            .background(group.badge).padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

@Composable
private fun UndoBar(text: String, onUndo: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().height(UNDO_HEIGHT).clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(start = 12.dp, end = 4.dp),
    ) {
        Text(text, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        GhostButton(shape = AppShape(6.dp), onClick = onUndo) {
            Text(
                stringResource(Res.string.macro_builder_undo),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

private val STEP_HEIGHT = 52.dp
private val STEP_GAP = 6.dp
private val UNDO_HEIGHT = 34.dp
private val BADGE_MIN_WIDTH = 74.dp
private const val SELECTED_ALPHA = 0.14f

/** -1 or 1 for Alt+Up or Alt+Down pressed, which move a step; 0 for any other key. */
private fun altArrowStep(event: KeyEvent): Int {
    if (event.type != KeyEventType.KeyDown || !event.isAltPressed) return 0
    return when (event.key) {
        Key.DirectionUp -> -1
        Key.DirectionDown -> 1
        else -> 0
    }
}

/** The step's delete: the design's thin trash can on a bare square, red with a red wash under the pointer. */
@Composable
private fun DeleteStepButton(description: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val error = MaterialTheme.colorScheme.error
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(DELETE_SIZE)
            .keyboardFocusRing(shape)
            .clip(shape)
            .background(if (hovered) error.copy(alpha = DELETE_WASH) else Color.Transparent)
            .border(1.dp, if (hovered) error.copy(alpha = DELETE_EDGE) else Color.Transparent, shape)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
    ) {
        Icon(
            TrashIcon,
            contentDescription = null,
            tint = if (hovered) error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp),
        )
    }
}

/** The design's trash can: a lid, a body and two lines, drawn in 2-unit strokes on a 24-unit square. */
private val TrashIcon: ImageVector = ImageVector.Builder(
    name = "MacroTrash",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).addPath(
    pathData = addPathNodes("M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3"),
    stroke = SolidColor(Color.Black),
    strokeLineWidth = 2f,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
).build()

private val DELETE_SIZE = 32.dp
private const val DELETE_WASH = 0.16f
private const val DELETE_EDGE = 0.45f
