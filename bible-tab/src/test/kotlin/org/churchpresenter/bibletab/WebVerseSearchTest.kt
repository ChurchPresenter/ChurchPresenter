package org.churchpresenter.bibletab

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Reading what the verse search sites answer, from answers written here -- no network. */
class WebVerseSearchTest {

    private fun topicVerse(reference: String, code: String, note: String, text: String) = """
        <div class="verse">
            <h3>
                <a href="https://example.test/passage" class="bibleref">$reference</a>
                <span class="note">
                    $note					</span>
                <span class="vote-buttons invisible"><button name="vote_u_$code" type="submit">Helpful</button>
                <button name="vote_d_$code" type="submit">Not Helpful</button></span>
            </h3>
            <p>
                $text				</p>
        </div>
    """.trimIndent()

    private val topicPage = "<h1>Fear</h1>" +
        topicVerse("Isaiah 41:10", "23041010", "ESV / 2,443 helpful votes", "Fear not, for I am with you;&#8221;") +
        topicVerse("Matthew 18:21-22", "40018021", "ESV / 900 helpful votes", "Then Peter came up &amp; said")

    @Test
    fun `a topic page gives each verse its place, passage end, translation and votes, in order`() {
        val verses = WebVerseSearcher.parseTopicPage(topicPage)
        assertEquals(2, verses.size)
        with(verses[0]) {
            assertEquals(Triple(23, 41, 10), Triple(book, chapter, verse))
            assertEquals(10, verseEnd)
            assertEquals("ESV", translation)
            assertEquals("2,443 helpful votes", note)
            assertEquals("Fear not, for I am with you;”", text)
        }
        assertEquals(Triple(40, 18, 21), verses[1].let { Triple(it.book, it.chapter, it.verse) })
        assertEquals(22, verses[1].verseEnd, "the reference's -22 is where the passage ends")
        assertEquals("Then Peter came up & said", verses[1].text)
    }

    @Test
    fun `a topic is asked for as OpenBible spells its pages`() {
        assertEquals("holy_spirit", WebVerseSearcher.topicSlug("  Holy   Spirit! "))
        assertEquals("", WebVerseSearcher.topicSlug("  ?? "))
    }

    private fun bolls(vararg hits: Triple<Int, Int, Int>) = """{"results": [""" +
        hits.joinToString(",") { (b, c, v) ->
            """{"pk": 1, "translation": "X", "book": $b, "chapter": $c, "verse": $v,
               "text": "The <mark>LORD</mark><S>3068</S> is my shepherd;<br/>I shall not want."}"""
        } + """], "exact_matches": 0, "total": ${hits.size}}"""

    @Test
    fun `a quote result reads as plain words, without Strong's numbers or markup`() {
        val hit = WebVerseSearcher.parseQuoteResults(bolls(Triple(19, 23, 1)), "KJV").single()
        assertEquals(Triple(19, 23, 1), Triple(hit.book, hit.chapter, hit.verse))
        assertEquals("The LORD is my shepherd; I shall not want.", hit.text)
        assertEquals("KJV", hit.translation)
    }

    @Test
    fun `a verse found in more translations ranks first and names them all`() {
        val kjv = WebVerseSearcher.parseQuoteResults(bolls(Triple(1, 1, 1), Triple(19, 23, 1)), "KJV")
        val esv = WebVerseSearcher.parseQuoteResults(bolls(Triple(19, 23, 1)), "ESV")
        val merged = WebVerseSearcher.mergeQuoteHits(listOf(kjv, esv))
        assertEquals(listOf(19 to 23, 1 to 1), merged.map { it.book to it.chapter })
        assertEquals(listOf("KJV", "ESV"), merged[0].foundIn)
        assertEquals(listOf("KJV"), merged[1].foundIn)
    }

    @Test
    fun `a quote found nowhere is tried again with its longest words`() = runBlocking {
        val asked = mutableListOf<String>()
        val searcher = WebVerseSearcher { url ->
            asked += url
            if ("prosper" in url && "you+to" !in url && "plans+to" !in url) bolls(Triple(24, 29, 11)) else bolls()
        }
        val found = searcher.quote("plans to prosper you")
        assertEquals(Triple(24, 29, 11), found.first().let { Triple(it.book, it.chapter, it.verse) })
        assertTrue(asked.any { "search=prosper+plans" in it }, asked.toString())
    }

    @Test
    fun `no source answering is reported, not shown as nothing found`() {
        val searcher = WebVerseSearcher { error("offline") }
        assertFailsWith<WebSearchUnavailable> { runBlocking { searcher.quote("anything at all") } }
    }

    @Test
    fun `a topic search reads the topic page it was sent to`() = runBlocking {
        var asked = ""
        val verses = WebVerseSearcher { url -> asked = url; topicPage }.search(WebSearchKind.TOPIC, "Fear")
        assertEquals("${WebVerseSearcher.OPENBIBLE_TOPICS}/fear", asked)
        assertEquals(2, verses.size)
    }

    @Test
    fun `google is searched for bible verses and bible gateway for the words alone`() {
        assertEquals(
            "https://www.google.com/search?q=bible+verse+hope+%26+peace",
            WebSearchSource.GOOGLE.browserUrl(" hope & peace "),
        )
        assertEquals(
            "https://www.biblegateway.com/quicksearch/?quicksearch=faith+hope+love",
            WebSearchSource.BIBLE_GATEWAY.browserUrl("faith hope love"),
        )
    }

    @Test
    fun `nothing opens in the browser for the verse list or a blank search`() {
        assertEquals(null, WebSearchSource.VERSES.browserUrl("hope"))
        assertEquals(null, WebSearchSource.GOOGLE.browserUrl("   "))
    }
}
