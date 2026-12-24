package org.churchpresenter.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

@Immutable
data class TypeScale(
    // Body: 13.5 sp on a 20 sp line, Normal by default.
    val body: TextStyle,
    val bodyBold: TextStyle,
    val bodySemiBold: TextStyle,

    // Caption: 12 sp on a 16 sp line, Normal by default.
    val caption: TextStyle,
    val captionBold: TextStyle,
    val captionSemiBold: TextStyle,

    // Caption small: 11 sp on a 16 sp line, Medium by default.
    /** The smallest running text: a badge, a count, a note under a control. */
    val captionSmall: TextStyle,
    val captionSmallBold: TextStyle,
    val captionSmallSemiBold: TextStyle,

    // Code: 13 sp on a 20 sp line, Normal by default.
    /** Text where every letter takes the same width: a code or text editor. */
    val code: TextStyle,
    val codeBold: TextStyle,
    val codeSemiBold: TextStyle,

    // Display: 32 sp on a 40 sp line, Light by default.
    val display: TextStyle,
    val displayBold: TextStyle,
    val displaySemiBold: TextStyle,

    // Grid number: 7 sp on a 7 sp line, Normal by default.
    /** The clue number in the corner of a puzzle square. */
    val gridNumber: TextStyle,
    val gridNumberBold: TextStyle,
    val gridNumberSemiBold: TextStyle,

    // Headline: 20 sp on a 28 sp line, SemiBold by default.
    val headline: TextStyle,
    val headlineBold: TextStyle,
    val headlineSemiBold: TextStyle,

    // Label: 13 sp on a 18 sp line, SemiBold by default.
    val label: TextStyle,
    val labelBold: TextStyle,
    val labelSemiBold: TextStyle,

    // Micro: 9 sp on a 16 sp line, Medium by default.
    /** Chart axes and marks inside a row, where [captionSmall] does not fit. */
    val micro: TextStyle,
    val microBold: TextStyle,
    val microSemiBold: TextStyle,

    // Overline: 10.5 sp on a 14 sp line, Bold by default.
    val overline: TextStyle,
    val overlineBold: TextStyle,
    val overlineSemiBold: TextStyle,

    // Reading: 17 sp on a 26 sp line, Normal by default.
    /** Long passages read or typed word for word, such as scripture. */
    val reading: TextStyle,
    val readingBold: TextStyle,
    val readingSemiBold: TextStyle,

    // Readout: 45 sp on a 52 sp line, Normal by default.
    /** A figure read from across the room, such as a running timer. */
    val readout: TextStyle,
    val readoutBold: TextStyle,
    val readoutSemiBold: TextStyle,

    // Specimen: 52 sp on a 60 sp line, Light by default.
    /** One word shown by itself at poster size, such as a dictionary headword. */
    val specimen: TextStyle,
    val specimenBold: TextStyle,
    val specimenSemiBold: TextStyle,

    // Subtitle: 14 sp on a 20 sp line, SemiBold by default.
    val subtitle: TextStyle,
    val subtitleBold: TextStyle,
    val subtitleSemiBold: TextStyle,

    // Title: 16 sp on a 22 sp line, SemiBold by default.
    val title: TextStyle,
    val titleBold: TextStyle,
    val titleSemiBold: TextStyle,
)

/** The face scripture is edited in: a serif, as a printed Bible is set. */
val ScriptureFontFamily: FontFamily = FontFamily.Serif

/**
 * The scale's sizes that a parameter can default to without reading the theme in composition; the
 * sizes are the same in every theme, which changes only the font. `@Stable`, as `.sp` itself is, so
 * that Compose takes such a default as a fixed one.
 */
object TypeSizes {
    val title: TextUnit
        @Stable get() = 16.sp
    val label: TextUnit
        @Stable get() = 13.sp
    val caption: TextUnit
        @Stable get() = 12.sp
    val overline: TextUnit
        @Stable get() = 10.5.sp
    val micro: TextUnit
        @Stable get() = 9.sp
}

private fun style(size: TextUnit, line: TextUnit, weight: FontWeight, tracking: TextUnit = 0.em) = TextStyle(
    fontWeight = weight,
    fontSize = size,
    lineHeight = line,
    letterSpacing = tracking,
)

private val BaseTypography = TypeScale(
    body = style(13.5.sp, 20.sp, FontWeight.Normal),
    bodyBold = style(13.5.sp, 20.sp, FontWeight.Bold),
    bodySemiBold = style(13.5.sp, 20.sp, FontWeight.SemiBold),

    caption = style(TypeSizes.caption, 16.sp, FontWeight.Normal),
    captionBold = style(TypeSizes.caption, 16.sp, FontWeight.Bold),
    captionSemiBold = style(TypeSizes.caption, 16.sp, FontWeight.SemiBold),

    captionSmall = style(11.sp, 16.sp, FontWeight.Medium),
    captionSmallBold = style(11.sp, 16.sp, FontWeight.Bold),
    captionSmallSemiBold = style(11.sp, 16.sp, FontWeight.SemiBold),

    code = style(13.sp, 20.sp, FontWeight.Normal).copy(fontFamily = FontFamily.Monospace),
    codeBold = style(13.sp, 20.sp, FontWeight.Bold).copy(fontFamily = FontFamily.Monospace),
    codeSemiBold = style(13.sp, 20.sp, FontWeight.SemiBold).copy(fontFamily = FontFamily.Monospace),

    display = style(32.sp, 40.sp, FontWeight.Light, (-0.01).em),
    displayBold = style(32.sp, 40.sp, FontWeight.Bold, (-0.01).em),
    displaySemiBold = style(32.sp, 40.sp, FontWeight.SemiBold, (-0.01).em),

    gridNumber = style(7.sp, 7.sp, FontWeight.Normal),
    gridNumberBold = style(7.sp, 7.sp, FontWeight.Bold),
    gridNumberSemiBold = style(7.sp, 7.sp, FontWeight.SemiBold),

    headline = style(20.sp, 28.sp, FontWeight.SemiBold, (-0.01).em),
    headlineBold = style(20.sp, 28.sp, FontWeight.Bold, (-0.01).em),
    headlineSemiBold = style(20.sp, 28.sp, FontWeight.SemiBold, (-0.01).em),

    label = style(TypeSizes.label, 18.sp, FontWeight.SemiBold),
    labelBold = style(TypeSizes.label, 18.sp, FontWeight.Bold),
    labelSemiBold = style(TypeSizes.label, 18.sp, FontWeight.SemiBold),

    micro = style(TypeSizes.micro, 16.sp, FontWeight.Medium),
    microBold = style(TypeSizes.micro, 16.sp, FontWeight.Bold),
    microSemiBold = style(TypeSizes.micro, 16.sp, FontWeight.SemiBold),

    overline = style(TypeSizes.overline, 14.sp, FontWeight.Bold, 0.06.em),
    overlineBold = style(TypeSizes.overline, 14.sp, FontWeight.Bold, 0.06.em),
    overlineSemiBold = style(TypeSizes.overline, 14.sp, FontWeight.SemiBold, 0.06.em),

    reading = style(17.sp, 26.sp, FontWeight.Normal),
    readingBold = style(17.sp, 26.sp, FontWeight.Bold),
    readingSemiBold = style(17.sp, 26.sp, FontWeight.SemiBold),

    readout = style(45.sp, 52.sp, FontWeight.Normal),
    readoutBold = style(45.sp, 52.sp, FontWeight.Bold),
    readoutSemiBold = style(45.sp, 52.sp, FontWeight.SemiBold),

    specimen = style(52.sp, 60.sp, FontWeight.Light),
    specimenBold = style(52.sp, 60.sp, FontWeight.Bold),
    specimenSemiBold = style(52.sp, 60.sp, FontWeight.SemiBold),

    subtitle = style(14.sp, 20.sp, FontWeight.SemiBold),
    subtitleBold = style(14.sp, 20.sp, FontWeight.Bold),
    subtitleSemiBold = style(14.sp, 20.sp, FontWeight.SemiBold),

    title = style(TypeSizes.title, 22.sp, FontWeight.SemiBold),
    titleBold = style(TypeSizes.title, 22.sp, FontWeight.Bold),
    titleSemiBold = style(TypeSizes.title, 22.sp, FontWeight.SemiBold),
)

/** The components' type scale, in [family] -- the font the app's theme uses. */
fun typeScale(family: FontFamily): TypeScale = with(BaseTypography) {
    TypeScale(
        body = body.copy(fontFamily = family),
        bodyBold = bodyBold.copy(fontFamily = family),
        bodySemiBold = bodySemiBold.copy(fontFamily = family),

        caption = caption.copy(fontFamily = family),
        captionBold = captionBold.copy(fontFamily = family),
        captionSemiBold = captionSemiBold.copy(fontFamily = family),

        captionSmall = captionSmall.copy(fontFamily = family),
        captionSmallBold = captionSmallBold.copy(fontFamily = family),
        captionSmallSemiBold = captionSmallSemiBold.copy(fontFamily = family),

        code = code,
        codeBold = codeBold,
        codeSemiBold = codeSemiBold,

        display = display.copy(fontFamily = family),
        displayBold = displayBold.copy(fontFamily = family),
        displaySemiBold = displaySemiBold.copy(fontFamily = family),

        gridNumber = gridNumber.copy(fontFamily = family),
        gridNumberBold = gridNumberBold.copy(fontFamily = family),
        gridNumberSemiBold = gridNumberSemiBold.copy(fontFamily = family),

        headline = headline.copy(fontFamily = family),
        headlineBold = headlineBold.copy(fontFamily = family),
        headlineSemiBold = headlineSemiBold.copy(fontFamily = family),

        label = label.copy(fontFamily = family),
        labelBold = labelBold.copy(fontFamily = family),
        labelSemiBold = labelSemiBold.copy(fontFamily = family),

        micro = micro.copy(fontFamily = family),
        microBold = microBold.copy(fontFamily = family),
        microSemiBold = microSemiBold.copy(fontFamily = family),

        overline = overline.copy(fontFamily = family),
        overlineBold = overlineBold.copy(fontFamily = family),
        overlineSemiBold = overlineSemiBold.copy(fontFamily = family),

        reading = reading.copy(fontFamily = family),
        readingBold = readingBold.copy(fontFamily = family),
        readingSemiBold = readingSemiBold.copy(fontFamily = family),

        readout = readout.copy(fontFamily = family),
        readoutBold = readoutBold.copy(fontFamily = family),
        readoutSemiBold = readoutSemiBold.copy(fontFamily = family),

        specimen = specimen.copy(fontFamily = family),
        specimenBold = specimenBold.copy(fontFamily = family),
        specimenSemiBold = specimenSemiBold.copy(fontFamily = family),

        subtitle = subtitle.copy(fontFamily = family),
        subtitleBold = subtitleBold.copy(fontFamily = family),
        subtitleSemiBold = subtitleSemiBold.copy(fontFamily = family),

        title = title.copy(fontFamily = family),
        titleBold = titleBold.copy(fontFamily = family),
        titleSemiBold = titleSemiBold.copy(fontFamily = family),
    )
}

fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

fun String.asOverline(): String = uppercase()
