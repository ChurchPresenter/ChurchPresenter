package org.churchpresenter.settings

import kotlinx.serialization.Serializable
import org.churchpresenter.core.models.text.TextBackdrop
import org.churchpresenter.core.models.text.TextOutline
import org.churchpresenter.settings.utils.Constants

@Serializable
data class STTSettings(
    val serverUrl: String = "http://localhost:80",
    val lastConnectedUrl: String = "", // URL of the last successful connection; gates the Bible-tab connect button
    /** Connect to [serverUrl] when the app starts. One per install ([STT_GLOBAL_KEYS]). */
    val connectOnStartup: Boolean = false,
    /** With [connectOnStartup]: put captions on air once that startup connection is up. One per install. */
    val goLiveOnStartup: Boolean = false,
    val displayMode: String = "transcribe", // "transcribe", "translate", "both"
    /** How the STT tab's own preview reads: one per install ([STT_GLOBAL_KEYS]), never an output's. */
    val tab: STTTabView = STTTabView(),
    // "stacked", "side_by_side" or "interleaved" (each line with its translation under it), each with
    // "_inverse" for the translation first
    val layout: String = "stacked",
    val showWordHighlighting: Boolean = false,
    val maxSegments: Int = 5, // last N segments shown on an output and in the STT tab (0 = unlimited)
    val maxLines: Int = 3, // max visible lines on projection display (0 = unlimited)
    val showInProgress: Boolean = false,
    val showTranslationInProgress: Boolean = false,
    val dripFeedEnabled: Boolean = true,
    val dripFeedSpeed: Int = 25, // ms per character
    /**
     * What the typing speed is set in: [DRIP_UNIT_MS] (the default, [dripFeedSpeed]) or
     * [DRIP_UNIT_WPM] ([dripFeedWpm]).
     */
    val dripFeedUnit: String = DRIP_UNIT_MS,
    /** The typing speed in words a minute, when [dripFeedUnit] is [DRIP_UNIT_WPM]. */
    val dripFeedWpm: Int = 400,
    /**
     * Reveal new words at the pace the speaker is talking -- measured from the audio timings of the
     * newest segments -- instead of at [dripFeedSpeed]: slower when they slow down, faster when they
     * speed up. Until enough timed speech has arrived to measure, [dripFeedSpeed] stands in for the
     * typing, and an ordinary speaking pace for words brought in a word at a time.
     */
    val matchSpeakerPace: Boolean = false,
    val textColor: String = "#FFFFFF",
    val translationTextColor: String = "#FFFFFF",
    val backgroundColor: String = Constants.COLOR_VALUE_TRANSPARENT,
    val backgroundOpacity: Int = 0,
    val fontSize: Int = 42,
    val lineSpacing: Int = 130, // line height as percentage of font size (100 = no extra spacing)
    val fontType: String = "Arial",
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val shadow: Boolean = false,
    val shadowColor: String = "#000000",
    val shadowSize: Int = 100,
    val shadowOpacity: Int = 78,
    /** The band behind each line and the box around the block. */
    val backdrop: TextBackdrop = TextBackdrop(),
    /** The stroke drawn around the glyphs, under the fill. */
    val outline: TextOutline = TextOutline(),
    val horizontalAlignment: String = Constants.CENTER,
    val position: String = Constants.BOTTOM,
    /**
     * Each item's own text box, keyed by [textBoxKey] with [CAPTION_TRANSCRIPT_BOX] or [CAPTION_TRANSLATION_BOX].
     * An item with none, or with one turned off, is drawn where it always was.
     */
    val textBoxes: Map<String, TextBox> = emptyMap(),
    /** How this page's boxes behave -- see [TextBoxOptions]. */
    val textBoxOptions: TextBoxOptions = TextBoxOptions(),
    /** How the words flow onto the screen and leave it -- see [CaptionReading]. */
    val reading: CaptionReading = CaptionReading(),
    /** The translation's own size, 0 for the transcript's; and its own weight and slant. */
    val translationFontSize: Int = 0,
    val translationBold: Boolean = false,
    val translationItalic: Boolean = false,
    val transcriptAllCaps: Boolean = false,
    val translationAllCaps: Boolean = false,
    /** Extra room between letters and at each word break, in pixels at the font size, as songs have. */
    val letterSpacing: Int = 0,
    val wordSpacing: Int = 0,
    /** How far the captions stay in from each edge, in pixels. 32 is the inset they always had. */
    val marginTop: Int = DEFAULT_CAPTION_MARGIN,
    val marginBottom: Int = DEFAULT_CAPTION_MARGIN,
    val marginLeft: Int = DEFAULT_CAPTION_MARGIN,
    val marginRight: Int = DEFAULT_CAPTION_MARGIN,
    /** [CAPTION_BOX_CARD], the rounded card, or [CAPTION_BOX_BAND], a full-width bar. */
    val boxShape: String = CAPTION_BOX_CARD,
    /** A band flush with the screen's bottom or top edge; off, it is held in by the margin on that side. */
    val bandTouchesEdge: Boolean = true,
    /** With both languages shown, each in a box of its own rather than the two sharing one. */
    val separateLanguageBoxes: Boolean = false,
)

const val CAPTION_BOX_CARD = "card"
const val CAPTION_BOX_BAND = "band"

const val DEFAULT_CAPTION_MARGIN = 32

/**
 * What makes live captions easier to follow: when they leave the screen, how fast they may arrive,
 * how the lines move and break, and how the newest words stand out. Every default draws captions
 * exactly as they were before these were settings.
 */
@Serializable
data class CaptionReading(
    /**
     * How captions are put on screen: [CAPTION_STYLE_ROLL_UP], [CAPTION_STYLE_POP_ON],
     * [CAPTION_STYLE_TICKER] or [CAPTION_STYLE_RSVP].
     */
    val style: String = CAPTION_STYLE_ROLL_UP,
    /** How fast the ticker crawls, in pixels a second. */
    val tickerSpeed: Int = 150,
    /** Fade the captions out once nothing new has been said for [clearAfterSeconds]. */
    val clearAfterSilence: Boolean = false,
    val clearAfterSeconds: Int = 8,
    val clearFadeMillis: Int = 600,
    /** Never bring words on faster than [readingSpeedCps] characters a second. */
    val readingSpeedLimit: Boolean = false,
    val readingSpeedCps: Int = 17,
    /** What the limit is measured in: [READING_UNIT_CPS] (the default) or [READING_UNIT_WPM]. */
    val readingSpeedUnit: String = READING_UNIT_CPS,
    /** The limit in words a minute, when [readingSpeedUnit] is [READING_UNIT_WPM]. */
    val readingSpeedWpm: Int = 150,
    /** Bring words on a whole word at a time instead of typing them out letter by letter. */
    val readingWholeWords: Boolean = false,
    /** Slide the lines up when a new one arrives instead of jumping. */
    val rollUp: Boolean = false,
    val rollUpMillis: Int = 250,
    /** Each older segment, or line when lines break, drawn [dimStepPercent] fainter, never below [dimFloorPercent]. */
    val dimOlderLines: Boolean = false,
    val dimStepPercent: Int = 25,
    val dimFloorPercent: Int = 40,
    /** [CAPTION_BREAK_NONE], [CAPTION_BREAK_SEGMENT] or [CAPTION_BREAK_SENTENCE]. */
    val lineBreaks: String = CAPTION_BREAK_NONE,
    /** A blank line between the units [lineBreaks] starts on new lines. */
    val blankLineBetween: Boolean = false,
    /** Wrap at this many characters as well as at the edge; 0 wraps at the edge only. */
    val maxCharsPerLine: Int = 0,
    /** RSVP: how many words each flash shows, 1 to 3 -- or [RSVP_FLASH_PHRASE], a natural phrase at a time. */
    val rsvpWordsPerFlash: Int = 1,
    /**
     * RSVP: words a minute -- the speed it flashes at, or, matching the speaker, the speed it never
     * goes past. A speaker faster than that is not caught up with by dropping words: the flashes fall
     * behind and catch up when the speaker pauses.
     */
    val rsvpWpm: Int = 300,
    /**
     * Bionic reading: the first part of each word drawn bold and the rest regular -- whatever the
     * caption's own weight -- so the eye can skim the bold starts and let the reader fill in the rest.
     */
    val bionicReading: Boolean = false,
)

/** [CaptionReading.readingSpeedUnit]: the limit is a number of characters a second. */
const val READING_UNIT_CPS = "cps"

/** [CaptionReading.readingSpeedUnit]: the limit is a number of words a minute. */
const val READING_UNIT_WPM = "wpm"

/** [CaptionReading.rsvpWordsPerFlash] for a natural phrase per flash rather than a set number of words. */
const val RSVP_FLASH_PHRASE = 0

/** A running transcript that grows at the bottom and pushes old lines off the top. */
const val CAPTION_STYLE_ROLL_UP = "roll_up"

/** A block that fills from the top and clears when full, so nothing moves while it is read. */
const val CAPTION_STYLE_POP_ON = "pop_on"

/** One line crawling sideways along its band. */
const val CAPTION_STYLE_TICKER = "ticker"

/** Rapid serial visual presentation: a word, or a few, at a time, each in the same place. */
const val CAPTION_STYLE_RSVP = "rsvp"

const val CAPTION_BREAK_NONE = "none"
const val CAPTION_BREAK_SEGMENT = "segment"
const val CAPTION_BREAK_SENTENCE = "sentence"

/**
 * The STT tab's own preview: what it shows and how, set in the tab's settings. Each output picks its
 * own captions in its profile; none of this reaches one.
 */
@Serializable
data class STTTabView(
    /** "transcribe", "translate" or "both". */
    val shows: String = "both",
    /** Finished lines each column keeps; 0 for all of them. */
    val maxSegments: Int = 5,
    /** The line still being spoken, under the transcription's finished ones. */
    val showInProgress: Boolean = true,
    /** The translation's line still being made, under its finished ones. */
    val showTranslationInProgress: Boolean = true,
    /** Colour the highlighted words, where the caption server sends them. */
    val wordHighlighting: Boolean = true,
    val fontSize: Int = 14,
    /** "side_by_side", or "stacked" for the translation under the transcription. */
    val layout: String = "side_by_side",
) {
    companion object {
        const val SHOWS_BOTH = "both"
        const val SHOWS_TRANSCRIPTION = "transcribe"
        const val SHOWS_TRANSLATION = "translate"
        const val LAYOUT_SIDE_BY_SIDE = "side_by_side"
        const val LAYOUT_STACKED = "stacked"
        val MAX_SEGMENTS = 0..50
        val FONT_SIZES = 10..40
    }
}

/** [STTSettings.dripFeedUnit]: the typing speed is milliseconds per letter. */
const val DRIP_UNIT_MS = "ms"

/** [STTSettings.dripFeedUnit]: the typing speed is words a minute. */
const val DRIP_UNIT_WPM = "wpm"

/** A word and the space after it, for turning words a minute into milliseconds per letter. */
const val CHARS_PER_WORD = 6L

private const val MS_PER_MINUTE = 60_000L
private val DRIP_WPM_RANGE = 30..2000

/** The typing speed in milliseconds per letter, whichever unit it is set in. */
fun STTSettings.dripFeedMsPerChar(): Long =
    if (dripFeedUnit == DRIP_UNIT_WPM) {
        (MS_PER_MINUTE / (dripFeedWpm.coerceIn(DRIP_WPM_RANGE) * CHARS_PER_WORD)).coerceAtLeast(1L)
    } else {
        dripFeedSpeed.toLong().coerceAtLeast(1L)
    }
