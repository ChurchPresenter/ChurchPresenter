package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.dialog_choose_color
import org.churchpresenter.strings.generated.resources.label_hex
import org.churchpresenter.strings.generated.resources.ok
import org.churchpresenter.strings.generated.resources.recent
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing20
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

private const val HUE_DEGREES = 360f
private const val HUE_SECTOR_DEGREES = 60f
private const val HUE_SECTOR_MAX = 5
private const val HUE_SECTOR_BLUE_GREEN = 3
private const val HUE_SECTOR_BLUE_RED = 4
private const val HEX_ARGB_LENGTH = 8
private const val HEX_RGB_LENGTH = 6
private const val HEX_RADIX = 16
private const val HEX_PAIR = 2

/**
 * A beautiful Compose-native color picker dialog.
 *
 * Features:
 *  - 2-D saturation/brightness gradient panel
 *  - Hue rainbow slider
 *  - Live color preview swatch
 *  - Hex text field (two-way bound)
 *  - OK / Cancel buttons
 *
 * @param initialHex  Starting color as "#RRGGBB"
 * @param onDismiss   Called when the dialog is dismissed (cancel or OK)
 * @param onColorSelected  Called with the new "#RRGGBB" hex when OK is pressed
 */
@Composable
fun ColorPickerDialog(
    initialHex: String,
    onDismiss: () -> Unit,
    onColorSelected: (String) -> Unit,
) {
    val initialColor = cpTryParseHex(initialHex) ?: Color.White
    val (initH, initS, initV) = cpColorToHsv(initialColor)

    var hue by remember { mutableStateOf(initH) }
    var saturation by remember { mutableStateOf(initS) }
    var brightness by remember { mutableStateOf(initV) }
    var hexText by remember { mutableStateOf(cpColorToHex(initialColor)) }
    var hexError by remember { mutableStateOf(false) }

    /** Recompute hex text from current HSV sliders */
    fun syncHex() {
        hexText = cpColorToHex(cpHsvToColor(hue, saturation, brightness))
        hexError = false
    }

    val currentColor = cpHsvToColor(hue, saturation, brightness)

    Dialog(onDismissRequest = onDismiss) {
        Panel(
            shape = AppTheme.shapes.dialog,
            color = AppTheme.colors.surface,
            tonalElevation = 8.dp,
            // No fixed heightIn cap: this Dialog is a Compose overlay layer bounded by whatever
            // window hosts it (AddLabelDialog's own fixed 500x400 native window, or the much
            // taller Options/Settings window), not an independent OS window — so an unscrollable
            // Column here can silently push the Cancel/OK row past the small AddLabelDialog
            // window's edge with nowhere to grow. A hardcoded dp cap "fixes" that by capping this
            // dialog's height in EVERY host, including tall ones with plenty of room, artificially
            // truncating content that would otherwise fit — the scrollable middle section below is
            // enough on its own: it consumes only whatever height is actually left over after the
            // fixed title/button rows, scrolling if that's not enough, sized to nothing if it is.
            modifier = Modifier.width(300.dp),
        ) {
            Column(
                modifier = Modifier.padding(spacing20),
                verticalArrangement = Arrangement.spacedBy(spacing12),
            ) {
                Text(
                    text = stringResource(Res.string.dialog_choose_color),
                    style = AppTheme.typography.title,
                    color = AppTheme.colors.onSurface,
                )

                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(spacing12),
                ) {
                    // ── Saturation / Brightness square ──────────────────────────
                    SvPanel(
                        hue = hue,
                        saturation = saturation,
                        brightness = brightness,
                        onChanged = { s, v ->
                            saturation = s
                            brightness = v
                            syncHex()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(AppTheme.shapes.control)
                            .testTag("colorPickerSvPanel"),
                    )

                    // ── Hue rainbow bar ─────────────────────────────────────────
                    HueBar(
                        hue = hue,
                        onHueChange = { h ->
                            hue = h
                            syncHex()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .clip(AppTheme.shapes.panel)
                            .testTag("colorPickerHueBar"),
                    )

                    // ── Preview swatch + hex text field ─────────────────────────
                    HexRow(currentColor, hexText, hexError) { text ->
                        hexText = text
                        val parsed = cpTryParseHex(text)
                        if (parsed != null) {
                            val (h, s, v) = cpColorToHsv(parsed)
                            hue = h
                            saturation = s
                            brightness = v
                            hexError = false
                        } else {
                            hexError = text.isNotEmpty() && text != "#"
                        }
                    }

                    // ── Recent colors ─────────────────────────────────────────
                    RecentColorSwatches { recentColor ->
                        val (h, s, v) = cpColorToHsv(recentColor)
                        hue = h
                        saturation = s
                        brightness = v
                        syncHex()
                    }
                }

                // ── Buttons ─────────────────────────────────────────────────
                ColorPickerButtons(
                    canConfirm = !hexError && cpTryParseHex(hexText) != null,
                    onCancel = onDismiss,
                    onConfirm = {
                        val hex = cpColorToHex(currentColor)
                        RecentColors.add(hex)
                        onColorSelected(hex)
                        onDismiss()
                    },
                )
            }
        }
    }
}

/** Cancel and OK, at the end of the dialog. */
@Composable
private fun ColorPickerButtons(canConfirm: Boolean, onCancel: () -> Unit, onConfirm: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StandardButton(
            text = stringResource(Res.string.cancel),
            onClick = onCancel,
            hierarchy = ButtonHierarchy.Tertiary,
        )
        Spacer(Modifier.width(8.dp))
        StandardButton(
            text = stringResource(Res.string.ok),
            onClick = onConfirm,
            hierarchy = ButtonHierarchy.Primary,
            enabled = canConfirm,
        )
    }
}

@Composable
private fun HexRow(currentColor: Color, hexText: String, hexError: Boolean, onHexChange: (String) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing12),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(AppTheme.shapes.control)
                .background(currentColor)
                .border(
                    1.dp,
                    AppTheme.colors.outline.copy(alpha = 0.5f),
                    AppTheme.shapes.control,
                ),
        )
        TextField(
            value = hexText,
            onValueChange = onHexChange,
            label = stringResource(Res.string.label_hex),
            invalid = hexError,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun RecentColorSwatches(onPick: (Color) -> Unit) {
    if (RecentColors.colors.isNotEmpty()) {
        Text(
            stringResource(Res.string.recent),
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.onSurfaceVariant,
        )
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing04),
            verticalArrangement = Arrangement.spacedBy(spacing04),
        ) {
            RecentColors.colors.forEach { recentHex ->
                val recentColor = cpTryParseHex(recentHex) ?: Color.White
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(recentColor, AppTheme.shapes.tag)
                        .border(1.dp, AppTheme.colors.outline.copy(alpha = 0.4f), AppTheme.shapes.tag)
                        .testTag("recentColor_$recentHex")
                        .clickable { onPick(recentColor) },
                )
            }
        }
    }
}

// ── Sub-composables ──────────────────────────────────────────────────────────

@Composable
internal fun SvPanel(
    hue: Float,
    saturation: Float,
    brightness: Float,
    onChanged: (saturation: Float, brightness: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val hueColor = cpHsvToColor(hue, 1f, 1f)

    Box(
        modifier = modifier
            .onSizeChanged { canvasSize = it }
            .pointerInput(canvasSize) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val (w, h) = canvasSize
                    fun update(pos: Offset) {
                        onChanged(
                            (pos.x / w).coerceIn(0f, 1f),
                            (1f - pos.y / h).coerceIn(0f, 1f),
                        )
                    }
                    update(down.position)
                    drag(down.id) { change ->
                        change.consume()
                        update(change.position)
                    }
                }
            },
    ) {
        // Background gradient layers
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(brush = Brush.horizontalGradient(listOf(Color.White, hueColor)))
            drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
        }
        // Circular selector indicator
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = saturation * size.width
            val cy = (1f - brightness) * size.height
            drawCircle(Color.White, radius = 8.dp.toPx(), center = Offset(cx, cy), style = Stroke(2.dp.toPx()))
            drawCircle(
                Color.Black.copy(alpha = 0.4f),
                radius = 9.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(1.dp.toPx()),
            )
        }
    }
}

@Composable
internal fun HueBar(
    hue: Float,
    onHueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var barWidth by remember { mutableStateOf(0) }

    // Rainbow stops: R → Y → G → C → B → M → R
    val rainbowBrush = remember {
        Brush.horizontalGradient(
            listOf(
                Color(0xFFFF0000),
                Color(0xFFFFFF00),
                Color(0xFF00FF00),
                Color(0xFF00FFFF),
                Color(0xFF0000FF),
                Color(0xFFFF00FF),
                Color(0xFFFF0000),
            ),
        )
    }

    Box(
        modifier = modifier
            .onSizeChanged { barWidth = it.width }
            .pointerInput(barWidth) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    fun update(x: Float) = onHueChange((x / barWidth * HUE_DEGREES).coerceIn(0f, HUE_DEGREES))
                    update(down.position.x)
                    drag(down.id) { change ->
                        change.consume()
                        update(change.position.x)
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(brush = rainbowBrush)
            // Thumb line
            val x = hue / 360f * size.width
            drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), strokeWidth = 3.dp.toPx())
            drawLine(
                Color.Black.copy(alpha = 0.35f),
                Offset(x - 1.dp.toPx(), 0f),
                Offset(x - 1.dp.toPx(), size.height),
                strokeWidth = 1.dp.toPx(),
            )
        }
    }
}

// ── Internal helpers (prefixed with "cp" to avoid clashing with other files) ──

internal fun cpHsvToColor(h: Float, s: Float, v: Float): Color {
    val c = v * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = v - c
    val (r, g, b) = when ((h / HUE_SECTOR_DEGREES).toInt().coerceIn(0, HUE_SECTOR_MAX)) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        HUE_SECTOR_BLUE_GREEN -> Triple(0f, x, c)
        HUE_SECTOR_BLUE_RED -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r + m).coerceIn(0f, 1f),
        green = (g + m).coerceIn(0f, 1f),
        blue = (b + m).coerceIn(0f, 1f),
    )
}

internal fun cpColorToHsv(color: Color): Triple<Float, Float, Float> {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val v = max
    val s = if (max > 0.001f) delta / max else 0f
    val h = when {
        delta < 0.001f -> 0f
        max == r -> 60f * (((g - b) / delta) % 6f)
        max == g -> 60f * ((b - r) / delta + 2f)
        else -> 60f * ((r - g) / delta + 4f)
    }.let { if (it < 0f) it + 360f else it }
    return Triple(h, s, v)
}

fun cpColorToHex(color: Color): String {
    val r = (color.red * 255f).toInt().coerceIn(0, 255)
    val g = (color.green * 255f).toInt().coerceIn(0, 255)
    val b = (color.blue * 255f).toInt().coerceIn(0, 255)
    return "#%02X%02X%02X".format(r, g, b)
}

fun cpTryParseHex(hex: String): Color? = try {
    val clean = hex.trim().removePrefix("#")
    when (clean.length) {
        HEX_ARGB_LENGTH -> {
            val a = clean.substring(0, 2).toInt(16)
            val r = clean.substring(2, 4).toInt(16)
            val g = clean.substring(4, 6).toInt(16)
            val b = clean.substring(6, 8).toInt(16)
            Color(r, g, b, a)
        }
        HEX_RGB_LENGTH -> Color(
            clean.substring(0, 2).toInt(HEX_RADIX),
            clean.substring(HEX_PAIR, HEX_PAIR * 2).toInt(HEX_RADIX),
            clean.substring(HEX_PAIR * 2, HEX_RGB_LENGTH).toInt(HEX_RADIX),
        )
        else -> null
    }
} catch (_: Exception) { null }
