package org.churchpresenter.macros

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.settings.MACRO_COLORS
import org.churchpresenter.settings.Macro
import org.churchpresenter.settings.colorHex
import org.churchpresenter.sharedui.utils.Utils
import org.churchpresenter.theme.elevationPalette
import org.churchpresenter.theme.raised

/** The colors the builder offers first -- see [MACRO_COLORS]. */
val MACRO_SWATCHES: List<String> get() = MACRO_COLORS

/** [macro]'s color: its own, or the swatch its place [index] in the list gives it. */
fun macroColor(macro: Macro, index: Int): Color =
    parseMacroColor(macro.colorHex(index)) ?: Utils.parseHexColor(MACRO_COLORS.first())

/** [label], a Run Macro key as Keyboard Shortcuts shows it, cut down for a key's corner: `⌃⌥1` → `⌥1`. */
fun shortKeyLabel(label: String): String = label.replace("⌃⌥", "⌥").replace("Ctrl+Alt+", "Alt+")

/** [hex] (`#RRGGBB`) as a color, or null for one that is not a color. */
fun parseMacroColor(hex: String): Color? =
    if (HEX.matches(hex.trim())) Utils.parseHexColor(hex.trim()) else null

private val HEX = Regex("#[0-9A-Fa-f]{6}")

/**
 * One macro as a key on a control surface: a raised key, its color as a light, its icon and name,
 * its shortcut in the corner, and a bar that fills as a run goes through its steps.
 *
 * [progress] is how far a run is, 0 to 1, or null when it is not running. With no icon the name is
 * set larger and the light becomes a bar.
 */
@Composable
@Suppress("LongParameterList")
fun MacroKey(
    name: String,
    icon: String,
    color: Color,
    keyLabel: String,
    progress: Float?,
    onClick: () -> Unit,
    clickLabel: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val running = progress != null
    val vector = remember(icon) { MacroIcons.icon(icon) }
    val palette = elevationPalette()
    // The theme's own raised key -- tinted with the macro's color while it runs, pressed in.
    val fill = if (running) palette.tinted(lerp(palette.key.bottom, color, RUNNING_TINT), Color.White) else palette.key
    val ink = if (running) Color.White else MaterialTheme.colorScheme.onSurface
    Box(
        modifier = modifier
            .height(KEY_HEIGHT)
            .raised(
                shape,
                fill,
                palette,
                pressed = pressed || running,
                hovered = hovered,
                ring = ringFor(running, color),
            )
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics { contentDescription = clickLabel },
    ) {
        if (vector != null) {
            Box(
                Modifier.padding(7.dp).size(6.dp).clip(CircleShape)
                    .background(color.copy(alpha = if (running) 1f else LED_OFF)),
            )
        } else {
            Box(
                Modifier.align(Alignment.TopCenter).padding(top = 7.dp).width(26.dp).height(4.dp)
                    .clip(RoundedCornerShape(2.dp)).background(color.copy(alpha = if (running) 1f else BAR_OFF)),
            )
        }
        Text(
            shortKeyLabel(keyLabel),
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 5.dp, end = 6.dp),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 4.dp).padding(top = 4.dp),
        ) {
            if (vector != null) {
                Icon(
                    vector,
                    contentDescription = null,
                    tint = if (running) ink else color,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                name,
                fontSize = if (vector != null) 10.sp else 12.sp,
                lineHeight = if (vector != null) 11.5.sp else 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = ink,
            )
        }
        Box(
            Modifier.align(Alignment.BottomCenter).padding(horizontal = 8.dp, vertical = 5.dp)
                .fillMaxWidth().height(2.dp).clip(RoundedCornerShape(1.dp))
                .background(Color.Black.copy(alpha = TRACK_ALPHA)),
        ) {
            Box(Modifier.fillMaxWidth(progress ?: 0f).height(2.dp).background(color))
        }
    }
}

/** How tall a macro key is. */
val KEY_HEIGHT: Dp = 74.dp

private const val RUNNING_TINT = 0.55f
private const val LED_OFF = 0.35f
private const val BAR_OFF = 0.75f
private const val TRACK_ALPHA = 0.35f

/** A running key is ringed in its color; one at rest has no ring of its own. */
private fun ringFor(running: Boolean, color: Color): Color = if (running) color else Color.Unspecified
