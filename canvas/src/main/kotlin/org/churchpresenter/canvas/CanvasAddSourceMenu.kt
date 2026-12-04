package org.churchpresenter.canvas

import org.churchpresenter.hosanna.composables.field.MenuDivider
import org.churchpresenter.hosanna.composables.field.MenuHeader
import org.churchpresenter.hosanna.composables.field.MenuItem
import org.churchpresenter.hosanna.composables.field.Menu
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.button.IconButton
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.scene.SceneSource
import org.churchpresenter.core.models.scene.SourceTransform
import org.churchpresenter.icons.generated.resources.ic_add
import org.churchpresenter.icons.generated.resources.ic_layer_bible
import org.churchpresenter.icons.generated.resources.ic_layer_browser
import org.churchpresenter.icons.generated.resources.ic_layer_camera
import org.churchpresenter.icons.generated.resources.ic_layer_clock
import org.churchpresenter.icons.generated.resources.ic_layer_color
import org.churchpresenter.icons.generated.resources.ic_layer_image
import org.churchpresenter.icons.generated.resources.ic_layer_ndi
import org.churchpresenter.icons.generated.resources.ic_layer_omt
import org.churchpresenter.icons.generated.resources.ic_layer_qr
import org.churchpresenter.icons.generated.resources.ic_layer_screen
import org.churchpresenter.icons.generated.resources.ic_layer_text
import org.churchpresenter.icons.generated.resources.ic_layer_video
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.canvas_add_source
import org.churchpresenter.strings.generated.resources.canvas_layer_group_content
import org.churchpresenter.strings.generated.resources.canvas_layer_group_live
import org.churchpresenter.strings.generated.resources.canvas_layer_group_sources
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.util.UUID
import org.churchpresenter.icons.generated.resources.Res as IconRes

/* The Canvas tab's Add source button and its menu of layer kinds, in three groups. */

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CanvasTabScope.AddSourceButton(sceneViewModel: SceneViewModel) {
    var showAddMenu by remember { mutableStateOf(false) }

    Box {
        val scheme = MaterialTheme.colorScheme
        TooltipArea(
            tooltip = {
                Surface(
                    color = scheme.inverseSurface,
                    shape = MaterialTheme.shapes.extraSmall,
                    tonalElevation = 4.dp,
                ) {
                    Text(
                        stringResource(Res.string.canvas_add_source),
                        color = scheme.inverseOnSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            tooltipPlacement = TooltipPlacement.ComponentRect(
                anchor = Alignment.BottomCenter,
                offset = DpOffset(0.dp, 4.dp),
            )
        ) {
            IconButton(
                icon = painterResource(IconRes.drawable.ic_add),
                contentDescription = stringResource(Res.string.canvas_add_source),
                onClick = { showAddMenu = true; activeTool = "select" },
                size = IconButtonSize.Small,
                hierarchy = ButtonHierarchy.Tertiary,
            )
        }

        Menu(
            expanded = showAddMenu,
            onDismiss = { showAddMenu = false },
            width = ADD_MENU_WIDTH,
            maxHeight = ADD_MENU_MAX_HEIGHT,
        ) {
            val groups = sourceNames.newSourceGroups()
            groups.forEachIndexed { index, group ->
                MenuHeader(stringResource(group.title))
                group.items.forEach { item ->
                    MenuItem(
                        label = item.label,
                        leadingIcon = painterResource(item.icon),
                        onClick = {
                            showAddMenu = false
                            sceneViewModel.addSource(item.make(UUID.randomUUID().toString()))
                        },
                    )
                }
                if (index < groups.lastIndex) MenuDivider()
            }
        }
    }
}

/** One kind of layer the menu adds: its label -- also the new layer's name -- its icon, and the layer. */
internal class NewSourceItem(val label: String, val icon: DrawableResource, val make: (id: String) -> SceneSource)

/** A titled group of the menu's layer kinds. */
internal class NewSourceGroup(val title: StringResource, val items: List<NewSourceItem>)

/** The Add layer menu's groups, in order: what you place, what shows live information, and live feeds. */
internal fun CanvasSourceNames.newSourceGroups(): List<NewSourceGroup> = listOf(
    NewSourceGroup(
        Res.string.canvas_layer_group_content,
        listOf(
            NewSourceItem(strImage, IconRes.drawable.ic_layer_image) { id ->
                SceneSource.ImageSource(
                    id = id, name = strImage, filePath = "", transform = SourceTransform(width = HALF, height = HALF),
                )
            },
            NewSourceItem(strText, IconRes.drawable.ic_layer_text) { id ->
                SceneSource.TextSource(
                    id = id, name = strText,
                    transform = SourceTransform(x = QUARTER, y = TEXT_TOP, width = HALF, height = TEXT_HEIGHT),
                )
            },
            NewSourceItem(strColor, IconRes.drawable.ic_layer_color) { id ->
                SceneSource.ColorSource(id = id, name = strColor, transform = SourceTransform())
            },
            NewSourceItem(strVideo, IconRes.drawable.ic_layer_video) { id ->
                SceneSource.VideoSource(id = id, name = strVideo, filePath = "", transform = SourceTransform())
            },
        ),
    ),
    NewSourceGroup(
        Res.string.canvas_layer_group_live,
        listOf(
            NewSourceItem(strTimer, IconRes.drawable.ic_layer_clock) { id ->
                SceneSource.ClockSource(
                    id = id, name = strTimer, transform = SourceTransform(width = TIMER_WIDTH, height = TIMER_HEIGHT),
                )
            },
            NewSourceItem(strQrCode, IconRes.drawable.ic_layer_qr) { id ->
                SceneSource.QRCodeSource(
                    id = id, name = strQrCode, transform = SourceTransform(width = QR_SIDE, height = QR_SIDE),
                )
            },
            NewSourceItem(strBible, IconRes.drawable.ic_layer_bible) { id ->
                SceneSource.BibleSource(
                    id = id, name = strBible,
                    transform = SourceTransform(x = INSET, y = BIBLE_TOP, width = WIDE, height = BIBLE_HEIGHT),
                )
            },
            NewSourceItem(strBrowser, IconRes.drawable.ic_layer_browser) { id ->
                SceneSource.BrowserSource(
                    id = id, name = strBrowser, url = "http://www.",
                    transform = SourceTransform(x = INSET, y = INSET, width = WIDE, height = WIDE),
                )
            },
        ),
    ),
    NewSourceGroup(
        Res.string.canvas_layer_group_sources,
        listOf(
            NewSourceItem(strCamera, IconRes.drawable.ic_layer_camera) { id ->
                SceneSource.CameraSource(id = id, name = strCamera, transform = SourceTransform())
            },
            NewSourceItem(strScreenCapture, IconRes.drawable.ic_layer_screen) { id ->
                SceneSource.ScreenCaptureSource(id = id, name = strScreenCapture, transform = SourceTransform())
            },
            NewSourceItem(strNdi, IconRes.drawable.ic_layer_ndi) { id ->
                SceneSource.NdiSource(id = id, name = strNdi, transform = SourceTransform())
            },
            NewSourceItem(strOmt, IconRes.drawable.ic_layer_omt) { id ->
                SceneSource.OmtSource(id = id, name = strOmt, transform = SourceTransform())
            },
        ),
    ),
)

/** Every entry of the menu, in order, as its label and the layer it adds under a given id. */
internal fun CanvasSourceNames.newSourceItems(): List<Pair<String, (id: String) -> SceneSource>> =
    newSourceGroups().flatMap { group -> group.items.map { it.label to it.make } }

private val ADD_MENU_WIDTH = 244.dp
private val ADD_MENU_MAX_HEIGHT = 560.dp
private const val HALF = 0.5f
private const val QUARTER = 0.25f
private const val TEXT_TOP = 0.4f
private const val TEXT_HEIGHT = 0.2f
private const val TIMER_WIDTH = 0.4f
private const val TIMER_HEIGHT = 0.15f
private const val QR_SIDE = 0.2f
private const val INSET = 0.1f
private const val WIDE = 0.8f
private const val BIBLE_TOP = 0.2f
private const val BIBLE_HEIGHT = 0.6f
