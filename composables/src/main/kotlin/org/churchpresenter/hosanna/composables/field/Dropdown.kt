package org.churchpresenter.hosanna.composables.field

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.theme.AppRadius
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.asOverline
import org.churchpresenter.hosanna.composables.button.icon
import org.churchpresenter.hosanna.composables.defaults.FieldDefaults
import org.churchpresenter.hosanna.composables.foundation.FieldState
import org.churchpresenter.hosanna.composables.foundation.dashedBorder
import org.churchpresenter.hosanna.composables.foundation.fieldColors
import org.churchpresenter.hosanna.composables.foundation.fieldState
import org.churchpresenter.hosanna.composables.foundation.focusRing
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.model.MenuSearch
import org.churchpresenter.icons.generated.resources.Res
import org.churchpresenter.icons.generated.resources.ic_arrow_down
import org.jetbrains.compose.resources.painterResource

private val EaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)

internal const val CHEVRON_MILLIS: Int = 150
internal const val REOPEN_GUARD_MILLIS: Long = 250

internal fun opensMenu(event: KeyEvent): Boolean = event.type == KeyEventType.KeyDown &&
    (event.key == Key.Enter || event.key == Key.Spacebar || event.key == Key.DirectionDown)

internal fun dropdownContainer(container: Color, state: FieldState, inline: Boolean): Color =
    if (inline && (state == FieldState.Rest || state == FieldState.Hovered)) Color.Transparent else container

internal fun dropdownBorder(border: Color, state: FieldState, inline: Boolean): Color =
    if (inline && state != FieldState.Focused) Color.Transparent else border

internal fun labelOf(entries: List<MenuEntry>, selected: String?): String? =
    entries.firstNotNullOfOrNull { (it as? MenuEntry.Item)?.takeIf { item -> item.key == selected }?.label }

/**
 * A field that opens a menu to pick one entry. ↑ ↓ and Enter work in the menu, and Esc closes it.
 *
 * @param entries the menu's lines.
 * @param selectedKey the key of the picked item, or null.
 * @param onSelect called with the key of the item picked.
 * @param modifier applied to the outermost layout.
 * @param interactionSource drives the hover, pressed and focus looks; pass one to watch or freeze them.
 * @param label an optional label above the field.
 * @param placeholder shown while nothing is picked.
 * @param error an error under the field, which also turns its edge red.
 * @param search turns on a search field at the top of the menu.
 * @param enabled whether the field can be used.
 * @param readOnly shows the pick but does not open the menu.
 * @param inline draws no fill or border until focused, so the field sits on whatever is
 *   under it, as in a table row.
 * @param itemLeading a picture for an item, such as a thumbnail, drawn on its menu line.
 * @param fieldLeading a picture drawn in the field before the pick, such as a small thumbnail of it.
 * @param menuWidth the menu's width where it must be wider than its field.
 */
@Composable
fun Dropdown(
    entries: List<MenuEntry>,
    selectedKey: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    label: String? = null,
    placeholder: String? = null,
    error: String? = null,
    search: MenuSearch? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    inline: Boolean = false,
    itemLeading: (@Composable (key: String) -> Unit)? = null,
    menuWidth: Dp? = null,
    fieldLeading: (@Composable () -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    var dismissedAt by remember { mutableLongStateOf(0L) }
    val hovered by interactionSource.collectIsHoveredAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val state = if (expanded) FieldState.Focused else fieldState(enabled, readOnly, hovered, focused)
    val colors = AppTheme.colors.fieldColors(state, error != null)
    val spec = tween<Color>(FieldDefaults.TRANSITION_MILLIS, easing = EaseOut)
    val container by animateColorAsState(dropdownContainer(colors.container, state, inline), spec)
    val border by animateColorAsState(dropdownBorder(colors.border, state, inline), spec)
    val turn by animateFloatAsState(if (expanded) 180f else 0f, tween(CHEVRON_MILLIS))
    val density = LocalDensity.current
    var fieldWidth by remember { mutableStateOf(0.dp) }
    val requester = remember { FocusRequester() }
    val shape = AppTheme.shapes.m
    val typography = AppTheme.typography
    val value = labelOf(entries, selectedKey)
    val interactive = enabled && !readOnly
    fun open() {
        if (System.currentTimeMillis() - dismissedAt > REOPEN_GUARD_MILLIS) expanded = true
    }
    Column(modifier) {
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { fieldWidth = with(density) { it.width.toDp() } }
                    .then(colors.ring?.let { Modifier.focusRing(it, AppRadius.M) } ?: Modifier)
                    .background(container, shape)
                    .then(
                        if (readOnly) {
                            Modifier.dashedBorder(border, FieldDefaults.Border, AppRadius.M)
                        } else {
                            Modifier.border(FieldDefaults.Border, border, shape)
                        },
                    )
                    .height(if (label != null) FieldDefaults.LabeledHeight else FieldDefaults.CompactHeight)
                    .focusRequester(requester)
                    .onPreviewKeyEvent { event -> (interactive && opensMenu(event)).also { if (it) open() } }
                    .then(
                        if (interactive) {
                            Modifier.clickable(interactionSource, null, role = Role.DropdownList) { open() }
                        } else {
                            Modifier
                                .focusable(enabled, interactionSource)
                                .semantics(mergeDescendants = true) { if (!enabled) disabled() }
                        },
                    )
                    .padding(horizontal = FieldDefaults.HorizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(FieldDefaults.IconGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                fieldLeading?.invoke()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    if (label != null) {
                        BasicText(
                            label.asOverline(),
                            style = typography.overline.copy(color = colors.label),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(FieldDefaults.LabelGap))
                    }
                    BasicText(
                        value ?: placeholder.orEmpty(),
                        style = typography.body.copy(color = if (value != null) colors.value else colors.icon),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!readOnly) {
                    FieldGlyph(
                        painterResource(Res.drawable.ic_arrow_down),
                        colors.icon,
                        FieldDefaults.Icon,
                        Modifier.rotate(turn),
                    )
                }
            }
            if (expanded) {
                DropdownMenu(
                    entries = entries,
                    selected = selectedKey,
                    onPick = {
                        onSelect(it)
                        expanded = false
                        requester.requestFocus()
                    },
                    onDismiss = {
                        expanded = false
                        dismissedAt = System.currentTimeMillis()
                    },
                    width = menuWidth ?: fieldWidth,
                    search = search,
                    itemLeading = itemLeading,
                )
            }
        }
        Supporting("", null, error, null, enabled)
    }
}
