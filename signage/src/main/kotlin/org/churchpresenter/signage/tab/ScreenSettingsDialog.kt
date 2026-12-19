package org.churchpresenter.signage.tab

import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.strings.generated.resources.signage_tv_on
import org.churchpresenter.strings.generated.resources.signage_tv_off
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import org.churchpresenter.hosanna.composables.surface.AlertDialog
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import org.churchpresenter.signage.core.KioskPin
import org.churchpresenter.signage.core.Orientation
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.save
import org.churchpresenter.strings.generated.resources.signage_device
import org.churchpresenter.strings.generated.resources.signage_factory_reset
import org.churchpresenter.strings.generated.resources.signage_kiosk_pin_hint
import org.churchpresenter.strings.generated.resources.signage_kiosk_pin_is_set
import org.churchpresenter.strings.generated.resources.signage_kiosk_pin_new
import org.churchpresenter.strings.generated.resources.signage_kiosk_pin_none
import org.churchpresenter.strings.generated.resources.signage_kiosk_pin_remove
import org.churchpresenter.strings.generated.resources.signage_kiosk_pin_removing
import org.churchpresenter.strings.generated.resources.signage_orientation_hint
import org.churchpresenter.strings.generated.resources.signage_orientation_landscape
import org.churchpresenter.strings.generated.resources.signage_orientation_landscape_flipped
import org.churchpresenter.strings.generated.resources.signage_orientation_portrait
import org.churchpresenter.strings.generated.resources.signage_orientation_portrait_flipped
import org.churchpresenter.strings.generated.resources.signage_power_hint
import org.churchpresenter.strings.generated.resources.signage_restart
import org.churchpresenter.strings.generated.resources.signage_screen_name
import org.churchpresenter.strings.generated.resources.signage_screen_settings
import org.churchpresenter.strings.generated.resources.signage_shut_down
import org.churchpresenter.strings.generated.resources.signage_touch_page
import org.churchpresenter.strings.generated.resources.signage_touch_gesture
import org.churchpresenter.strings.generated.resources.signage_touch_gesture_hint
import org.churchpresenter.strings.generated.resources.signage_touch_none
import org.churchpresenter.strings.generated.resources.signage_touch_target
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Settings
import org.churchpresenter.hosanna.composables.icon.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import org.churchpresenter.strings.generated.resources.signage_mounting
import org.churchpresenter.strings.generated.resources.signage_power_title
import org.churchpresenter.theme.keyboardFocusRing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12

/**
 * A screen's own settings: its name and how it is mounted, which turns everything it shows. Under
 * Touchscreen: whether holding its corner switches to a touch page, to which, and the PIN it asks for
 * (never shown, only replaced or removed). Under Device: what [deviceInfo] says of it, and Restart,
 * Shut down and Factory reset, apart from Save, each asked about before it is done.
 */
@Composable
internal fun ScreenSettingsDialog(
    initial: ScreenSettingsInput,
    onSave: (ScreenSettingsEdit) -> Unit,
    /** Restart, shut down or factory reset, each asked about on the card before it is done. */
    onAsk: (CardQuestion) -> Unit,
    onDismiss: () -> Unit,
    /** Turns the TV on (true) or to standby now; offered only where [ScreenSettingsInput.canTv]. */
    onTv: (Boolean) -> Unit = {},
    /** The device's address, model, player and health, as the card knows them. */
    deviceInfo: @Composable () -> Unit = {},
    /** The line under the title: the screen's name and what it runs on. */
    subtitle: String? = null,
) {
    var newName by remember { mutableStateOf(initial.name) }
    var mounted by remember { mutableStateOf(initial.orientation) }
    val touch = remember { TouchChoices(initial) }
    val labels = Orientation.entries.associateWith { stringResource(labelOf(it)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            SignageDialogTitle(
                stringResource(Res.string.signage_screen_settings),
                subtitle,
                icon = Icons.Filled.Settings,
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(spacing12),
                modifier = Modifier.width(DIALOG_WIDTH).verticalScroll(rememberScrollState()),
            ) {
                TextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = stringResource(Res.string.signage_screen_name),
                    modifier = Modifier.fillMaxWidth().testTag(SCREEN_NAME_TAG),
                )
                Column {
                    FieldCaption(
                        stringResource(Res.string.signage_mounting),
                        info = stringResource(Res.string.signage_orientation_hint),
                    )
                    Row(
                        modifier = Modifier.selectableGroup().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(spacing08),
                    ) {
                        Orientation.entries.forEach { orientation ->
                            MountTile(
                                orientation = orientation,
                                label = labels.getValue(orientation),
                                selected = mounted == orientation,
                                onClick = { mounted = orientation },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                    }
                }
                HorizontalDivider(color = AppTheme.colors.outlineVariant)
                TouchSection(initial, touch)
                HorizontalDivider(color = AppTheme.colors.outlineVariant)
                DeviceSection(initial, onTv, deviceInfo) { question ->
                    onDismiss()
                    onAsk(question)
                }
            }
        },
        confirmButton = {
            StandardButton(
                text = stringResource(Res.string.save),
                onClick = {
                    onSave(
                        ScreenSettingsEdit(
                            newName.trim(), mounted, touch.pinChange, touch.gesture, touch.playlistId,
                        ),
                    )
                    onDismiss()
                },
                enabled = newName.isNotBlank() && touch.pinIsValid,
            )
        },
        dismissButton = { CancelButton(onDismiss) },
    )
}

/** The Touchscreen section's choices while the dialog is open. */
private class TouchChoices(initial: ScreenSettingsInput) {
    var gesture by mutableStateOf(initial.gesture)
    var playlistId by mutableStateOf(initial.gesturePlaylistId)
    var newPin by mutableStateOf("")
    var removing by mutableStateOf(false)

    val pinChange: PinChange
        get() = when {
            newPin.isNotEmpty() -> PinChange.Set(newPin)
            removing -> PinChange.Remove
            else -> PinChange.Keep
        }

    val pinIsValid: Boolean get() = newPin.isEmpty() || KioskPin.isValid(newPin)
}

/**
 * Whether holding the corner switches to a touch page; while it does, which playlist (when there is a
 * choice) and the PIN it asks for.
 */
@Composable
private fun TouchSection(initial: ScreenSettingsInput, touch: TouchChoices) {
    InfoSwitch(
        title = stringResource(Res.string.signage_touch_page),
        info = stringResource(Res.string.signage_touch_gesture) + ". " +
            stringResource(Res.string.signage_touch_gesture_hint),
        checked = touch.gesture,
        onChange = { touch.gesture = it },
    )
    if (!touch.gesture) return
    val pages = initial.touchPlaylists
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(AppTheme.colors.onSurface.copy(alpha = PANEL_WASH), AppTheme.shapes.l)
            .border(1.dp, AppTheme.colors.outlineVariant, AppTheme.shapes.l)
            .padding(spacing12),
        verticalArrangement = Arrangement.spacedBy(spacing10),
    ) {
        if (pages.isEmpty()) Hint(stringResource(Res.string.signage_touch_none))
        // Where it switches to and the PIN it asks for, side by side: a PIN is
        // eight digits at most.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing08)) {
            if (pages.isNotEmpty()) {
                val current = pages.firstOrNull { it.id == touch.playlistId } ?: pages.first()
                PickerField(
                    value = current.name,
                    name = stringResource(Res.string.signage_touch_target),
                    options = pages.map { PickerOption(it.name) { KindTile(tileKindOf(it.kind), size = 22.dp) } },
                    onPick = { touch.playlistId = pages[it].id },
                    leading = { KindTile(tileKindOf(current.kind), size = 22.dp) },
                    height = 42.dp,
                    modifier = Modifier.weight(1f),
                )
            }
            PinField(initial.hasPin, touch)
        }
        val status = when {
            touch.removing -> Res.string.signage_kiosk_pin_removing
            initial.hasPin -> Res.string.signage_kiosk_pin_is_set
            else -> Res.string.signage_kiosk_pin_none
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Hint(stringResource(status))
            Spacer(Modifier.width(4.dp))
            InfoHint(stringResource(Res.string.signage_kiosk_pin_hint))
        }
    }
}

/**
 * One way the TV can hang, as a tile: a little screen in that shape with an arrow to its top, and its
 * name under it.
 */
@Composable
private fun MountTile(
    orientation: Orientation,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val scheme = AppTheme.colors
    val shape = AppTheme.shapes.l
    val ink = if (selected) scheme.primary else scheme.onSurfaceVariant
    val portrait = orientation == Orientation.PORTRAIT || orientation == Orientation.PORTRAIT_FLIPPED
    val flipped = orientation == Orientation.LANDSCAPE_FLIPPED || orientation == Orientation.PORTRAIT_FLIPPED
    Column(
        modifier = modifier
            .keyboardFocusRing(shape)
            .clip(shape)
            .background(
                if (selected) scheme.primary.copy(alpha = CHOICE_WASH) else scheme.onSurface.copy(alpha = PANEL_WASH),
            )
            .border(1.5.dp, if (selected) scheme.primary else scheme.outlineVariant, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(start = spacing06, end = spacing06, top = spacing12, bottom = spacing10),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        Box(Modifier.height(40.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier.size(if (portrait) 22.dp else 38.dp, if (portrait) 38.dp else 22.dp)
                    .border(2.dp, ink, AppTheme.shapes.xs),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.ArrowUpward,
                    contentDescription = null,
                    tint = ink,
                    modifier = Modifier.size(12.dp).rotate(if (flipped) HALF_TURN else 0f),
                )
            }
        }
        Text(
            label,
            style = AppTheme.typography.captionStrong,
            fontWeight = FontWeight.SemiBold,
            color = ink,
            textAlign = TextAlign.Center,
        )
    }
}

/** A new PIN, short as the PIN is, and removing the one set. */
@Composable
private fun PinField(hasPin: Boolean, touch: TouchChoices) {
    TextField(
        value = touch.newPin,
        onValueChange = { typed ->
            touch.newPin = typed.filter(Char::isDigit).take(KioskPin.MAX_DIGITS)
            if (touch.newPin.isNotEmpty()) touch.removing = false
        },
        label = stringResource(Res.string.signage_kiosk_pin_new),
        invalid = !touch.pinIsValid,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.width(PIN_WIDTH).testTag(SCREEN_PIN_TAG),
    )
    if (hasPin && !touch.removing) {
        StandardButton(
            text = stringResource(Res.string.signage_kiosk_pin_remove),
            onClick = {
                touch.removing = true
                touch.newPin = ""
            },
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )
    }
}

/** The device itself: what the card knows of it, and Restart, Shut down and Factory reset. */
@Composable
private fun DeviceSection(
    initial: ScreenSettingsInput,
    onTv: (Boolean) -> Unit,
    info: @Composable () -> Unit,
    onAsk: (CardQuestion) -> Unit,
) {
    val canPower = initial.canPower
    // The TV's own power, over HDMI, where it answers: at once, without changing what plays.
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing08)) {
        SectionTitle(stringResource(Res.string.signage_device), Modifier.weight(1f))
        if (initial.canTv) {
            StandardButton(
                text = stringResource(Res.string.signage_tv_on),
                onClick = { onTv(true) },
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
            )
            StandardButton(
                text = stringResource(Res.string.signage_tv_off),
                onClick = { onTv(false) },
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
            )
        }
    }
    info()
    val shape = AppTheme.shapes.l
    Column(
        modifier = Modifier.fillMaxWidth()
            .border(1.dp, AppTheme.colors.error.copy(alpha = DANGER_EDGE), shape)
            .padding(spacing12),
        verticalArrangement = Arrangement.spacedBy(spacing10),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.signage_power_title),
                style = AppTheme.typography.body,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.width(6.dp))
            InfoHint(stringResource(Res.string.signage_power_hint))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing08)) {
            StandardButton(
                text = stringResource(Res.string.signage_restart),
                onClick = { onAsk(CardQuestion.RESTART) },
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
                enabled = canPower,
            )
            StandardButton(
                text = stringResource(Res.string.signage_shut_down),
                onClick = { onAsk(CardQuestion.SHUT_DOWN) },
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
                enabled = canPower,
            )
            Spacer(Modifier.weight(1f))
            // The error red makes it the danger key.
            StandardButton(
                text = stringResource(Res.string.signage_factory_reset),
                onClick = { onAsk(CardQuestion.FACTORY_RESET) },
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Critical,
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = AppTheme.typography.reading, fontWeight = FontWeight.SemiBold, modifier = modifier)
}

@Composable
private fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = AppTheme.typography.caption,
        color = AppTheme.colors.onSurfaceVariant,
        modifier = modifier,
    )
}

private fun labelOf(orientation: Orientation): StringResource = when (orientation) {
    Orientation.LANDSCAPE -> Res.string.signage_orientation_landscape
    Orientation.PORTRAIT -> Res.string.signage_orientation_portrait
    Orientation.LANDSCAPE_FLIPPED -> Res.string.signage_orientation_landscape_flipped
    Orientation.PORTRAIT_FLIPPED -> Res.string.signage_orientation_portrait_flipped
}

/** The dialog's text fields, whose captions are drawn apart from the box a test types into. */
internal const val SCREEN_NAME_TAG = "signage-screen-name"
internal const val SCREEN_PIN_TAG = "signage-screen-pin"
private val DIALOG_WIDTH = 540.dp
private const val PANEL_WASH = 0.03f
private const val CHOICE_WASH = 0.10f
private const val DANGER_EDGE = 0.4f
private const val HALF_TURN = 180f
private val PIN_WIDTH = 120.dp
