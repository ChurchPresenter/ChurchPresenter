package org.churchpresenter.dialogs.screenshot

import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.dialogs.SavePresetDialogContent
import org.churchpresenter.sharedui.screenshot.captureComponent
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.preset_save_failed
import org.jetbrains.compose.resources.stringResource
import kotlin.test.Test

/** The Save preset sheet, through its content: the dialog around it opens in a layer of its own. */
class SavePresetDialogScreenshotTest {

    private fun shoot(name: String, existing: List<String> = emptyList(), failedIn: String? = null) =
        captureComponent("savePresetDialog", name) {
            SavePresetDialogContent(
                item = ScheduleItem.SceneItem("s", "scene-1", "Welcome Loop"),
                existingNames = existing,
                onConfirm = {},
                onDismiss = {},
                error = failedIn?.let { stringResource(Res.string.preset_save_failed, it) },
            )
        }

    @Test
    fun `naming a preset`() = shoot("naming")

    @Test
    fun `a name already used`() = shoot("replaces", existing = listOf("Welcome Loop"))

    @Test
    fun `a folder that cannot be written to`() = shoot("save_failed", failedIn = "C:\\")
}
