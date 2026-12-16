package org.churchpresenter.bibletab

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder

/**
 * One verse a web search found: where it is, in the 66-book numbering the Bible modules share
 * (Genesis 1 … Revelation 66), how far it runs, what the source quoted, and why it was listed.
 */
data class WebVerse(
    val book: Int,
    val chapter: Int,
    val verse: Int,
    /** The last verse of a passage (Matthew 18:21-22), or [verse] for a single one. */
    val verseEnd: Int = verse,
    /** The wording the source gave, in [translation]. */
    val text: String,
    val translation: String,
    /** What the source said of it: "4,322 helpful votes" for a topic. */
    val note: String = "",
    /** For a quote, every translation it was found in. */
    val foundIn: List<String> = emptyList(),
)

/** What the web search panel looks for: verses about a subject, or a half-remembered wording. */
enum class WebSearchKind { TOPIC, QUOTE }

/**
 * Where the web search panel looks. [VERSES] lists the verses in the panel itself; the others are
 * sites with no feed an app may read, so a search there opens the site in the browser.
 */
enum class WebSearchSource {
    VERSES,
    GOOGLE,
    BIBLE_GATEWAY;

    /** The page [query] is searched on, for a source that opens in the browser; null for [VERSES]. */
    fun browserUrl(query: String): String? {
        val q = query.trim()
        if (q.isEmpty()) return null
        return when (this) {
            VERSES -> null
            // "bible verse" in front keeps the answers to scripture, not to whatever else the words mean.
            GOOGLE -> "https://www.google.com/search?q=" + URLEncoder.encode("bible verse $q", Charsets.UTF_8)
            BIBLE_GATEWAY -> "https://www.biblegateway.com/quicksearch/?quicksearch=" +
                URLEncoder.encode(q, Charsets.UTF_8)
        }
    }
}

/**
 * Searches the web for verses. Topics come from OpenBible.info, whose topical Bible ranks verses
 * by how many people found them helpful; a remembered wording is searched in several translations
 * at once on bolls.life, so a quote is found whichever translation it was learned from, and a verse
 * found in more of them ranks higher.
 *
 * [fetch] reads a URL and returns its body, or throws -- the one step that needs the network, so
 * the reading of what comes back is tested without it.
 */
class WebVerseSearcher(private val fetch: suspend (String) -> String = ::fetchText) {

    suspend fun search(kind: WebSearchKind, query: String): List<WebVerse> = when (kind) {
        WebSearchKind.TOPIC -> topic(query)
        WebSearchKind.QUOTE -> quote(query)
    }

    /** Verses about [topic], most helpful first. */
    suspend fun topic(topic: String): List<WebVerse> {
        val slug = topicSlug(topic)
        if (slug.isEmpty()) return emptyList()
        return parseTopicPage(fetch("$OPENBIBLE_TOPICS/$slug"))
    }

    /**
     * Verses worded like [words] in any of [QUOTE_TRANSLATIONS]. When the whole of it is found
     * nowhere -- a word remembered wrong -- it is tried again with its longest words alone.
     */
    suspend fun quote(words: String): List<WebVerse> {
        val query = words.trim()
        if (query.isEmpty()) return emptyList()
        val found = quoteIn(query)
        if (found.isNotEmpty()) return found
        val keyWords = keyWordsOf(query)
        return if (keyWords.isNotEmpty() && keyWords != query) quoteIn(keyWords) else found
    }

    private suspend fun quoteIn(query: String): List<WebVerse> = coroutineScope {
        val perTranslation = QUOTE_TRANSLATIONS.map { translation ->
            async { runCatching { parseQuoteResults(fetch(quoteUrl(translation, query)), translation) }.getOrNull() }
        }.map { it.await() }
        // Every translation failing is the network, not an empty answer: say so.
        if (perTranslation.all { it == null }) throw WebSearchUnavailable()
        mergeQuoteHits(perTranslation.filterNotNull())
    }

    companion object {
        const val OPENBIBLE_TOPICS = "https://www.openbible.info/topics"
        private const val BOLLS_FIND = "https://bolls.life/v2/find"
        private const val QUOTE_LIMIT = 15
        private const val RESULT_LIMIT = 30
        private const val KEY_WORD_COUNT = 3
        private const val KEY_WORD_MIN_LENGTH = 4

        /** OpenBible's verse code: two digits of book, three of chapter, three of verse. */
        private const val BOOK_DIGITS = 2
        private const val CHAPTER_DIGITS = 3
        private const val VERSE_DIGITS = 3
        private const val TEXT_GROUP = 4

        /** The translations a quote is looked for in -- the ones most often memorised from. */
        val QUOTE_TRANSLATIONS = listOf("KJV", "NKJV", "ESV", "NLT", "NASB", "AMP", "NET", "MSG")

        private val json = Json { ignoreUnknownKeys = true }

        /** OpenBible's topic address: lowercase, words joined by underscores. */
        internal fun topicSlug(topic: String): String =
            topic.trim().lowercase().replace(Regex("[^\\p{L}\\p{Nd}' ]"), " ").trim()
                .split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString("_")

        internal fun quoteUrl(translation: String, query: String): String =
            "$BOLLS_FIND/$translation?search=${URLEncoder.encode(query, Charsets.UTF_8)}" +
                "&match_case=false&match_whole=false&limit=$QUOTE_LIMIT&page=1"

        /** The longest few words of [query], for a second try when the whole of it matched nothing. */
        internal fun keyWordsOf(query: String): String =
            query.split(Regex("[^\\p{L}']+")).filter { it.length >= KEY_WORD_MIN_LENGTH }
                .sortedByDescending { it.length }.take(KEY_WORD_COUNT).joinToString(" ")

        private val TOPIC_VERSE = Regex(
            """<div class="verse">.*?class="bibleref">([^<]*)</a>.*?<span class="note">\s*([^<]*?)\s*</span>""" +
                """.*?name="vote_u_(\d{8})".*?<p>(.*?)</p>""",
            RegexOption.DOT_MATCHES_ALL,
        )

        /**
         * The verses on an OpenBible topic page, in its order. Each carries its place as an
         * eight-digit code -- book, chapter and verse, `49004032` for Ephesians 4:32 -- and the
         * reference it shows, whose `-22` gives where a passage ends.
         */
        internal fun parseTopicPage(html: String): List<WebVerse> = TOPIC_VERSE.findAll(html).map { match ->
            val (reference, note, code) = match.destructured
            val text = match.groupValues[TEXT_GROUP]
            val verse = code.takeLast(VERSE_DIGITS).toInt()
            val parts = note.split("/", limit = 2).map { it.trim() }
            val translation = parts[0]
            val votes = parts.getOrElse(1) { "" }
            WebVerse(
                book = code.take(BOOK_DIGITS).toInt(),
                chapter = code.substring(BOOK_DIGITS, BOOK_DIGITS + CHAPTER_DIGITS).toInt(),
                verse = verse,
                verseEnd = reference.substringAfterLast("-", "").trim().toIntOrNull()?.takeIf { it > verse }
                    ?: verse,
                text = plainText(text),
                translation = translation,
                note = votes,
            )
        }.take(RESULT_LIMIT).toList()

        /** One translation's answer from bolls.life, best match first. */
        internal fun parseQuoteResults(body: String, translation: String): List<WebVerse> =
            json.parseToJsonElement(body).jsonObject["results"]?.jsonArray.orEmpty().mapNotNull { element ->
                val hit = element as? JsonObject ?: return@mapNotNull null
                WebVerse(
                    book = hit["book"]?.jsonPrimitive?.int ?: return@mapNotNull null,
                    chapter = hit["chapter"]?.jsonPrimitive?.int ?: return@mapNotNull null,
                    verse = hit["verse"]?.jsonPrimitive?.int ?: return@mapNotNull null,
                    text = plainText(hit["text"]?.jsonPrimitive?.content.orEmpty()),
                    translation = translation,
                )
            }

        /**
         * One list from each translation's answer: a verse found in more translations first, then the
         * one its translations ranked highest. It keeps the wording of the translation that ranked it
         * best, and names every translation it was found in.
         */
        internal fun mergeQuoteHits(perTranslation: List<List<WebVerse>>): List<WebVerse> {
            data class Tally(val first: WebVerse, val translations: MutableList<String>, var bestRank: Int)
            val tallies = linkedMapOf<Triple<Int, Int, Int>, Tally>()
            perTranslation.forEach { hits ->
                hits.forEachIndexed { rank, hit ->
                    val key = Triple(hit.book, hit.chapter, hit.verse)
                    val tally = tallies.getOrPut(key) { Tally(hit, mutableListOf(), rank) }
                    if (hit.translation !in tally.translations) tally.translations += hit.translation
                    tally.bestRank = minOf(tally.bestRank, rank)
                }
            }
            return tallies.values
                .sortedWith(compareByDescending<Tally> { it.translations.size }.thenBy { it.bestRank })
                .take(RESULT_LIMIT)
                .map { it.first.copy(foundIn = it.translations.toList()) }
        }

        /** [html] as plain words: Strong's numbers dropped, tags and entities gone, spaces tidied. */
        internal fun plainText(html: String): String =
            html.replace(Regex("<S>.*?</S>", RegexOption.IGNORE_CASE), "")
                .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("<[^>]+>"), "")
                .replace(Regex("&#(\\d+);")) { it.groupValues[1].toInt().toChar().toString() }
                .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'")
                .replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
                .replace(Regex("\\s+"), " ").trim()
    }
}

/** The web could not be reached: no source answered. */
class WebSearchUnavailable : Exception("The verse search sites could not be reached")

private const val TIMEOUT_MS = 15_000L

private val webClient by lazy {
    HttpClient(CIO) {
        install(HttpTimeout) {
            requestTimeoutMillis = TIMEOUT_MS
            connectTimeoutMillis = TIMEOUT_MS
        }
    }
}

/** GETs [url] and returns its body; anything but a success is an error. */
private suspend fun fetchText(url: String): String {
    val response = webClient.get(url) { header("User-Agent", "ChurchPresenter") }
    check(response.status.isSuccess()) { "HTTP ${response.status.value} from $url" }
    return response.bodyAsText()
}
