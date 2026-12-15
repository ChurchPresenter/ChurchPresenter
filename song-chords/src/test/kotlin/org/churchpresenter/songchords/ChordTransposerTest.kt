package org.churchpresenter.songchords

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordTransposerTest {

    // ── Telling a chord from a section name ─────────────────────────────────────

    @Test
    fun `plain triads, slashes, extensions and suspensions all read as chords`() {
        listOf("G", "Em", "C#m7", "Bbmaj7", "Asus4", "D/F#", "Gsus", "Ab", "F#dim").forEach {
            assertTrue(ChordTransposer.isChord(it), "$it should read as a chord")
        }
    }

    @Test
    fun `section names never read as chords`() {
        listOf("Verse 1", "Chorus", "Bridge", "Intro", "Tag", "Pre-Chorus", "", "Hello").forEach {
            assertFalse(ChordTransposer.isChord(it), "$it should not read as a chord")
        }
    }

    @Test
    fun `a whole line in brackets is a header`() {
        assertTrue(ChordTransposer.isSectionHeader("[Verse 1]"))
        assertTrue(ChordTransposer.isSectionHeader("{Chorus}"))
        assertTrue(ChordTransposer.isSectionHeader("  [Bridge]  "))
    }

    @Test
    fun `a line that is only a chord is not a header`() {
        // An instrumental writes its one chord on a line of its own.
        assertFalse(ChordTransposer.isSectionHeader("[Am]"))
    }

    @Test
    fun `a line of nothing but chords is not a header`() {
        // Opens with [ and closes with ], so the naive test called this a section named "Cm] [Bb...".
        assertFalse(ChordTransposer.isSectionHeader("[Cm] [Bb] [Ab] [G]"))
    }

    @Test
    fun `a line with words around a bracket is not a header`() {
        assertFalse(ChordTransposer.isSectionHeader("[G]Amazing grace"))
    }

    // ── The manual slide break ──────────────────────────────────────────────────

    @Test
    fun `a slide break is not a section header`() {
        // It used to be one, named "---", so half a chorus came out badged `---` (issue #404).
        assertFalse(ChordTransposer.isSectionHeader(ChordTransposer.SLIDE_BREAK))
        assertFalse(ChordTransposer.isSectionHeader("  [---]  "))
    }

    @Test
    fun `the break is recognised however many dashes and spaces it is typed with`() {
        for (line in listOf("[---]", "[-]", "[----------]", "{---}", "  [- - -]  ", "[ --- ]")) {
            assertTrue(ChordTransposer.isSlideBreak(line), "should be a slide break: \"$line\"")
            assertFalse(ChordTransposer.isSectionHeader(line), "and so not a header: \"$line\"")
        }
    }

    @Test
    fun `a section whose name merely contains dashes is still a section`() {
        for (line in listOf("[--- Chorus ---]", "[Pre-Chorus]", "[Verse 1]", "[]", "[ ]")) {
            assertFalse(ChordTransposer.isSlideBreak(line), "should not be a slide break: \"$line\"")
        }
        assertTrue(ChordTransposer.isSectionHeader("[--- Chorus ---]"))
    }

    @Test
    fun `a dash inside a lyric line is not a break`() {
        assertFalse(ChordTransposer.isSlideBreak("well — he said"))
        assertFalse(ChordTransposer.isSlideBreak("[G]one - two"))
    }

    // ── Background directives ───────────────────────────────────────────────────

    @Test
    fun `a background directive is read as a key and a value`() {
        assertEquals("background" to "gradient", ChordTransposer.backgroundDirectiveOf("[background: gradient]"))
        assertEquals(
            "lower-third-background-dim" to "25",
            ChordTransposer.backgroundDirectiveOf("  [Lower-Third-Background-Dim: 25]  "),
        )
    }

    @Test
    fun `a background directive is not a section header`() {
        for (line in listOf("[background: color]", "[background-color: #101010]", "[background: ]")) {
            assertTrue(ChordTransposer.isBackgroundDirective(line), "should be a directive: \"$line\"")
            assertFalse(ChordTransposer.isSectionHeader(line), "and so not a header: \"$line\"")
        }
    }

    @Test
    fun `a value keeps every colon after the first`() {
        // A Windows path is the reason: the key stops at the first colon and the rest is the value.
        assertEquals(
            "background-image" to "C:\\pics\\dusk.jpg",
            ChordTransposer.backgroundDirectiveOf("[background-image: C:\\pics\\dusk.jpg]"),
        )
    }

    /**
     * A camera's keys are the longest the vocabulary has, and the pattern accepts lowercase letters
     * and hyphens only — a key holding a digit would be read as a lyric line, silently, and the
     * device it names would be lost the next time the song was saved.
     */
    @Test
    fun `a camera's device keys are directives`() {
        assertEquals(
            "background-camera-device-path" to "avfoundation://0",
            ChordTransposer.backgroundDirectiveOf("[background-camera-device-path: avfoundation://0]"),
        )
        assertEquals(
            "lower-third-background-camera-decklink-index" to "1",
            ChordTransposer.backgroundDirectiveOf("[lower-third-background-camera-decklink-index: 1]"),
        )
    }

    @Test
    fun `a camera name holding brackets is still one directive`() {
        assertEquals(
            "background-camera-device-name" to "OBS Virtual Camera [UID: 7626645E-4425-469E-9D8B-97E0FA59AC75]",
            ChordTransposer.backgroundDirectiveOf(
                "[background-camera-device-name: OBS Virtual Camera [UID: 7626645E-4425-469E-9D8B-97E0FA59AC75]]",
            ),
        )
    }

    @Test
    fun `a chord line with brackets is not a background directive`() {
        for (line in listOf("[G] [C: x] [D]", "[Am]grace [F]", "[Verse 1: [x]]")) {
            assertNull(ChordTransposer.backgroundDirectiveOf(line), "should not be a directive: \"$line\"")
        }
    }

    @Test
    fun `a line that is not a background key is left as it was`() {
        for (line in listOf("[Verse 1]", "[Chorus: loud]", "[G]he said: hello", "background: color", "[]")) {
            assertNull(ChordTransposer.backgroundDirectiveOf(line), "should not be a directive: \"$line\"")
        }
        assertTrue(ChordTransposer.isSectionHeader("[Chorus: loud]"), "a named section keeps its colon")
    }

    @Test
    fun `stripping leaves a slide break alone`() {
        // It is not a chord, so it survives to the splitter that consumes it.
        assertEquals(ChordTransposer.SLIDE_BREAK, ChordTransposer.stripChords(ChordTransposer.SLIDE_BREAK))
    }

    // ── Moving chords ───────────────────────────────────────────────────────────

    @Test
    fun `transposing up moves the root`() {
        assertEquals("A", ChordTransposer.transposeChord("G", 2))
        assertEquals("Gm", ChordTransposer.transposeChord("Em", 3))
    }

    @Test
    fun `both halves of a slash chord move`() {
        assertEquals("A/C#", ChordTransposer.transposeChord("G/B", 2))
    }

    @Test
    fun `the quality and extension are carried through untouched`() {
        assertEquals("C#m7", ChordTransposer.transposeChord("Bbm7", 3))
        assertEquals("Dsus4", ChordTransposer.transposeChord("Csus4", 2))
    }

    @Test
    fun `transposing wraps around the octave`() {
        assertEquals("C", ChordTransposer.transposeChord("B", 1))
        assertEquals("B", ChordTransposer.transposeChord("C", -1))
    }

    @Test
    fun `no movement leaves the chord exactly as written`() {
        assertEquals("Bb", ChordTransposer.transposeChord("Bb", 0))
    }

    @Test
    fun `something that is not a chord is returned untouched`() {
        assertEquals("Verse 1", ChordTransposer.transposeChord("Verse 1", 5))
    }

    // ── Spelling ────────────────────────────────────────────────────────────────

    @Test
    fun `a flat key spells its chords with flats`() {
        // Same pitch either way; only one of them is how a musician reads it.
        assertEquals("Ab", ChordTransposer.transposeChord("G", 1, flats = true))
        assertEquals("G#", ChordTransposer.transposeChord("G", 1, flats = false))
    }

    @Test
    fun `the keys written with flats are the ones asked for`() {
        listOf("F", "Bb", "Eb", "Ab", "Db", "Gb").forEach {
            assertTrue(ChordTransposer.prefersFlats(it), "$it is a flat key")
        }
        listOf("C", "G", "D", "A", "E", "B").forEach {
            assertFalse(ChordTransposer.prefersFlats(it), "$it is not a flat key")
        }
    }

    @Test
    fun `an enharmonic spelling still resolves to its pitch`() {
        assertEquals(ChordTransposer.pitchOf("C#"), ChordTransposer.pitchOf("Db"))
        assertNull(ChordTransposer.pitchOf("H"))
    }

    // ── Stripping ───────────────────────────────────────────────────────────────

    @Test
    fun `stripping removes chords and leaves the words`() {
        assertEquals(
            "Amazing grace how sweet the sound",
            ChordTransposer.stripChords("[G]Amazing grace how [G/B]sweet the [C]sound"),
        )
    }

    @Test
    fun `stripping leaves a section header alone`() {
        assertEquals("[Verse 1]", ChordTransposer.stripChords("[Verse 1]"))
    }

    @Test
    fun `a line of nothing but chords strips to nothing worth showing`() {
        assertTrue(ChordTransposer.stripChords("[Cm] [Bb] [Ab] [G]").isBlank())
    }

    @Test
    fun `a line without chords is left exactly as it was`() {
        val line = "Amazing grace how sweet the sound"
        assertEquals(line, ChordTransposer.stripChords(line))
        assertFalse(ChordTransposer.hasChords(line))
    }

    // ── Splitting a line ────────────────────────────────────────────────────────

    @Test
    fun `each chord takes the text up to the next one`() {
        val segments = ChordTransposer.parseLine("[G]Amazing grace how [C]sweet")
        assertEquals(
            listOf(ChordSegment("G", "Amazing grace how "), ChordSegment("C", "sweet")),
            segments,
        )
    }

    @Test
    fun `words before the first chord become a chordless run`() {
        val segments = ChordTransposer.parseLine("That [G]saved a wretch")
        assertEquals(ChordSegment("", "That "), segments.first())
        assertEquals(ChordSegment("G", "saved a wretch"), segments[1])
    }

    @Test
    fun `a chord written past the last word carries no text`() {
        val segments = ChordTransposer.parseLine("moря[Ab][G]")
        assertEquals(listOf("", "Ab", "G"), segments.map { it.chord })
        assertEquals("", segments.last().text)
    }

    @Test
    fun `splitting with chords off gives back the plain line`() {
        val segments = ChordTransposer.parseLine("[G]Amazing [C]grace", showChords = false)
        assertEquals(listOf(ChordSegment("", "Amazing grace")), segments)
    }

    @Test
    fun `splitting transposes on the way through`() {
        assertEquals(
            listOf("A", "D"),
            ChordTransposer.parseLine("[G]Amazing [C]grace", steps = 2).map { it.chord },
        )
    }

    // ── Key and palette ─────────────────────────────────────────────────────────

    @Test
    fun `the key is the first chord named`() {
        assertEquals("G", ChordTransposer.detectKey("[G]Amazing [C]grace"))
    }

    @Test
    fun `a song naming no chords falls back rather than failing`() {
        assertEquals("C", ChordTransposer.detectKey("Amazing grace"))
    }

    @Test
    fun `the palette is the seven chords of the key`() {
        assertEquals(
            listOf("G", "Am", "Bm", "C", "D", "Em", "F#dim"),
            ChordTransposer.diatonicChords("G"),
        )
    }

    @Test
    fun `a flat key's palette is spelled with flats`() {
        assertEquals(listOf("F", "Gm", "Am", "Bb", "C", "Dm", "Edim"), ChordTransposer.diatonicChords("F"))
    }

    @Test
    fun `a palette is only offered for a real key`() {
        assertEquals(emptyList(), ChordTransposer.diatonicChords("Verse"))
    }

    // ── The picker's chord types ────────────────────────────────────────────────

    @Test
    fun `every chord type the picker offers reads as a chord on every root`() {
        for (root in listOf("C", "F#", "Bb")) {
            ChordTransposer.CHORD_QUALITIES.forEach { quality ->
                assertTrue(ChordTransposer.isChord(root + quality), "$root$quality should read as a chord")
            }
        }
    }

    @Test
    fun `a half-diminished chord reads as one and moves as one`() {
        assertTrue(ChordTransposer.isChord("Bm7b5"))
        assertTrue(ChordTransposer.isChord("C7#5"))
        assertEquals("C#m7b5", ChordTransposer.transposeChord("Cm7b5", 1))
    }

    @Test
    fun `widening the chord grammar still leaves every section name alone`() {
        val headings = listOf(
            "Verse 1", "Verse 2", "Chorus", "Bridge", "Intro", "Outro", "Tag", "Pre-Chorus",
            "Ending", "Coda", "Break", "Instrumental", "B5", "Bb5 riff",
        )
        headings.filter { it != "B5" }.forEach {
            assertFalse(ChordTransposer.isChord(it), "$it should not read as a chord")
        }
        // A bare power chord is a real chord, as it was before the b5/#5 modifier existed.
        assertTrue(ChordTransposer.isChord("B5"))
    }

    // ── Rewriting a whole song ──────────────────────────────────────────────────

    @Test
    fun `a whole text moves every chord and nothing else`() {
        val song = "[Verse 1]\n[G]Amazing [C]grace, how [D/F#]sweet\n{Chorus}\n[Em]the sound"
        assertEquals(
            "[Verse 1]\n[A]Amazing [D]grace, how [E/G#]sweet\n{Chorus}\n[F#m]the sound",
            ChordTransposer.transposeText(song, 2),
        )
    }

    @Test
    fun `a whole text is spelled as asked`() {
        assertEquals("[Bb]one [Eb]two", ChordTransposer.transposeText("[A]one [D]two", 1, flats = true))
    }

    @Test
    fun `moving a text by nothing gives it back unchanged`() {
        val song = "[Bridge]\n[G]one"
        assertEquals(song, ChordTransposer.transposeText(song, 0))
    }

    @Test
    fun `moving a text there and back restores it`() {
        val song = "[Verse 1]\n[G]one [Em7]two [Cadd9]three"
        assertEquals(song, ChordTransposer.transposeText(ChordTransposer.transposeText(song, 5), -5))
    }
}
