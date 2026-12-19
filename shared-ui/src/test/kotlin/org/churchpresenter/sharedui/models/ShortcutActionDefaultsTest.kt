package org.churchpresenter.sharedui.models

import androidx.compose.ui.input.key.Key
import org.churchpresenter.core.models.shortcuts.KeyChord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Guards the shipped bindings.
 *
 * Before the registry existed each binding was a `Key.X` literal at its handler, so a default that
 * collided with another was invisible until someone pressed the key. These assertions make a bad
 * default fail the build instead.
 */
class ShortcutActionDefaultsTest {

    @Test
    fun `no two defaults collide within overlapping scopes`() {
        val clashes = ShortcutAction.entries.flatMap { action ->
            action.defaults.mapNotNull { chord ->
                ShortcutAction.entries.firstOrNull { other ->
                    other != action &&
                        other.ordinal > action.ordinal && // report each pair once
                        other.scope.overlaps(action.scope) &&
                        chord in other.defaults
                }?.let { "$action and $it both default to $chord" }
            }
        }

        assertEquals(emptyList(), clashes)
    }

    @Test
    fun `only Save As, Take, the screen holds, the tenth background and the macro and group slots ship unbound`() {
        // Deliberately unbound actions. Save As has no accelerator in the app today and exists
        // here so it can be given one; Take and the two screen holds are left for each operator to bind, on
        // the controller or key they use. The tenth quick-background slot has no key left to take:
        // one to nine are spent on the first nine slots and Ctrl+0 on the reset, so it ships
        // unbound rather than claiming a two-handed chord nobody asked for. The clear-group slots are an
        // operator's own; the macro slots ship on Ctrl+Alt and a digit, as the Macro Builder lays them out.
        val unbound = ShortcutAction.entries.filter { it.defaults.isEmpty() }

        assertEquals(
            listOf(
                ShortcutAction.SAVE_SCHEDULE_AS,
                ShortcutAction.TAKE,
                ShortcutAction.HOLD_ALL_SCREENS,
                ShortcutAction.SCHEDULE_STEP_NEXT,
                ShortcutAction.SCHEDULE_STEP_PREVIOUS,
                ShortcutAction.RELEASE_ALL_SCREENS,
                ShortcutAction.QUICK_BACKGROUND_10,
            ) + CLEAR_GROUP_ACTIONS,
            unbound,
        )
    }

    @Test
    fun `the Help menu's three windows open on Ctrl+Shift shortcuts of their own`() {
        assertEquals(listOf(KeyChord.of(Key.L, ctrl = true, shift = true)), ShortcutAction.OPEN_SONG_LIBRARY.defaults)
        assertEquals(listOf(KeyChord.of(Key.K, ctrl = true, shift = true)), ShortcutAction.OPEN_CONVERTER.defaults)
        assertEquals(
            listOf(KeyChord.of(Key.D, ctrl = true, shift = true)),
            ShortcutAction.OPEN_CALENDAR_MANAGER.defaults,
        )
        val windows = listOf(
            ShortcutAction.OPEN_SONG_LIBRARY,
            ShortcutAction.OPEN_CONVERTER,
            ShortcutAction.OPEN_CALENDAR_MANAGER,
        )
        assertTrue(
            windows.all { it.scope == ShortcutScope.MENU },
            "menu accelerators, dispatched by the menu bar",
        )
    }

    @Test
    fun `exactly the tab-switching actions carry a target tab`() {
        val withTab = ShortcutAction.entries.filter { it.targetTab != null }

        assertEquals(
            listOf(
                Tabs.BIBLE,
                Tabs.SONGS,
                Tabs.PICTURES,
                Tabs.PRESENTATION,
                Tabs.MEDIA,
                Tabs.LOWER_THIRD,
                Tabs.ANNOUNCEMENTS,
            ),
            withTab.map { it.targetTab },
        )
        assertTrue(withTab.all { it.scope == ShortcutScope.GLOBAL })
    }

    @Test
    fun `the shipped bindings are the ones the app had before they became configurable`() {
        // Spot-check across every scope, so a careless edit to the table is caught rather than
        // silently changing what the app responds to.
        assertEquals(listOf(KeyChord.of(Key.Z, ctrl = true)), ShortcutAction.UNDO.defaults)
        assertEquals(listOf(KeyChord.of(Key.Z, ctrl = true, shift = true)), ShortcutAction.REDO.defaults)
        assertEquals(listOf(KeyChord.of(Key.Escape)), ShortcutAction.CLEAR_OUTPUT.defaults)
        assertEquals(listOf(KeyChord.of(Key.S, ctrl = true)), ShortcutAction.SAVE_SCHEDULE.defaults)
        assertEquals(listOf(KeyChord.of(Key.F6)), ShortcutAction.SWITCH_TO_BIBLE.defaults)
        assertEquals(listOf(KeyChord.of(Key.DirectionUp)), ShortcutAction.BIBLE_PREVIOUS_VERSE.defaults)
        assertEquals(listOf(KeyChord.of(Key.Spacebar)), ShortcutAction.MEDIA_PLAY_PAUSE.defaults)
        assertEquals(listOf(KeyChord.of(Key.M)), ShortcutAction.MEDIA_MUTE.defaults)
        assertEquals(
            listOf(KeyChord.of(Key.DirectionRight), KeyChord.of(Key.DirectionDown)),
            ShortcutAction.PRESENTATION_NEXT.defaults,
        )
        assertEquals(
            listOf(KeyChord.of(Key.B), KeyChord.of(Key.Period)),
            ShortcutAction.PRESENTATION_BLANK.defaults,
        )
        assertEquals(
            listOf(KeyChord.of(Key.Delete), KeyChord.of(Key.Backspace)),
            ShortcutAction.CANVAS_DELETE_SOURCE.defaults,
        )
    }

    @Test
    fun `scope overlap is symmetric and global overlaps everything`() {
        ShortcutScope.entries.forEach { a ->
            ShortcutScope.entries.forEach { b ->
                assertEquals(a.overlaps(b), b.overlaps(a), "overlap of $a and $b must be symmetric")
            }
            assertTrue(ShortcutScope.GLOBAL.overlaps(a))
            assertTrue(a.overlaps(a))
        }
        // Two different tab scopes never compete.
        assertTrue(!ShortcutScope.MEDIA.overlaps(ShortcutScope.PICTURES))
        assertTrue(!ShortcutScope.MENU.overlaps(ShortcutScope.CANVAS))
    }

    @Test
    fun `only Take is dev only`() {
        val devOnly = ShortcutAction.entries.filter { it.devOnly }.toSet()

        assertEquals(setOf(ShortcutAction.TAKE), devOnly)
        assertTrue(MACRO_ACTIONS.none { it.devOnly }, "the macro keys are in production")
        assertTrue(!ShortcutAction.SAVE_SCHEDULE.devOnly)
        assertTrue(CLEAR_GROUP_ACTIONS.none { it.devOnly }, "the clear groups are in production")
    }

    @Test
    fun `the tabs scope competes with every tab and the global keys, not the menus`() {
        val tabScopes = ShortcutScope.entries - setOf(ShortcutScope.MENU, ShortcutScope.GLOBAL, ShortcutScope.TABS)
        tabScopes.forEach { assertTrue(ShortcutScope.TABS.overlaps(it), "TABS must compete with $it") }
        assertTrue(ShortcutScope.TABS.overlaps(ShortcutScope.GLOBAL))
        assertTrue(!ShortcutScope.TABS.overlaps(ShortcutScope.MENU))
    }

    @Test
    fun `go live ships on enter and the search-live switch on ctrl tab`() {
        assertEquals(listOf(KeyChord.of(Key.Enter), KeyChord.of(Key.NumPadEnter)), ShortcutAction.GO_LIVE.defaults)
        assertEquals(listOf(KeyChord.of(Key.Tab, ctrl = true)), ShortcutAction.SWITCH_SEARCH_LIVE.defaults)
        assertEquals(ShortcutScope.TABS, ShortcutAction.GO_LIVE.scope)
        assertEquals(ShortcutScope.TABS, ShortcutAction.SWITCH_SEARCH_LIVE.scope)
    }

    @Test
    fun `the macro and clear-group key lists hold the keys themselves, slot 1 first`() {
        // Built while the enum was still being made, they once held nulls, and no key ever matched.
        assertEquals(ShortcutAction.MACRO_1, MACRO_ACTIONS.first())
        assertEquals(ShortcutAction.MACRO_12, MACRO_ACTIONS.last())
        assertEquals(12, MACRO_ACTIONS.filterNotNull().size)
        assertEquals(ShortcutAction.CLEAR_GROUP_1, CLEAR_GROUP_ACTIONS.first())
        assertEquals(9, CLEAR_GROUP_ACTIONS.filterNotNull().size)
    }
}
