package org.churchpresenter.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.settings.BLANK_OUTPUT_PROFILE_ID
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.ProjectionSettings
import org.churchpresenter.settings.ScreenAssignment
import org.churchpresenter.settings.isScreenUnused
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.browser_source_output_label
import org.churchpresenter.strings.generated.resources.identify_screen
import org.churchpresenter.strings.generated.resources.ndi_output_numbered
import org.churchpresenter.strings.generated.resources.omt_output_numbered
import org.churchpresenter.strings.generated.resources.output_profile_blank
import org.churchpresenter.strings.generated.resources.profile_not_in_use
import org.churchpresenter.strings.generated.resources.profile_outputs_empty
import org.churchpresenter.strings.generated.resources.profile_outputs_group
import org.churchpresenter.strings.generated.resources.profile_outputs_hint
import org.churchpresenter.strings.generated.resources.profile_outputs_not_used
import org.churchpresenter.strings.generated.resources.profile_outputs_uses_other
import org.churchpresenter.strings.generated.resources.profile_outputs_uses_this
import org.churchpresenter.strings.generated.resources.screen_number
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.jetbrains.compose.resources.stringResource

/** Which of the three output lists a tile stands for. */
internal enum class OutputKind { SCREEN, NDI, OMT, BROWSER_SOURCE }

/** One output as the Outputs page shows it: where it lives, what it is called, what it follows. */
internal data class OutputTile(
    val kind: OutputKind,
    val index: Int,
    val label: String,
    val size: String?,
    val profileId: String?,
    /** A screen whose monitor is marked "Don't use": shown, but no profile can be put on it. */
    val notUsed: Boolean = false,
)

/**
 * Every output, labelled the way its own card on the Projection tab labels it: the screens, then
 * the NDI outputs, the OMT outputs, then the Browser Sources.
 */
@Composable
internal fun outputTiles(proj: ProjectionSettings): List<OutputTile> = buildList {
    proj.screenAssignments.forEachIndexed { index, a ->
        add(
            OutputTile(
                OutputKind.SCREEN,
                index,
                proj.screenLabelOr(a, stringResource(Res.string.screen_number, index + 1)),
                sizeLabel(a.targetBoundsW, a.targetBoundsH),
                a.activeProfileId,
                notUsed = proj.isScreenUnused(a.targetScreenKey),
            ),
        )
    }
    proj.ndiOutputs.forEachIndexed { index, a ->
        add(
            OutputTile(
                OutputKind.NDI,
                index,
                a.ndiLabelOr(stringResource(Res.string.ndi_output_numbered, index + 1)),
                sizeLabel(a.ndiWidth, a.ndiHeight),
                a.activeProfileId,
            ),
        )
    }
    proj.omtOutputs.forEachIndexed { index, a ->
        add(
            OutputTile(
                OutputKind.OMT,
                index,
                a.omtLabelOr(stringResource(Res.string.omt_output_numbered, index + 1)),
                sizeLabel(a.omtWidth, a.omtHeight),
                a.activeProfileId,
            ),
        )
    }
    proj.browserSourceOutputs.forEachIndexed { index, a ->
        add(
            OutputTile(
                OutputKind.BROWSER_SOURCE,
                index,
                a.browserSourceLabelOr(stringResource(Res.string.browser_source_output_label, index + 1)),
                sizeLabel(a.browserSourceWidth, a.browserSourceHeight),
                a.activeProfileId,
            ),
        )
    }
}

private fun sizeLabel(width: Int, height: Int): String? = if (width > 0 && height > 0) "$width×$height" else null

/**
 * [this] with the output behind [tile] following [profileId].
 *
 * The one write the Outputs page makes; the output's own wiring -- its monitor, its network name,
 * its key output -- is untouched.
 */
internal fun ProjectionSettings.withTileProfile(tile: OutputTile, profileId: String): ProjectionSettings {
    fun List<ScreenAssignment>.set() =
        mapIndexed { i, a -> if (i == tile.index) a.copy(activeProfileId = profileId) else a }
    return when (tile.kind) {
        OutputKind.SCREEN -> copy(screenAssignments = screenAssignments.set())
        OutputKind.NDI -> copy(ndiOutputs = ndiOutputs.set())
        OutputKind.OMT -> copy(omtOutputs = omtOutputs.set())
        OutputKind.BROWSER_SOURCE -> copy(browserSourceOutputs = browserSourceOutputs.set())
    }
}

/**
 * Outputs: every output as a tile, and which profile each follows.
 *
 * Clicking a tile gives it this profile. Clicking one that already follows it sets it to Blank
 * ([BLANK_OUTPUT_PROFILE_ID]) -- an output always follows exactly one profile, so taking this one
 * off has to put something on, and Blank shows nothing rather than jumping the output to whichever
 * other profile happens to be listed first. A screen on a monitor marked "Don't use" reads
 * "Not used" and takes no click.
 */
@Composable
internal fun ProfileOutputsPage(
    profile: OutputProfile,
    profiles: List<OutputProfile>,
    proj: ProjectionSettings,
    onProjectionChange: ((ProjectionSettings) -> ProjectionSettings) -> Unit,
    onIdentify: () -> Unit,
) {
    val tiles = outputTiles(proj)
    SettingsGroup(
        caption = stringResource(Res.string.profile_outputs_group),
        key = "outputs",
        action = {
            StandardButton(
                text = stringResource(Res.string.identify_screen),
                onClick = onIdentify,
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
            )
        },
    ) {
        SettingsWideRow {
            Text(
                stringResource(Res.string.profile_outputs_hint),
                fontSize = AppTheme.typography.caption.fontSize,
                color = AppTheme.colors.onSurfaceVariant,
            )
            if (tiles.isEmpty()) {
                Text(
                    stringResource(Res.string.profile_outputs_empty),
                    fontSize = AppTheme.typography.caption.fontSize,
                    color = profilesPalette().faintText,
                )
            }
            tiles.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(spacing10)) {
                    pair.forEach { tile ->
                        OutputTileCard(
                            tile = tile,
                            profile = profile,
                            other = profiles.find { it.id == tile.profileId && it.id != profile.id },
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val target = if (tile.profileId == profile.id) BLANK_OUTPUT_PROFILE_ID else profile.id
                                onProjectionChange { it.withTileProfile(tile, target) }
                            },
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
    ProfileMergeCard(
        profile = profile,
        proj = proj,
        tiles = tiles,
        onMergeChange = { merge ->
            onProjectionChange { p ->
                val profiles = p.outputProfiles.map { if (it.id == profile.id) it.copy(merge = merge) else it }
                p.copy(outputProfiles = profiles)
            }
        },
    )
}

@Composable
private fun OutputTileCard(
    tile: OutputTile,
    profile: OutputProfile,
    other: OutputProfile?,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val scheme = AppTheme.colors
    val palette = profilesPalette()
    val mine = tile.profileId == profile.id && !tile.notUsed
    val shape = AppTheme.shapes.card
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (mine) scheme.surfaceContainerHigh else palette.card)
            .border(if (mine) 2.dp else 1.dp, if (mine) scheme.primary else palette.cardBorder, shape)
            .clickable(enabled = !tile.notUsed, onClick = onClick)
            .testTag(outputTileTag(tile.kind, tile.index))
            .padding(spacing12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing10),
    ) {
        Icon(tile.kind.icon, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing02)) {
            Text(
                tile.label,
                style = AppTheme.typography.labelSemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // What the output is showing as -- the mode of the profile it follows -- and its size.
            val follows = if (mine) profile else other
            val description = listOfNotNull(follows?.let { displayModeLabel(it.displayMode) }, tile.size)
            if (description.isNotEmpty()) {
                Text(
                    description.joinToString(" · "),
                    fontSize = AppTheme.typography.captionSmall.fontSize,
                    color = palette.faintText,
                    maxLines = 1,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing04),
            ) {
                when {
                    tile.notUsed -> Text(
                        stringResource(Res.string.profile_outputs_not_used),
                        fontSize = AppTheme.typography.captionSmall.fontSize,
                        color = palette.faintText,
                    )
                    mine -> Text(
                        stringResource(Res.string.profile_outputs_uses_this),
                        fontSize = AppTheme.typography.captionSmall.fontSize,
                        color = scheme.primary,
                    )
                    other != null -> {
                        ProfileModeDot(other.displayMode)
                        Text(
                            stringResource(Res.string.profile_outputs_uses_other, other.displayName()),
                            fontSize = AppTheme.typography.captionSmall.fontSize,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    tile.profileId == BLANK_OUTPUT_PROFILE_ID -> Text(
                        stringResource(Res.string.output_profile_blank),
                        fontSize = AppTheme.typography.captionSmall.fontSize,
                        color = palette.faintText,
                    )
                    else -> Text(
                        stringResource(Res.string.profile_not_in_use),
                        fontSize = AppTheme.typography.captionSmall.fontSize,
                        color = palette.faintText,
                    )
                }
            }
        }
        if (mine) {
            Box {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private val OutputKind.icon: ImageVector
    get() = when (this) {
        OutputKind.SCREEN -> Icons.Filled.Tv
        OutputKind.NDI -> Icons.Filled.SettingsInputAntenna
        OutputKind.OMT -> Icons.Filled.Lan
        OutputKind.BROWSER_SOURCE -> Icons.Filled.Language
    }

/** Test handle for one output tile. */
internal fun outputTileTag(kind: OutputKind, index: Int): String = "profile_output_${kind.name}_$index"
