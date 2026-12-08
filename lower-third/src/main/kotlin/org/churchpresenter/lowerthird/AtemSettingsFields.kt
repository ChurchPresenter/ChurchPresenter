package org.churchpresenter.lowerthird

import org.churchpresenter.atem.AtemState
import org.churchpresenter.atem.formatAtemFps
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import org.churchpresenter.hosanna.composables.field.NumberField
import org.churchpresenter.hosanna.composables.model.NumberFieldActions
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.timer_step_decrease
import org.churchpresenter.strings.generated.resources.timer_step_increase
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import androidx.compose.ui.Modifier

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

/** The highest slot, M/E or keyer number the field takes before the switcher has been detected. */
private const val UNDETECTED_SLOT_MAX = 99

/**
 * A slot, M/E or keyer number. Stored 0-based (protocol) but displayed 1-based like ATEM Software
 * Control; once the switcher has been [detected] to have that many, the label gives the range and
 * the field keeps to it. [onSlot] receives the 0-based value.
 */
@Composable
internal fun AtemSlotField(
    baseLabel: String,
    slot: Int,
    detected: Int,
    modifier: Modifier = Modifier,
    onSlot: (Int) -> Unit,
) {
    val label = if (detected > 0) "$baseLabel (1–$detected)" else baseLabel
    AtemNumberField(
        value = slot + 1,
        label = label,
        range = NumberRange(1.0, (if (detected > 0) detected else UNDETECTED_SLOT_MAX).toDouble()),
        modifier = modifier,
        name = baseLabel,
    ) { onSlot((it - 1).coerceAtLeast(0)) }
}

/** A whole-number setting over [range], its arrows named after [name] (the [label] by default). */
@Composable
internal fun AtemNumberField(
    value: Int,
    label: String,
    range: NumberRange,
    modifier: Modifier = Modifier,
    name: String = label,
    onValue: (Int) -> Unit,
) {
    NumberField(
        value = value.toDouble(),
        onValueChange = { onValue(it.roundToInt()) },
        label = label,
        range = range,
        actions = NumberFieldActions(
            increase = stringResource(Res.string.timer_step_increase, name),
            decrease = stringResource(Res.string.timer_step_decrease, name),
        ),
        modifier = modifier,
    )
}
