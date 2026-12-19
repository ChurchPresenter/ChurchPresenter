package org.churchpresenter.stt

import org.churchpresenter.sharedui.utils.SttClock
import org.churchpresenter.sharedui.utils.TrainingDataLogger
import org.json.JSONObject
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * How [STTManager] turns the STT server's socket payloads into caption state.
 *
 * The three `handle*Update` parsers are the pure core (the socket wiring around them needs a live
 * server); they are `internal`, so they're called directly with hand-built [JSONObject]s and the
 * result read back through the public state. What matters: optional fields fall back to sane
 * defaults, translation prefers `translated_text` but degrades to `text`, `in_progress` may arrive
 * as a string OR an object OR null, and highlighted words whose colour group is disabled are dropped.
 * Every payload may also carry STT's `session_id`, which names the training-data and on-screen
 * history logs.
 */
class STTManagerParsingTest {

    private val created = mutableListOf<STTManager>()

    private fun manager() = STTManager().also { created.add(it) }

    @AfterTest
    fun cleanUp() {
        created.forEach { runCatching { it.dispose() } }
        created.clear()
        TrainingDataLogger.sessionId = null
        SttClock.reset()
    }

    private fun STTManager.transcription(json: String) = transcript.handleTranscriptionUpdate(JSONObject(json))
    private fun STTManager.translation(json: String) = transcript.handleTranslationUpdate(JSONObject(json))
    private fun STTManager.highlighting(json: String) = transcript.handleWordHighlightingUpdate(JSONObject(json))

    // ── Starting afresh ──────────────────────────────────────────────────────────

    @Test
    fun `a window keeps its ids through an append, a front trim and a correction`() {
        val stt = manager()

        stt.translateWindow(1 to "alpha", 2 to "bravo")
        stt.translateWindow(1 to "alpha", 2 to "bravo", 3 to "charlie")
        stt.translateWindow(2 to "bravo", 3 to "charlie", 4 to "delta")
        stt.translateWindow(2 to "bravo", 3 to "CHARLIE", 4 to "delta")

        assertEquals(listOf(2, 3, 4), stt.translationSegments.map { it.id })
        assertEquals(listOf("bravo", "CHARLIE", "delta"), stt.translationSegments.map { it.text })
        assertEquals(0, stt.translationEpoch.value, "none of these is a fresh start")
    }

    @Test
    fun `a new session starts the translation afresh, the first one does not`() {
        val stt = manager()

        stt.translateWindow(1 to "alpha", sessionId = "s-one")
        stt.translateWindow(1 to "alpha", 2 to "bravo", sessionId = "s-one")
        assertEquals(0, stt.translationEpoch.value)

        stt.translateWindow(1 to "kilo", sessionId = "s-two")
        assertEquals(1, stt.translationEpoch.value)
        assertEquals(0, stt.transcriptEpoch.value, "the transcript has had no update of its own yet")
    }

    @Test
    fun `the first lists after a connect start afresh, the updates after them do not`() {
        val stt = manager()
        stt.translateWindow(1 to "alpha")

        stt.transcript.expectResync()
        stt.translateWindow(1 to "kilo", 2 to "lima")
        stt.translateWindow(1 to "kilo", 2 to "lima", 3 to "mike")
        stt.transcribe("hello")

        assertEquals(1, stt.translationEpoch.value)
        assertEquals(1, stt.transcriptEpoch.value)
    }

    @Test
    fun `an in-progress update alone does not use up the fresh start`() {
        val stt = manager()

        stt.transcript.expectResync()
        stt.translateInProgress("still")
        stt.translateWindow(1 to "kilo")

        assertEquals(1, stt.translationEpoch.value)
    }

    // ── Transcription ────────────────────────────────────────────────────────────

    @Test
    fun `a transcription segment carries all its fields`() {
        val stt = manager()

        stt.transcription(
            """{"segments":[{"id":7,"timestamp":"00:01","text":"hello","start":0.5,"end":1.5,"completed":true}]}""",
        )

        val seg = stt.segments.single()
        assertEquals(7, seg.id)
        assertEquals("00:01", seg.timestamp)
        assertEquals("hello", seg.text)
        assertEquals(0.5, seg.start)
        assertEquals(1.5, seg.end)
        assertEquals(true, seg.completed)
    }

    @Test
    fun `missing segment fields fall back to defaults`() {
        val stt = manager()

        stt.transcription("""{"segments":[{}]}""")

        val seg = stt.segments.single()
        assertEquals(0, seg.id, "the array index is the fallback id")
        assertEquals("", seg.text)
        assertEquals(0.0, seg.start)
        assertEquals(true, seg.completed, "a segment defaults to completed")
    }

    @Test
    fun `in-progress text is read as a plain string`() {
        val stt = manager()
        stt.transcription("""{"in_progress":"typing now"}""")
        assertEquals("typing now", stt.inProgressText.value)
    }

    @Test
    fun `a null or missing in-progress becomes empty`() {
        val stt = manager()
        stt.transcription("""{"in_progress":"seed"}""")
        stt.transcription("""{"in_progress":null}""")
        assertEquals("", stt.inProgressText.value)

        stt.transcription("""{"in_progress":"seed"}""")
        stt.transcription("""{}""")
        assertEquals("", stt.inProgressText.value, "a missing key is treated the same as null")
    }

    @Test
    fun `a payload with no segments array leaves the segments untouched`() {
        val stt = manager()
        stt.transcription("""{"segments":[{"id":1,"text":"kept"}]}""")

        stt.transcription("""{"in_progress":"just a progress update"}""")

        assertEquals("kept", stt.segments.single().text, "a progress-only update must not wipe the segment list")
    }

    // ── Translation ──────────────────────────────────────────────────────────────

    @Test
    fun `a translation segment prefers translated_text`() {
        val stt = manager()

        stt.translation(
            """{"segments":[{"id":1,"translated_text":"hola","text":"hello"}],"target_language_name":"Spanish"}""",
        )

        assertEquals("hola", stt.translationSegments.single().text)
        assertEquals("Spanish", stt.translationLanguage.value)
    }

    @Test
    fun `a translation segment falls back to text when the translation is blank`() {
        val stt = manager()

        stt.translation("""{"segments":[{"translated_text":"","text":"original"}]}""")

        assertEquals("original", stt.translationSegments.single().text)
    }

    @Test
    fun `in-progress translation may be an object with translated_text`() {
        val stt = manager()
        stt.translation("""{"in_progress":{"translated_text":"escribiendo"}}""")
        assertEquals("escribiendo", stt.inProgressTranslation.value)
    }

    @Test
    fun `in-progress translation may also be a plain string`() {
        val stt = manager()
        stt.translation("""{"in_progress":"partial"}""")
        assertEquals("partial", stt.inProgressTranslation.value)
    }

    @Test
    fun `an in-progress value of some other type is shown as its own text`() {
        // `in_progress` is whatever the STT server put there — the two parsers accept a string and
        // (for translation) an object, and everything else falls through to `toString()`. A server
        // sending a bare number is the realistic case, and it has to reach the screen as the
        // characters the speaker is part-way through rather than being dropped to blank.
        val stt = manager()

        stt.transcription("""{"in_progress":2026}""")
        assertEquals("2026", stt.inProgressText.value)

        stt.translation("""{"in_progress":2026}""")
        assertEquals("2026", stt.inProgressTranslation.value)
    }

    @Test
    fun `an in-progress array does not crash the caption`() {
        // The other shape a loose server can produce. Nothing renders an array usefully, but the
        // parser must not throw — this runs on every socket frame while someone is speaking, and
        // an exception here stops captions for the rest of the service.
        val stt = manager()

        stt.transcription("""{"in_progress":["a","b"]}""")

        assertTrue(stt.inProgressText.value.isNotEmpty(), "something readable, rather than a blank line")
    }

    // ── Word highlighting ────────────────────────────────────────────────────────

    @Test
    fun `a highlighted word carries its colour and flags`() {
        val stt = manager()

        stt.highlighting(
            """{"enabled":true,"words":[{"word":"Jesus","color":"#ff0000","case_sensitive":true,"is_regex":true}]}""",
        )

        assertTrue(stt.wordHighlightingEnabled.value)
        val w = stt.highlightedWords.single()
        assertEquals("Jesus", w.word)
        assertEquals("#ff0000", w.color)
        assertEquals(true, w.caseSensitive)
        assertEquals(true, w.isRegex)
    }

    @Test
    fun `a word with no colour defaults to yellow`() {
        val stt = manager()
        stt.highlighting("""{"words":[{"word":"grace"}]}""")
        assertEquals("#ffff00", stt.highlightedWords.single().color)
    }

    @Test
    @Suppress("MaxLineLength")
    fun `words in a disabled colour group are dropped`() {
        val stt = manager()

        stt.highlighting(
            """{"words":[{"word":"keep","color":"#00ff00"},{"word":"drop","color":"#ff0000"}],"disabled_colors":["#ff0000"]}""",
        )

        assertEquals(listOf("keep"), stt.highlightedWords.map { it.word }, "a disabled colour group is filtered out")
    }

    @Test
    fun `highlighting defaults to enabled and clears the word list each update`() {
        val stt = manager()
        stt.highlighting("""{"words":[{"word":"first","color":"#111"}]}""")

        stt.highlighting("""{}""") // no words, no enabled flag

        assertTrue(stt.wordHighlightingEnabled.value, "enabled defaults to true when the flag is absent")
        assertTrue(stt.highlightedWords.isEmpty(), "each update replaces the previous word list")
    }

    // ── JSON null is absence, never the string "null" ────────────────────────────
    // org.json's optString returns "null" for a JSON null instead of the supplied default, so a
    // server sending an explicit null used to put the literal word on screen.

    @Test
    fun `a null caption text does not put the word null on screen`() {
        val stt = manager()

        stt.transcription("""{"segments":[{"id":1,"text":null,"timestamp":null}]}""")

        val seg = stt.segments.single()
        assertEquals("", seg.text, "a null text must read as empty, not as \"null\"")
        assertEquals("", seg.timestamp)
    }

    @Test
    fun `a null translated_text falls back to the original text`() {
        // Doubly broken before: "null" is not blank, so ifBlank never reached the fallback AND
        // the word "null" was shown in place of the translation.
        val stt = manager()

        stt.translation("""{"segments":[{"id":1,"translated_text":null,"text":"original"}]}""")

        assertEquals("original", stt.translationSegments.single().text)
    }

    @Test
    fun `a null in-progress translation is empty`() {
        val stt = manager()

        stt.translation("""{"in_progress":{"translated_text":null}}""")

        assertEquals("", stt.inProgressTranslation.value)
    }

    @Test
    fun `a null target language reads as unset`() {
        val stt = manager()

        stt.translation("""{"target_language_name":null}""")

        assertEquals("", stt.translationLanguage.value)
    }

    @Test
    fun `a null highlighted word and colour do not become the string null`() {
        val stt = manager()

        stt.highlighting("""{"words":[{"word":null,"color":null}]}""")

        val w = stt.highlightedWords.single()
        assertEquals("", w.word, "a null word must not highlight every occurrence of \"null\"")
        assertEquals("#ffff00", w.color, "a null colour falls back to the default, not to \"null\"")
    }

    @Test
    fun `a null colour is not silently disabled by a null entry in disabled_colors`() {
        // Both nulls used to collapse to the same string "null", so the word matched the disabled
        // set and vanished from the captions entirely — a dropped highlight, not just a cosmetic one.
        val stt = manager()

        stt.highlighting("""{"words":[{"word":"grace","color":null}],"disabled_colors":[null]}""")

        assertEquals(listOf("grace"), stt.highlightedWords.map { it.word }, "the word must survive")
        assertEquals("#ffff00", stt.highlightedWords.single().color)
    }

    // ── Trivial state ────────────────────────────────────────────────────────────

    @Test
    fun `setLive reflects whether STT is being projected`() {
        val stt = manager()
        stt.setLive(true)
        assertTrue(stt.isLive.value)
        stt.setLive(false)
        assertTrue(!stt.isLive.value)
    }

    @Test
    fun `a translation payload with no segments array leaves the translation segments untouched`() {
        val stt = manager()
        stt.translation("""{"segments":[{"id":1,"translated_text":"hola"}]}""")

        stt.translation("""{"target_language_name":"Spanish"}""")

        assertEquals(1, stt.translationSegments.size)
        assertEquals("Spanish", stt.translationLanguage.value)
    }

    @Test
    fun `an empty segments array clears what was there`() {
        val stt = manager()
        stt.transcription("""{"segments":[{"id":1,"text":"first"}]}""")

        stt.transcription("""{"segments":[]}""")

        assertTrue(stt.segments.isEmpty())
    }

    // ── Session id ───────────────────────────────────────────────────────────────

    @Test
    fun `a transcription payload names the session the logs belong to`() {
        manager().transcription("""{"session_id":"2026-10-04_095812","segments":[]}""")

        assertEquals("2026-10-04_095812", TrainingDataLogger.sessionId)
    }

    @Test
    fun `a translation payload names it too`() {
        manager().translation("""{"session_id":"translated-service","segments":[]}""")

        assertEquals("translated-service", TrainingDataLogger.sessionId)
    }

    @Test
    fun `a new session id in a later payload moves the logs to it`() {
        // STT starts a new session per service; the socket hears it on the next payload rather
        // than at the next minute's health poll.
        val stt = manager()
        stt.transcription("""{"session_id":"first","segments":[]}""")
        stt.transcription("""{"session_id":"second","segments":[]}""")

        assertEquals("second", TrainingDataLogger.sessionId)
    }

    @Test
    fun `a payload without a session id leaves the current one alone`() {
        val stt = manager()
        stt.transcription("""{"session_id":"kept","segments":[]}""")

        stt.transcription("""{"segments":[]}""")
        stt.transcription("""{"session_id":null,"segments":[]}""")
        stt.transcription("""{"session_id":"  ","segments":[]}""")

        assertEquals("kept", TrainingDataLogger.sessionId, "an STT that has not shipped the field yet")
    }

    // ── The recording's clock ────────────────────────────────────────────────────

    @Test
    fun `a transcription update tells the on-screen history how far into the recording STT is`() {
        val before = System.currentTimeMillis()
        manager().transcription(
            """{"session_id":"clocked","segments":[{"id":1,"text":"a","start":10.0,"end":12.0},""" +
                """{"id":2,"text":"b","start":12.0,"end":15.5}]}""",
        )
        val at = SttClock.secondsAt(before)!!
        assertTrue(at in 14.5..15.5, "the newest segment ends at 15.5 s, so now is about then, was $at")
    }

    @Test
    fun `a new session forgets the old recording's clock`() {
        val stt = manager()
        stt.transcription("""{"session_id":"first","segments":[{"id":1,"text":"a","start":0.0,"end":900.0}]}""")
        stt.transcription("""{"session_id":"second","segments":[]}""")
        assertNull(SttClock.secondsAt(System.currentTimeMillis()), "the second recording starts again at 0")
    }

    @Test
    fun `disconnecting on purpose leaves the session and its clock`() {
        val stt = manager()
        stt.transcription("""{"session_id":"left","segments":[{"id":1,"text":"a","start":0.0,"end":30.0}]}""")
        stt.disconnect()
        assertNull(TrainingDataLogger.sessionId, "what goes on screen next is no longer that session's")
        assertNull(SttClock.secondsAt(System.currentTimeMillis()))
    }
}
