package org.churchpresenter.serverui

import org.churchpresenter.hosanna.composables.selection.SwitchControl
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import org.churchpresenter.server.DevicePermission
import org.churchpresenter.server.DevicePermissions
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.device_permission_add_to_schedule
import org.churchpresenter.strings.generated.resources.device_permission_add_to_schedule_desc
import org.churchpresenter.strings.generated.resources.device_permission_control_output
import org.churchpresenter.strings.generated.resources.device_permission_control_output_desc
import org.churchpresenter.strings.generated.resources.device_permission_go_live
import org.churchpresenter.strings.generated.resources.device_permission_go_live_desc
import org.churchpresenter.strings.generated.resources.device_permission_remove_from_schedule
import org.churchpresenter.strings.generated.resources.device_permission_remove_from_schedule_desc
import org.churchpresenter.strings.generated.resources.device_permission_plan_calendar
import org.churchpresenter.strings.generated.resources.device_permission_plan_calendar_desc
import org.churchpresenter.strings.generated.resources.device_permission_show_toasts
import org.churchpresenter.strings.generated.resources.device_permission_show_toasts_desc
import org.churchpresenter.strings.generated.resources.device_permission_upload_files
import org.churchpresenter.strings.generated.resources.device_permission_upload_files_desc
import org.churchpresenter.strings.generated.resources.remote_client_no_toasts
import org.churchpresenter.strings.generated.resources.remote_client_permissions_all
import org.churchpresenter.strings.generated.resources.remote_client_permissions_count
import org.churchpresenter.strings.generated.resources.remote_client_permissions_note
import org.churchpresenter.theme.components.toggleRow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing52

/** The permissions that refuse something when switched off; the toasts are not one of them. */
private val GATES = DevicePermission.entries - DevicePermission.SHOW_TOASTS

/** How an allowed device's permissions read while its row is closed: all, or how many of them. */
@Composable
internal fun PermissionsSummary(permissions: DevicePermissions) {
    val allowed = GATES.count(permissions::allows)
    if (allowed == GATES.size) {
        Pill(stringResource(Res.string.remote_client_permissions_all), AppTheme.colors.success, round = false)
    } else {
        Pill(
            stringResource(Res.string.remote_client_permissions_count, allowed, GATES.size),
            AppTheme.colors.warning,
            round = false,
        )
    }
    if (!permissions.allows(DevicePermission.SHOW_TOASTS)) {
        Pill(
            stringResource(Res.string.remote_client_no_toasts),
            AppTheme.colors.onSurfaceVariant,
            round = false,
        )
    }
}

/** One switch per permission, under an allowed device's row. */
@Composable
internal fun ClientPermissionsPanel(
    permissions: DevicePermissions,
    onPermissionChange: (DevicePermission, Boolean) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(
            start = spacing52, end = spacing12, top = spacing08, bottom = spacing10,
        ),
        verticalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        DimText(stringResource(Res.string.remote_client_permissions_note), small = true)
        DevicePermission.entries.forEach { permission ->
            val (title, description) = permissionText(permission)
            PermissionSwitch(
                title = stringResource(title),
                description = stringResource(description),
                checked = permissions.allows(permission),
                onCheckedChange = { onPermissionChange(permission, it) },
            )
        }
    }
}

@Composable
private fun PermissionSwitch(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier.fillMaxWidth().toggleRow(checked, onCheckedChange, interaction),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing12),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = AppTheme.typography.caption, fontWeight = FontWeight.SemiBold)
            DimText(description, small = true)
        }
        SwitchControl(checked = checked, onCheckedChange = null, interactionSource = interaction)
    }
}

private fun permissionText(permission: DevicePermission): Pair<StringResource, StringResource> = when (permission) {
    DevicePermission.CONTROL_OUTPUT ->
        Res.string.device_permission_control_output to Res.string.device_permission_control_output_desc
    DevicePermission.ADD_TO_SCHEDULE ->
        Res.string.device_permission_add_to_schedule to Res.string.device_permission_add_to_schedule_desc
    DevicePermission.REMOVE_FROM_SCHEDULE ->
        Res.string.device_permission_remove_from_schedule to Res.string.device_permission_remove_from_schedule_desc
    DevicePermission.GO_LIVE -> Res.string.device_permission_go_live to Res.string.device_permission_go_live_desc
    DevicePermission.UPLOAD_FILES ->
        Res.string.device_permission_upload_files to Res.string.device_permission_upload_files_desc
    DevicePermission.PLAN_CALENDAR ->
        Res.string.device_permission_plan_calendar to Res.string.device_permission_plan_calendar_desc
    DevicePermission.SHOW_TOASTS ->
        Res.string.device_permission_show_toasts to Res.string.device_permission_show_toasts_desc
}
