package org.churchpresenter.profiles

import androidx.compose.runtime.Composable
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BackgroundConfig
import org.churchpresenter.settings.ColorKey
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.SlideBackdrop
import org.churchpresenter.settings.SlideBackdrops
import org.churchpresenter.settings.SlideBackgroundSource
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.percent_suffix
import org.churchpresenter.strings.generated.resources.pictures
import org.churchpresenter.strings.generated.resources.presentation
import org.churchpresenter.strings.generated.resources.profile_bg_open_background
import org.churchpresenter.strings.generated.resources.profile_bg_own
import org.churchpresenter.strings.generated.resources.profile_bg_profile_default
import org.churchpresenter.strings.generated.resources.profile_bg_row
import org.churchpresenter.strings.generated.resources.profile_bg_sub_app
import org.churchpresenter.strings.generated.resources.profile_bg_sub_profile
import org.churchpresenter.strings.generated.resources.slide_bg_both
import org.churchpresenter.strings.generated.resources.slide_bg_none
import org.churchpresenter.strings.generated.resources.slide_bg_none_sub
import org.churchpresenter.strings.generated.resources.slide_bg_shared
import org.churchpresenter.strings.generated.resources.slide_key_color
import org.churchpresenter.strings.generated.resources.slide_key_softness
import org.churchpresenter.strings.generated.resources.slide_key_switch
import org.churchpresenter.strings.generated.resources.slide_key_switch_sub
import org.churchpresenter.strings.generated.resources.slide_key_threshold
import org.churchpresenter.strings.generated.resources.slide_key_threshold_sub
import org.jetbrains.compose.resources.stringResource

private const val BACKDROPS = "slideBackdrops"
private const val PICTURES_PATH = "$BACKDROPS.pictures"
private const val PRESENTATION_PATH = "$BACKDROPS.presentation"

/**
 * Pictures & Presentation: what is behind a picture or slide -- nothing, the profile's default
 * background or one of its own -- and which color of it is see-through. One choice for both, or one
 * each once they are no longer shared.
 */
@Composable
internal fun ProfileSlidesPage(
    draft: AppSettings,
    profile: OutputProfile,
    onProfileChange: (OutputProfile) -> Unit,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    onOpenPage: (ProfilePage) -> Unit,
) {
    val backdrops = profile.slideBackdrops
    val update: (SlideBackdrops) -> Unit = { onProfileChange(profile.copy(slideBackdrops = it)) }
    SettingsGroup("", key = "slides_shared") {
        SettingsSwitchRow(
            Res.string.slide_bg_shared,
            backdrops.sameForBoth,
            { update(backdrops.withShared(it)) },
            paths = listOf("$BACKDROPS.sameForBoth"),
        )
    }
    val group: @Composable (String, String, SlideBackdrop, (SlideBackdrop) -> Unit) -> Unit =
        { caption, path, backdrop, onChange ->
            BackdropGroup(caption, path, backdrop, onChange, draft, profile, onSettingsChange, onOpenPage)
        }
    val picturesCaption = if (backdrops.sameForBoth) Res.string.slide_bg_both else Res.string.pictures
    group(stringResource(picturesCaption), PICTURES_PATH, backdrops.pictures) {
        update(backdrops.copy(pictures = it))
    }
    if (!backdrops.sameForBoth) {
        group(stringResource(Res.string.presentation), PRESENTATION_PATH, backdrops.presentation) {
            update(backdrops.copy(presentation = it))
        }
    }
}

@Composable
private fun BackdropGroup(
    caption: String,
    path: String,
    backdrop: SlideBackdrop,
    onChange: (SlideBackdrop) -> Unit,
    draft: AppSettings,
    profile: OutputProfile,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    onOpenPage: (ProfilePage) -> Unit,
) {
    val defaultScope = if (profile.isLowerThird) BackgroundScope.DEFAULT_LOWER_THIRD else BackgroundScope.DEFAULT
    SettingsGroup(caption, key = path, paths = listOf(path), summary = { backdrop.summary() }) {
        SettingsRow(
            Res.string.profile_bg_row,
            sub = when (backdrop.backgroundSource) {
                SlideBackgroundSource.NO_BACKGROUND -> stringResource(Res.string.slide_bg_none_sub)
                SlideBackgroundSource.PROFILE_DEFAULT ->
                    if (defaultScope.name in profile.backgroundOverrides) {
                        stringResource(Res.string.profile_bg_sub_profile, profile.displayName())
                    } else {
                        stringResource(Res.string.profile_bg_sub_app)
                    }
                SlideBackgroundSource.OWN_BACKGROUND -> null
            },
            paths = listOf("$path.backgroundSource"),
        ) {
            RowSegmented(
                options = SlideBackgroundSource.entries.map {
                    RowOption(it, it.label(), slideSourceTag(path, it))
                },
                selected = backdrop.backgroundSource,
                onSelect = { picked ->
                    onChange(backdrop.from(picked, draft.backgroundSettings.resolvedConfigFor(defaultScope)))
                },
            )
        }
        when (backdrop.backgroundSource) {
            SlideBackgroundSource.NO_BACKGROUND -> return@SettingsGroup
            SlideBackgroundSource.PROFILE_DEFAULT -> SettingsWideRow {
                LinkText(
                    stringResource(Res.string.profile_bg_open_background),
                    { onOpenPage(ProfilePage.Appearance(CustomizePane.BACKGROUND)) },
                )
            }
            SlideBackgroundSource.OWN_BACKGROUND -> BackgroundConfigRows(
                // A song's surface offers what this one does: every type, and the wash above a band.
                scope = if (profile.isLowerThird) BackgroundScope.SONG_LOWER_THIRD else BackgroundScope.SONG,
                settings = draft,
                config = backdrop.own,
                onConfig = { onChange(backdrop.copy(own = it)) },
                onSettingsChange = onSettingsChange,
                includeLottie = false,
                lottiePickerHere = false,
            )
        }
        ColorKeyRows(backdrop.key, "$path.key") { onChange(backdrop.copy(key = it)) }
    }
}

/** The transparent color: its switch, and while it is on the color, how much of it goes and how softly. */
@Composable
private fun ColorKeyRows(key: ColorKey, path: String, onChange: (ColorKey) -> Unit) {
    val percent = stringResource(Res.string.percent_suffix)
    SettingsSwitchRow(
        Res.string.slide_key_switch,
        key.keyEnabled,
        { onChange(key.copy(keyEnabled = it)) },
        sub = stringResource(Res.string.slide_key_switch_sub),
        paths = listOf("$path.keyEnabled"),
    )
    if (!key.keyEnabled) return
    SettingsRow(Res.string.slide_key_color, paths = listOf("$path.keyColor")) {
        RowColor(key.keyColor, { onChange(key.copy(keyColor = it)) })
    }
    SettingsRow(
        Res.string.slide_key_threshold,
        sub = stringResource(Res.string.slide_key_threshold_sub),
        paths = listOf("$path.keyThreshold"),
    ) {
        RowStepper(key.keyThreshold, { onChange(key.copy(keyThreshold = it)) }, PERCENT_RANGE, unit = percent)
    }
    SettingsRow(Res.string.slide_key_softness, paths = listOf("$path.keySoftness")) {
        RowStepper(key.keySoftness, { onChange(key.copy(keySoftness = it)) }, PERCENT_RANGE, step = 5, unit = percent)
    }
}

/**
 * [this] drawing on [source]. Its own background starts from [showing], the default it would
 * otherwise have, the first time it is chosen -- as a Bible or song background taken over does.
 */
internal fun SlideBackdrop.from(source: SlideBackgroundSource, showing: BackgroundConfig): SlideBackdrop {
    val untouched = own == BackgroundConfig()
    val seeded = if (source == SlideBackgroundSource.OWN_BACKGROUND && untouched) own.ownAgain(showing) else own
    return copy(backgroundSource = source, own = seeded)
}

@Composable
private fun SlideBackdrop.summary(): String =
    if (backgroundSource == SlideBackgroundSource.OWN_BACKGROUND) {
        backgroundSummary(backgroundSource.label(), own)
    } else {
        backgroundSource.label()
    }

@Composable
private fun SlideBackgroundSource.label(): String = stringResource(
    when (this) {
        SlideBackgroundSource.NO_BACKGROUND -> Res.string.slide_bg_none
        SlideBackgroundSource.PROFILE_DEFAULT -> Res.string.profile_bg_profile_default
        SlideBackgroundSource.OWN_BACKGROUND -> Res.string.profile_bg_own
    },
)

/** Test handle for one background source of the backdrop stored at [path]. */
internal fun slideSourceTag(path: String, source: SlideBackgroundSource): String = "$path.${source.name}"
