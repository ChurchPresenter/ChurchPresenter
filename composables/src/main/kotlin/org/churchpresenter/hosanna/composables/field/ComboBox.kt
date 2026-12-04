package org.churchpresenter.hosanna.composables.field

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.defaults.MenuDefaults
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.ComboBoxLabels
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.model.MenuPositionProvider
import org.churchpresenter.icons.generated.resources.Res
import org.churchpresenter.icons.generated.resources.ic_arrow_down
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.theme.AppTheme
import org.jetbrains.compose.resources.painterResource

/** The options that contain [query], ignoring case; all of them while nothing is typed. */
internal fun matching(options: List<String>, query: String): List<String> =
    if (query.isBlank()) options else options.filter { it.contains(query, ignoreCase = true) }

/**
 * A field whose value is also a search box: focusing it clears it for a fresh search, typing narrows the
 * menu to the options that contain what was typed, and only a pick changes the value. Done picks the one
 * option left. For lists too long to scan by scrolling; a short list wants a [Dropdown].
 *
 * @param value the picked option, shown while the field is at rest.
 * @param options every option, each also its label.
 * @param onValueChange called with the option picked.
 * @param labels the screen-reader names of the field's buttons and the line shown when nothing matches.
 * @param modifier applied to the outermost layout.
 * @param label an optional label above the field.
 * @param leadingIcon an optional icon before the text.
 * @param menuWidth the menu's width.
 * @param menuHeight how tall the menu may grow before it scrolls.
 * @param onClear when given, shows a button that clears the pick.
 */
@Composable
fun ComboBox(
    value: String,
    options: List<String>,
    onValueChange: (String) -> Unit,
    labels: ComboBoxLabels,
    modifier: Modifier = Modifier,
    label: String? = null,
    leadingIcon: Painter? = null,
    menuWidth: Dp = MenuDefaults.ComboWidth,
    menuHeight: Dp = MenuDefaults.MaxHeight,
    onClear: (() -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    var dismissedAt by remember { mutableLongStateOf(0L) }
    var query by remember(value) { mutableStateOf("") }
    val requester = remember { FocusRequester() }
    val shown = remember(options, query) { matching(options, query) }
    fun close() {
        expanded = false
        query = ""
    }
    fun pick(option: String) {
        close()
        onValueChange(option)
    }
    Box(modifier) {
        TextField(
            value = if (focused) query else value,
            onValueChange = {
                query = it
                expanded = true
            },
            modifier = Modifier.fillMaxWidth(),
            label = label,
            placeholder = value,
            leadingIcon = leadingIcon,
            name = value,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { shown.singleOrNull()?.let(::pick) }),
            inputModifier = Modifier
                .focusRequester(requester)
                .onFocusChanged {
                    focused = it.isFocused
                    if (it.isFocused) expanded = true else close()
                },
            trailing = {
                ComboButtons(
                    labels = labels,
                    onClear = onClear?.let { clear ->
                        {
                            close()
                            clear()
                        }
                    },
                    onToggle = {
                        // A press on the arrow of an open list has already dismissed it by the time it
                        // arrives here, and must not open it again.
                        if (expanded) {
                            close()
                        } else if (System.currentTimeMillis() - dismissedAt > REOPEN_GUARD_MILLIS) {
                            requester.requestFocus()
                            expanded = true
                        }
                    },
                )
            },
        )
        if (expanded) {
            val dismiss = {
                dismissedAt = System.currentTimeMillis()
                close()
            }
            ComboMenu(shown, value, labels.noMatches(query), menuWidth, menuHeight, dismiss, ::pick)
        }
    }
}

@Composable
private fun ComboButtons(labels: ComboBoxLabels, onClear: (() -> Unit)?, onToggle: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (onClear != null) {
            IconButton(
                icon = painterResource(Res.drawable.ic_close),
                contentDescription = labels.clear,
                onClick = onClear,
                size = IconButtonSize.Compact,
                hierarchy = ButtonHierarchy.Tertiary,
                intent = ButtonIntent.Neutral,
            )
        }
        IconButton(
            icon = painterResource(Res.drawable.ic_arrow_down),
            contentDescription = labels.showList,
            onClick = onToggle,
            size = IconButtonSize.Compact,
            hierarchy = ButtonHierarchy.Tertiary,
            intent = ButtonIntent.Neutral,
        )
    }
}

/** The matching options, drawn lazily so that a list of thousands stays quick to filter. */
@Composable
private fun ComboMenu(
    options: List<String>,
    selected: String,
    noMatches: String,
    width: Dp,
    maxHeight: Dp,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    val gap = with(LocalDensity.current) { MenuDefaults.Gap.roundToPx() }
    val listState = rememberLazyListState()
    // Not focusable, so the field above keeps taking what is typed.
    Popup(
        popupPositionProvider = remember(gap) { MenuPositionProvider(gap) },
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false),
    ) {
        MenuSurface(width) {
            if (options.isEmpty()) {
                BasicText(
                    noMatches,
                    Modifier.padding(MenuDefaults.RowPadding),
                    style = AppTheme.typography.body.copy(color = AppTheme.colors.onSurfaceFaint),
                )
                return@MenuSurface
            }
            val height = minOf(MenuDefaults.RowHeight * options.size, maxHeight)
            Box(Modifier.heightIn(max = maxHeight)) {
                LazyColumn(state = listState, modifier = Modifier.height(height)) {
                    items(options) { option ->
                        MenuRow(
                            item = MenuEntry.Item(key = option, label = option),
                            selected = option == selected,
                            active = false,
                            onHover = {},
                            onClick = { onPick(option) },
                        )
                    }
                }
                if (listState.canScrollForward || listState.canScrollBackward) {
                    VerticalScrollbar(
                        adapter = rememberScrollbarAdapter(listState),
                        modifier = Modifier.align(Alignment.CenterEnd).height(height),
                    )
                }
            }
        }
    }
}
