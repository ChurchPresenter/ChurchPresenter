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
    /** A figure read from across the room, such as a running timer. */
    /** One word shown by itself at poster size, such as a dictionary headword. */
    val specimen: TextStyle,
    val specimenSemiBold: TextStyle,
    val specimenBold: TextStyle,
    val readout: TextStyle,
    val readoutSemiBold: TextStyle,
    val readoutBold: TextStyle,
    val display: TextStyle,
    val displaySemiBold: TextStyle,
    val displayBold: TextStyle,
    val headline: TextStyle,
    val headlineSemiBold: TextStyle,
    val headlineBold: TextStyle,
    val title: TextStyle,
    val titleSemiBold: TextStyle,
    val titleBold: TextStyle,
    val subtitle: TextStyle,
    val subtitleSemiBold: TextStyle,
    val subtitleBold: TextStyle,
    val body: TextStyle,
    val bodySemiBold: TextStyle,
    val bodyBold: TextStyle,
    val label: TextStyle,
    val labelSemiBold: TextStyle,
    val labelBold: TextStyle,
    val labelMedium: TextStyle,
    val caption: TextStyle,
    val captionSemiBold: TextStyle,
    val captionBold: TextStyle,
    /** The smallest running text: a badge, a count, a note under a control. */
    val captionSmall: TextStyle,
    val captionSmallSemiBold: TextStyle,
    /** A badge or count that has to stand out. */
    val captionSmallBold: TextStyle,
    /** Chart axes and marks inside a row, where [captionSmall] does not fit. */
    val micro: TextStyle,
    val microSemiBold: TextStyle,
    /** A mark inside a row that has to stand out. */
    val microBold: TextStyle,
    val overline: TextStyle,
    val overlineSemiBold: TextStyle,
    /** A heading heavier than [overline], which is bold already. */
    val overlineBold: TextStyle,
    /** The clue number in the corner of a puzzle square. */
    val gridNumber: TextStyle,
    val gridNumberSemiBold: TextStyle,
    val gridNumberBold: TextStyle,
    /** Text where every letter takes the same width: a code or text editor. */
    val code: TextStyle,
    val codeSemiBold: TextStyle,
    val codeBold: TextStyle,
    /** Long passages read or typed word for word, such as scripture. */
    val reading: TextStyle,
    val readingSemiBold: TextStyle,
    val readingBold: TextStyle,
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
    specimen = style(52.sp, 60.sp, FontWeight.Light),
    specimenSemiBold = style(52.sp, 60.sp, FontWeight.SemiBold),
    specimenBold = style(52.sp, 60.sp, FontWeight.Bold),
    readout = style(45.sp, 52.sp, FontWeight.Normal),
    readoutSemiBold = style(45.sp, 52.sp, FontWeight.SemiBold),
    readoutBold = style(45.sp, 52.sp, FontWeight.Bold),
    display = style(32.sp, 40.sp, FontWeight.Light, (-0.01).em),
    displaySemiBold = style(32.sp, 40.sp, FontWeight.SemiBold, (-0.01).em),
    displayBold = style(32.sp, 40.sp, FontWeight.Bold, (-0.01).em),
    headline = style(20.sp, 28.sp, FontWeight.SemiBold, (-0.01).em),
    headlineSemiBold = style(20.sp, 28.sp, FontWeight.SemiBold, (-0.01).em),
    headlineBold = style(20.sp, 28.sp, FontWeight.Bold, (-0.01).em),
    title = style(TypeSizes.title, 22.sp, FontWeight.SemiBold),
    titleSemiBold = style(TypeSizes.title, 22.sp, FontWeight.SemiBold),
    titleBold = style(TypeSizes.title, 22.sp, FontWeight.Bold),
    subtitle = style(14.sp, 20.sp, FontWeight.SemiBold),
    subtitleSemiBold = style(14.sp, 20.sp, FontWeight.SemiBold),
    subtitleBold = style(14.sp, 20.sp, FontWeight.Bold),
    body = style(13.5.sp, 20.sp, FontWeight.Normal),
    bodySemiBold = style(13.5.sp, 20.sp, FontWeight.SemiBold),
    bodyBold = style(13.5.sp, 20.sp, FontWeight.Bold),
    label = style(TypeSizes.label, 18.sp, FontWeight.SemiBold),
    labelSemiBold = style(TypeSizes.label, 18.sp, FontWeight.SemiBold),
    labelBold = style(TypeSizes.label, 18.sp, FontWeight.Bold),
    labelMedium = style(TypeSizes.label, 18.sp, FontWeight.Medium),
    caption = style(TypeSizes.caption, 16.sp, FontWeight.Normal),
    captionBold = style(TypeSizes.caption, 16.sp, FontWeight.Bold),
    captionSemiBold = style(TypeSizes.caption, 16.sp, FontWeight.SemiBold),
    captionSmall = style(11.sp, 16.sp, FontWeight.Medium),
    captionSmallSemiBold = style(11.sp, 16.sp, FontWeight.SemiBold),
    captionSmallBold = style(11.sp, 16.sp, FontWeight.Bold),
    micro = style(TypeSizes.micro, 16.sp, FontWeight.Medium),
    microSemiBold = style(TypeSizes.micro, 16.sp, FontWeight.SemiBold),
    microBold = style(TypeSizes.micro, 16.sp, FontWeight.Bold),
    overline = style(TypeSizes.overline, 14.sp, FontWeight.Bold, 0.06.em),
    overlineSemiBold = style(TypeSizes.overline, 14.sp, FontWeight.SemiBold, 0.06.em),
    overlineBold = style(TypeSizes.overline, 14.sp, FontWeight.ExtraBold, 0.06.em),
    gridNumber = style(7.sp, 7.sp, FontWeight.Normal),
    gridNumberSemiBold = style(7.sp, 7.sp, FontWeight.SemiBold),
    gridNumberBold = style(7.sp, 7.sp, FontWeight.Bold),
    code = style(13.sp, 20.sp, FontWeight.Normal).copy(fontFamily = FontFamily.Monospace),
    codeSemiBold = style(13.sp, 20.sp, FontWeight.SemiBold).copy(fontFamily = FontFamily.Monospace),
    codeBold = style(13.sp, 20.sp, FontWeight.Bold).copy(fontFamily = FontFamily.Monospace),
    reading = style(17.sp, 26.sp, FontWeight.Normal),
    readingSemiBold = style(17.sp, 26.sp, FontWeight.SemiBold),
    readingBold = style(17.sp, 26.sp, FontWeight.Bold),
)

/** The components' type scale, in [family] -- the font the app's theme uses. */
fun typeScale(family: FontFamily): TypeScale = with(BaseTypography) {
    TypeScale(
        specimen = specimen.copy(fontFamily = family),
        specimenSemiBold = specimenSemiBold.copy(fontFamily = family),
        specimenBold = specimenBold.copy(fontFamily = family),
        readout = readout.copy(fontFamily = family),
        readoutSemiBold = readoutSemiBold.copy(fontFamily = family),
        readoutBold = readoutBold.copy(fontFamily = family),
        display = display.copy(fontFamily = family),
        displaySemiBold = displaySemiBold.copy(fontFamily = family),
        displayBold = displayBold.copy(fontFamily = family),
        headline = headline.copy(fontFamily = family),
        headlineSemiBold = headlineSemiBold.copy(fontFamily = family),
        headlineBold = headlineBold.copy(fontFamily = family),
        title = title.copy(fontFamily = family),
        titleSemiBold = titleSemiBold.copy(fontFamily = family),
        titleBold = titleBold.copy(fontFamily = family),
        subtitle = subtitle.copy(fontFamily = family),
        subtitleSemiBold = subtitleSemiBold.copy(fontFamily = family),
        subtitleBold = subtitleBold.copy(fontFamily = family),
        body = body.copy(fontFamily = family),
        bodySemiBold = bodySemiBold.copy(fontFamily = family),
        bodyBold = bodyBold.copy(fontFamily = family),
        label = label.copy(fontFamily = family),
        labelSemiBold = labelSemiBold.copy(fontFamily = family),
        labelBold = labelBold.copy(fontFamily = family),
        labelMedium = labelMedium.copy(fontFamily = family),
        caption = caption.copy(fontFamily = family),
        captionBold = captionBold.copy(fontFamily = family),
        captionSemiBold = captionSemiBold.copy(fontFamily = family),
        captionSmall = captionSmall.copy(fontFamily = family),
        captionSmallSemiBold = captionSmallSemiBold.copy(fontFamily = family),
        captionSmallBold = captionSmallBold.copy(fontFamily = family),
        micro = micro.copy(fontFamily = family),
        microSemiBold = microSemiBold.copy(fontFamily = family),
        microBold = microBold.copy(fontFamily = family),
        overline = overline.copy(fontFamily = family),
        overlineSemiBold = overlineSemiBold.copy(fontFamily = family),
        overlineBold = overlineBold.copy(fontFamily = family),
        gridNumber = gridNumber.copy(fontFamily = family),
        gridNumberSemiBold = gridNumberSemiBold.copy(fontFamily = family),
        gridNumberBold = gridNumberBold.copy(fontFamily = family),
        code = code,
        codeSemiBold = codeSemiBold,
        codeBold = codeBold,
        reading = reading.copy(fontFamily = family),
        readingSemiBold = readingSemiBold.copy(fontFamily = family),
        readingBold = readingBold.copy(fontFamily = family),
    )
}

fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

fun String.asOverline(): String = uppercase()
