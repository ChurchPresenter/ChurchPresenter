package org.churchpresenter.settings

import kotlinx.serialization.Serializable
import org.churchpresenter.core.models.songs.MAX_SONG_EXTRA_TRANSLATIONS
import org.churchpresenter.core.models.songs.MAX_SONG_TRANSLATIONS
import org.churchpresenter.core.models.text.TextBackdrop
import org.churchpresenter.settings.utils.Constants

/** The credits' default look: a quieter grey than the title, at half its size. */
private const val CREDIT_COLOR = "#B9C0C8"
private const val CREDIT_SIZE = 34
private const val CREDIT_SIZE_LOWER_THIRD = 20

/** The CCLI number and the tempo: smaller and quieter still, being reference rather than credit. */
private const val DETAIL_COLOR = "#8A9099"
private const val DETAIL_SIZE = 26
private const val DETAIL_SIZE_LOWER_THIRD = 16

@Serializable
data class SongSettings(
    // Song file management
    val storageDirectory: String = "",
    val songFiles: List<String> = emptyList(),

    // Song list column widths (dp)
    val colWidthNumber: Int = 70,
    val colWidthTitle: Int = 220,
    val colWidthSongbook: Int = 100,
    val colWidthTune: Int = 60,
    val colWidthPlayCount: Int = 60,
    val colWidthAuthor: Int = 120,
    val colWidthComposer: Int = 120,

    // Left/right panel split — lyrics panel width in dp (0 = use default weight)
    val lyricsPanelWidthDp: Int = 0,

    // Title settings
    val titleDisplay: String = Constants.FIRST_PAGE,
    val titleFontSize: Int = 70,
    val titleFontType: String = "Arial",
    val titleMinFontSize: Int = 16,
    val titleMaxFontSize: Int = 72,
    /**
     * Where the title sits -- one of [SONG_ELEMENT_POSITIONS].
     *
     * This defaulted to [Constants.MIDDLE], which `SongPresenter` draws the title row at neither of
     * -- it renders the row only above or below -- so out of the box the title was configured to
     * appear and then appeared nowhere. Above matches where the number is not, and where a title
     * belongs.
     */
    val titlePosition: String = Constants.ABOVE_VERSE,
    val titleHorizontalAlignment: String = Constants.CENTER,
    val titleColor: String = "#FFFFFF", // White
    val titleBold: Boolean = false,
    val titleItalic: Boolean = false,
    val titleUnderline: Boolean = false,
    val titleShadow: Boolean = false,

    // Title settings — lower third
    val titleLowerThirdDisplay: String = Constants.FIRST_PAGE,
    val titleLowerThirdFontSize: Int = 28,
    val titleLowerThirdFontType: String = "Arial",
    val titleLowerThirdPosition: String = Constants.ABOVE_VERSE,
    val titleLowerThirdHorizontalAlignment: String = Constants.CENTER,
    val titleLowerThirdColor: String = "#FFFFFF",
    val titleLowerThirdBold: Boolean = false,
    val titleLowerThirdItalic: Boolean = false,
    val titleLowerThirdUnderline: Boolean = false,
    val titleLowerThirdShadow: Boolean = false,

    // Lyrics settings
    val lyricsFontSize: Int = 70,
    val lyricsFontSizeAutoFit: Boolean = true,
    val lyricsLowerThirdFontSize: Int = 28,
    val lyricsLowerThirdFontSizeAutoFit: Boolean = true,
    val lyricsFontType: String = "Arial",
    val lyricsMinFontSize: Int = 12,
    val lyricsMaxFontSize: Int = 60,
    val wordWrap: Boolean = false,

    /**
     * Whether a chorus is repeated after every verse, rather than presented only where it is
     * written.
     *
     * A hymnal writes the chorus once and expects it sung after each verse, which is what this does
     * and why it defaults on -- switching it off for existing installs would rearrange every song
     * they present without warning. A song that writes each repeat out in full, or that places a
     * chorus deliberately (before verse 1, after verse 2 only), wants it off: then the sections are
     * presented exactly as the file has them.
     *
     * Either way no chorus is ever dropped, and a second distinct chorus is never collapsed into the
     * first -- that was a data-loss bug (#403), not a mode.
     */
    val autoRepeatChorus: Boolean = true,
    val lyricsAlignment: String = Constants.MIDDLE,
    val lyricsHorizontalAlignment: String = Constants.CENTER,
    val lyricsLowerThirdHorizontalAlignment: String = Constants.CENTER,
    val lyricsColor: String = "#FFFFFF", // White
    /** The chords' own color in a chart; everything else about them follows the lyrics. */
    val lyricsChordColor: String = "#4FD3E8",
    val lyricsBold: Boolean = false,
    val lyricsItalic: Boolean = false,
    val lyricsUnderline: Boolean = false,
    val lyricsShadow: Boolean = false,

    // Lyrics settings — lower third
    val lyricsLowerThirdFontType: String = "Arial",
    val lyricsLowerThirdColor: String = "#FFFFFF",
    val lyricsLowerThirdChordColor: String = "#4FD3E8",
    val lyricsLowerThirdBold: Boolean = false,
    val lyricsLowerThirdItalic: Boolean = false,
    val lyricsLowerThirdUnderline: Boolean = false,
    val lyricsLowerThirdShadow: Boolean = false,

    /**
     * Whether the song editor's preview shows chords. An editor preference rather than a per-song
     * one: someone who works with chord charts wants them on for every song they open, and someone
     * who never uses them should not have to switch them off again each time.
     */
    val editorShowChords: Boolean = true,

    // Song Title Slide settings
    val titleSlideEnabled: Boolean = false,
    val titleSlideShowSongNumber: Boolean = true,
    /**
     * Which of the song's other details the title slide carries, under its number and title.
     *
     * The author and the composer are on by default because the slide always drew them -- as one
     * "author / composer" line before each had a look of its own -- and a file written then keeps
     * showing what it showed. The CCLI number and the tempo are new and off.
     */
    val titleSlideShowTitle: Boolean = true,
    val titleSlideShowAuthor: Boolean = true,
    val titleSlideShowComposer: Boolean = true,
    val titleSlideShowCcli: Boolean = false,
    val titleSlideShowTempo: Boolean = false,
    /**
     * Whether the number shares the title's row, ahead of it -- "427 Amazing Grace" -- or has a row
     * of its own above. On by default, which is the one line the slide always drew.
     */
    val titleSlideNumberBeforeTitle: Boolean = true,
    /**
     * Where the title slide's block -- number, title and credits together -- sits on the screen:
     * [Constants.TOP], [Constants.MIDDLE] or [Constants.BOTTOM]. Its own rather than the lyrics'
     * [lyricsAlignment], because a title sits differently from a verse. The lower third ignores it
     * and keeps the block at the bottom of the band, as it does the lyrics.
     */
    val titleSlideVerticalAlignment: String = Constants.MIDDLE,
    // How each credit is drawn, per output. The number and the title use their own fields above.
    val titleSlideAuthor: SongCreditStyle = SongCreditStyle(color = CREDIT_COLOR, fontSize = CREDIT_SIZE),
    val titleSlideAuthorLowerThird: SongCreditStyle =
        SongCreditStyle(color = CREDIT_COLOR, fontSize = CREDIT_SIZE_LOWER_THIRD),
    val titleSlideComposer: SongCreditStyle = SongCreditStyle(color = CREDIT_COLOR, fontSize = CREDIT_SIZE),
    val titleSlideComposerLowerThird: SongCreditStyle =
        SongCreditStyle(color = CREDIT_COLOR, fontSize = CREDIT_SIZE_LOWER_THIRD),
    val titleSlideCcli: SongCreditStyle = SongCreditStyle(color = DETAIL_COLOR, fontSize = DETAIL_SIZE),
    val titleSlideCcliLowerThird: SongCreditStyle =
        SongCreditStyle(color = DETAIL_COLOR, fontSize = DETAIL_SIZE_LOWER_THIRD),
    val titleSlideTempo: SongCreditStyle = SongCreditStyle(color = DETAIL_COLOR, fontSize = DETAIL_SIZE),
    val titleSlideTempoLowerThird: SongCreditStyle =
        SongCreditStyle(color = DETAIL_COLOR, fontSize = DETAIL_SIZE_LOWER_THIRD),

    // Song number settings
    val songNumberFontSize: Int = 70,
    val songNumberLowerThirdFontSize: Int = 28,
    val showNumber: String = Constants.FIRST_PAGE,
    val songNumberPosition: String = Constants.BELOW_VERSE,
    /**
     * Pins the number to a corner of the slide instead of letting it flow with the title.
     *
     * [Constants.NONE] leaves it in the row above or below the lyrics that [songNumberPosition] and
     * [songNumberHorizontalAlignment] describe. Any of [Constants.TOP_LEFT], [Constants.TOP_RIGHT],
     * [Constants.BOTTOM_LEFT] or [Constants.BOTTOM_RIGHT] takes it out of that row and draws it over
     * the slide in that corner, inside the configured margins -- so it costs the lyrics no height
     * and never moves when the title does.
     *
     * Bottom right by default, which is where [songNumberPosition] and
     * [songNumberHorizontalAlignment] already put it out of the box -- so a fresh install looks the
     * same either way, and a corner is what the number is now pinned by rather than a row it shares.
     * Documents written before this field existed are pinned to [Constants.NONE] by the schema 9
     * migration instead, so an operator who had moved the number keeps where they put it.
     */
    val songNumberCorner: String = Constants.BOTTOM_RIGHT,
    val songNumberHorizontalAlignment: String = Constants.RIGHT,
    val songNumberColor: String = "#FFFFFF", // White
    val songNumberBold: Boolean = false,
    val songNumberItalic: Boolean = false,
    val songNumberUnderline: Boolean = false,
    val songNumberShadow: Boolean = false,

    // Song number settings — lower third
    val showNumberLowerThird: String = Constants.FIRST_PAGE,
    val songNumberLowerThirdColor: String = "#FFFFFF",
    val songNumberLowerThirdPosition: String = Constants.BELOW_VERSE,
    /** [songNumberCorner] for the lower third; the corners are the band's, not the screen's. */
    val songNumberLowerThirdCorner: String = Constants.BOTTOM_RIGHT,
    val songNumberLowerThirdHorizontalAlignment: String = Constants.RIGHT,
    val songNumberLowerThirdBold: Boolean = false,
    val songNumberLowerThirdItalic: Boolean = false,
    val songNumberLowerThirdUnderline: Boolean = false,
    val songNumberLowerThirdShadow: Boolean = false,
    val songNumberBeforeTitle: Boolean = true,

    // Text margins (additional padding inside global projection offsets)
    val marginTop: Int = 54,
    val marginBottom: Int = 54,
    val marginLeft: Int = 96,
    val marginRight: Int = 96,

    /** Content-region width/offset, the section label and the song number's own offset, folded
     * into one field -- see [SongLayoutExtras] for why. */
    val layoutExtras: SongLayoutExtras = SongLayoutExtras(),

    /**
     * How much of the output's height the lower-third band takes, as a whole percentage. 10..60.
     *
     * Per content type rather than global. It used to be one number on `ProjectionSettings`, and
     * two things were wrong with that. Only the Bible and song presenters ever read it -- the Lottie
     * lower third, announcements, captions and Q&A all size themselves -- so it was never a property
     * of the projection window; and being single, it forced scripture and lyrics into the same band,
     * when wanting a shallow one for a verse and a deeper one for two lines of a chorus is the usual
     * reason to reach for the number at all.
     *
     * This one is lyrics'. Every output kind honours it without knowing it exists: a screen
     * window, a Browser Source and an NDI sender all render the same presenter with the same
     * `AppSettings`. The control it replaced reached only the first of those -- it lived on the
     * Screen Assignment card, so an operator sending an NDI lower third could see the band on air
     * and find nothing in settings that moved it.
     */
    val lowerThirdHeightPercent: Int = 33,

    // Shadow customization — per-element (title)
    val titleShadowColor: String = "#000000",
    val titleShadowSize: Int = 100,
    val titleShadowOpacity: Int = 90,
    val titleLowerThirdShadowColor: String = "#000000",
    val titleLowerThirdShadowSize: Int = 100,
    val titleLowerThirdShadowOpacity: Int = 90,

    // Shadow customization — per-element (lyrics)
    val lyricsShadowColor: String = "#000000",
    val lyricsShadowSize: Int = 100,
    val lyricsShadowOpacity: Int = 90,
    val lyricsLowerThirdShadowColor: String = "#000000",
    val lyricsLowerThirdShadowSize: Int = 100,
    val lyricsLowerThirdShadowOpacity: Int = 90,

    // Legacy shared shadow properties (kept for backward compatibility)
    val shadowColor: String = "#000000",
    val shadowSize: Int = 100,
    val shadowOpacity: Int = 90,
    val lowerThirdShadowColor: String = "#000000",
    val lowerThirdShadowSize: Int = 100,
    val lowerThirdShadowOpacity: Int = 90,

    // Transition animation
    val fadeIn: Boolean = true,
    val fadeOut: Boolean = true,
    val crossfade: Boolean = false,
    val transitionDuration: Float = 500f,

    // Fullscreen display
    val fullscreenDisplayMode: String = Constants.SONG_DISPLAY_MODE_VERSE, // "verse" or "line"
    /**
     * **Overridden at every live call site -- see [ScreenAssignment.songMode].**
     *
     * This and the three fields like it below are read by `SongPresenter` only when it is given no
     * `languageOverride`, and every real caller passes that output's own `songMode`, which is never
     * blank. So a control wired to these restricts nothing that reaches a screen. The Song settings
     * tab writes `songMode` instead.
     */
    val fullscreenLanguageDisplay: String = Constants.SONG_LANG_BOTH, // "both", "primary", "secondary"

    // Lower third display
    val lowerThirdDisplayMode: String = Constants.SONG_DISPLAY_MODE_LINE, // "verse" or "line"
    val lowerThirdLanguageDisplay: String = Constants.SONG_LANG_BOTH, // "both", "primary", "secondary"

    // End-of-song indicator: whether the asterisks are drawn under the last section at all,
    // and the number of spaces between each asterisk
    val showEndOfSongIndicator: Boolean = true,
    val endOfSongIndicatorSpacing: Int = 2,

    // Bilingual layout: "side_by_side" or "top_bottom"
    //
    // Named for the two-language case it was written for; it now arranges however many languages
    // the song carries -- side by side is that many columns, top/bottom that many bands. The name
    // is kept because it is a stored key, and renaming it would silently reset the choice on every
    // machine that has one.
    val bilingualLayout: String = Constants.BILINGUAL_SIDE_BY_SIDE,

    /**
     * The languages beside the primary, in order -- how each is labelled and, where it asks for it,
     * how it is drawn. Up to [MAX_SONG_EXTRA_TRANSLATIONS] of them.
     *
     * Position `n` here is look `n + 1`: language `n + 1`'s own look, or the look of place `n + 1`
     * in the display order on a profile whose looks follow the place
     * ([SongLayoutExtras.languageLooksFollowPlace]). Absent or short is normal and means "no styling of
     * its own": a language with no entry draws exactly like the primary, which is what every
     * bilingual song did before this list existed.
     */
    val translations: List<SongTranslationSettings> = emptyList(),

    /**
     * What the operator calls each of a song's languages -- "English", "Yoruba" -- where the app
     * would otherwise say "Language N". Position `n` is language `n + 1`, the primary first; absent
     * or blank means unnamed.
     *
     * One list for the install, in [SONG_GLOBAL_KEYS]: a language is called the same thing on every
     * output. Not [translations]' `label`, which sits inside per-profile styling, so every profile
     * would carry a stale copy of its own.
     */
    val languageNames: List<String> = emptyList(),

    /**
     * The order a song's languages are shown in, by slot -- `0` the primary -- as the Songs tab's
     * Languages menu sets it. One order for the install, in [SONG_GLOBAL_KEYS]. A profile's own
     * `songTranslations` names places in it (`songLanguagePicks`), so moving a language changes what
     * every output shows without changing any profile. Read through [languageDisplayOrder], which
     * fills in whatever this leaves out.
     */
    val languageOrder: List<Int> = emptyList(),

    // Look-ahead — fullscreen. The display mode and the languages are live; the style fields below
    // them, and their lower-third twins, are read only by `migrateLookAheadIntoLyrics`: the current
    // lines on a look-ahead output are drawn with the lyrics' style.
    val lookAheadDisplayMode: String = Constants.SONG_DISPLAY_MODE_VERSE,
    val lookAheadLanguageDisplay: String = Constants.SONG_LANG_PRIMARY,
    val lookAheadHorizontalAlignment: String = Constants.CENTER,
    val lookAheadFontSize: Int = 70,
    val lookAheadFontSizeAutoFit: Boolean = true,
    val lookAheadFontType: String = "Arial",
    val lookAheadColor: String = "#FFFFFF",
    val lookAheadBold: Boolean = false,
    val lookAheadItalic: Boolean = false,
    val lookAheadUnderline: Boolean = false,
    val lookAheadShadow: Boolean = false,
    val lookAheadShadowColor: String = "#000000",
    val lookAheadShadowSize: Int = 100,
    val lookAheadShadowOpacity: Int = 90,

    // Look-ahead next section preview styling — fullscreen
    val lookAheadNextFontSize: Int = 70,
    val lookAheadNextFontSizeAutoFit: Boolean = true,
    val lookAheadNextFontType: String = "Arial",
    val lookAheadNextColor: String = "#888888",
    val lookAheadNextBold: Boolean = false,
    val lookAheadNextItalic: Boolean = true,
    val lookAheadNextUnderline: Boolean = false,
    val lookAheadNextShadow: Boolean = false,
    val lookAheadNextShadowColor: String = "#000000",
    val lookAheadNextShadowSize: Int = 100,
    val lookAheadNextShadowOpacity: Int = 90,

    // Look-ahead styling — lower third
    val lowerThirdLookAheadDisplayMode: String = Constants.SONG_DISPLAY_MODE_LINE,
    val lowerThirdLookAheadLanguageDisplay: String = Constants.SONG_LANG_PRIMARY,
    val lowerThirdLookAheadHorizontalAlignment: String = Constants.CENTER,
    val lowerThirdLookAheadFontSize: Int = 28,
    val lowerThirdLookAheadFontSizeAutoFit: Boolean = true,
    val lowerThirdLookAheadFontType: String = "Arial",
    val lowerThirdLookAheadColor: String = "#FFFFFF",
    val lowerThirdLookAheadBold: Boolean = false,
    val lowerThirdLookAheadItalic: Boolean = false,
    val lowerThirdLookAheadUnderline: Boolean = false,
    val lowerThirdLookAheadShadow: Boolean = false,
    val lowerThirdLookAheadShadowColor: String = "#000000",
    val lowerThirdLookAheadShadowSize: Int = 100,
    val lowerThirdLookAheadShadowOpacity: Int = 90,

    // Look-ahead next section preview styling — lower third
    val lowerThirdLookAheadNextFontSize: Int = 28,
    val lowerThirdLookAheadNextFontSizeAutoFit: Boolean = true,
    val lowerThirdLookAheadNextFontType: String = "Arial",
    val lowerThirdLookAheadNextColor: String = "#888888",
    val lowerThirdLookAheadNextBold: Boolean = false,
    val lowerThirdLookAheadNextItalic: Boolean = true,
    val lowerThirdLookAheadNextUnderline: Boolean = false,
    val lowerThirdLookAheadNextShadow: Boolean = false,
    val lowerThirdLookAheadNextShadowColor: String = "#000000",
    val lowerThirdLookAheadNextShadowSize: Int = 100,
    val lowerThirdLookAheadNextShadowOpacity: Int = 90,

    // ── Typography that reaches the text rather than the TextStyle alone ─────────────────────────
    //
    // Struck-through text, tracking, word spacing and a case transform, for each of the five things
    // a song draws and on each of the two outputs. Spacing is in points at the element's own
    // configured size and is turned into a fraction of the em as it is drawn, so it keeps its
    // proportion through the output's resolution scale and the auto-fit; the transform is one of
    // [Constants.TEXT_TRANSFORM_NONE], `_UPPERCASE`, `_LOWERCASE` or `_CAPITALIZE` and is applied at
    // draw time, so the stored lyrics are never altered.

    // The song number
    val songNumberFontType: String = "",
    val songNumberLowerThirdFontType: String = "",
    val songNumberShadowColor: String = "#000000",
    val songNumberShadowSize: Int = 100,
    val songNumberShadowOpacity: Int = 90,
    val songNumberLowerThirdShadowColor: String = "#000000",
    val songNumberLowerThirdShadowSize: Int = 100,
    val songNumberLowerThirdShadowOpacity: Int = 90,
    /**
     * Where the next-section marker sits across the slide.
     *
     * It had no alignment of its own and inherited the look-ahead line's; blank keeps doing that, so
     * a settings file written before this reads back looking exactly as it did.
     */
    val lookAheadNextHorizontalAlignment: String = "",
    val lowerThirdLookAheadNextHorizontalAlignment: String = "",

    val songNumberStrikethrough: Boolean = false,
    val songNumberLetterSpacing: Int = 0,
    val songNumberWordSpacing: Int = 0,
    val songNumberTransform: String = Constants.TEXT_TRANSFORM_NONE,
    val songNumberLowerThirdStrikethrough: Boolean = false,
    val songNumberLowerThirdLetterSpacing: Int = 0,
    val songNumberLowerThirdWordSpacing: Int = 0,
    val songNumberLowerThirdTransform: String = Constants.TEXT_TRANSFORM_NONE,

    // The song title
    val titleStrikethrough: Boolean = false,
    val titleLetterSpacing: Int = 0,
    val titleWordSpacing: Int = 0,
    val titleTransform: String = Constants.TEXT_TRANSFORM_NONE,
    val titleLowerThirdStrikethrough: Boolean = false,
    val titleLowerThirdLetterSpacing: Int = 0,
    val titleLowerThirdWordSpacing: Int = 0,
    val titleLowerThirdTransform: String = Constants.TEXT_TRANSFORM_NONE,

    // The lyrics
    val lyricsStrikethrough: Boolean = false,
    val lyricsLetterSpacing: Int = 0,
    val lyricsWordSpacing: Int = 0,
    val lyricsTransform: String = Constants.TEXT_TRANSFORM_NONE,
    val lyricsLowerThirdStrikethrough: Boolean = false,
    val lyricsLowerThirdLetterSpacing: Int = 0,
    val lyricsLowerThirdWordSpacing: Int = 0,
    val lyricsLowerThirdTransform: String = Constants.TEXT_TRANSFORM_NONE,

    // The look-ahead line
    val lookAheadStrikethrough: Boolean = false,
    val lookAheadLetterSpacing: Int = 0,
    val lookAheadWordSpacing: Int = 0,
    val lookAheadTransform: String = Constants.TEXT_TRANSFORM_NONE,
    val lowerThirdLookAheadStrikethrough: Boolean = false,
    val lowerThirdLookAheadLetterSpacing: Int = 0,
    val lowerThirdLookAheadWordSpacing: Int = 0,
    val lowerThirdLookAheadTransform: String = Constants.TEXT_TRANSFORM_NONE,

    // The next-section marker
    val lookAheadNextStrikethrough: Boolean = false,
    val lookAheadNextLetterSpacing: Int = 0,
    val lookAheadNextWordSpacing: Int = 0,
    val lookAheadNextTransform: String = Constants.TEXT_TRANSFORM_NONE,
    val lowerThirdLookAheadNextStrikethrough: Boolean = false,
    val lowerThirdLookAheadNextLetterSpacing: Int = 0,
    val lowerThirdLookAheadNextWordSpacing: Int = 0,
    val lowerThirdLookAheadNextTransform: String = Constants.TEXT_TRANSFORM_NONE,

    // The band behind each line and the box around the block, one record per profile. Nested
    // rather than ten more families of flat fields: these are eleven numbers each, and a
    // hundred and ten fields is not a settings class anyone can read.
    val songNumberBackdrop: TextBackdrop = TextBackdrop(),
    val songNumberLowerThirdBackdrop: TextBackdrop = TextBackdrop(),
    val titleBackdrop: TextBackdrop = TextBackdrop(),
    val titleLowerThirdBackdrop: TextBackdrop = TextBackdrop(),
    val lyricsBackdrop: TextBackdrop = TextBackdrop(),
    val lyricsLowerThirdBackdrop: TextBackdrop = TextBackdrop(),
    val lookAheadBackdrop: TextBackdrop = TextBackdrop(),
    val lowerThirdLookAheadBackdrop: TextBackdrop = TextBackdrop(),
    val lookAheadNextBackdrop: TextBackdrop = TextBackdrop(),
    val lowerThirdLookAheadNextBackdrop: TextBackdrop = TextBackdrop(),

    /** The outline around each profile's glyphs — see [SongOutlines], which says why it is nested. */
    val outlines: SongOutlines = SongOutlines(),
)

/**
 * Carries a styled title's look across to the song number, once and only for a file that predates
 * the number having a look of its own.
 *
 * The number used to be drawn with the title's font, colour and face -- its own stored fields were
 * there but nothing read them, so every settings file has them sitting at their defaults. Now that
 * the number is drawn from its own fields, a file whose title was styled would have shown a plain
 * white number where it used to show a styled one. This copies the title across so nothing changes
 * appearance; a number already styled away from the defaults is left alone, which is what makes it
 * idempotent and what stops it treading on a deliberate choice.
 *
 * The font is deliberately **not** copied. A blank [songNumberFontType] already means "use the
 * title's", which is what the presenter falls back to -- writing the title's face in would pin the
 * number to whatever the title happened to be that day and stop it following a later change.
 */
fun SongSettings.migrateSongNumberStyle(): SongSettings {
    val untouched = SongSettings()
    fun styled(target: SongSettings) = target.songNumberColor != untouched.songNumberColor ||
        target.songNumberBold != untouched.songNumberBold ||
        target.songNumberItalic != untouched.songNumberItalic ||
        target.songNumberUnderline != untouched.songNumberUnderline ||
        target.songNumberShadow != untouched.songNumberShadow ||
        target.songNumberFontType.isNotEmpty()
    if (styled(this)) return this
    return copy(
        songNumberColor = titleColor,
        songNumberBold = titleBold,
        songNumberItalic = titleItalic,
        songNumberUnderline = titleUnderline,
        songNumberShadow = titleShadow,
        songNumberShadowColor = titleShadowColor,
        songNumberShadowSize = titleShadowSize,
        songNumberShadowOpacity = titleShadowOpacity,
        songNumberLowerThirdColor = titleLowerThirdColor,
        songNumberLowerThirdBold = titleLowerThirdBold,
        songNumberLowerThirdItalic = titleLowerThirdItalic,
        songNumberLowerThirdUnderline = titleLowerThirdUnderline,
        songNumberLowerThirdShadow = titleLowerThirdShadow,
        songNumberLowerThirdShadowColor = titleLowerThirdShadowColor,
        songNumberLowerThirdShadowSize = titleLowerThirdShadowSize,
        songNumberLowerThirdShadowOpacity = titleLowerThirdShadowOpacity,
    )
}

/**
 * How language [index] is configured -- `0` being the first language beside the primary.
 *
 * A default record for one that has never been configured, so every reader can treat the list as
 * though it were always [MAX_SONG_EXTRA_TRANSLATIONS] long.
 */
fun SongSettings.translationSettings(index: Int): SongTranslationSettings =
    translations.getOrNull(index) ?: SongTranslationSettings()

/** These settings with language [index] rebuilt by [transform], the list grown to reach it. */
fun SongSettings.withTranslationSettings(
    index: Int,
    transform: (SongTranslationSettings) -> SongTranslationSettings,
): SongSettings {
    if (index !in 0 until MAX_SONG_EXTRA_TRANSLATIONS) return this
    val grown = List(maxOf(translations.size, index + 1)) { translationSettings(it) }
    return copy(translations = grown.mapIndexed { i, t -> if (i == index) transform(t) else t })
}

/**
 * Every language slot once, in the order [SongSettings.languageOrder] puts them: the stored order
 * first, anything it does not name after it in slot order. Empty -- a settings file from before
 * this existed -- reads as `0, 1, 2, 3`.
 */
fun SongSettings.languageDisplayOrder(): List<Int> {
    val slots = 0 until MAX_SONG_TRANSLATIONS
    val named = languageOrder.filter { it in slots }.distinct()
    return named + slots.filterNot { it in named }
}

/**
 * What the operator has named language [slot] -- `0` being the primary -- or blank when unnamed.
 */
fun SongSettings.languageLabel(slot: Int): String = languageNames.getOrNull(slot).orEmpty()

/**
 * These settings with the languages named [names], the primary first. Trailing blanks are dropped,
 * so naming nothing stores nothing.
 */
fun SongSettings.withLanguageNames(names: List<String>): SongSettings =
    copy(languageNames = names.map { it.trim() }.dropLastWhile { it.isEmpty() })

/** These settings with language [slot] -- `0` being the primary -- named [name]; blank unnames it. */
fun SongSettings.withLanguageName(slot: Int, name: String): SongSettings =
    withLanguageNames(List(maxOf(languageNames.size, slot + 1)) { if (it == slot) name else languageLabel(it) })

/**
 * What language [translation] draws [element] with on this output -- `0` is the primary.
 *
 * The inheritance rule in one place: a language draws with its own profile only where it has asked
 * to, and otherwise with the primary's, which is [primaryStyle]'s job to supply. Callers pass the
 * primary's resolver in rather than this module reaching for it, because the flat field families it
 * reads are unpacked in `:composeApp`.
 */
fun SongSettings.translationStyle(
    translation: Int,
    element: SongTranslationElement,
    lowerThird: Boolean,
    primaryStyle: (SongTranslationElement, Boolean) -> SongTextStyle,
): SongTextStyle {
    if (translation <= 0) return primaryStyle(element, lowerThird)
    val settings = translationSettings(translation - 1)
    return if (settings.overrideStyle) {
        settings.style(element, lowerThird)
    } else {
        primaryStyle(element, lowerThird)
    }
}

/**
 * Puts the title's and the number's position back onto the two values the presenter draws, keeping
 * what the screen showed.
 *
 * [titlePosition] used to be a vertical alignment -- `Top`, `Middle`, `Bottom` -- and was renamed
 * in place, for a while still defaulting to `Middle`, without its stored value ever being
 * rewritten; so a file from that time says `Middle` to this day.
 * The presenter has only ever matched the value against the two rows it draws, so a title
 * positioned on neither was drawn on neither, whatever its Show setting said -- an install left on
 * the default showed no title at all. So such an element is placed above the verse **and switched
 * off**: reading it as "above" and leaving it on, as the old dropdown did, put a title on every one
 * of those installs the first time they upgraded.
 *
 * Idempotent: an element already on one of the four places is left exactly as it is, Show included.
 */
fun SongSettings.migrateElementPositions(): SongSettings {
    fun drawn(position: String) = position in SONG_ELEMENT_POSITIONS
    fun position(value: String) = if (drawn(value)) value else Constants.ABOVE_VERSE
    fun display(position: String, value: String) = if (drawn(position)) value else Constants.NONE
    return copy(
        titlePosition = position(titlePosition),
        titleDisplay = display(titlePosition, titleDisplay),
        titleLowerThirdPosition = position(titleLowerThirdPosition),
        titleLowerThirdDisplay = display(titleLowerThirdPosition, titleLowerThirdDisplay),
        songNumberPosition = position(songNumberPosition),
        showNumber = display(songNumberPosition, showNumber),
        songNumberLowerThirdPosition = position(songNumberLowerThirdPosition),
        showNumberLowerThird = display(songNumberLowerThirdPosition, showNumberLowerThird),
    )
}

/**
 * Where a song element can sit, in the order the settings offer them: the content area's top edge,
 * held against the lyrics above or below, and the bottom edge.
 */
val SONG_ELEMENT_POSITIONS: List<String> = listOf(
    Constants.ABOVE_VERSE,
    Constants.ABOVE_LYRICS,
    Constants.BELOW_LYRICS,
    Constants.BELOW_VERSE,
)
