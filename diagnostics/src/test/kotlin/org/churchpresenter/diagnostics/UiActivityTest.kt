package org.churchpresenter.diagnostics

import java.awt.Component
import java.awt.Toolkit
import java.awt.event.MouseEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun whoCalled(): String = UiActivity.callerOf("org.churchpresenter.diagnostics.UiActivityTestKt")

class UiActivityTest {

    private var now = 0L
    private val crumbs = mutableListOf<String>()
    private var window: String? = "main"
    private val activity = UiActivity(clock = { now }, crumb = { crumbs += it }, activeWindow = { window })

    @Test
    fun `a note is a breadcrumb and the last one before a stall is what set it off`() {
        now = 1_000
        activity.note("tab", "SONGS")
        now = 3_000
        activity.note("dialog", "EditSongDialogKt.EditSongDialog")

        val tags = activity.stallTags(startedAt = 3_200)
        val extras = activity.stallExtras(startedAt = 3_200)

        assertEquals(listOf("tab:SONGS", "dialog:EditSongDialogKt.EditSongDialog"), crumbs)
        assertEquals("dialog:EditSongDialogKt.EditSongDialog", tags["stall.after"])
        assertEquals("200", extras["stall.after.ms"])
        assertEquals(
            "tab:SONGS 2200ms before, dialog:EditSongDialogKt.EditSongDialog 200ms before",
            extras["stall.recent"],
        )
        assertEquals("main", tags["stall.window"])
    }

    @Test
    fun `a note long before the stall is history, not the cause`() {
        activity.note("tab", "BIBLE")
        val startedAt = UiActivity.AFTER_MS + 1

        assertNull(activity.stallTags(startedAt)["stall.after"])
        assertNull(activity.stallExtras(startedAt)["stall.after.ms"])
        assertTrue(activity.stallExtras(startedAt).getValue("stall.recent").startsWith("tab:BIBLE"))
    }

    @Test
    fun `only the last five notes are kept`() {
        repeat(7) { activity.note("tab", "T$it") }

        assertFalse(activity.stallExtras(0)["stall.recent"]!!.contains("T1 "))
        assertTrue(activity.stallExtras(0)["stall.recent"]!!.contains("T6 "))
    }

    @Test
    fun `nothing done and no active window says only that the mouse was free`() {
        window = null
        assertEquals(mapOf("stall.input" to UiActivity.INPUT_NONE), activity.stallTags(0))
        assertTrue(activity.stallExtras(0).isEmpty())
    }

    @Test
    fun `the mouse is held, dragging, or free as the stall begins`() {
        val source = object : Component() {}
        fun mouse(id: Int) = activity.listener.eventDispatched(MouseEvent(source, id, now, 0, 0, 0, 1, false))

        now = 100
        mouse(MouseEvent.MOUSE_PRESSED)
        assertEquals(UiActivity.INPUT_PRESSED, activity.stallTags(200)["stall.input"])

        mouse(MouseEvent.MOUSE_DRAGGED)
        assertEquals(UiActivity.INPUT_DRAGGING, activity.stallTags(200)["stall.input"])
        assertEquals(
            UiActivity.INPUT_PRESSED,
            activity.stallTags(100 + UiActivity.DRAG_RECENT_MS + 1)["stall.input"],
            "held still after a drag is only pressed",
        )

        mouse(MouseEvent.MOUSE_MOVED)
        mouse(MouseEvent.MOUSE_RELEASED)
        assertEquals(UiActivity.INPUT_NONE, activity.stallTags(200)["stall.input"])

        mouse(MouseEvent.MOUSE_PRESSED)
        assertEquals(
            UiActivity.INPUT_PRESSED,
            activity.stallTags(200)["stall.input"],
            "a new press forgets the old drag",
        )
    }

    @Test
    fun `the caller is the first frame past the skipped class, or unknown`() {
        assertTrue(whoCalled().startsWith("org.churchpresenter.diagnostics.UiActivityTest."), whoCalled())
        assertEquals(UiActivity.UNKNOWN_CALLER, UiActivity.callerOf("no.such.Class"))
    }

    @Test
    fun `AWT's numbered window names keep only their kind`() {
        assertEquals("frame", windowKind("frame0"))
        assertEquals("dialog", windowKind("dialog12"))
        assertEquals("EditSongDialogKt.EditSongDialog", windowKind("EditSongDialogKt.EditSongDialog"))
        assertNull(activeWindowName(), "nothing is active in a headless test")
    }

    @Test
    fun `installing listens to the toolkit's mouse events`() {
        val toolkit = Toolkit.getDefaultToolkit()
        UiActivity.install(toolkit)
        try {
            assertTrue(toolkit.awtEventListeners.isNotEmpty())
        } finally {
            toolkit.removeAWTEventListener(UiActivity.shared.listener)
        }
    }

    @Test
    fun `a sent stall carries what was being done`() {
        var clock = 0L
        val sent = mutableListOf<StallEvent>()
        val trail = UiActivity(clock = { clock }, crumb = {}, activeWindow = { "main" })
        val reporter = UiStallReporter(idleBudgetMs = 500, clock = { clock }, send = { sent += it }, activity = trail)
        reporter.firstFrame()
        clock = UiStallReporter.SETTLE_MS + 10_000
        trail.note("dialog", "Opener")
        clock += 1_500
        val frames = listOf(StackTraceElement("org.churchpresenter.liveoutput.PresenterScreen", "draw", "P.kt", 1))

        reporter.stalled(Stall(lateMs = 1_200, budgetMs = 500, frames = frames))

        val event = sent.single()
        assertEquals("dialog:Opener", event.tags["stall.after"])
        assertEquals("main", event.tags["stall.window"])
        assertEquals(UiActivity.INPUT_NONE, event.tags["stall.input"])
        assertEquals("300", event.extras["stall.after.ms"])
    }
}
