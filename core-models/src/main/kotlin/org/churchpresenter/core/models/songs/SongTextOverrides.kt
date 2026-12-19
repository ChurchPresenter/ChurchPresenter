package org.churchpresenter.core.models.songs

import kotlinx.serialization.Serializable

/**
 * One song's own changes to how its lyrics look, over whatever the output's profile says: its
 * font, its size, its text colour, its second and third voices' colours, bold, italic, underline,
 * shadow, outline, alignment and whether it shrinks to fit. Blank, 100% or null means the profile
 * decides, so a song that sets nothing looks exactly as every other song does.
 *
 * Written in the `.song` header as `font:`, `size:`, `color:`, `voice2:`, `voice3:`, `bold:`,
 * `italic:`, `underline:`, `shadow:`, `outline:` (each `on` or `off`), `align:` (`left`, `center`,
 * `right`) and `autosize:` (`on` or `off`) — see [songTextOverridesFrom] and [songTextOverrideFields].
 */
@Serializable
data class SongTextOverrides(
    /** A font family name, or blank for the profile's. */
    val font: String = "",
    /** The profile's lyric size scaled by this percentage; auto-fit still shrinks it to fit. */
    val sizePercent: Int = FULL_SIZE_PERCENT,
    /** A `#RRGGBB` lyric colour, or blank for the profile's. */
    val color: String = "",
    /** A `#RRGGBB` colour for the second voice, or blank for the profile's. */
    val secondVoiceColor: String = "",
    /** A `#RRGGBB` colour for the third voice, or blank for the profile's. */
    val thirdVoiceColor: String = "",
    /** Bold on or off, or null for the profile's. */
    val bold: Boolean? = null,
    /** Italic on or off, or null for the profile's. */
    val italic: Boolean? = null,
    /** Underline on or off, or null for the profile's. */
    val underline: Boolean? = null,
    /** The profile's shadow on or off, or null for the profile's choice. */
    val shadow: Boolean? = null,
    /** The profile's outline on or off, or null for the profile's choice. */
    val outline: Boolean? = null,
    /** [ALIGN_LEFT], [ALIGN_CENTER] or [ALIGN_RIGHT], or blank for the profile's. */
    val alignment: String = "",
    /** Whether the lyrics shrink to fit the screen, or null for the profile's. */
    val autoSize: Boolean? = null,
) {
    /** True when the song changes anything at all. */
    val isCustom: Boolean get() = this != SongTextOverrides()

    /** [sizePercent] as a factor, held to the range the editor offers. */
    val sizeScale: Float get() = sizePercent.coerceIn(MIN_SIZE_PERCENT, MAX_SIZE_PERCENT) / FULL_SIZE_PERCENT.toFloat()

    companion object {
        const val FULL_SIZE_PERCENT = 100
        const val MIN_SIZE_PERCENT = 50
        const val MAX_SIZE_PERCENT = 200

        /** The alignments, spelt as the profile's own settings spell them. */
        const val ALIGN_LEFT = "Left"
        const val ALIGN_CENTER = "Center"
        const val ALIGN_RIGHT = "Right"
    }
}

/** The header keys the overrides are written under. */
internal const val SONG_FONT_KEY = "font"
internal const val SONG_SIZE_KEY = "size"
internal const val SONG_COLOR_KEY = "color"
internal const val SONG_VOICE2_KEY = "voice2"
internal const val SONG_VOICE3_KEY = "voice3"
internal const val SONG_BOLD_KEY = "bold"
internal const val SONG_ITALIC_KEY = "italic"
internal const val SONG_UNDERLINE_KEY = "underline"
internal const val SONG_SHADOW_KEY = "shadow"
internal const val SONG_OUTLINE_KEY = "outline"
internal const val SONG_ALIGN_KEY = "align"
internal const val SONG_AUTOSIZE_KEY = "autosize"

/** Every header key [songTextOverridesFrom] reads. */
internal val SONG_TEXT_OVERRIDE_KEYS =
    setOf(
        SONG_FONT_KEY, SONG_SIZE_KEY, SONG_COLOR_KEY, SONG_VOICE2_KEY, SONG_VOICE3_KEY, SONG_BOLD_KEY,
        SONG_ITALIC_KEY, SONG_UNDERLINE_KEY, SONG_SHADOW_KEY, SONG_OUTLINE_KEY, SONG_ALIGN_KEY, SONG_AUTOSIZE_KEY,
    )

private val ALIGNMENTS = listOf(
    SongTextOverrides.ALIGN_LEFT,
    SongTextOverrides.ALIGN_CENTER,
    SongTextOverrides.ALIGN_RIGHT,
)

private val HEX_COLOR = Regex("^#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$")

/**
 * The overrides a `.song` header's [fields] carry. A size is read with or without its `%`; a
 * colour that is not `#RRGGBB` (or `#AARRGGBB`) and a size that is not a number are ignored, so a
 * hand-typed mistake costs the override rather than the song.
 */
fun songTextOverridesFrom(fields: Map<String, String>): SongTextOverrides = SongTextOverrides(
    font = fields[SONG_FONT_KEY].orEmpty().trim(),
    sizePercent = fields[SONG_SIZE_KEY]?.trim()?.removeSuffix("%")?.trim()?.toIntOrNull()
        ?.coerceIn(SongTextOverrides.MIN_SIZE_PERCENT, SongTextOverrides.MAX_SIZE_PERCENT)
        ?: SongTextOverrides.FULL_SIZE_PERCENT,
    color = hexColorField(fields, SONG_COLOR_KEY),
    secondVoiceColor = hexColorField(fields, SONG_VOICE2_KEY),
    thirdVoiceColor = hexColorField(fields, SONG_VOICE3_KEY),
    bold = switchField(fields, SONG_BOLD_KEY),
    italic = switchField(fields, SONG_ITALIC_KEY),
    underline = switchField(fields, SONG_UNDERLINE_KEY),
    shadow = switchField(fields, SONG_SHADOW_KEY),
    outline = switchField(fields, SONG_OUTLINE_KEY),
    alignment = fields[SONG_ALIGN_KEY].orEmpty().trim()
        .let { typed -> ALIGNMENTS.firstOrNull { it.equals(typed, ignoreCase = true) } }.orEmpty(),
    autoSize = switchField(fields, SONG_AUTOSIZE_KEY),
)

/** `on`/`off` (or `true`/`false`, `yes`/`no`) as a switch; anything else is the profile's. */
private fun switchField(fields: Map<String, String>, key: String): Boolean? =
    when (fields[key]?.trim()?.lowercase()) {
        "on", "true", "yes" -> true
        "off", "false", "no" -> false
        else -> null
    }

private fun Boolean.onOff(): String = if (this) "on" else "off"

private fun hexColorField(fields: Map<String, String>, key: String): String =
    fields[key].orEmpty().trim().takeIf { HEX_COLOR.matches(it) }.orEmpty()

/** The header lines [overrides] is written as, in a fixed order; none for what the profile decides. */
fun songTextOverrideFields(overrides: SongTextOverrides): List<Pair<String, String>> = buildList {
    if (overrides.font.isNotBlank()) add(SONG_FONT_KEY to overrides.font)
    if (overrides.sizePercent != SongTextOverrides.FULL_SIZE_PERCENT) add(SONG_SIZE_KEY to "${overrides.sizePercent}%")
    if (overrides.color.isNotBlank()) add(SONG_COLOR_KEY to overrides.color)
    if (overrides.secondVoiceColor.isNotBlank()) add(SONG_VOICE2_KEY to overrides.secondVoiceColor)
    if (overrides.thirdVoiceColor.isNotBlank()) add(SONG_VOICE3_KEY to overrides.thirdVoiceColor)
    overrides.bold?.let { add(SONG_BOLD_KEY to it.onOff()) }
    overrides.italic?.let { add(SONG_ITALIC_KEY to it.onOff()) }
    overrides.underline?.let { add(SONG_UNDERLINE_KEY to it.onOff()) }
    overrides.shadow?.let { add(SONG_SHADOW_KEY to it.onOff()) }
    overrides.outline?.let { add(SONG_OUTLINE_KEY to it.onOff()) }
    if (overrides.alignment.isNotBlank()) add(SONG_ALIGN_KEY to overrides.alignment.lowercase())
    overrides.autoSize?.let { add(SONG_AUTOSIZE_KEY to it.onOff()) }
}
