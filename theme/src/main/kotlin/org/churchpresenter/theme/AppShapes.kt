package org.churchpresenter.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How rounded the whole app is: every radius in [AppRadius] is its own size times this. 1 is the
 * app as designed, 0 is square corners everywhere. Pills and circles stay round whatever it is.
 */
const val ROUNDNESS = 1f

/** A radius of the app's own surfaces, written as a [base] drawn at [CORNER_SCALE]. */
private fun surface(base: Int): Dp = base.dp * CORNER_SCALE * ROUNDNESS

/** A radius drawn as written. */
private fun exact(radius: Int): Dp = radius.dp * ROUNDNESS

/**
 * Every corner radius in the app, defined here and nowhere else.
 *
 * [XS] to [XL] are the components' steps. [Hairline] to [Hero] are the app's own surfaces, smallest
 * first. The last group is for outlines drawn on a canvas that match none of the others.
 */
object AppRadius {
    val XS: Dp = exact(4)
    val S: Dp = exact(6)
    val M: Dp = exact(8)
    val L: Dp = exact(12)
    val XL: Dp = exact(16)

    val Hairline: Dp = surface(1)
    val Mark: Dp = surface(2)
    val Badge: Dp = surface(3)
    val Tag: Dp = surface(4)
    val Swatch: Dp = surface(5)
    val Chip: Dp = surface(6)
    val Tile: Dp = surface(7)
    val Control: Dp = surface(8)
    val Row: Dp = surface(9)
    val Card: Dp = surface(10)
    val Section: Dp = surface(11)
    val Panel: Dp = surface(12)
    val Well: Dp = surface(13)
    val Feature: Dp = surface(14)
    val Dialog: Dp = surface(16)
    val Popover: Dp = surface(17)
    val Hero: Dp = surface(18)

    /** The line under the selected tab. */
    val TabIndicator: Dp = exact(3)

    /** The dashed area files are dropped on in the Converter. */
    val FileDropOutline: Dp = exact(10)

    /** The dashed "add a step" row of a signage rotation. */
    val AddStepOutline: Dp = exact(11)

    /** The dashed box around what only dev mode shows. */
    val DevBoxOutline: Dp = exact(14)

    /** The radius of a track [padding] around corners of [inner]: square when they are. */
    fun nested(inner: Dp, padding: Dp): Dp = if (inner == 0.dp) 0.dp else inner + padding
}

/**
 * The corners of what the outputs draw. [ROUNDNESS] does not apply: restyling the app must not change
 * what is projected.
 */
object OutputRadius {
    /** The cards behind dictionary entries, captions and subtitles. */
    val Card: Dp = 16.dp

    /** The Q&A question and QR panels. */
    val Panel: Dp = 24.dp
}

@Immutable
data class AppShapes(
    val xs: Shape,
    val s: Shape,
    val m: Shape,
    val l: Shape,
    val xl: Shape,
    val full: Shape,
) {
    // The app's own surfaces, smallest first -- each is the radius of the same name in AppRadius.
    val hairline: RoundedCornerShape = RoundedCornerShape(AppRadius.Hairline)
    val mark: RoundedCornerShape = RoundedCornerShape(AppRadius.Mark)
    val badge: RoundedCornerShape = RoundedCornerShape(AppRadius.Badge)
    val tag: RoundedCornerShape = RoundedCornerShape(AppRadius.Tag)
    val swatch: RoundedCornerShape = RoundedCornerShape(AppRadius.Swatch)
    val chip: RoundedCornerShape = RoundedCornerShape(AppRadius.Chip)
    val tile: RoundedCornerShape = RoundedCornerShape(AppRadius.Tile)
    val control: RoundedCornerShape = RoundedCornerShape(AppRadius.Control)
    val row: RoundedCornerShape = RoundedCornerShape(AppRadius.Row)
    val card: RoundedCornerShape = RoundedCornerShape(AppRadius.Card)
    val section: RoundedCornerShape = RoundedCornerShape(AppRadius.Section)
    val panel: RoundedCornerShape = RoundedCornerShape(AppRadius.Panel)
    val well: RoundedCornerShape = RoundedCornerShape(AppRadius.Well)
    val feature: RoundedCornerShape = RoundedCornerShape(AppRadius.Feature)
    val dialog: RoundedCornerShape = RoundedCornerShape(AppRadius.Dialog)
    val popover: RoundedCornerShape = RoundedCornerShape(AppRadius.Popover)
    val hero: RoundedCornerShape = RoundedCornerShape(AppRadius.Hero)

    /** The colored chip of a live tool, rounded in proportion to its [size]. */
    fun liveTool(size: Dp): RoundedCornerShape = proportional(size, LIVE_TOOL_ROUNDING)

    /** The tile that shows what kind of thing a signage entry is. */
    fun kindTile(size: Dp): RoundedCornerShape = proportional(size, KIND_TILE_ROUNDING)

    /** The tinted square behind a settings card's icon. */
    fun iconChip(size: Dp): RoundedCornerShape = proportional(size, ICON_CHIP_ROUNDING)

    private fun proportional(size: Dp, fraction: Float) = RoundedCornerShape(size * fraction * ROUNDNESS)
}

private const val LIVE_TOOL_ROUNDING = 0.31f
private const val KIND_TILE_ROUNDING = 0.27f
private const val ICON_CHIP_ROUNDING = 0.3f * CORNER_SCALE

/** This shape with only its top corners rounded. */
fun CornerBasedShape.top(): CornerBasedShape = copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize)

/** This shape with only its bottom corners rounded. */
fun CornerBasedShape.bottom(): CornerBasedShape = copy(topStart = ZeroCornerSize, topEnd = ZeroCornerSize)

val DefaultAppShapes = AppShapes(
    xs = RoundedCornerShape(AppRadius.XS),
    s = RoundedCornerShape(AppRadius.S),
    m = RoundedCornerShape(AppRadius.M),
    l = RoundedCornerShape(AppRadius.L),
    xl = RoundedCornerShape(AppRadius.XL),
    full = CircleShape,
)

/** A speech bubble said from the start side: its tail corner is the top start one. */
val SpeechFromStartShape: Shape = RoundedCornerShape(
    topStart = AppRadius.XS,
    topEnd = AppRadius.L,
    bottomEnd = AppRadius.L,
    bottomStart = AppRadius.L,
)

/** A speech bubble said from the end side: its tail corner is the bottom end one. */
val SpeechFromEndShape: Shape = RoundedCornerShape(
    topStart = AppRadius.L,
    topEnd = AppRadius.L,
    bottomEnd = AppRadius.XS,
    bottomStart = AppRadius.L,
)
