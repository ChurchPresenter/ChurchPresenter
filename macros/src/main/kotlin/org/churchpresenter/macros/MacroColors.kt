package org.churchpresenter.macros

import androidx.compose.ui.graphics.Color
import org.churchpresenter.settings.MACRO_COLORS
import org.churchpresenter.settings.Macro
import org.churchpresenter.settings.colorHex
import org.churchpresenter.sharedui.utils.Utils

/** The colors the builder offers first -- see [MACRO_COLORS]. */
val MACRO_SWATCHES: List<String> get() = MACRO_COLORS

/** [macro]'s color: its own, or the swatch its place [index] in the list gives it. */
fun macroColor(macro: Macro, index: Int): Color =
    parseMacroColor(macro.colorHex(index)) ?: Utils.parseHexColor(MACRO_COLORS.first())

/** [macro]'s key background, or null for the theme's own key. */
fun macroBackground(macro: Macro): Color? = parseMacroColor(macro.background)

/** [hex] (`#RRGGBB`) as a color, or null for one that is not a color. */
fun parseMacroColor(hex: String): Color? =
    if (HEX.matches(hex.trim())) Utils.parseHexColor(hex.trim()) else null

private val HEX = Regex("#[0-9A-Fa-f]{6}")
