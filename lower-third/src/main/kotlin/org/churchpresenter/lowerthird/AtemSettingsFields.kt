package org.churchpresenter.lowerthird

import org.churchpresenter.atem.AtemState
import org.churchpresenter.atem.formatAtemFps
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import org.churchpresenter.hosanna.composables.field.TextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType

/** The switcher's video mode and frame rate, and how much clip memory it holds, in one line. */
internal fun describeAtemState(state: AtemState): String = buildString {
    val fpsLabel = formatAtemFps(state.fps)
    append("${state.videoMode} ($fpsLabel fps)")
    if (state.clipMaxFrames.isNotEmpty()) {
        val capacity = state.clipMaxFrames.distinct()
            .joinToString("/") { frames ->
                val secs = String.format(java.util.Locale.US, "%.1f", frames / state.fps)
                "$frames frames (≈${secs}s)"
            }
        append(" — ${state.clipSlots.size} clips × up to $capacity")
        if (state.unassignedFrames > 0) {
            append(", ${state.unassignedFrames} frames unassigned")
        }
    }
}

/**
 * A slot, M/E or keyer number. Stored 0-based (protocol) but displayed 1-based like ATEM Software
 * Control; once the switcher has been [detected] to have that many, the label gives the range and a
 * number outside it shows as an error. [onSlot] receives the 0-based value.
 */
@Composable
internal fun AtemSlotField(
    baseLabel: String,
    slot: Int,
    detected: Int,
    modifier: Modifier = Modifier,
    onSlot: (Int) -> Unit,
) {
    var text by remember(slot) { mutableStateOf((slot + 1).toString()) }
    TextField(
        value = text,
        onValueChange = { v ->
            text = v
            v.toIntOrNull()?.let { onSlot((it - 1).coerceAtLeast(0)) }
        },
        label = if (detected > 0) "$baseLabel (1–$detected)" else baseLabel,
        modifier = modifier,
        invalid = detected > 0 && text.toIntOrNull()?.let { it !in 1..detected } != false,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

/** A whole-number setting, saved whenever its text parses. */
@Composable
internal fun AtemNumberField(value: Int, label: String, modifier: Modifier = Modifier, onValue: (Int) -> Unit) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    TextField(
        value = text,
        onValueChange = { v ->
            text = v
            v.toIntOrNull()?.let(onValue)
        },
        label = label,
        modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}
