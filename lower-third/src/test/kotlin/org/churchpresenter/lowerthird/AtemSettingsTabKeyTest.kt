@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.lowerthird

import androidx.compose.ui.test.performClick
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The key-sequencing row: which keyer Go Live and the Companion trigger drive, and the margins either
 * side of the animation.
 *
 * The row shows **one of two shapes**, decided by the downstream-key switch: upstream means an M/E
 * box and a keyer box, downstream means a single DSK box. Both shapes are driven here, including the
 * swap itself, because a box that is not composed cannot be typed into — a test that only ever saw
 * the default shape would never touch the DSK box at all.
 *
 * The keyer range is the one caption on the tab that depends on **another box**: how many upstream
 * keyers exist is a property of the selected M/E, so changing the M/E re-ranges the keyer beside it.
 */
class AtemSettingsTabKeyTest {

    // ── M/E ─────────────────────────────────────────────────────────────────────────────────────

    @Test
    fun `the M-E box stores one less than it shows`() = atemTab { get ->
        assertEquals(0, get().atemSettings.keyMixEffect, "the first M/E is the default")

        type(atemFieldUnder(AtemLabel.ME), "2")

        assertEquals(1, get().atemSettings.keyMixEffect, "M/E 2 on screen is bus 1 on the wire")
        assertEquals(0, get().atemSettings.keyIndex, "the keyer must be untouched")
        atemFieldUnder(AtemLabel.ME).assertShows("2", "the M/E box")
    }

    @Test
    fun `an M-E below the first one is clamped when committed`() = atemTab(
        initial = atemSettings { copy(keyMixEffect = 2) },
    ) { get ->
        type(atemFieldUnder(AtemLabel.ME), "0")
        commit(atemFieldUnder(AtemLabel.ME))

        assertEquals(0, get().atemSettings.keyMixEffect, "0 must clamp to the first M/E")
        atemFieldUnder(AtemLabel.ME).assertShows("1", "the box must show the bus it settled on")
    }

    @Test
    fun `an M-E the switcher does not have is clamped to its last one`() = atemTab(
        initial = atemSettings { copy(detectedMixEffects = 2) },
    ) { get ->
        type(atemFieldUnder(AtemLabel.ME), "4")
        commit(atemFieldUnder(AtemLabel.ME))

        assertEquals(1, get().atemSettings.keyMixEffect, "a two-M/E switcher has no M/E 4")
        atemFieldUnder(AtemLabel.ME).assertShows("2", "the box must show the bus it settled on")
    }

    // ── Upstream keyer ──────────────────────────────────────────────────────────────────────────

    @Test
    fun `the keyer box stores one less than it shows`() = atemTab { get ->
        assertEquals(0, get().atemSettings.keyIndex, "the first keyer is the default")

        type(atemFieldUnder(AtemLabel.KEY), "3")

        assertEquals(2, get().atemSettings.keyIndex, "key 3 on screen is keyer 2 on the wire")
        assertEquals(0, get().atemSettings.keyMixEffect, "the M/E must be untouched")
        atemFieldUnder(AtemLabel.KEY).assertShows("3", "the keyer box")
    }

    @Test
    fun `a keyer below the first one is clamped when committed`() = atemTab(
        initial = atemSettings { copy(keyIndex = 3) },
    ) { get ->
        type(atemFieldUnder(AtemLabel.KEY), "0")
        commit(atemFieldUnder(AtemLabel.KEY))

        assertEquals(0, get().atemSettings.keyIndex, "0 must clamp to the first keyer")
        atemFieldUnder(AtemLabel.KEY).assertShows("1", "the box must show the keyer it settled on")
    }

    /**
     * How many upstream keyers exist is per-M/E, so the keyer caption has to follow the M/E box. On
     * a switcher whose second M/E carries fewer keyers, switching bus narrows the range beside it.
     */
    @Test
    fun `the keyer range follows the selected M-E`() = atemTab(
        initial = atemSettings { copy(detectedMixEffects = 2, detectedKeyersPerMe = listOf(4, 1)) },
    ) { _ ->
        assertEquals("${AtemLabel.KEY} (1–4)", captionOf(AtemLabel.KEY), "M/E 1 carries four keyers")

        type(atemFieldUnder(AtemLabel.ME), "2")

        assertEquals("${AtemLabel.KEY} (1–1)", captionOf(AtemLabel.KEY), "M/E 2 carries one")
    }

    @Test
    fun `a keyer the selected M-E does not have is clamped to its last one`() = atemTab(
        initial = atemSettings {
            copy(keyMixEffect = 1, detectedMixEffects = 2, detectedKeyersPerMe = listOf(4, 1))
        },
    ) { get ->
        type(atemFieldUnder(AtemLabel.KEY), "3")
        commit(atemFieldUnder(AtemLabel.KEY))

        assertEquals(0, get().atemSettings.keyIndex, "M/E 2 carries a single keyer")
        atemFieldUnder(AtemLabel.KEY).assertShows("1", "the box must show the keyer it settled on")
    }

    @Test
    fun `the keyer caption is bare while the switcher is unknown`() = atemTab { _ ->
        assertEquals(AtemLabel.ME, captionOf(AtemLabel.ME), "no M/E count is known yet")
        assertEquals(AtemLabel.KEY, captionOf(AtemLabel.KEY), "no keyer count is known yet")
    }

    // ── Downstream keyer ────────────────────────────────────────────────────────────────────────

    /**
     * The row holds one shape or the other, never both — an upstream key and a downstream key are
     * different hardware, and offering both boxes would let a service be configured for a keyer it
     * is not driving.
     */
    @Test
    fun `the downstream switch swaps the M-E and keyer boxes for a DSK box`() = atemTab { _ ->
        assertTrue(hasFieldUnder(AtemLabel.ME), "upstream is the default shape")
        assertTrue(hasFieldUnder(AtemLabel.KEY), "upstream is the default shape")
        assertFalse(hasFieldUnder(AtemLabel.DSK), "and there is no DSK box while it is")

        atemSwitchFor(AtemLabel.DSK_SWITCH).performClick()
        waitForIdle()

        assertTrue(hasFieldUnder(AtemLabel.DSK), "switching to downstream must offer the DSK box")
        assertFalse(hasFieldUnder(AtemLabel.ME), "and take the M/E box away")
        assertFalse(hasFieldUnder(AtemLabel.KEY), "and the keyer box with it")
    }

    @Test
    fun `the DSK box stores one less than it shows`() = atemTab(
        initial = atemSettings { copy(useDownstreamKey = true) },
    ) { get ->
        assertEquals(0, get().atemSettings.dskIndex, "the first DSK is the default")

        type(atemFieldUnder(AtemLabel.DSK), "2")

        assertEquals(1, get().atemSettings.dskIndex, "DSK 2 on screen is keyer 1 on the wire")
        assertEquals(0, get().atemSettings.keyIndex, "the upstream keyer must be left as it was")
        atemFieldUnder(AtemLabel.DSK).assertShows("2", "the DSK box")
    }

    @Test
    fun `a DSK below the first one is clamped when committed`() = atemTab(
        initial = atemSettings { copy(useDownstreamKey = true, dskIndex = 2) },
    ) { get ->
        type(atemFieldUnder(AtemLabel.DSK), "0")
        commit(atemFieldUnder(AtemLabel.DSK))

        assertEquals(0, get().atemSettings.dskIndex, "0 must clamp to the first DSK")
        atemFieldUnder(AtemLabel.DSK).assertShows("1", "the box must show the keyer it settled on")
    }

    @Test
    fun `a detected downstream keyer count is printed in the DSK caption`() = atemTab(
        initial = atemSettings { copy(useDownstreamKey = true, detectedDownstreamKeyers = 2) },
    ) { _ ->
        assertEquals("${AtemLabel.DSK} (1–2)", captionOf(AtemLabel.DSK), "the detected DSK count")
    }

    @Test
    fun `the DSK caption is bare while the switcher is unknown`() = atemTab(
        initial = atemSettings { copy(useDownstreamKey = true) },
    ) { _ ->
        assertEquals(AtemLabel.DSK, captionOf(AtemLabel.DSK), "no DSK count is known yet")
    }

    @Test
    fun `a DSK the switcher does not have is clamped to its last one`() = atemTab(
        initial = atemSettings { copy(useDownstreamKey = true, detectedDownstreamKeyers = 2) },
    ) { get ->
        type(atemFieldUnder(AtemLabel.DSK), "3")
        commit(atemFieldUnder(AtemLabel.DSK))

        assertEquals(1, get().atemSettings.dskIndex, "a two-DSK switcher has no DSK 3")
        atemFieldUnder(AtemLabel.DSK).assertShows("2", "the box must show the keyer it settled on")
    }

    // ── Roll margins ────────────────────────────────────────────────────────────────────────────

    @Test
    fun `the pre-roll box stores what is typed`() = atemTab { get ->
        assertEquals(300, get().atemSettings.keyPreRollMs, "300ms is the default")

        type(atemFieldUnder(AtemLabel.PRE_ROLL), "150")

        assertEquals(150, get().atemSettings.keyPreRollMs, "the typed delay must be stored")
        assertEquals(300, get().atemSettings.keyPostRollMs, "the post-roll must be untouched")
        atemFieldUnder(AtemLabel.PRE_ROLL).assertShows("150", "the pre-roll box")
    }

    @Test
    fun `a pre-roll beyond ten seconds is clamped when committed`() = atemTab { get ->
        type(atemFieldUnder(AtemLabel.PRE_ROLL), "20000")
        assertEquals(300, get().atemSettings.keyPreRollMs, "an out-of-range delay must not be stored while typed")

        commit(atemFieldUnder(AtemLabel.PRE_ROLL))

        assertEquals(10000, get().atemSettings.keyPreRollMs, "committing must clamp to the longest delay")
        atemFieldUnder(AtemLabel.PRE_ROLL).assertShows("10000", "the box must show the delay it settled on")
    }

    @Test
    fun `the post-roll box stores what is typed`() = atemTab { get ->
        assertEquals(300, get().atemSettings.keyPostRollMs, "300ms is the default")

        type(atemFieldUnder(AtemLabel.POST_ROLL), "450")

        assertEquals(450, get().atemSettings.keyPostRollMs, "the typed delay must be stored")
        assertEquals(300, get().atemSettings.keyPreRollMs, "the pre-roll must be untouched")
        atemFieldUnder(AtemLabel.POST_ROLL).assertShows("450", "the post-roll box")
    }

    /** A negative margin would order the key off air before the animation had finished. */
    @Test
    fun `a post-roll box takes no minus sign`() = atemTab { get ->
        type(atemFieldUnder(AtemLabel.POST_ROLL), "-1")

        assertEquals(1, get().atemSettings.keyPostRollMs, "the minus sign must be dropped")
        atemFieldUnder(AtemLabel.POST_ROLL).assertShows("1", "the box must show the delay it kept")
    }

    /** The roll margins apply to whichever keyer is driven, so they survive the shape swap. */
    @Test
    fun `the roll boxes stay on both sides of the downstream switch`() = atemTab(
        initial = atemSettings { copy(keyPreRollMs = 120, keyPostRollMs = 480) },
    ) { _ ->
        atemFieldUnder(AtemLabel.PRE_ROLL).assertShows("120", "the pre-roll box, upstream")
        atemFieldUnder(AtemLabel.POST_ROLL).assertShows("480", "the post-roll box, upstream")

        atemSwitchFor(AtemLabel.DSK_SWITCH).performClick()
        waitForIdle()

        atemFieldUnder(AtemLabel.PRE_ROLL).assertShows("120", "the pre-roll box, downstream")
        atemFieldUnder(AtemLabel.POST_ROLL).assertShows("480", "the post-roll box, downstream")
    }
}
