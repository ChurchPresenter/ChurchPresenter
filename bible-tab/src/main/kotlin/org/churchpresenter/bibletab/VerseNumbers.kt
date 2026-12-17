package org.churchpresenter.bibletab

/** The superscript digits ⁰ to ⁹, by value. */
private const val SUPERSCRIPT_DIGITS = "⁰¹²³⁴⁵⁶⁷⁸⁹"

/** [number] in superscript digits: 12 is ¹². */
internal fun superscriptNumber(number: Int): String =
    number.toString().map { SUPERSCRIPT_DIGITS[it - '0'] }.joinToString("")

/**
 * One verse of a passage of several, led by its number in superscript -- `¹ In the beginning` --
 * so the passage on screen shows where each verse starts, as a printed Bible does. The digits are
 * characters of the text rather than styling, so every output that shows the verse shows them.
 */
internal fun numberedVerse(number: Int, text: String): String = "${superscriptNumber(number)} $text"
