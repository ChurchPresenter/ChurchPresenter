package org.churchpresenter.media.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.no_video_selected
import org.churchpresenter.strings.generated.resources.video_files_filter
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.jetbrains.compose.resources.stringResource
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.io.path.Path
import kotlin.io.path.absolutePathString

@Composable
fun FileVideoPicker(
    videoPath: String,
    onVideoPathChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    fileChooser: FileChooser = FileChooser.platformInstance,
) {
    val scope = rememberCoroutineScope()
    val videoFilesFilterStr = stringResource(Res.string.video_files_filter)
    Row(
        modifier = modifier
            .height(32.dp)
            .clickable {
                scope.launch {
                    val file = fileChooser.chooseSingle(
                        path = Path(videoPath),
                        filters = listOf(
                            FileNameExtensionFilter(videoFilesFilterStr, "mp4", "mov", "avi", "mkv", "webm"),
                        ),
                        title = "",
                        selectDirectory = false,
                    )
                    if (file != null) {
                        onVideoPathChange(file.absolutePathString())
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
            text = if (videoPath.isEmpty()) {
                stringResource(Res.string.no_video_selected)
            } else {
                videoPath.substringAfterLast('/').substringAfterLast('\\')
            },
            style = AppTheme.typography.caption,
            color = if (videoPath.isEmpty()) {
                AppTheme.colors.onSurface.copy(alpha = 0.6f)
            } else {
                AppTheme.colors.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.Default.Videocam,
            contentDescription = null,
            tint = AppTheme.colors.primary,
        )
    }
}
