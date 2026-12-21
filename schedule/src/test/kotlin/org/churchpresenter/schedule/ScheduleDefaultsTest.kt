@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.schedule

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.calendar.ScheduleServiceLink
import org.churchpresenter.calendar.model.UpcomingLoad
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.settings.KeyboardShortcutSettings
import org.churchpresenter.sharedui.models.ShortcutAction
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.ShortcutMap
import java.io.File
import java.nio.file.Files
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScheduleDefaultsTest {

    private val song = ScheduleItem.SongItem("s1", 1, "Amazing Grace", "Hymns", "Hymns::1")
    private val label = ScheduleItem.LabelItem("l1", "Welcome", "", "")
    private val allHidden = ScheduleToolbarButton.entries.map { it.name }.toSet()

    @Test
    fun `the header, toolbar and rows draw with their defaults and with every button hidden`() = runComposeUiTest {
        // Undo and Redo unbound: their tooltips then say so.
        val unbound = ShortcutMap.from(
            KeyboardShortcutSettings(
                overrides = mapOf(ShortcutAction.UNDO.name to emptyList(), ShortcutAction.REDO.name to emptyList()),
            ),
        )
        setContent {
            CompositionLocalProvider(LocalShortcuts provides unbound) {
                MaterialTheme {
                    Column {
                        header(hidden = emptySet())
                        ScheduleHeader(
                            itemCount = 0, density = ScheduleDensity.COMPACT, onZoomOut = {}, onZoomIn = {},
                            canZoomOut = false, canZoomIn = false, onNewSchedule = {}, onOpenSchedule = {},
                            onSaveSchedule = {}, canUndo = false, canRedo = false, onUndo = {}, onRedo = {},
                            onAddLabel = {}, onImportPlanningCenter = {}, onOpenCalendar = {}, onClearSchedule = {},
                            canClear = false, rowButtons = ScheduleRowButtons.UNDER_TITLE, onRowButtonsChange = {},
                            showThumbnails = true, onShowThumbnailsChange = {}, highlightLive = true,
                            onHighlightLiveChange = {}, hiddenButtons = allHidden, onToggleButton = {},
                            toolbarIconSize = ScheduleToolbarIconSize.LARGE, onToolbarIconSizeChange = {},
                        )
                        ScheduleFileButtons(allHidden, ScheduleToolbarIconSize.SMALL, {}, {}, {}, {})
                        ScheduleHistoryButtons(emptySet(), ScheduleToolbarIconSize.SMALL, true, true, {}, {})
                        SchedulePlanningButtons(allHidden, ScheduleToolbarIconSize.SMALL, {}, {}, {})
                        ScheduleRowActionButton(rememberVectorPainter(Icons.Filled.Add), "Plain", {})
                        ScheduleRowActionButton(
                            rememberVectorPainter(Icons.Filled.Add),
                            "Below",
                            {},
                            tooltipBelow = true,
                        )
                        ScheduleAddFilesButton(onClick = {})
                        listOf(song, label).forEach { item ->
                            ScheduleItemRow(
                                item = item, density = ScheduleDensity.NORMAL, showThumbnail = false, isLive = false,
                                isSelected = false, note = "", onSelect = {}, onMoveUp = {}, onMoveDown = {},
                                onRemove = {}, onPresent = {},
                            )
                            ScheduleItemContent(
                                item = item,
                                density = ScheduleDensity.NORMAL,
                                isSelected = true,
                                isLive = true,
                            )
                        }
                        ScheduleAutoLoadNotice(UpcomingLoad("svc", "Sunday", LocalDateTime.now().plusMinutes(5)), {})
                        ScheduleSaveToCalendarNotice(ScheduleServiceLink("svc", "Sunday", hasChanges = true), {})
                        ScheduleAddToCalendarNotice(onAdd = {})
                    }
                }
            }
        }
        waitForIdle()
        assertEquals(2, onAllNodesWithText("Amazing Grace", substring = true).fetchSemanticsNodes().size)
    }

    @Composable
    private fun header(hidden: Set<String>) = ScheduleHeader(
        itemCount = 2, density = ScheduleDensity.NORMAL, onZoomOut = {}, onZoomIn = {}, canZoomOut = true,
        canZoomIn = true, onNewSchedule = {}, onOpenSchedule = {}, onSaveSchedule = {}, canUndo = true,
        canRedo = true, onUndo = {}, onRedo = {}, onAddLabel = {}, onImportPlanningCenter = {}, onOpenCalendar = {},
        onClearSchedule = {}, showThumbnails = false, onShowThumbnailsChange = {}, highlightLive = false,
        onHighlightLiveChange = {}, hiddenButtons = hidden,
    )

    @Test
    fun `a picture row names its own image before its folder`() {
        val folderOnly = ScheduleItem.PictureItem(
            id = "p",
            folderPath = "/pics/Easter",
            folderName = "Easter",
            imageCount = 3,
        )
        assertEquals("/pics/Easter", scheduleItemDetailText(folderOnly))
        assertEquals("/pics/Easter/a.png", scheduleItemDetailText(folderOnly.copy(imagePath = "/pics/Easter/a.png")))
    }

    @Test
    fun `a move to a place that is not in the schedule is no move`() {
        val vm = ScheduleViewModel()
        try {
            vm.addLabel("One", "", "")
            vm.addLabel("Two", "", "")
            vm.moveItem(0, 5)
            vm.moveItem(-1, 0)
            assertEquals(listOf("One", "Two"), vm.scheduleItems.map { it.displayText })
        } finally {
            vm.dispose()
        }
    }

    @Test
    fun `a dropped folder with no pictures, and one that cannot be listed, are skipped`() {
        val dir = Files.createTempDirectory("cp-schedule-defaults").toFile()
        try {
            val empty = File(dir, "empty").apply { mkdirs() }
            val items = readDroppedFiles(listOf(empty, File(dir, "gone")))
            assertTrue(items.all { it is DroppedItem.Skipped })
        } finally {
            dir.deleteRecursively()
        }
    }
}
