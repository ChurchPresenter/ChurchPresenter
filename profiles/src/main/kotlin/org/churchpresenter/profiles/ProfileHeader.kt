package org.churchpresenter.profiles

import org.churchpresenter.hosanna.composables.interaction.chipClick
import org.churchpresenter.theme.DefaultAppShapes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LinkOff
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.output_profile_badge_full
import org.churchpresenter.strings.generated.resources.output_profile_badge_lower_third
import org.churchpresenter.strings.generated.resources.output_profile_badge_stage
import org.churchpresenter.strings.generated.resources.profile_assign_output
import org.churchpresenter.strings.generated.resources.profile_detail_advanced
import org.churchpresenter.strings.generated.resources.profile_detail_basic
import org.churchpresenter.strings.generated.resources.profile_link_standalone
import org.churchpresenter.strings.generated.resources.profile_not_in_use
import org.churchpresenter.strings.generated.resources.profile_page_title
import org.churchpresenter.strings.generated.resources.profile_shown_on
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.utils.Constants
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10

private const val BADGE_FILL_ALPHA = 0.16f

/**
 * The top of the settings column: which profile and page this is, how the profile is linked, which
 * outputs show it, and Basic / Advanced.
 *
 * [linkState] is the start of the second line -- "Standalone profile" until a profile can be
 * linked -- and [usedBy] the outputs following it, each a chip; "Assign output" opens the Outputs
 * page, where one is picked. Fold all / Open all sit under Basic / Advanced when given.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfilePageHeader(
    profile: OutputProfile,
    page: ProfilePage,
    usedBy: List<String>,
    detail: SettingsDetail,
    onDetailChange: (SettingsDetail) -> Unit,
    onAssignOutput: () -> Unit,
    modifier: Modifier = Modifier,
    linkState: @Composable RowScope.() -> Unit = { StandaloneLinkState() },
    onFoldAll: (() -> Unit)? = null,
    onOpenAll: (() -> Unit)? = null,
) {
    val palette = profilesPalette()
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing06)) {
            Row(
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing10),
            ) {
                // The title and its badge take the line, the title giving way only when it must.
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing10),
                ) {
                    Text(
                        text = stringResource(Res.string.profile_page_title, profile.displayName(), page.label()),
                        fontSize = AppTheme.typography.headline.fontSize,
                        fontWeight = FontWeight.SemiBold,
                        color = AppTheme.colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).testTag(PROFILE_PAGE_TITLE_TAG),
                    )
                    ProfileModeBadge(profile.displayMode)
                }
                // Without Basic / Advanced to sit under, the links end the title line, leaving the
                // line below its full width.
                if (!page.hasDetailSwitch) FoldLinks(onFoldAll, onOpenAll)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing06),
                verticalArrangement = Arrangement.spacedBy(spacing04),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing04),
                ) {
                    linkState()
                }
                Text("|", fontSize = AppTheme.typography.caption.fontSize, color = palette.faintText)
                Text(
                    stringResource(Res.string.profile_shown_on),
                    fontSize = AppTheme.typography.caption.fontSize,
                    color = AppTheme.colors.onSurfaceVariant,
                )
                usedBy.forEach { OutputChip(it) }
                AssignOutputChip(onAssignOutput)
            }
        }
        if (page.hasDetailSwitch) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(spacing06)) {
                RowSegmented(
                    options = listOf(
                        RowOption(
                            SettingsDetail.BASIC,
                            stringResource(Res.string.profile_detail_basic),
                            DETAIL_BASIC_TAG,
                        ),
                        RowOption(
                            SettingsDetail.ADVANCED,
                            stringResource(Res.string.profile_detail_advanced),
                            DETAIL_ADVANCED_TAG,
                        ),
                    ),
                    selected = detail,
                    onSelect = onDetailChange,
                )
                FoldLinks(onFoldAll, onOpenAll)
            }
        }
    }
}

/** "Standalone profile", with its icon -- a profile linked to nothing. */
@Composable
internal fun StandaloneLinkState() {
    HeaderLinkLine(Icons.Filled.LinkOff, stringResource(Res.string.profile_link_standalone))
}

/** The icon and words at the start of the header's second line. */
@Composable
internal fun HeaderLinkLine(icon: ImageVector, text: String) {
    Icon(
        icon,
        contentDescription = null,
        tint = AppTheme.colors.onSurfaceVariant,
        modifier = Modifier.size(15.dp),
    )
    Text(text, fontSize = AppTheme.typography.caption.fontSize, color = AppTheme.colors.onSurfaceVariant, maxLines = 1)
}

/** One output following the profile: a pill with a green dot. */
@Composable
internal fun OutputChip(label: String) {
    Row(
        modifier = Modifier
            .height(22.dp)
            .clip(AppTheme.shapes.full)
            .background(AppTheme.colors.primaryContainer)
            .padding(horizontal = spacing08),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing04),
    ) {
        Box(Modifier.size(6.dp).background(AppTheme.colors.success, CircleShape))
        Text(
            label,
            fontSize = AppTheme.typography.captionSmall.fontSize,
            fontWeight = FontWeight.SemiBold,
            color = AppTheme.colors.onPrimaryContainer,
            maxLines = 1,
        )
    }
}

@Composable
private fun AssignOutputChip(onClick: () -> Unit) {
    val palette = profilesPalette()
    Row(
        modifier = Modifier
            .height(22.dp)
            .dashedBorder(AppTheme.colors.outline, DefaultAppShapes.section)
            .clip(AppTheme.shapes.full)
            .chipClick(onClick = onClick)
            .testTag(ASSIGN_OUTPUT_TAG)
            .padding(horizontal = spacing08),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing02),
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = palette.faintText, modifier = Modifier.size(12.dp))
        Text(
            stringResource(Res.string.profile_assign_output),
            fontSize = AppTheme.typography.captionSmall.fontSize,
            color = AppTheme.colors.onSurfaceVariant,
        )
    }
}

/** The profile's name, or its id when it has none. */
internal fun OutputProfile.displayName(): String = name.ifBlank { id }

/** The outputs using a profile, "Screen 1, NDI 2" -- or that none are. */
@Composable
internal fun usageText(usedBy: List<String>): String =
    if (usedBy.isEmpty()) stringResource(Res.string.profile_not_in_use) else usedBy.joinToString(", ")

/** The colour a display mode is marked with, in the list and on its badge. */
@Composable
internal fun profileModeColor(displayMode: String): Color = when (shownDisplayMode(displayMode)) {
    Constants.DISPLAY_MODE_STAGE_MONITOR -> AppTheme.colors.success
    Constants.DISPLAY_MODE_LOWER_THIRD_HORIZONTAL -> AppTheme.colors.warning
    else -> AppTheme.colors.primary
}

/** FULL / LOWER 3RD / STAGE, tinted with the mode's own colour. */
@Composable
internal fun ProfileModeBadge(displayMode: String) {
    val color = profileModeColor(displayMode)
    val label = when (shownDisplayMode(displayMode)) {
        Constants.DISPLAY_MODE_STAGE_MONITOR -> stringResource(Res.string.output_profile_badge_stage)
        Constants.DISPLAY_MODE_LOWER_THIRD_HORIZONTAL -> stringResource(Res.string.output_profile_badge_lower_third)
        else -> stringResource(Res.string.output_profile_badge_full)
    }
    Text(
        text = label.uppercase(),
        fontSize = AppTheme.typography.micro.fontSize,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp,
        color = color,
        maxLines = 1,
        modifier = Modifier
            .background(color.copy(alpha = BADGE_FILL_ALPHA), AppTheme.shapes.tag)
            .padding(horizontal = spacing04, vertical = spacing02),
    )
}

/** A small dot in the mode's colour, leading a row of the profile list. */
@Composable
internal fun ProfileModeDot(displayMode: String) {
    Box(
        modifier = Modifier
            .size(7.dp)
            .background(profileModeColor(displayMode), CircleShape),
    )
}

/** Test handle for the page title. */
internal const val PROFILE_PAGE_TITLE_TAG = "profile_page_title"

/** Test handles for the Basic / Advanced segments. */
internal const val DETAIL_BASIC_TAG = "profile_detail_basic"
internal const val DETAIL_ADVANCED_TAG = "profile_detail_advanced"

/** Test handle for the "Assign output" chip. */
internal const val ASSIGN_OUTPUT_TAG = "profile_assign_output"
