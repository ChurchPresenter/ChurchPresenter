package org.churchpresenter.sharedui.composables

import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.button.IconButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.close
import org.churchpresenter.strings.generated.resources.color
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.strings.generated.resources.outline_show
import org.churchpresenter.strings.generated.resources.text_outline
import org.churchpresenter.strings.generated.resources.text_outline_width
import org.churchpresenter.core.models.text.TextOutline
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12

private val DIALOG_WIDTH = 300.dp
private val SECTION_PADDING = spacing12
private val WIDTH_FIELD_WIDTH = 104.dp

/**
 * The outline's colour and width, behind the caret of the toolbar's outline button.
 *
 * A dialog for the reason [TextBackdropDialog] is one: the button sits in a row of square toggles
 * that has no room for a colour picker, and the row is shared by every panel that styles text.
 * The switch is repeated here as well as on the button, so an operator who opened this to set a
 * colour is not left with a look that draws nothing until they find the toggle again.
 */
@Composable
fun TextOutlineDialog(
    outline: TextOutline,
    onChange: (TextOutline) -> Unit,
    onDismiss: () -> Unit,
) {
    // Edits land in a draft and reach the output only on Apply or OK, so a colour tried and
    // abandoned leaves nothing behind.
    var applied by remember { mutableStateOf(outline) }
    var draft by remember { mutableStateOf(outline) }
    Dialog(onDismissRequest = onDismiss) {
        Panel(
            shape = AppTheme.shapes.panel,
            color = AppTheme.colors.surface,
            tonalElevation = 8.dp,
            modifier = Modifier.width(DIALOG_WIDTH),
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(SECTION_PADDING),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(Res.string.text_outline).uppercase(),
                        fontSize = AppTheme.typography.overline.fontSize,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                        color = AppTheme.colors.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        icon = painterResource(IconRes.drawable.ic_close),
                        contentDescription = stringResource(Res.string.close),
                        onClick = onDismiss,
                        hierarchy = ButtonHierarchy.Tertiary,
                    )
                }
                HorizontalDivider(color = AppTheme.colors.outlineVariant)
                Column(
                    modifier = Modifier.padding(SECTION_PADDING),
                    verticalArrangement = Arrangement.spacedBy(spacing10),
                ) {
                    LabeledCheckbox(
                        checked = draft.enabled,
                        onCheckedChange = { draft = draft.copy(enabled = it) },
                        label = stringResource(Res.string.outline_show),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing08),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HexColorField(
                            label = stringResource(Res.string.color).removeSuffix(":"),
                            color = draft.color,
                            onColorChange = { draft = draft.copy(color = it) },
                            modifier = Modifier.weight(1f),
                        )
                        NumberSettingsTextField(
                            label = stringResource(Res.string.text_outline_width),
                            initialText = draft.width,
                            onValueChange = { draft = draft.copy(width = it) },
                            range = TextOutline.WIDTH_RANGE,
                            modifier = Modifier.width(WIDTH_FIELD_WIDTH),
                        )
                    }
                }
                HorizontalDivider(color = AppTheme.colors.outlineVariant)
                StyleDialogButtons(
                    changed = draft != applied,
                    onCancel = onDismiss,
                    onApply = {
                        onChange(draft)
                        applied = draft
                    },
                    onOk = {
                        onChange(draft)
                        onDismiss()
                    },
                )
            }
        }
    }
}
