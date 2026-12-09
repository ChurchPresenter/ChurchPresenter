package org.churchpresenter.settings

import org.churchpresenter.settings.utils.Constants
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The translation stack's cycle and order edits -- what the macro, Companion and remote actions
 * run -- against the stack `[kjv, rst, niv]`, which a profile draws at 70, 40 and 20: where a size
 * ends up says which look a Bible was given. Each edit ends in the same step as the Bible tab's own
 * move, so a place keeps its look where the profile's looks follow the place, and a Bible keeps its
 * own where they follow the Bible.
 */
class TranslationStackOrderTest {

    private fun profile(
        id: String = "main",
        byPlace: Boolean = true,
        boxes: Map<String, TextBox> = emptyMap(),
        overrides: Set<String> = emptySet(),
        parentId: String? = null,
        shown: List<Int> = emptyList(),
    ) = OutputProfile(
        id = id,
        parentId = parentId,
        bibleTranslations = shown,
        bibleSettings = BibleSettings(
            looksFollowPosition = byPlace,
            translations = listOf(
                BibleTranslationSettings(fileName = KJV, textFontSize = 70),
                BibleTranslationSettings(fileName = RST, textFontSize = 40),
                BibleTranslationSettings(fileName = NIV, textFontSize = 20),
            ),
            textBoxes = boxes,
        ),
        overrides = overrides,
    )

    private fun app(vararg profiles: OutputProfile) = AppSettings(
        bibleSettings = BibleSettings().withTranslations(
            listOf(KJV, RST, NIV).map { BibleTranslationSettings(fileName = it) },
        ),
        projectionSettings = ProjectionSettings(outputProfiles = profiles.toList()),
    )

    private fun AppSettings.names() = bibleSettings.translationList().map { it.fileName }

    private fun AppSettings.stored(id: String = "main") = projectionSettings.outputProfiles.first { it.id == id }

    /** Each translation's file and size as an output on profile [id] draws it. */
    private fun AppSettings.drawn(id: String = "main") =
        bibleSettingsFor(stored(id)).translationList().map { it.fileName to it.textFontSize }

    // ── Cycle ───────────────────────────────────────────────────────────────────────────────────

    @Test
    fun `the stack turns a place either way and one Bible stays as it is`() {
        val three = app(profile())
        assertEquals(listOf(RST, NIV, KJV), three.cycleBibleTranslations(forward = true).names())
        assertEquals(listOf(NIV, KJV, RST), three.cycleBibleTranslations(forward = false).names())

        val one = AppSettings(bibleSettings = BibleSettings().withTranslations(listOf(BibleTranslationSettings(KJV))))
        assertEquals(one, one.cycleBibleTranslations(forward = true))
        assertEquals(one, one.cycleBibleTranslations(forward = false))
    }

    @Test
    fun `a cycle leaves each place looking as it did`() {
        val three = app(profile())

        assertEquals(listOf(RST to 70, NIV to 40, KJV to 20), three.cycleBibleTranslations(true).drawn())
        assertEquals(listOf(NIV to 70, KJV to 40, RST to 20), three.cycleBibleTranslations(false).drawn())
    }

    @Test
    fun `by Bible a cycle carries each look with its Bible`() {
        val three = app(profile(byPlace = false))

        assertEquals(listOf(RST to 40, NIV to 20, KJV to 70), three.cycleBibleTranslations(true).drawn())
        assertEquals(listOf(NIV to 20, KJV to 70, RST to 40), three.cycleBibleTranslations(false).drawn())
    }

    @Test
    fun `a swap is the first two exchanging places, looks and all`() {
        val three = app(profile())

        assertEquals(listOf(RST, KJV, NIV), three.swapBibleTranslations().names())
        assertEquals(listOf(RST to 70, KJV to 40, NIV to 20), three.swapBibleTranslations().drawn())
    }

    @Test
    fun `a cycle moves a place's boxes and a follower's own values with its look`() {
        val box = TextBox(enabled = true, xPercent = 10f)
        val after = app(
            profile(boxes = mapOf(textBoxKey(BIBLE_REFERENCE_BOX, lowerThird = true, language = KJV) to box)),
            profile(id = "follower", overrides = setOf("bibleSettings.translations[kjv.spb].textFontSize")),
        ).cycleBibleTranslations(forward = true)

        assertEquals(
            mapOf(textBoxKey(BIBLE_REFERENCE_BOX, lowerThird = true, language = RST) to box),
            after.stored().bibleSettings.textBoxes,
        )
        assertEquals(setOf("bibleSettings.translations[rst.spb].textFontSize"), after.stored("follower").overrides)
    }

    @Test
    fun `a follower inherits its master's cycled look`() {
        val master = profile(id = "master")
        val follower = profile(id = "follower", byPlace = false, parentId = "master")
            .copy(overrides = setOf("bibleSettings.looksFollowPosition"))
        val after = app(master, follower).cycleBibleTranslations(forward = true)

        assertEquals(listOf(RST to 70, NIV to 40, KJV to 20), after.drawn("follower"))
    }

    @Test
    fun `a cycle leaves every selection on its place`() {
        val after = app(profile(shown = listOf(1))).cycleBibleTranslations(forward = true)

        assertEquals(listOf(1), after.stored().bibleTranslations)
    }

    // ── Order ───────────────────────────────────────────────────────────────────────────────────

    @Test
    fun `an order keeps each translation's look, and one new to the stack starts from the defaults`() {
        val styled = BibleTranslationSettings(fileName = KJV, textFontSize = 90)
        val settings = AppSettings(
            bibleSettings = BibleSettings(translations = listOf(styled, BibleTranslationSettings(RST))),
        )

        val ordered = settings.orderBibleTranslations(listOf(UKR, KJV))

        assertEquals(listOf(UKR, KJV), ordered.names())
        assertEquals(90, ordered.bibleSettings.translationList()[1].textFontSize)
        assertEquals(BibleTranslationSettings(fileName = UKR), ordered.bibleSettings.translationList()[0])
        assertEquals(settings, settings.orderBibleTranslations(emptyList()))
    }

    @Test
    fun `an order that is the stack already changes nothing`() {
        val three = app(profile())

        assertEquals(three, three.orderBibleTranslations(listOf(KJV, RST, NIV)))
    }

    @Test
    fun `an order leaves each place looking as it did`() {
        val after = app(profile()).orderBibleTranslations(listOf(NIV, KJV, RST))

        assertEquals(listOf(NIV to 70, KJV to 40, RST to 20), after.drawn())
    }

    @Test
    fun `by Bible an order carries each look with its Bible`() {
        val after = app(profile(byPlace = false)).orderBibleTranslations(listOf(NIV, KJV, RST))

        assertEquals(listOf(NIV to 20, KJV to 70, RST to 40), after.drawn())
    }

    @Test
    fun `a Bible new to the stack takes its place's look, or the defaults by Bible`() {
        val byPlace = app(profile()).orderBibleTranslations(listOf(UKR, KJV))
        assertEquals(listOf(UKR to 70, KJV to 40), byPlace.drawn())

        val byBible = app(profile(byPlace = false)).orderBibleTranslations(listOf(UKR, KJV))
        assertEquals(
            listOf(UKR to BibleTranslationSettings().textFontSize, KJV to 70),
            byBible.drawn(),
            "ukr has no look of its own to bring",
        )
    }

    @Test
    fun `an order drops the places that are gone from every profile`() {
        val after = app(profile(shown = listOf(0, 2)), profile(id = "second", shown = listOf(1)))
            .orderBibleTranslations(listOf(NIV, KJV))

        assertEquals(listOf(0), after.stored().bibleTranslations)
        assertEquals(listOf(1), after.stored("second").bibleTranslations)
    }

    @Test
    fun `a profile left with no place switches its scripture off`() {
        val after = app(profile(shown = listOf(2))).orderBibleTranslations(listOf(NIV, KJV))

        assertEquals(emptyList(), after.stored().bibleTranslations)
        assertEquals(Constants.SONG_LANG_OFF, after.stored().bibleMode)
    }

    @Test
    fun `an order moves the boxes of the places it reorders`() {
        val box = TextBox(enabled = true, xPercent = 10f)
        val after = app(
            profile(boxes = mapOf(textBoxKey(BIBLE_REFERENCE_BOX, lowerThird = false, language = KJV) to box)),
        ).orderBibleTranslations(listOf(NIV, KJV, RST))

        assertEquals(
            mapOf(textBoxKey(BIBLE_REFERENCE_BOX, lowerThird = false, language = NIV) to box),
            after.stored().bibleSettings.textBoxes,
        )
    }

    private companion object {
        const val KJV = "kjv.spb"
        const val RST = "rst.spb"
        const val NIV = "niv.spb"
        const val UKR = "ukr.spb"
    }
}
