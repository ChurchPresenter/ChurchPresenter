package org.churchpresenter.hosanna.composables.model

import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter

/**
 * How much a button stands out: [Primary] is filled, [Secondary] is tonal and [Tertiary] is text only.
 */
enum class ButtonHierarchy { Primary, Secondary, Tertiary }

/**
 * What a button does, which picks its colors: [Default] (primary), [Critical] (error), [Neutral] (secondary),
 * [Success] (success), [Warning] (tertiary) and [Subtle] (the gray of the surface it sits on).
 */
enum class ButtonIntent { Default, Critical, Neutral, Success, Warning, Subtle }

/**
 * The side of an icon or circular button: [Large], [Medium], [Small], or [Compact] for the dense rows of a list.
 */
enum class IconButtonSize { Large, Medium, Small, Compact }

/**
 * The size of a floating action button: [Regular] or [Small].
 */
enum class FabSize { Regular, Small }

/**
 * The height of a segmented button: [Default] or [Small].
 */
enum class SegmentedButtonSize { Default, Small }

/**
 * A font style that can be switched on and off: [Bold], [Italic], [Underline], [Strikethrough], [Shadow] and
 * [Outline].
 */
enum class TextStyleToggle { Bold, Italic, Underline, Strikethrough, Shadow, Outline }

/**
 * One segment of a [org.churchpresenter.hosanna.composables.button.SegmentedButton].
 *
 * @property label the segment's text, also its name for screen readers when [iconOnly] is set.
 * @property icon an optional icon before the label.
 * @property iconOnly shows only the icon.
 * @property enabled whether the segment can be picked.
 * @property modifier applied to this segment, such as a guide target or a test tag.
 */
class SegmentedOption(
    val label: String,
    val icon: Painter? = null,
    val iconOnly: Boolean = false,
    val enabled: Boolean = true,
    val modifier: Modifier = Modifier,
    val tooltip: String? = null,
)
