package org.churchpresenter.profiles

import androidx.compose.runtime.Composable
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.settings.withBackground
import org.churchpresenter.settings.withLook
import org.churchpresenter.settings.withMedia
import org.churchpresenter.settings.withSlide
import org.churchpresenter.sharedui.guide.GuideTarget
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.background
import org.churchpresenter.strings.generated.resources.bible
import org.churchpresenter.strings.generated.resources.content_bible_background
import org.churchpresenter.strings.generated.resources.content_pictures
import org.churchpresenter.strings.generated.resources.content_songs_background
import org.churchpresenter.strings.generated.resources.display_lower_third
import org.churchpresenter.strings.generated.resources.media
import org.churchpresenter.strings.generated.resources.media_subtitles
import org.churchpresenter.strings.generated.resources.profile_lower_third_over_content
import org.churchpresenter.strings.generated.resources.projection_content_lt_background
import org.churchpresenter.strings.generated.resources.projection_content_web
import org.churchpresenter.strings.generated.resources.songs
import org.churchpresenter.strings.generated.resources.tab_canvas
import org.jetbrains.compose.resources.stringResource

/** One content switch: its caption, whether it is on, and how to write it onto a profile. */
internal class ContentSwitch(
    val label: String,
    val checked: Boolean,
    /**
     * Whether this switch shows or hides a kind of content. An option on how content is shown --
     * over the slide or in place of it -- is not, so the summary and Show all/Hide all leave it be.
     */
    val isContent: Boolean = true,
    /** What the helper's tours call this switch, for one a tour points at. */
    val guideTarget: GuideTarget? = null,
    val edit: (OutputProfile, Boolean) -> OutputProfile,
)

/** Scripture or songs on or off, stored as the language mode rather than as a flag of their own. */
internal fun languageMode(on: Boolean): String = if (on) Constants.SONG_LANG_BOTH else Constants.SONG_LANG_OFF

/** The pictures, video, web, canvas and lower-third switches. */
@Composable
internal fun mediaSwitches(profile: OutputProfile) = buildList {
    add(
        ContentSwitch(stringResource(Res.string.content_pictures), profile.look.media.pictures) { p, v ->
            p.withLook { withMedia { copy(pictures = v) } }
        },
    )
    add(
        ContentSwitch(stringResource(Res.string.media), profile.look.media.video) { p, v ->
            p.withLook { withMedia { copy(video = v) } }
        },
    )
    // Whether video carries its subtitle overlay on this output; read by MediaPresenter.
    add(
        ContentSwitch(stringResource(Res.string.media_subtitles), profile.look.media.subtitles) { p, v ->
            p.withLook { withMedia { copy(subtitles = v) } }
        },
    )
    add(
        ContentSwitch(stringResource(Res.string.projection_content_web), profile.look.slide.web) { p, v ->
            p.withLook { withSlide { copy(web = v) } }
        },
    )
    add(
        ContentSwitch(stringResource(Res.string.tab_canvas), profile.look.slide.canvas) { p, v ->
            p.withLook { withSlide { copy(canvas = v) } }
        },
    )
    add(
        ContentSwitch(stringResource(Res.string.display_lower_third), profile.look.graphics) { p, v ->
            p.withLook { copy(graphics = v) }
        },
    )
    // Over the content or in place of it -- offered only while the lower third is shown here.
    if (profile.look.graphics) {
        val label = stringResource(Res.string.profile_lower_third_over_content)
        add(
            ContentSwitch(label, profile.lowerThirdOverContent, isContent = false) { p, v ->
                p.copy(lowerThirdOverContent = v)
            },
        )
    }
}

/** Which of this profile's outputs draw a background. */
@Composable
internal fun backgroundSwitches(profile: OutputProfile) = listOf(
    ContentSwitch(
        stringResource(Res.string.background),
        profile.look.background.fullscreen,
    ) { p, v -> p.withLook { withBackground { copy(fullscreen = v) } } },
    ContentSwitch(
        stringResource(Res.string.projection_content_lt_background),
        profile.look.background.lowerThird,
    ) { p, v -> p.withLook { withBackground { copy(lowerThird = v) } } },
    ContentSwitch(stringResource(Res.string.content_bible_background), profile.look.background.bible) { p, v ->
        p.withLook { withBackground { copy(bible = v) } }
    },
    ContentSwitch(stringResource(Res.string.content_songs_background), profile.look.background.songs) { p, v ->
        p.withLook { withBackground { copy(songs = v) } }
    },
)
