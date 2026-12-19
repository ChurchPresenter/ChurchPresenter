package org.churchpresenter.liveoutput.preview

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BLANK_OUTPUT_PROFILE_ID
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.getBrowserSourceOutput
import org.churchpresenter.settings.getNdiOutput
import org.churchpresenter.settings.getOmtOutput
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.settings.withBrowserSourceOutput
import org.churchpresenter.settings.withNdiOutput
import org.churchpresenter.settings.withOmtOutput
import org.churchpresenter.sharedui.utils.OutputKind
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.display_lower_third
import org.churchpresenter.strings.generated.resources.display_stage_monitor
import org.churchpresenter.strings.generated.resources.full_screen
import org.churchpresenter.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The settings change that points output [screenIndex] of [outputKind] at profile [pickedId]. */
internal fun withPreviewProfile(
    outputKind: OutputKind,
    screenIndex: Int,
    pickedId: String,
): (AppSettings) -> AppSettings = { s ->
    val proj = s.projectionSettings
    val updatedProj = when (outputKind) {
        OutputKind.SCREEN -> proj.withAssignment(
            screenIndex,
            proj.getAssignment(screenIndex).copy(activeProfileId = pickedId),
        )
        OutputKind.BROWSER_SOURCE -> proj.withBrowserSourceOutput(
            screenIndex,
            proj.getBrowserSourceOutput(screenIndex).copy(activeProfileId = pickedId),
        )
        OutputKind.NDI -> proj.withNdiOutput(
            screenIndex,
            proj.getNdiOutput(screenIndex).copy(activeProfileId = pickedId),
        )
        OutputKind.OMT -> proj.withOmtOutput(
            screenIndex,
            proj.getOmtOutput(screenIndex).copy(activeProfileId = pickedId),
        )
    }
    s.copy(projectionSettings = updatedProj)
}

/** The chip above a preview naming its display mode -- every mode, full screen included. */
@Composable
internal fun displayModeLabel(displayMode: String): String {
    return when (displayMode) {
        Constants.DISPLAY_MODE_STAGE_MONITOR -> stringResource(Res.string.display_stage_monitor)
        // One label for both stored modes. Vertical is an orientation the app works out from the
        // output's own shape, not a mode the operator picks -- the Display Mode dropdown offers a
        // single "Lower Third" entry -- so naming it here invented a distinction the rest of the UI
        // does not have.
        Constants.DISPLAY_MODE_LOWER_THIRD_HORIZONTAL,
        Constants.DISPLAY_MODE_LOWER_THIRD_VERTICAL,
        -> stringResource(Res.string.display_lower_third)
        // Full screen is the remaining mode, and it used to be the one with no chip at all -- so a
        // stack of previews named the two special outputs and left the ordinary ones to be guessed
        // at. It is also the row that has to be there for the header below to be clickable.
        else -> stringResource(Res.string.full_screen)
    }
}

private const val MIN_PREVIEW_CROSSFADE_MS = 100

/**
 * How long the tile fades between modes: the longer of the Bible's and the songs' transition when
 * either crossfades, at least 100ms, and no fade at all when neither does.
 */
internal fun previewCrossfadeMs(outputSettings: AppSettings): Int {
    val bible = outputSettings.bibleSettings
    val songs = outputSettings.songSettings
    if (!bible.crossfade && !songs.crossfade) return 0
    return maxOf(
        if (bible.crossfade) bible.transitionDuration.toInt() else 0,
        if (songs.crossfade) songs.transitionDuration.toInt() else 0,
    ).coerceAtLeast(MIN_PREVIEW_CROSSFADE_MS)
}

/**
 * Which bus a tile shows while preview mode is on, in a vision mixer's colours: Preview's tile is
 * framed green, Program's red, whatever is on them.
 */
internal enum class BusRole { PREVIEW, PROGRAM }

/** How thick a tile's frame is while preview mode is on. */
internal val BUS_BORDER_WIDTH = 3.dp

/**
 * The tile's border: red while it is live, the ordinary outline otherwise, faded between. While
 * preview mode is on the [role] decides instead: green for Preview, red for Program.
 */
@Composable
internal fun previewBorderColor(isLive: Boolean, role: BusRole? = null): Color {
    val borderColor by animateColorAsState(
        targetValue = when {
            role == BusRole.PREVIEW -> AppTheme.colors.tallyPreview
            role == BusRole.PROGRAM -> AppTheme.colors.tallyProgram
            isLive -> AppTheme.colors.tallyProgram.copy(alpha = 0.85f)
            else -> AppTheme.colors.outlineVariant
        },
        animationSpec = tween(300),
        label = "border_color",
    )
    return borderColor
}

/** Whether [PreviewProfileLabel] draws anything for this output -- nothing when no profile is chosen. */
internal fun showsProfileLabel(profiles: List<OutputProfile>, activeProfileId: String?): Boolean =
    activeProfileId == BLANK_OUTPUT_PROFILE_ID || profiles.any { it.id == activeProfileId }
