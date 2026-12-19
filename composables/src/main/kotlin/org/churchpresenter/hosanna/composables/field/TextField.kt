package org.churchpresenter.hosanna.composables.field

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.icon
import org.churchpresenter.hosanna.composables.defaults.FieldDefaults
import org.churchpresenter.hosanna.composables.foundation.dashedBorder
import org.churchpresenter.hosanna.composables.foundation.fieldColors
import org.churchpresenter.hosanna.composables.foundation.fieldState
import org.churchpresenter.hosanna.composables.foundation.focusRing
import org.churchpresenter.icons.generated.resources.Res
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.icons.generated.resources.ic_warning
import org.churchpresenter.theme.AppRadius
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.StateAlpha
import org.churchpresenter.theme.asOverline
import org.churchpresenter.theme.tabular
import org.jetbrains.compose.resources.painterResource

private val EaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)

internal fun isOverLimit(value: String, maxLength: Int?): Boolean = maxLength != null && value.length > maxLength

internal fun counterText(value: String, maxLength: Int): String = "${value.length} / $maxLength"

internal fun showClear(clearable: Boolean, value: String, editable: Boolean, active: Boolean): Boolean =
    clearable && value.isNotEmpty() && editable && active

/**
 * A text field with an optional label, helper or error text, character counter and clear button.
 *
 * @param value the text.
 * @param onValueChange called with the new text.
 * @param modifier applied to the outermost layout.
 * @param interactionSource drives the hover, pressed and focus looks; pass one to watch or freeze them.
 * @param label an optional label above the field.
 * @param placeholder a hint shown while the field is empty.
 * @param multiline lets the text wrap onto more lines.
 * @param leadingIcon an optional icon before the text.
 * @param suffix optional text after the value, such as a unit.
 * @param clearContentDescription turns on the clear button and names it for screen readers.
 * @param helper an optional line under the field.
 * @param error an error under the field, which also turns its edge red.
 * @param invalid turns the edge red with no line under it, where the reason is said elsewhere.
 * @param maxLength shows a counter and marks the field when the text is longer.
 * @param enabled whether the field can be used.
 * @param readOnly shows the text but stops editing.
 * @param keyboardOptions passed to the text input.
 * @param keyboardActions passed to the text input.
 * @param visualTransformation changes how the text is drawn, such as hiding a password.
 * @param trailing an optional control after the text, such as a copy or show button.
 * @param textStyle the text's style in place of the body style, such as the theme's `code` for an editor.
 * @param fillHeight makes a multiline field take all the height [modifier] gives it, for an editor; its
 *   text then scrolls inside the field, with a scrollbar once it is longer than the field.
 * @param name the field's name for screen readers, for a field with no visible [label].
 * @param compact the shorter field with narrower sides, for a value edited inside a dense row; a multiline
 * one starts a line tall and grows.
 * @param inputModifier applied to the editable text itself, for a test tag or a key handler.
 */
@Composable
fun TextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    label: String? = null,
    placeholder: String? = null,
    multiline: Boolean = false,
    leadingIcon: Painter? = null,
    suffix: String? = null,
    clearContentDescription: String? = null,
    helper: String? = null,
    error: String? = null,
    invalid: Boolean = false,
    maxLength: Int? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
    textStyle: TextStyle? = null,
    fillHeight: Boolean = false,
    name: String? = null,
    compact: Boolean = false,
    inputModifier: Modifier = Modifier,
) {
    TextFieldFrame(
        text = value,
        onClear = { onValueChange("") },
        modifier = modifier,
        interactionSource = interactionSource,
        look = FieldLook(
            label, placeholder, multiline, leadingIcon, suffix, clearContentDescription, helper, error, invalid,
            maxLength, enabled, readOnly, trailing, textStyle, fillHeight, name, compact, inputModifier,
        ),
    ) { fieldModifier, textStyle, cursor, decoration ->
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = fieldModifier,
            enabled = enabled,
            readOnly = readOnly,
            textStyle = textStyle,
            singleLine = !multiline,
            cursorBrush = cursor,
            interactionSource = interactionSource,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            decorationBox = decoration,
        )
    }
}

/**
 * [TextField] for a caller that places the cursor or the selection itself — a field that starts with
 * text in it and is typed after it, say. The parameters are [TextField]'s.
 */
@Composable
fun TextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    label: String? = null,
    placeholder: String? = null,
    multiline: Boolean = false,
    leadingIcon: Painter? = null,
    suffix: String? = null,
    clearContentDescription: String? = null,
    helper: String? = null,
    error: String? = null,
    invalid: Boolean = false,
    maxLength: Int? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
    textStyle: TextStyle? = null,
    fillHeight: Boolean = false,
    name: String? = null,
    compact: Boolean = false,
    inputModifier: Modifier = Modifier,
) {
    TextFieldFrame(
        text = value.text,
        onClear = { onValueChange(TextFieldValue("")) },
        modifier = modifier,
        interactionSource = interactionSource,
        look = FieldLook(
            label, placeholder, multiline, leadingIcon, suffix, clearContentDescription, helper, error, invalid,
            maxLength, enabled, readOnly, trailing, textStyle, fillHeight, name, compact, inputModifier,
        ),
    ) { fieldModifier, textStyle, cursor, decoration ->
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = fieldModifier,
            enabled = enabled,
            readOnly = readOnly,
            textStyle = textStyle,
            singleLine = !multiline,
            cursorBrush = cursor,
            interactionSource = interactionSource,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            decorationBox = decoration,
        )
    }
}

@Composable
internal fun TextFieldFrame(
    text: String,
    onClear: () -> Unit,
    modifier: Modifier,
    interactionSource: MutableInteractionSource,
    look: FieldLook,
    editor: @Composable (Modifier, TextStyle, Brush, @Composable (@Composable () -> Unit) -> Unit) -> Unit,
) {
    val hovered by interactionSource.collectIsHoveredAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val overLimit = isOverLimit(text, look.maxLength)
    val colors = AppTheme.colors.fieldColors(
        fieldState(look.enabled, look.readOnly, hovered, focused),
        error = look.error != null || look.invalid || overLimit,
    )
    val spec = tween<Color>(FieldDefaults.TRANSITION_MILLIS, easing = EaseOut)
    val container by animateColorAsState(colors.container, spec)
    val border by animateColorAsState(colors.border, spec)
    val shape = AppTheme.shapes.m
    val typography = AppTheme.typography
    val multiline = look.multiline
    val clear = showClear(
        look.clearContentDescription != null,
        text,
        look.enabled && !look.readOnly,
        hovered || focused,
    )
    Column(modifier) {
        val area = if (look.fillHeight) Modifier.weight(1f) else Modifier
        val frame = Modifier
            .then(colors.ring?.let { Modifier.focusRing(it, AppRadius.M) } ?: Modifier)
            .background(container, shape)
            .then(
                if (look.readOnly) {
                    Modifier.dashedBorder(border, FieldDefaults.Border, AppRadius.M)
                } else {
                    Modifier.border(FieldDefaults.Border, border, shape)
                },
            )
        val named = look.name?.let { name -> Modifier.semantics { contentDescription = name } } ?: Modifier
        // An editor that fills its height scrolls its text inside the frame, with a scrollbar, rather
        // than the frame growing: the frame goes on the box and the text scrolls within it.
        val scrolls = look.fillHeight && multiline
        val scroll = rememberScrollState()
        val boxModifier = area.fillMaxWidth().hoverable(interactionSource, look.enabled)
        Box(if (scrolls) boxModifier.then(frame).fillMaxHeight() else boxModifier) {
            val fieldModifier = if (scrolls) {
                look.inputModifier.fillMaxSize().then(named).verticalScroll(scroll).then(fieldSizing(look))
            } else {
                look.inputModifier.fillMaxWidth().then(named).then(frame).then(fieldSizing(look))
            }
            editor(
                fieldModifier,
                (look.textStyle ?: typography.body).copy(color = colors.value),
                SolidColor(colors.caret),
            ) { inner ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(FieldDefaults.IconGap),
                    verticalAlignment = if (multiline) Alignment.Top else Alignment.CenterVertically,
                ) {
                    look.leadingIcon?.let { FieldGlyph(it, colors.icon, FieldDefaults.Icon) }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                        if (look.label != null) {
                            BasicText(
                                look.label.asOverline(),
                                style = typography.overline.copy(color = colors.label),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(FieldDefaults.LabelGap))
                        }
                        Box {
                            if (text.isEmpty() && look.placeholder != null) {
                                BasicText(
                                    look.placeholder,
                                    style = typography.body.copy(color = colors.icon),
                                    maxLines = if (multiline) Int.MAX_VALUE else 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            inner()
                        }
                    }
                    look.suffix?.let { BasicText(it, style = typography.caption.copy(color = colors.icon)) }
                    look.trailing?.invoke()
                    if (clear) Spacer(Modifier.width(FieldDefaults.ClearCircle))
                }
            }
            if (scrolls) FieldScrollbar(scroll)
            if (clear) {
                ClearButton(
                    contentDescription = look.clearContentDescription.orEmpty(),
                    tint = colors.icon,
                    modifier = Modifier
                        .align(if (multiline) Alignment.TopEnd else Alignment.CenterEnd)
                        .padding(
                            end = FieldDefaults.HorizontalPadding,
                            top = if (multiline) FieldDefaults.MultilineVerticalPadding else 0.dp,
                        ),
                    onClear = onClear,
                )
            }
        }
        Supporting(text, look.helper, look.error, look.maxLength, look.enabled)
    }
}

/** The scrollbar of an editor that scrolls inside its frame, shown once its text is longer than it. */
@Composable
private fun BoxScope.FieldScrollbar(scroll: ScrollState) {
    if (scroll.maxValue == 0) return
    VerticalScrollbar(
        adapter = rememberScrollbarAdapter(scroll),
        modifier = Modifier.align(Alignment.CenterEnd)
            // Asked for its size with no height to fill -- a row measuring its natural height -- the
            // bar takes none: the platform scrollbar would report an endless one and fail the layout.
            .layout { measurable, constraints ->
                if (!constraints.hasBoundedHeight) return@layout layout(0, 0) {}
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
            .fillMaxHeight()
            .padding(FieldDefaults.ScrollbarInset),
        style = menuScrollbarStyle(),
    )
}

@Composable
internal fun Supporting(value: String, helper: String?, error: String?, maxLength: Int?, enabled: Boolean) {
    val message = error ?: helper
    if (message == null && maxLength == null) return
    val colors = AppTheme.colors
    val caption = AppTheme.typography.caption
    val muted = if (enabled) {
        colors.onSurfaceVariant
    } else {
        colors.onSurface.copy(alpha = StateAlpha.DISABLED_CONTENT)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = FieldDefaults.HorizontalPadding, top = FieldDefaults.SupportingGap),
        horizontalArrangement = Arrangement.spacedBy(FieldDefaults.SupportingIconGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (error != null) {
            FieldGlyph(painterResource(Res.drawable.ic_warning), colors.error, FieldDefaults.SupportingIcon)
        }
        BasicText(
            message.orEmpty(),
            modifier = Modifier.weight(1f),
            style = caption.copy(color = if (error != null) colors.error else muted),
        )
        maxLength?.let {
            BasicText(
                counterText(value, it),
                style = caption.tabular().copy(color = if (isOverLimit(value, it)) colors.error else muted),
            )
        }
    }
}

@Composable
internal fun ClearButton(
    contentDescription: String,
    tint: Color,
    modifier: Modifier,
    side: Dp = FieldDefaults.ClearCircle,
    onClear: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Box(
        modifier = modifier
            .size(side)
            .background(
                if (hovered) tint.copy(alpha = StateAlpha.HOVER) else Color.Transparent,
                AppTheme.shapes.full,
            )
            .clickable(source, null, role = Role.Button, onClick = onClear)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        FieldGlyph(painterResource(Res.drawable.ic_close), tint, FieldDefaults.ClearGlyph)
    }
}

@Composable
internal fun FieldGlyph(icon: Painter, tint: Color, size: Dp, modifier: Modifier = Modifier) {
    Image(icon, null, modifier.size(size), colorFilter = ColorFilter.tint(tint))
}
