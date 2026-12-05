package org.churchpresenter.profiles

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The one translation the Text rows are pointed at, when it is not All: which of its values are its
 * own rather than All's, and how to give one back.
 *
 * [entryPath] is where the translation's values live -- `bibleSettings.translations[kjv.spb]` -- so
 * a row can tell which of its [SettingsRow] paths are this translation's, and [ownKeys] names its
 * fields that do not follow All.
 */
internal class StyleTarget(
    val label: String,
    val entryPath: String,
    val ownKeys: Set<String>,
    val onClear: (Collection<String>) -> Unit,
) {
    /** The fields among [paths] this translation keeps as its own. */
    fun ownFields(paths: Collection<String>): List<String> = paths
        .filter { it.startsWith("$entryPath.") }
        .map { it.removePrefix("$entryPath.").substringBefore('.') }
        .filter { it in ownKeys }
        .distinct()
}

/** The translation the Text group's rows edit, when one is picked; null under All. */
internal val LocalStyleTarget = staticCompositionLocalOf<StyleTarget?> { null }
