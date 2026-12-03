package org.churchpresenter.dialogs

import androidx.compose.ui.graphics.Color
import org.churchpresenter.sharedui.composables.cpColorToHex
import org.churchpresenter.sharedui.composables.cpTryParseHex
import org.churchpresenter.sharedui.utils.Utils
import org.churchpresenter.settings.CustomThemeColors
import org.churchpresenter.settings.ListRowSpacing
import org.churchpresenter.theme.DEFAULT_ROW_SPACING
import org.churchpresenter.theme.DefaultCustomAccent
import org.churchpresenter.theme.ThemeCustomization

/**
 * What the Customize Theme dialog hands back on Apply, in the shape settings store it.
 *
 * [useCustomColors] says whether to switch to the Custom theme; font and sizes apply either way.
 */
data class ThemeCustomizationChoice(
    val useCustomColors: Boolean,
    val accentHex: String,
    val dark: Boolean,
    val colors: CustomThemeColors = CustomThemeColors(),
    val fontFamily: String,
    val fontScale: Float,
    val uiScale: Float = 1f,
    val rowSpacing: ListRowSpacing = ListRowSpacing.NORMAL,
)

private fun String.toColorOrNull(): Color? = takeIf { it.isNotBlank() }?.let(::cpTryParseHex)

fun ThemeCustomizationChoice.toCustomization() = ThemeCustomization(
    accent = cpTryParseHex(accentHex) ?: DefaultCustomAccent,
    dark = dark,
    background = colors.background.toColorOrNull(),
    secondary = colors.secondary.toColorOrNull(),
    text = colors.text.toColorOrNull(),
    success = colors.success.toColorOrNull(),
    warning = colors.warning.toColorOrNull(),
    error = colors.error.toColorOrNull(),
    selection = colors.selection.toColorOrNull(),
    fontFamily = fontFamily.takeIf { it.isNotBlank() }?.let(Utils::systemFontFamilyOrDefault),
    fontScale = fontScale,
    uiScale = uiScale,
    rowSpacing = rowSpacing.factor,
)

/** How far each [ListRowSpacing] shrinks a row's padding. */
val ListRowSpacing.factor: Float
    get() = when (this) {
        ListRowSpacing.NORMAL -> DEFAULT_ROW_SPACING
        ListRowSpacing.THIN -> THIN_ROW_SPACING
        ListRowSpacing.THINNER -> THINNER_ROW_SPACING
    }

private const val THIN_ROW_SPACING = 0.35f
private const val THINNER_ROW_SPACING = 0.1f

fun defaultChoice(useCustomColors: Boolean) = ThemeCustomizationChoice(
    useCustomColors = useCustomColors,
    accentHex = cpColorToHex(DefaultCustomAccent),
    dark = ThemeCustomization().dark,
    colors = CustomThemeColors(),
    fontFamily = "",
    fontScale = ThemeCustomization().fontScale,
)

/** A picked color as the settings store it; no color is Auto, the empty string. */
internal fun hexOf(color: Color?): String = color?.let { cpColorToHex(it).uppercase() }.orEmpty()
