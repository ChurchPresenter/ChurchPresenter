package org.churchpresenter.presenter

import org.churchpresenter.core.models.songs.SongTextOverrides
import org.churchpresenter.settings.SongLayoutExtras
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.sharedui.utils.Utils.parseHexColor
import org.churchpresenter.sharedui.utils.VoiceColors
import kotlin.math.roundToInt

/**
 * These settings with one song's own font, size and colours ([overrides]) written over the
 * primary lyrics' look, full screen and lower third alike.
 *
 * Applied once, where a song is drawn, so everything that reads the look — the slide, the fit, the
 * boxes, the band — sees the song's values without being told about them. A language with a look
 * of its own keeps it; one that follows the primary follows the song too.
 */
internal fun SongSettings.withTextOverrides(overrides: SongTextOverrides): SongSettings {
    if (!overrides.isCustom) return this
    val scale = overrides.sizeScale
    return copy(
        lyricsFontType = overrides.font.ifBlank { lyricsFontType },
        lyricsLowerThirdFontType = overrides.font.ifBlank { lyricsLowerThirdFontType },
        lyricsFontSize = (lyricsFontSize * scale).roundToInt(),
        lyricsLowerThirdFontSize = (lyricsLowerThirdFontSize * scale).roundToInt(),
        lyricsColor = overrides.color.ifBlank { lyricsColor },
        lyricsLowerThirdColor = overrides.color.ifBlank { lyricsLowerThirdColor },
        layoutExtras = layoutExtras.copy(
            secondVoiceColor = overrides.secondVoiceColor.ifBlank { layoutExtras.secondVoiceColor },
            thirdVoiceColor = overrides.thirdVoiceColor.ifBlank { layoutExtras.thirdVoiceColor },
        ),
    ).withStyleOverrides(overrides)
}

/** Bold, italic, underline, shadow, outline, alignment and fitting, where the song sets them. */
private fun SongSettings.withStyleOverrides(overrides: SongTextOverrides): SongSettings = copy(
    lyricsBold = overrides.bold ?: lyricsBold,
    lyricsLowerThirdBold = overrides.bold ?: lyricsLowerThirdBold,
    lyricsItalic = overrides.italic ?: lyricsItalic,
    lyricsLowerThirdItalic = overrides.italic ?: lyricsLowerThirdItalic,
    lyricsUnderline = overrides.underline ?: lyricsUnderline,
    lyricsLowerThirdUnderline = overrides.underline ?: lyricsLowerThirdUnderline,
    lyricsShadow = overrides.shadow ?: lyricsShadow,
    lyricsLowerThirdShadow = overrides.shadow ?: lyricsLowerThirdShadow,
    lyricsHorizontalAlignment = overrides.alignment.ifBlank { lyricsHorizontalAlignment },
    lyricsLowerThirdHorizontalAlignment = overrides.alignment.ifBlank { lyricsLowerThirdHorizontalAlignment },
    lyricsFontSizeAutoFit = overrides.autoSize ?: lyricsFontSizeAutoFit,
    lyricsLowerThirdFontSizeAutoFit = overrides.autoSize ?: lyricsLowerThirdFontSizeAutoFit,
    outlines = overrides.outline?.let { on ->
        outlines.copy(
            lyrics = outlines.lyrics.copy(enabled = on),
            lyricsLowerThird = outlines.lyricsLowerThird.copy(enabled = on),
        )
    } ?: outlines,
)

/** The colours the second and third voices are drawn in, as these settings pick them. */
internal fun SongLayoutExtras.voiceColors(): VoiceColors =
    VoiceColors(parseHexColor(secondVoiceColor), parseHexColor(thirdVoiceColor))
