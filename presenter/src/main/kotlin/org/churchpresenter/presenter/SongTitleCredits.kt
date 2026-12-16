package org.churchpresenter.presenter

import org.churchpresenter.settings.SongSettings

/**
 * The credits line drawn under the title on lyric pages -- the author and the composer the profile
 * asks for, joined as the title slide would list them -- or null when it asks for none or the song
 * has none. One person who wrote both is named once.
 */
internal fun titleCreditsText(author: String, composer: String, settings: SongSettings): String? =
    listOfNotNull(
        author.trim().takeIf { settings.layoutExtras.titleCredits.showAuthor && it.isNotEmpty() },
        composer.trim().takeIf { settings.layoutExtras.titleCredits.showComposer && it.isNotEmpty() },
    ).distinct().joinToString(CREDITS_SEPARATOR).ifEmpty { null }

private const val CREDITS_SEPARATOR = " · "
