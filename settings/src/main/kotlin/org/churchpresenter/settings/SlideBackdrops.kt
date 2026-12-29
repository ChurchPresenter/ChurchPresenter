package org.churchpresenter.settings

import kotlinx.serialization.Serializable
import org.churchpresenter.settings.utils.Constants

/** Where the background behind a picture or a presentation slide comes from. */
enum class SlideBackgroundSource {
    /** Black, whatever the rest of the output shows. */
    NO_BACKGROUND,

    /** The profile's default background, which falls back to the app's. */
    PROFILE_DEFAULT,

    /** One of its own: [SlideBackdrop.own]. */
    OWN_BACKGROUND,
}

/**
 * One color of a picture or slide drawn as transparent, so what is behind it shows.
 *
 * [keyThreshold] and [keySoftness] are percentages of the distance between black and white: a pixel within
 * [keyThreshold] of [keyColor] is gone, and one up to [keySoftness] further away is partly there.
 */
@Serializable
data class ColorKey(
    val keyEnabled: Boolean = false,
    val keyColor: String = "#000000",
    val keyThreshold: Int = DEFAULT_THRESHOLD,
    val keySoftness: Int = DEFAULT_SOFTNESS,
) {
    companion object {
        /** Enough to clear the noise a JPEG leaves in a black slide. */
        const val DEFAULT_THRESHOLD = 5
        const val DEFAULT_SOFTNESS = 25
    }
}

/** What is behind one kind of slide content, and which of its colors lets it through. */
@Serializable
data class SlideBackdrop(
    val backgroundSource: SlideBackgroundSource = SlideBackgroundSource.NO_BACKGROUND,
    /** The background [SlideBackgroundSource.OWN_BACKGROUND] draws, kept while another source is chosen. */
    val own: BackgroundConfig = BackgroundConfig(),
    val key: ColorKey = ColorKey(),
) {
    /** The background to draw, or null for none. */
    val config: BackgroundConfig?
        get() = when (backgroundSource) {
            SlideBackgroundSource.NO_BACKGROUND -> null
            SlideBackgroundSource.PROFILE_DEFAULT ->
                BackgroundConfig(backgroundType = Constants.BACKGROUND_DEFAULT)
            SlideBackgroundSource.OWN_BACKGROUND -> own
        }

    /** The color key to draw with: none without a background, which would only show black through black. */
    val activeKey: ColorKey?
        get() = key.takeIf { it.keyEnabled && backgroundSource != SlideBackgroundSource.NO_BACKGROUND }
}

/**
 * The backgrounds behind pictures and presentation slides. While [sameForBoth], [pictures] is both; read
 * through [forPictures] and [forPresentation].
 */
@Serializable
data class SlideBackdrops(
    val sameForBoth: Boolean = true,
    val pictures: SlideBackdrop = SlideBackdrop(),
    val presentation: SlideBackdrop = SlideBackdrop(),
) {
    val forPictures: SlideBackdrop get() = pictures
    val forPresentation: SlideBackdrop get() = if (sameForBoth) pictures else presentation

    /** [this] with the two sharing one backdrop, or each with its own, starting from the shared one. */
    fun withShared(value: Boolean): SlideBackdrops = when (value) {
        sameForBoth -> this
        true -> copy(sameForBoth = true)
        false -> copy(sameForBoth = false, presentation = pictures)
    }
}
