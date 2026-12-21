package org.churchpresenter.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_folder
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.image_files_filter
import org.churchpresenter.strings.generated.resources.no_image_selected
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.io.path.Path
import org.churchpresenter.icons.generated.resources.Res as IconRes

@Composable
fun FileImagePicker(
    imagePath: String, // File path string
    onImagePathChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    fileChooser: FileChooser = FileChooser.platformInstance,
) {
    val imageFilesFilterStr = stringResource(Res.string.image_files_filter)
    val scope = rememberCoroutineScope()
    Row(
        modifier = modifier
            .height(32.dp)
            .clickable {
                scope.launch {
                    val path = if (imagePath.isNotEmpty()) {
                        Path(imagePath)
                    } else {
                        Path(System.getProperty(Constants.SystemProperties.USER_HOME))
                    }
                    val file = fileChooser.chooseSingle(
                        path = path,
                        filters = listOf(
                            FileNameExtensionFilter(
                                imageFilesFilterStr,
                                "jpg",
                                "jpeg",
                                "png",
                                "gif",
                                "bmp",
                            ),
                        ),
                        title = "",
                        selectDirectory = false,
                    )
                    if (file != null) {
                        onImagePathChange(file.toString())
                    }
                }
            }
            .background(
                color = AppTheme.colors.surface,
                shape = AppTheme.shapes.tag,
            )
            .border(
                width = 1.dp,
                color = AppTheme.colors.outline,
                shape = AppTheme.shapes.tag,
            )
            .padding(horizontal = spacing12),
        horizontalArrangement = Arrangement.spacedBy(spacing08),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (imagePath.isEmpty()) {
                stringResource(Res.string.no_image_selected)
            } else {
                imagePath.substringAfterLast('/').substringAfterLast('\\')
            },
            style = AppTheme.typography.caption,
            color = if (imagePath.isEmpty()) {
                AppTheme.colors.onSurface.copy(alpha = 0.6f)
            } else {
                AppTheme.colors.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            painter = painterResource(IconRes.drawable.ic_folder),
            contentDescription = null,
            tint = AppTheme.colors.primary,
        )
    }
}
