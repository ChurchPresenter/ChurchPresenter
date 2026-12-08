@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.lowerthird

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The four media-pool slot boxes: the still and clip slots a lower third is uploaded to, and the two
 * still slots the Backgrounds settings upload to.
 *
 * All four behave identically and all four are tested separately, because the thing that would break
 * them is a copy-paste slip between the four `copy(...)` calls that back them — a test that drove one
 * box and trusted the rest would never see it. Each one therefore asserts that it writes **its own**
 * setting and that the other three are untouched.
 *
 * Two behaviours are shared and asserted per box:
 *
 *  * **1-based on screen, 0-based in the file**, matching ATEM Software Control. Typing 5 stores 4.
 *  * **A slot stays within range.** A number outside it is clamped when the box is committed, and the
 *    box shows the slot it settled on.
 *
 * The range shown in a caption is only known once a Test Connection has reported how many slots the
 * switcher actually has; until then a slot is held to 1–99. Both states are driven here.
 */
class AtemSettingsTabSlotsTest {

    // ── Still slot ──────────────────────────────────────────────────────────────────────────────

    @Test
    fun `the still slot box stores one less than it shows`() = atemTab { get ->
        assertEquals(0, get().atemSettings.defaultStillSlot, "the first slot is the default")

        type(atemFieldUnder(AtemLabel.STILL_SLOT), "5")

        assertEquals(4, get().atemSettings.defaultStillSlot, "slot 5 on screen is slot 4 on the wire")
        assertEquals(0, get().atemSettings.defaultClipSlot, "the clip slot must be untouched")
        assertEquals(1, get().atemSettings.backgroundSlot1, "background slot 1 must be untouched")
        assertEquals(2, get().atemSettings.backgroundSlot2, "background slot 2 must be untouched")
        atemFieldUnder(AtemLabel.STILL_SLOT).assertShows("5", "the still slot box")
    }

    @Test
    fun `a still slot below the first one is clamped when committed`() = atemTab(
        initial = atemSettings { copy(defaultStillSlot = 4) },
    ) { get ->
        type(atemFieldUnder(AtemLabel.STILL_SLOT), "0")
        commit(atemFieldUnder(AtemLabel.STILL_SLOT))

        assertEquals(0, get().atemSettings.defaultStillSlot, "0 must clamp to the first slot, not go negative")
        atemFieldUnder(AtemLabel.STILL_SLOT).assertShows("1", "the box must show the slot it settled on")
    }

    // ── Clip slot ───────────────────────────────────────────────────────────────────────────────

    @Test
    fun `the clip slot box stores one less than it shows`() = atemTab { get ->
        assertEquals(0, get().atemSettings.defaultClipSlot, "the first slot is the default")

        type(atemFieldUnder(AtemLabel.CLIP_SLOT), "2")

        assertEquals(1, get().atemSettings.defaultClipSlot, "slot 2 on screen is slot 1 on the wire")
        assertEquals(0, get().atemSettings.defaultStillSlot, "the still slot must be untouched")
        atemFieldUnder(AtemLabel.CLIP_SLOT).assertShows("2", "the clip slot box")
    }

    @Test
    fun `a clip slot below the first one is clamped when committed`() = atemTab(
        initial = atemSettings { copy(defaultClipSlot = 3) },
    ) { get ->
        type(atemFieldUnder(AtemLabel.CLIP_SLOT), "0")
        commit(atemFieldUnder(AtemLabel.CLIP_SLOT))

        assertEquals(0, get().atemSettings.defaultClipSlot, "0 must clamp to the first slot")
        atemFieldUnder(AtemLabel.CLIP_SLOT).assertShows("1", "the box must show the slot it settled on")
    }

    // ── Background slots ────────────────────────────────────────────────────────────────────────

    /**
     * The background slots live in their own card precisely so a background upload can never land on
     * the lower-third still; that separation is only real if the box writes its own field, so the
     * lower-third slot is asserted unchanged.
     */
    @Test
    fun `the first background slot box stores one less than it shows`() = atemTab { get ->
        assertEquals(1, get().atemSettings.backgroundSlot1, "the second slot is the shipped default")

        type(atemFieldUnder(AtemLabel.BACKGROUND_SLOT_1), "7")

        assertEquals(6, get().atemSettings.backgroundSlot1, "slot 7 on screen is slot 6 on the wire")
        assertEquals(2, get().atemSettings.backgroundSlot2, "the second background slot must be untouched")
        assertEquals(0, get().atemSettings.defaultStillSlot, "the lower-third still slot must be untouched")
        atemFieldUnder(AtemLabel.BACKGROUND_SLOT_1).assertShows("7", "the first background slot box")
    }

    @Test
    fun `the second background slot box stores one less than it shows`() = atemTab { get ->
        assertEquals(2, get().atemSettings.backgroundSlot2, "the third slot is the shipped default")

        type(atemFieldUnder(AtemLabel.BACKGROUND_SLOT_2), "9")

        assertEquals(8, get().atemSettings.backgroundSlot2, "slot 9 on screen is slot 8 on the wire")
        assertEquals(1, get().atemSettings.backgroundSlot1, "the first background slot must be untouched")
        assertEquals(0, get().atemSettings.defaultStillSlot, "the lower-third still slot must be untouched")
        atemFieldUnder(AtemLabel.BACKGROUND_SLOT_2).assertShows("9", "the second background slot box")
    }

    @Test
    fun `a background slot below the first one is clamped when committed`() = atemTab { get ->
        type(atemFieldUnder(AtemLabel.BACKGROUND_SLOT_1), "0")
        commit(atemFieldUnder(AtemLabel.BACKGROUND_SLOT_1))

        assertEquals(0, get().atemSettings.backgroundSlot1, "0 must clamp to the first slot")
        atemFieldUnder(AtemLabel.BACKGROUND_SLOT_1).assertShows("1", "the box must show the slot it settled on")
    }

    // ── What a Test Connection teaches the slot boxes ───────────────────────────────────────────

    @Test
    fun `a slot caption is bare until the switcher reports how many slots it has`() = atemTab { _ ->
        assertEquals(AtemLabel.STILL_SLOT, captionOf(AtemLabel.STILL_SLOT), "no range is known yet")
        assertEquals(AtemLabel.CLIP_SLOT, captionOf(AtemLabel.CLIP_SLOT), "no range is known yet")
        assertEquals(AtemLabel.BACKGROUND_SLOT_1, captionOf(AtemLabel.BACKGROUND_SLOT_1), "no range is known yet")
        assertEquals(AtemLabel.BACKGROUND_SLOT_2, captionOf(AtemLabel.BACKGROUND_SLOT_2), "no range is known yet")
    }

    @Test
    fun `a detected slot count is printed in the caption`() = atemTab(
        initial = atemSettings { copy(detectedStillSlots = 20, detectedClipSlots = 2) },
    ) { _ ->
        assertEquals("${AtemLabel.STILL_SLOT} (1–20)", captionOf(AtemLabel.STILL_SLOT), "the still store size")
        assertEquals("${AtemLabel.CLIP_SLOT} (1–2)", captionOf(AtemLabel.CLIP_SLOT), "the clip bank count")
        assertEquals(
            "${AtemLabel.BACKGROUND_SLOT_1} (1–20)",
            captionOf(AtemLabel.BACKGROUND_SLOT_1),
            "background uploads go to the still store, so they share its range",
        )
        assertEquals("${AtemLabel.BACKGROUND_SLOT_2} (1–20)", captionOf(AtemLabel.BACKGROUND_SLOT_2))
    }

    /** Uploading to a slot the switcher does not have would fail later with nothing on screen to warn. */
    @Test
    fun `a slot the switcher does not have is clamped to its last one`() = atemTab(
        initial = atemSettings { copy(defaultStillSlot = 4, detectedStillSlots = 20) },
    ) { get ->
        type(atemFieldUnder(AtemLabel.STILL_SLOT), "99")
        assertEquals(4, get().atemSettings.defaultStillSlot, "an out-of-range slot must not be stored while typed")

        commit(atemFieldUnder(AtemLabel.STILL_SLOT))

        assertEquals(19, get().atemSettings.defaultStillSlot, "slot 99 on a 20-slot switcher must clamp to 20")
        atemFieldUnder(AtemLabel.STILL_SLOT).assertShows("20", "the box must show the slot it settled on")
    }

    @Test
    fun `a slot is held to 99 before a Test Connection has run`() = atemTab { get ->
        type(atemFieldUnder(AtemLabel.STILL_SLOT), "150")
        commit(atemFieldUnder(AtemLabel.STILL_SLOT))

        assertEquals(98, get().atemSettings.defaultStillSlot, "an unknown switcher is held to 99 slots")
        atemFieldUnder(AtemLabel.STILL_SLOT).assertShows("99", "the box must show the slot it settled on")
    }

    @Test
    fun `a background slot outside the still store is clamped to its last one`() = atemTab(
        initial = atemSettings { copy(backgroundSlot1 = 1, detectedStillSlots = 20) },
    ) { get ->
        type(atemFieldUnder(AtemLabel.BACKGROUND_SLOT_1), "40")
        commit(atemFieldUnder(AtemLabel.BACKGROUND_SLOT_1))

        assertEquals(19, get().atemSettings.backgroundSlot1, "background uploads share the still store's range")
        assertEquals(2, get().atemSettings.backgroundSlot2, "and its neighbour must be untouched")
        atemFieldUnder(AtemLabel.BACKGROUND_SLOT_1).assertShows("20", "the box must show the slot it settled on")
    }

    @Test
    fun `a clip slot outside the clip banks is clamped to the last bank`() = atemTab(
        initial = atemSettings { copy(defaultClipSlot = 0, detectedClipSlots = 2) },
    ) { get ->
        type(atemFieldUnder(AtemLabel.CLIP_SLOT), "5")
        commit(atemFieldUnder(AtemLabel.CLIP_SLOT))

        assertEquals(1, get().atemSettings.defaultClipSlot, "a two-bank switcher has no clip slot 5")
        atemFieldUnder(AtemLabel.CLIP_SLOT).assertShows("2", "the box must show the slot it settled on")
    }
}
