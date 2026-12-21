package org.churchpresenter.planningcenter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.interaction.rowClick
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.model.ProgressSpinnerSize
import org.churchpresenter.hosanna.composables.progress.ProgressSpinner
import org.churchpresenter.hosanna.composables.selection.CheckboxControl
import org.churchpresenter.hosanna.composables.selection.minimumTouchTarget
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.planningcenter.PcoItemType
import org.churchpresenter.planningcenter.PlanningCenterClient
import org.churchpresenter.settings.PlanningCenterSettings
import org.churchpresenter.sharedui.composables.LabeledCheckbox
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.planning_center_disconnect
import org.churchpresenter.strings.generated.resources.planning_center_import_add_song
import org.churchpresenter.strings.generated.resources.planning_center_import_button
import org.churchpresenter.strings.generated.resources.planning_center_import_deselect_all
import org.churchpresenter.strings.generated.resources.planning_center_import_file_count
import org.churchpresenter.strings.generated.resources.planning_center_import_items
import org.churchpresenter.strings.generated.resources.planning_center_import_matched
import org.churchpresenter.strings.generated.resources.planning_center_import_select_all
import org.churchpresenter.strings.generated.resources.planning_center_import_select_plan
import org.churchpresenter.strings.generated.resources.planning_center_import_service_type
import org.churchpresenter.strings.generated.resources.planning_center_status_connected
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.components.toggleRow
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing40
import org.jetbrains.compose.resources.stringResource

/** The service type and plan pickers, and who is connected with a way to disconnect. */
@Composable
internal fun PcoImportHeader(
    viewModel: PlanningCenterImportViewModel,
    settings: PlanningCenterSettings,
    onDisconnect: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Dropdown(
            entries = viewModel.serviceTypes.map { it.id to it.name }.map {
                MenuEntry.Item(key = it.first, label = it.second)
            },
            selectedKey = viewModel.selectedServiceTypeId,
            onSelect = { id -> viewModel.selectServiceType(id) },
            modifier = Modifier.weight(1f).guideTarget(GuideTargets.PCO_SERVICE_TYPE),
            label = stringResource(Res.string.planning_center_import_service_type),
        )
        if (viewModel.plans.isNotEmpty() && !viewModel.isLoadingPlans) {
            Spacer(Modifier.width(12.dp))
            Dropdown(
                entries = viewModel.plans.map { plan ->
                    plan.id to "${plan.title}${if (plan.dates.isNotBlank()) " — ${plan.dates}" else ""}"
                }.map { MenuEntry.Item(key = it.first, label = it.second) },
                selectedKey = viewModel.selectedPlanId ?: "",
                onSelect = { viewModel.selectPlan(it) },
                modifier = Modifier.weight(1f).guideTarget(GuideTargets.PCO_PLAN),
                label = stringResource(Res.string.planning_center_import_select_plan),
            )
        }
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier.size(8.dp).clip(CircleShape).background(AppTheme.colors.success),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            stringResource(
                Res.string.planning_center_status_connected,
                settings.connectedPersonName.ifBlank { "?" },
            ),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.success,
        )
        Spacer(Modifier.width(10.dp))
        StandardButton(
            text = stringResource(Res.string.planning_center_disconnect),
            onClick = onDisconnect,
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )
    }
}

/** The items heading, with select all. */
@Composable
internal fun PcoItemsHeader(viewModel: PlanningCenterImportViewModel) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.planning_center_import_items),
            style = AppTheme.typography.subtitleBold,
        )
        Spacer(Modifier.width(12.dp))
        val selectAllInteraction = remember { MutableInteractionSource() }
        val canSelect = viewModel.planItems.isNotEmpty()
        Row(
            modifier = Modifier.toggleRow(
                checked = viewModel.allSelected,
                onCheckedChange = { viewModel.setAllSelected(it) },
                interaction = selectAllInteraction,
                role = Role.Checkbox,
                enabled = canSelect,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CheckboxControl(
                checked = viewModel.allSelected,
                onCheckedChange = null,
                enabled = canSelect,
                interactionSource = selectAllInteraction,
                modifier = Modifier.minimumTouchTarget(),
            )
            Text(
                if (viewModel.allSelected) {
                    stringResource(Res.string.planning_center_import_deselect_all)
                } else {
                    stringResource(Res.string.planning_center_import_select_all)
                },
                style = AppTheme.typography.caption,
            )
        }
    }
}

/**
 * One plan item: its row by type, the scripture it mentions, and -- expanded -- its attachments.
 * [onAddSong] asks to add a song the library does not have yet.
 */
@Composable
internal fun PcoPlanItemRow(
    entry: PlanningCenterImportViewModel.ImportPlanItem,
    viewModel: PlanningCenterImportViewModel,
    isFetchingArrangement: String?,
    onAddSong: (PlanningCenterClient.PlanItem) -> Unit,
) {
    val pco = entry.pco
// Scoped to the whole row (not just the button's branch) so the
// attachments list below can also check it — a real accordion.
    var expanded by remember(pco.id) { mutableStateOf(false) }
    val hasScripture = viewModel.detectedScripturesByItemId[pco.id]?.isNotEmpty() == true
    val isExpandable = pco.itemType == PcoItemType.ITEM && !hasScripture &&
        viewModel.attachmentsByItemId.containsKey(pco.id) &&
        (viewModel.attachmentsByItemId[pco.id]?.size ?: 0) > 0
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = spacing04)) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .then(
                    if (isExpandable) Modifier.rowClick { expanded = !expanded } else Modifier,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            when (pco.itemType) {
                PcoItemType.SONG -> SongItemCells(entry, viewModel, isFetchingArrangement, onAddSong)
                PcoItemType.HEADER -> {
                    CheckboxControl(
                        checked = entry.selected,
                        onCheckedChange = { viewModel.toggleItemSelected(pco.id) },
                    )
                    PlanItemTypeIcon(
                        Icons.AutoMirrored.Filled.Label,
                        tint = AppTheme.colors.warning,
                    )
                    Text(
                        pco.title,
                        style = AppTheme.typography.subtitleBold,
                        modifier = Modifier.weight(1f),
                    )
                }
                PcoItemType.MEDIA -> {
                    // PCO "media" items reference video/audio that lives
                    // in the Media Library, not the Attachments API — the
                    // "attachments" this endpoint would return are incidental
                    // files, not the actual media, so there's nothing usable
                    // to import. Show the row disabled — a greyed,
                    // uncheckable checkbox and muted title (e.g. YouTube/
                    // Vimeo videos, which are external links, not files).
                    // Non-null (no-op) onCheckedChange keeps the same
                    // minimumInteractiveComponentSize footprint as the
                    // interactive rows so the checkbox stays aligned.
                    CheckboxControl(checked = false, enabled = false, onCheckedChange = {})
                    PlanItemTypeIcon(
                        Icons.Filled.PlayCircle,
                        tint = AppTheme.colors.onSurface.copy(alpha = 0.4f),
                    )
                    Text(
                        pco.title,
                        modifier = Modifier.weight(1f),
                        color = AppTheme.colors.onSurface.copy(alpha = 0.5f),
                        textDecoration = TextDecoration.LineThrough,
                    )
                }
                else -> GenericItemCells(entry, viewModel, hasScripture)
            }
        }

        ItemScriptures(pco, viewModel)

        if (expanded && pco.itemType == PcoItemType.ITEM) ItemAttachments(pco, viewModel)
    }
}

/** A song row: matched to the library, or offering to add it. */
@Composable
private fun RowScope.SongItemCells(
    entry: PlanningCenterImportViewModel.ImportPlanItem,
    viewModel: PlanningCenterImportViewModel,
    isFetchingArrangement: String?,
    onAddSong: (PlanningCenterClient.PlanItem) -> Unit,
) {
    val pco = entry.pco
    CheckboxControl(
        checked = entry.selected && entry.matchedSongId != null,
        enabled = entry.matchedSongId != null,
        onCheckedChange = { viewModel.toggleItemSelected(pco.id) },
    )
    PlanItemTypeIcon(Icons.Filled.MusicNote)
    Text(pco.songTitle ?: pco.title, modifier = Modifier.weight(1f))
    if (entry.matchedSongId != null) {
        MatchedTag()
    } else if (isFetchingArrangement == pco.id) {
        ProgressSpinner(size = ProgressSpinnerSize.Small)
    } else {
        StandardButton(
            text = stringResource(Res.string.planning_center_import_add_song),
            onClick = { onAddSong(pco) },
        )
    }
}

/** A generic plan item: imported as an announcement, or by its scripture or attachments. */
@Composable
private fun RowScope.GenericItemCells(
    entry: PlanningCenterImportViewModel.ImportPlanItem,
    viewModel: PlanningCenterImportViewModel,
    hasScripture: Boolean,
) {
    val pco = entry.pco
    // Generic "item" rows: if scripture references were
    // detected (see below), that accordion IS the selection
    // mechanism — no separate announcement checkbox needed.
    // Otherwise fall back to a plain checkbox (import the
    // title as an announcement). hasScripture is hoisted above.
    if (!hasScripture) {
        CheckboxControl(
            checked = entry.selected,
            onCheckedChange = { viewModel.toggleItemSelected(pco.id) },
        )
    } else {
        Spacer(Modifier.width(40.dp))
    }
    PlanItemTypeIcon(
        if (hasScripture) Icons.Filled.MenuBook else Icons.Filled.Campaign,
    )
    Text(
        pco.title,
        modifier = Modifier.weight(1f),
        color = AppTheme.colors.onSurface.copy(alpha = 0.7f),
    )
    // Attachments are now loaded eagerly (see selectPlan),
    // so the button only appears once we actually know
    // there's something to show — never a dead-end click.
    val attachmentsLoaded = viewModel.attachmentsByItemId.containsKey(pco.id)
    val fileCount = viewModel.attachmentsByItemId[pco.id]?.size ?: 0
    if (!attachmentsLoaded) {
        ProgressSpinner(size = ProgressSpinnerSize.Small)
    } else if (fileCount > 0) {
        // Plain badge — the whole row is the click target
        // for expand/collapse (see isExpandable above).
        Box(
            modifier = Modifier
                .clip(AppTheme.shapes.full)
                .background(
                    AppTheme.colors.surfaceVariant.copy(alpha = 0.7f),
                )
                .border(
                    1.dp,
                    AppTheme.colors.outline.copy(alpha = 0.4f),
                    AppTheme.shapes.full,
                )
                .padding(horizontal = spacing12, vertical = spacing04),
        ) {
            Text(
                stringResource(
                    Res.string.planning_center_import_file_count,
                    fileCount,
                ),
                style = AppTheme.typography.captionSemiBold,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
    }
}

/** The scripture references detected in an item, each with its own checkbox. */
@Composable
private fun ItemScriptures(pco: PlanningCenterClient.PlanItem, viewModel: PlanningCenterImportViewModel) {
    val scriptures = viewModel.detectedScripturesByItemId[pco.id].orEmpty()
    if (scriptures.isNotEmpty()) {
        val selectedScriptureIdx = viewModel.selectedScriptureIndices[pco.id].orEmpty()
        scriptures.forEachIndexed { index, verse ->
            LabeledCheckbox(
                checked = index in selectedScriptureIdx,
                onCheckedChange = { viewModel.toggleScriptureSelected(pco.id, index) },
                label = verse.displayReference,
                modifier = Modifier.fillMaxWidth().padding(start = spacing40),
            )
        }
    }
}

/** An expanded item's attachments, each with its own checkbox; unsupported files are struck through. */
@Composable
private fun ItemAttachments(pco: PlanningCenterClient.PlanItem, viewModel: PlanningCenterImportViewModel) {
    val attachments = viewModel.attachmentsByItemId[pco.id].orEmpty()
    val selectedIds = viewModel.selectedAttachmentIds[pco.id].orEmpty()
    attachments.forEach { att ->
        val ext = att.filename.substringAfterLast('.', "").lowercase()
        val supported = isSupportedAttachment(att.filename)
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = spacing40),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            CheckboxControl(
                checked = supported && att.id in selectedIds,
                enabled = supported,
                onCheckedChange = { viewModel.toggleAttachmentSelected(pco.id, att.id) },
            )
            val thumbUrl = att.thumbnailUrl
            if (thumbUrl != null && isImageExtension(ext)) {
                AttachmentThumbnail(thumbUrl, viewModel)
            } else {
                PlanItemTypeIcon(attachmentExtensionIcon(ext))
            }
            Text(
                att.filename,
                style = AppTheme.typography.caption,
                color = if (supported) {
                    Color.Unspecified
                } else {
                    AppTheme.colors.onSurface.copy(alpha = 0.4f)
                },
                textDecoration = if (supported) null else TextDecoration.LineThrough,
            )
        }
    }
}

/** A green "✓ Matched" tag shown on song rows already matched to the local library. */
@Composable
private fun MatchedTag() {
    Box(
        modifier = Modifier
            .clip(AppTheme.shapes.full)
            .background(AppTheme.colors.successContainer)
            .padding(horizontal = spacing10, vertical = spacing04),
    ) {
        // The string already carries a leading "✓".
        Text(
            stringResource(Res.string.planning_center_import_matched),
            style = AppTheme.typography.captionSemiBold,
            color = AppTheme.colors.onSuccessContainer,
        )
    }
}

/** Row-leading type icon inside a small tinted rounded badge (matches the design's item tree). */
@Composable
private fun PlanItemTypeIcon(
    icon: ImageVector,
    tint: Color = AppTheme.colors.primary,
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(AppTheme.shapes.tile)
            .background(tint.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
    }
}

/** Cancel, and import -- with a spinner while the import runs. */
@Composable
internal fun PcoImportFooter(
    isImporting: Boolean,
    canImport: Boolean,
    onDismiss: () -> Unit,
    onImport: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = spacing12),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StandardButton(
            text = stringResource(Res.string.cancel),
            onClick = onDismiss,
            modifier = Modifier.padding(end = spacing08),
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )
        StandardButton(
            text = stringResource(Res.string.planning_center_import_button),
            onClick = onImport,
            modifier = Modifier.guideTarget(GuideTargets.PCO_IMPORT),
            enabled = !isImporting && canImport,
            loading = isImporting,
        )
    }
}
