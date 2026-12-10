package org.churchpresenter.bibletab

enum class BibleSearchMode { AUTO, REFERENCE, TEXT }

/**
 * A choice in Search in, by its display [name]. All Bibles comes first, under the [fileName]
 * `SEARCH_ALL_TRANSLATIONS`; then the primary, under "" (which is what
 * `BibleSettings.searchTranslationFile` holds for each); then every other installed translation
 * under its file name.
 */
internal data class SearchInOption(val fileName: String, val name: String)

enum class DetectionSource { EXPLICIT, REVERSE, CONTINUATION, CHAPTER_SCAN, CHAPTER_HISTORY }

enum class DetectionTrack { TRANSCRIPTION, TRANSLATION }

enum class TextMatchLevel { OFF, CONSERVATIVE, BALANCED, AGGRESSIVE }

enum class ContinuationSpeed { BALANCED, FAST }

data class DetectedReference(
    val bookIndex: Int,
    val chapter: Int,
    val verseStart: Int?,
    val verseEnd: Int?,
    val label: String,
    val key: String,
    val sources: Set<DetectionSource> = emptySet(),
    val tracks: Set<DetectionTrack> = emptySet(),
    val verseText: String? = null,

    val detectedVersion: String? = null,
    /** What the engine sent, so the reference can be placed again when the primary Bible changes. */
    val origin: DetectionOrigin? = null,
)

/**
 * A detection as the engine reported it, independent of any one Bible's book order or numbering.
 * [bookIndex][DetectedReference.bookIndex] is a position in the primary Bible's book list, and the
 * Synodal order puts James–Jude straight after Acts, so a suggestion kept across a swap from KJV to
 * RST pointed at a different book (1 Peter 5:8 became 2 Thessalonians 5:8). This is what it is
 * placed from again.
 *
 * [canonicalCodeStart]/[canonicalCodeEnd] are the engine's `BXXXCXXXVXXX` codes, when it sent them;
 * otherwise [bookId], [chapter], [verseStart] and [verseEnd] are used as they came.
 */
data class DetectionOrigin(
    val bookId: Int,
    val chapter: Int,
    val verseStart: Int,
    val verseEnd: Int?,
    val canonicalCodeStart: String?,
    val canonicalCodeEnd: String?,
)

internal fun DetectionSource.toMatchTypeLabel(): String = when (this) {
    DetectionSource.EXPLICIT -> "explicit"
    DetectionSource.CONTINUATION -> "continuation"
    DetectionSource.CHAPTER_SCAN -> "chapter-scan"
    DetectionSource.CHAPTER_HISTORY -> "chapter-history"
    DetectionSource.REVERSE -> "reverse"
}

internal fun DetectedReference.matchTypeLabel(): String? =
    sources.takeIf { it.isNotEmpty() }?.joinToString(",") { it.toMatchTypeLabel() }
