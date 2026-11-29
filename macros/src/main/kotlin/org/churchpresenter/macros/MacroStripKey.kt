package org.churchpresenter.macros

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.theme.components.ControlTooltip
import org.churchpresenter.theme.elevationPalette
import org.churchpresenter.theme.raised

/**
 * One macro as a 48dp square key on the Macros strip: its color as a light, its icon (or its
 * initials when it has none), a bar that fills as a run goes through its steps, and its name and
 * shortcut in a tooltip.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
@Suppress("LongParameterList")
fun MacroStripKey(
    name: String,
    icon: String,
    color: Color,
    /** The key's background, or null for the theme's own key. */
    background: Color?,
    keyLabel: String,
    progress: Float?,
    onClick: () -> Unit,
    clickLabel: String,
    modifier: Modifier = Modifier,
) {
    val tip = if (keyLabel.isBlank()) name else "$name  ·  $keyLabel"
    TooltipArea(
        tooltip = { ControlTooltip(tip) },
        tooltipPlacement = TooltipPlacement.ComponentRect(
            anchor = Alignment.TopCenter,
            alignment = Alignment.TopCenter,
            offset = DpOffset(0.dp, -TOOLTIP_GAP),
        ),
        modifier = modifier,
    ) {
        StripKeyFace(name, icon, color, background, progress, onClick, clickLabel)
    }
}

@Composable
@Suppress("LongParameterList")
private fun StripKeyFace(
    name: String,
    icon: String,
    color: Color,
    background: Color?,
    progress: Float?,
    onClick: () -> Unit,
    clickLabel: String,
) {
    val shape = RoundedCornerShape(8.dp)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val running = progress != null
    val vector = remember(icon) { MacroIcons.icon(icon) }
    val palette = elevationPalette()
    // The theme's own raised key -- tinted with the macro's color while it runs, pressed in.
    val base = background ?: palette.key.bottom
    val fill = when {
        running -> palette.tinted(lerp(base, color, RUNNING_TINT), Color.White)
        background != null -> palette.tinted(background, Color.White)
        else -> palette.key
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(STRIP_KEY_SIZE)
            .raised(
                shape,
                fill,
                palette,
                pressed = pressed || running,
                hovered = hovered,
                ring = if (running) color else Color.Unspecified,
            )
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = clickLabel },
    ) {
        Box(
            Modifier.align(Alignment.TopStart).padding(5.dp).size(5.dp).clip(CircleShape)
                .background(color.copy(alpha = if (running) 1f else LED_OFF)),
        )
        if (vector != null) {
            Icon(
                vector,
                contentDescription = null,
                tint = if (running) Color.White else color,
                modifier = Modifier.padding(bottom = 3.dp).size(20.dp),
            )
        } else {
            Text(
                initials(name),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (running) Color.White else color,
                modifier = Modifier.padding(bottom = 3.dp),
            )
        }
        Box(
            Modifier.align(Alignment.BottomCenter).padding(horizontal = 6.dp, vertical = 4.dp)
                .fillMaxWidth().height(2.dp).clip(RoundedCornerShape(1.dp))
                .background(Color.Black.copy(alpha = TRACK_ALPHA)),
        ) {
            Box(Modifier.fillMaxWidth(progress ?: 0f).height(2.dp).background(color))
        }
    }
}

/**
 * [name]'s initials for a key with no icon: the first letter of its first two words, `Altar Call` →
 * `AC`, or a single word's first two letters, `Sermon` → `SE`.
 */
internal fun initials(name: String): String {
    val words = name.split(' ').filter { it.isNotBlank() }
    val letters = if (words.size > 1) "${words[0].first()}${words[1].first()}" else words.firstOrNull()?.take(2) ?: "?"
    return letters.uppercase()
}

/** How big a key on the Macros strip is. */
val STRIP_KEY_SIZE: Dp = 48.dp

private val TOOLTIP_GAP = 6.dp
private const val RUNNING_TINT = 0.55f
private const val LED_OFF = 0.45f
private const val TRACK_ALPHA = 0.35f
