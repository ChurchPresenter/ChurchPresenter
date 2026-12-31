package org.churchpresenter.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp

/** What the output shows behind content: black, whatever the app's theme, as a projector does. */
private val OutputScreen = Color(0xFF0B0C0E)
private val OnOutputScreen = Color(0xFFFFFFFF)

private val CheckerLight = Color(0xFF8C8C8C)
private val CheckerDark = Color(0xFF6B6B6B)

private val DiffAddedFill = Color(0xFF1B3A2A)
private val DiffAddedInk = Color(0xFF7EE2A8)
private val DiffRemovedFill = Color(0xFF3A1B1B)
private val DiffRemovedInk = Color(0xFFE27E7E)

private const val SELECTED_ACCENT_TOWARD_TEXT = 0.35f
private const val SELECTED_ACCENT_STEP = 0.05f

private val TallyPreview = Color(0xFF00C853)

/** A printed puzzle: it looks like paper in every theme. */
private val Paper = Color(0xFFFFFFFF)
private val OnPaper = Color(0xFF1A1A1A)
private val PaperLine = Color(0xFF9E9E9E)
private val PaperMarker = Color(0xFF1565C0)
private val PaperMarkerContainer = Color(0xFFBBDEFB)

/**
 * The colors components draw with, read from the app's active theme: its Material roles from
 * [scheme] and the roles Material has no name for from [semantic]. The names are the theme's own,
 * so a component asks for `live` or `onSurfaceFaint` and the theme decides what that is.
 */
@Immutable
class ThemeColors(private val scheme: ColorScheme, private val semantic: SemanticColors) {
    /** The Material scheme itself, for a tool that derives a palette of its own from it. */
    val materialScheme get() = scheme

    val selectedAccent: Color
        get() {
            val row = selectedFill(hovered = true).compositeOver(if (isDark) surfaceContainer else surface)
            return generateSequence(SELECTED_ACCENT_TOWARD_TEXT) { it + SELECTED_ACCENT_STEP }
                .takeWhile { it < 1f }
                .map { lerp(primary, onSurface, it) }
                .firstOrNull { contrast(it, row) >= MIN_TEXT_CONTRAST }
                ?: onSurface
        }

    fun selectedFill(hovered: Boolean = false): Color {
        val base = if (isDark) StateAlpha.SELECTED_DARK else StateAlpha.SELECTED_LIGHT
        return onSurface.copy(alpha = base + if (hovered) StateAlpha.SELECTED_HOVER else 0f)
    }

    val primary get() = scheme.primary
    val onPrimary get() = scheme.onPrimary
    val primaryContainer get() = scheme.primaryContainer
    val onPrimaryContainer get() = scheme.onPrimaryContainer
    val secondary get() = scheme.secondary
    val onSecondary get() = scheme.onSecondary
    val secondaryContainer get() = scheme.secondaryContainer
    val onSecondaryContainer get() = scheme.onSecondaryContainer
    val tertiary get() = scheme.tertiary
    val onTertiary get() = scheme.onTertiary
    val tertiaryContainer get() = scheme.tertiaryContainer
    val onTertiaryContainer get() = scheme.onTertiaryContainer
    val error get() = scheme.error
    val onError get() = scheme.onError
    val errorContainer get() = scheme.errorContainer
    val onErrorContainer get() = scheme.onErrorContainer
    val background get() = scheme.background
    val onBackground get() = scheme.onBackground
    val surface get() = scheme.surface
    val onSurface get() = scheme.onSurface
    val surfaceVariant get() = scheme.surfaceVariant
    val onSurfaceVariant get() = scheme.onSurfaceVariant
    val surfaceContainerLowest get() = scheme.surfaceContainerLowest
    val surfaceContainerLow get() = scheme.surfaceContainerLow
    val surfaceContainer get() = scheme.surfaceContainer
    val surfaceContainerHigh get() = scheme.surfaceContainerHigh
    val surfaceContainerHighest get() = scheme.surfaceContainerHighest
    val outline get() = scheme.outline
    val outlineVariant get() = scheme.outlineVariant
    val inverseSurface get() = scheme.inverseSurface
    val inverseOnSurface get() = scheme.inverseOnSurface
    val scrim get() = scheme.scrim

    val success get() = semantic.success
    val onSuccess get() = semantic.onSuccess
    val successContainer get() = semantic.successContainer
    val onSuccessContainer get() = semantic.onSuccessContainer
    val live get() = semantic.live
    val onLive get() = semantic.onLive
    val star get() = semantic.favorite
    val onSurfaceFaint get() = semantic.onSurfaceFaint
    val disabledContainer get() = semantic.disabledContainer
    val onDisabled get() = semantic.onDisabled
    val warning get() = semantic.warning
    val onWarning get() = semantic.onWarning
    val warningContainer get() = semantic.warningContainer
    val onWarningContainer get() = semantic.onWarningContainer
    val info get() = semantic.info
    val marker get() = semantic.marker
    val dropIndicator get() = semantic.dropIndicator
    val hebrew get() = semantic.hebrew
    val greek get() = semantic.greek

    val override get() = semantic.override
    val overrideContainer get() = semantic.overrideContainer
    val onOverrideContainer get() = semantic.onOverrideContainer
    val inherited get() = semantic.inherited
    val targetContainer get() = semantic.targetContainer
    val onTargetContainer get() = semantic.onTargetContainer
    val adjustHandle get() = semantic.adjustHandle
    val onAdjustHandle get() = semantic.onAdjustHandle
    val adjustAccent get() = semantic.adjustAccent
    val onAdjustAccent get() = semantic.onAdjustAccent

    val song get() = semantic.contentSongs
    val bible get() = semantic.contentBible
    val presentation get() = semantic.contentPresentation
    val pictures get() = semantic.contentPictures
    val media get() = semantic.contentMedia
    val lowerThird get() = semantic.contentLowerThird
    val announcement get() = semantic.contentAnnouncement
    val calendar get() = semantic.contentCalendar
    val schedule get() = semantic.contentSchedule

    val verse get() = semantic.chordVerse
    val chorus get() = semantic.chordChorus
    val bridge get() = semantic.chordBridge
    val intro get() = semantic.chordIntro
    val tag get() = semantic.chordTag
    val voice get() = semantic.chordVoice
    val otherSection get() = semantic.chordOther

    /** Whether this is one of the dark themes. */
    val isDark get() = isDarkScheme(scheme)

    /** True black, as a projector with nothing on it: behind a preview of an output. */
    val projector get() = Color.Black

    /** White in every theme: lifts a fill toward light, and reads on a strong one. */
    val shine get() = Color.White

    /** The squares behind a preview of a transparent background, the same in every theme. */
    val checkerLight get() = CheckerLight
    val checkerDark get() = CheckerDark

    /** Lines of a comparison: put in and taken out, with the ink on each. */
    val diffAddedFill get() = DiffAddedFill
    val diffAddedInk get() = DiffAddedInk
    val diffRemovedFill get() = DiffRemovedFill
    val diffRemovedInk get() = DiffRemovedInk

    /** The tally lights of a vision mixer, the same in every theme: on air, and cued next. */
    val tallyProgram get() = Color.Red
    val tallyPreview get() = TallyPreview

    /** A sheet of paper and what is printed on it, the same in every theme. */
    val paper get() = Paper
    val onPaper get() = OnPaper
    val paperLine get() = PaperLine
    val paperMarker get() = PaperMarker
    val paperMarkerContainer get() = PaperMarkerContainer

    /** The output's own black and white, the same in every theme. */
    val screen get() = OutputScreen
    val onScreen get() = OnOutputScreen
}

/** [mode]'s colors outside a composition -- what a test of a color rule reads. */
fun themeColorsFor(mode: ThemeMode): ThemeColors {
    val scheme = colorSchemeFor(mode)
    return ThemeColors(scheme, semanticColorsFor(mode, scheme))
}
