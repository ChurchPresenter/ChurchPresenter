package org.churchpresenter.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.interaction.linkClick
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BackgroundConfig
import org.churchpresenter.settings.BackgroundSettings
import org.churchpresenter.settings.BackgroundSurface
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.fieldKeys
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.profile_bg_app_default
import org.churchpresenter.strings.generated.resources.profile_bg_comes_from
import org.churchpresenter.strings.generated.resources.profile_bg_follow_app
import org.churchpresenter.strings.generated.resources.profile_bg_level_uses_before
import org.churchpresenter.strings.generated.resources.profile_bg_open_background
import org.churchpresenter.strings.generated.resources.profile_bg_own
import org.churchpresenter.strings.generated.resources.profile_bg_profile_default
import org.churchpresenter.strings.generated.resources.profile_bg_profile_default_level
import org.churchpresenter.strings.generated.resources.profile_bg_row
import org.churchpresenter.strings.generated.resources.profile_bg_set_for
import org.churchpresenter.strings.generated.resources.profile_bg_sub_app
import org.churchpresenter.strings.generated.resources.profile_bg_sub_app_surface
import org.churchpresenter.strings.generated.resources.profile_bg_sub_profile
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.jetbrains.compose.resources.stringResource

/**
 * [profile] carrying its own copy of [scope], set to [config].
 *
 * The profile's background settings are written whole from [draft] -- the resolved document the
 * editor shows -- exactly as every other background edit on this tab writes them: resolution reads
 * a surface the profile does not own not at all, so carrying the rest costs nothing.
 */
internal fun OutputProfile.withOwnSurface(
    scope: BackgroundScope,
    draft: BackgroundSettings,
    config: BackgroundConfig,
): OutputProfile = copy(
    backgroundOverrides = backgroundOverrides + scope.name,
    backgroundSettings = draft.withConfigFor(scope, config),
)

/** Where the background of [this] surface is stored on a profile. */
internal fun BackgroundScope.surfacePaths(): List<String> =
    BackgroundSurface.valueOf(name).fieldKeys.map { "backgroundSettings.$it" }

/** Where a content surface's background comes from: the profile's default, or its own. */
private enum class ContentBackgroundSource { PROFILE_DEFAULT, OWN }

/**
 * The BACKGROUND group at the top of the Bible and Songs pages.
 *
 * Three levels decide what is behind the text -- the app's default (Settings → Background), the
 * profile's default (its Background page), and this content's own -- and each either uses the level
 * before it or has one of its own. The row picks between the last two; the strip underneath shows
 * all three with the one in effect ticked, and opens the Background page.
 *
 * A profile that still follows the app's own Bible or Songs background -- every profile made before
 * this page, until it is changed -- shows that background as its own and says where it comes from,
 * and can be sent back to it with the link at the strip's end.
 */
@Composable
internal fun ContentBackgroundGroup(
    scope: BackgroundScope,
    contentLabel: String,
    draft: AppSettings,
    profile: OutputProfile,
    onProfileChange: (OutputProfile) -> Unit,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    onOpenBackground: () -> Unit,
) {
    val backgrounds = draft.backgroundSettings
    val config = backgrounds.configFor(scope)
    val defaultScope = if (scope.lowerThird) BackgroundScope.DEFAULT_LOWER_THIRD else BackgroundScope.DEFAULT
    val owned = scope.name in profile.backgroundOverrides
    val source = if (config.backgroundType == scope.inheritType) {
        ContentBackgroundSource.PROFILE_DEFAULT
    } else {
        ContentBackgroundSource.OWN
    }
    val name = profile.displayName()
    val sub = when {
        source == ContentBackgroundSource.OWN && !owned -> stringResource(Res.string.profile_bg_sub_app_surface)
        source == ContentBackgroundSource.OWN -> stringResource(Res.string.profile_bg_set_for, name, contentLabel)
        defaultScope.name in profile.backgroundOverrides -> stringResource(Res.string.profile_bg_sub_profile, name)
        else -> stringResource(Res.string.profile_bg_sub_app)
    }
    SettingsGroup(
        caption = stringResource(Res.string.profile_bg_row),
        key = "background",
        paths = scope.surfacePaths(),
        summary = {
            if (source == ContentBackgroundSource.OWN) {
                backgroundSummary(stringResource(Res.string.profile_bg_own), config)
            } else {
                stringResource(Res.string.profile_bg_profile_default)
            }
        },
        footer = {
            ComesFromStrip(
                scope = scope,
                defaultScope = defaultScope,
                draft = draft,
                profile = profile,
                contentLabel = contentLabel,
                source = source,
                onOpenBackground = onOpenBackground,
                onFollowApp = if (owned) {
                    { onProfileChange(profile.copy(backgroundOverrides = profile.backgroundOverrides - scope.name)) }
                } else {
                    null
                },
            )
        },
    ) {
        SettingsRow(Res.string.profile_bg_row, sub = sub) {
            RowSegmented(
                options = listOf(
                    RowOption(
                        ContentBackgroundSource.PROFILE_DEFAULT,
                        stringResource(Res.string.profile_bg_profile_default),
                        BG_PROFILE_DEFAULT_TAG,
                    ),
                    RowOption(ContentBackgroundSource.OWN, stringResource(Res.string.profile_bg_own), BG_OWN_TAG),
                ),
                selected = source,
                onSelect = { picked ->
                    // Own on a surface still following the app's own takes it over as it is.
                    if (picked == source && (owned || picked != ContentBackgroundSource.OWN)) return@RowSegmented
                    val next = when (picked) {
                        ContentBackgroundSource.PROFILE_DEFAULT -> config.followingDefault(scope)
                        ContentBackgroundSource.OWN -> config.ownAgain(backgrounds.resolvedConfigFor(scope))
                    }
                    onProfileChange(profile.withOwnSurface(scope, backgrounds, next))
                },
            )
        }
        if (source == ContentBackgroundSource.OWN) {
            val edit = ownershipEdit(scope, draft, profile, onProfileChange, onSettingsChange)
            // A lower-third surface can be a Lottie band as well as an ordinary picture; a full
            // screen has nowhere to play one. The template picker itself lives in the "Lower third
            // band" card, next to its height and its own App default/Own shortcut -- not here.
            BackgroundSurfaceRows(scope, draft, edit, includeLottie = scope.lowerThird, lottiePickerHere = false)
        }
    }
}

/**
 * [transform] applied through [onSettingsChange] once [scope] is this profile's own; while it still
 * follows the app's own, the *first* edit is what takes the surface over -- see [withOwnSurface] --
 * so it goes through [onProfileChange] instead, seeded from [draft], which is stale the instant that
 * write lands.
 *
 * Shared by [ContentBackgroundGroup]'s own Own/App default row and `BandGroup`'s Lottie picker, so
 * an edit made from either place claims ownership the same way.
 */
internal fun ownershipEdit(
    scope: BackgroundScope,
    draft: AppSettings,
    profile: OutputProfile,
    onProfileChange: (OutputProfile) -> Unit,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
): ((AppSettings) -> AppSettings) -> Unit = { transform ->
    if (scope.name in profile.backgroundOverrides) {
        onSettingsChange(transform)
    } else {
        val updated = transform(draft).backgroundSettings
        onProfileChange(profile.withOwnSurface(scope, updated, updated.configFor(scope)))
    }
}

/**
 * "Comes from: App default · Black › Sanctuary default · worship.jpg › Youth night Bible · uses
 * the level before", the level in effect ticked, then Open Background.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComesFromStrip(
    scope: BackgroundScope,
    defaultScope: BackgroundScope,
    draft: AppSettings,
    profile: OutputProfile,
    contentLabel: String,
    source: ContentBackgroundSource,
    onOpenBackground: () -> Unit,
    onFollowApp: (() -> Unit)?,
) {
    val palette = profilesPalette()
    val backgrounds = draft.backgroundSettings
    val profileOwnsDefault = defaultScope.name in profile.backgroundOverrides
    val usesBefore = stringResource(Res.string.profile_bg_level_uses_before)
    val app = stringResource(Res.string.profile_bg_app_default) + " · " +
        describeBackground(backgrounds.resolvedConfigFor(defaultScope))
    val profileDefault = stringResource(Res.string.profile_bg_profile_default_level, profile.displayName()) + " · " +
        if (profileOwnsDefault) describeBackground(backgrounds.resolvedConfigFor(defaultScope)) else usesBefore
    val own = stringResource(Res.string.profile_bg_set_for, profile.displayName(), contentLabel) + " · " +
        if (source == ContentBackgroundSource.OWN) describeBackground(backgrounds.configFor(scope)) else usesBefore
    val inEffect = when {
        source == ContentBackgroundSource.OWN -> 2
        profileOwnsDefault -> 1
        else -> 0
    }
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppTheme.colors.surfaceContainerHigh)
            .padding(horizontal = spacing12, vertical = spacing08),
        horizontalArrangement = Arrangement.spacedBy(spacing06),
        verticalArrangement = Arrangement.spacedBy(spacing06),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.profile_bg_comes_from),
            fontSize = AppTheme.typography.captionSmall.fontSize,
            color = palette.faintText,
        )
        listOf(app, profileDefault, own).forEachIndexed { index, text ->
            if (index > 0) {
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = palette.faintText,
                    modifier = Modifier.size(14.dp),
                )
            }
            LevelChip(text, inEffect = index == inEffect)
        }
        LinkText(stringResource(Res.string.profile_bg_open_background), onOpenBackground)
        if (onFollowApp != null) LinkText(stringResource(Res.string.profile_bg_follow_app), onFollowApp)
    }
}

@Composable
private fun LevelChip(text: String, inEffect: Boolean) {
    val scheme = AppTheme.colors
    val shape = AppTheme.shapes.full
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (inEffect) scheme.primaryContainer else profilesPalette().card)
            .border(1.dp, if (inEffect) scheme.primary else profilesPalette().cardBorder, shape)
            .padding(horizontal = spacing08, vertical = spacing02),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing04),
    ) {
        if (inEffect) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(12.dp),
            )
        }
        Text(
            text,
            fontSize = AppTheme.typography.captionSmall.fontSize,
            fontWeight = if (inEffect) FontWeight.SemiBold else FontWeight.Normal,
            color = if (inEffect) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** An underlined word that does something -- "Open Background", "Undo". */
@Composable
internal fun LinkText(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontSize = AppTheme.typography.captionSmall.fontSize,
        color = AppTheme.colors.primary,
        textDecoration = TextDecoration.Underline,
        modifier = modifier.clip(
            AppTheme.shapes.tag,
        ).linkClick(onClick = onClick).testTag(linkTag(text)).padding(spacing02),
    )
}

/** Test handle for a [LinkText], by its words. */
internal fun linkTag(text: String): String = "profile_link_$text"

/** Test handles for the Background row's two segments. */
internal const val BG_PROFILE_DEFAULT_TAG = "profile_bg_profile_default"
internal const val BG_OWN_TAG = "profile_bg_own"
