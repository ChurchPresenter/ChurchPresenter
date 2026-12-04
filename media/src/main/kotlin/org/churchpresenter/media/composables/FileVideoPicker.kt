package org.churchpresenter.media.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import org.churchpresenter.theme.AppShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Videocam
import org.churchpresenter.hosanna.composables.icon.Icon
import androidx.compose.material3.MaterialTheme
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.no_video_selected
import org.churchpresenter.strings.generated.resources.video_files_filter
import kotlinx.coroutines.launch
import org.churchpresenter.sharedui.filechooser.FileChooser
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
                            FileNameExtensionFilter(videoFilesFilterStr, "mp4", "mov", "avi", "mkv", "webm")
                        ),
                        title = "",
                        selectDirectory = false
                    )
                    if (file != null) {
                        onVideoPathChange(file.absolutePathString())
                    }
                }
            }
            .background(
                color = MaterialTheme.colorScheme.surface,
                shape = AppShape(4.dp)
            )
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline,
                shape = AppShape(4.dp)
            )
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (videoPath.isEmpty()) {
                stringResource(Res.string.no_video_selected)
            } else {
                videoPath.substringAfterLast('/').substringAfterLast('\\')
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (videoPath.isEmpty())
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            else
                MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Default.Videocam,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
    }
}
