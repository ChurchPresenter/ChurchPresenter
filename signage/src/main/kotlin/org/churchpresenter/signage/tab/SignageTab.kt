package org.churchpresenter.signage.tab

import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CloudOff
import org.churchpresenter.hosanna.composables.surface.LocalContentColor
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.widthIn
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import org.churchpresenter.strings.generated.resources.signage_no_screens
import org.churchpresenter.strings.generated.resources.signage_server_off_title
import org.churchpresenter.strings.generated.resources.signage_summary
import org.churchpresenter.strings.generated.resources.tab_signage
import java.io.IOException
import java.nio.file.Path
import java.time.Clock
import kotlinx.coroutines.delay
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.sharedui.utils.UrlOpener
import org.churchpresenter.signage.core.Features
import org.churchpresenter.signage.core.Orientation
import org.churchpresenter.signage.core.PowerAction
import org.churchpresenter.signage.core.ScheduleBlock
import org.churchpresenter.signage.hub.LatestRelease
import org.churchpresenter.signage.hub.PairedScreen
import org.churchpresenter.signage.hub.ScreenLink
import org.churchpresenter.signage.smugmug.SmugMugSite
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.signage_default_name
import org.churchpresenter.strings.generated.resources.signage_message_button
import org.churchpresenter.strings.generated.resources.signage_no_screens_hint
import org.churchpresenter.strings.generated.resources.signage_screens
import org.churchpresenter.strings.generated.resources.signage_server_off
import org.churchpresenter.strings.generated.resources.signage_turn_on_server
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.churchpresenter.theme.spacing28
import org.churchpresenter.theme.spacing36

/**
 * The Signage tab: the lobby screens this ChurchPresenter owns, the ones asking to
 * join, and the playlists they play. Everything it changes is kept by
 * [controller], which goes on running while another tab is selected.
 *
 * @param serverRunning whether the companion server is on; the screens reach ChurchPresenter only
 *   through it.
 * @param onTurnOnServer turns the companion server on.
 * @param desktop the file and folder chooser, file manager and Trash the tab uses.
 * @param smugMugApiKey the SmugMug API key the slideshows read with, this computer's own.
 * @param onSmugMugApiKey saves a SmugMug API key typed into a slideshow's dialog.
 */
@Composable
fun SignageTab(
    controller: SignageController,
    serverRunning: Boolean,
    onTurnOnServer: () -> Unit,
    modifier: Modifier = Modifier,
    desktop: SignageDesktop = remember { SignageDesktop() },
    smugMugApiKey: String = "",
    onSmugMugApiKey: (String) -> Unit = {},
) {
    val folder by controller.state.collectAsState()
    val screens by controller.screens.collectAsState()
    val pending by controller.pending.collectAsState()
    val links by controller.links.collectAsState()
    // Read so the cards offer an update once a newer release is found.
    val latest by controller.controls.latestRelease.collectAsState()
    var largePreview by remember { mutableStateOf<String?>(null) }
    var writingMessage by remember { mutableStateOf(false) }
    // One set for the tab's life, so a card whose screen did not change is skipped on recomposition.
    val actions = remember(controller) { screenActions(controller) { largePreview = it } }
    // Only while the tab is showing: look for a player update now and daily, and ask for pictures.
    LaunchedEffect(controller) {
        while (true) {
            controller.controls.checkForUpdates()
            delay(UPDATE_CHECK_MS)
        }
    }
    LaunchedEffect(controller, largePreview) {
        while (true) {
            controller.controls.requestPreviews(largePreview)
            delay(PREVIEW_EVERY_MS)
        }
    }
    val folderActions = folderActions(controller, desktop, smugMugApiKey, onSmugMugApiKey)
    val messageTargets = targets(screens, links, controller)
    // No Surface sits under the tab, so text that names no colour would otherwise be drawn black.
    CompositionLocalProvider(LocalContentColor provides AppTheme.colors.onSurface) {
        Column(modifier = modifier.fillMaxSize()) {
            SignageHeader(
                summary = stringResource(
                    Res.string.signage_summary,
                    screens.count { links[it.id] != null },
                    screens.size,
                    folder.playlists.size,
                ),
                canMessage = messageTargets.isNotEmpty(),
                onMessage = { writingMessage = true },
                addMenu = { AddPlaylistMenu(folder, folderActions) },
            )
            HorizontalDivider(color = AppTheme.colors.outlineVariant)
            Column(
                modifier = Modifier.fillMaxSize().padding(
                    start = spacing16, end = spacing16, top = spacing12, bottom = spacing08,
                ),
                verticalArrangement = Arrangement.spacedBy(spacing12),
            ) {
                if (!serverRunning) ServerOffBanner(onTurnOnServer)
                val message = folder.settings.message
                if (message != null && message.showsAt(System.currentTimeMillis())) {
                    ActiveMessageCard(
                        message,
                        messageTargets,
                        onEdit = { writingMessage = true },
                        onClear = { controller.setMessage(null) },
                    )
                }
                val lookingSinceMs = remember(serverRunning) { System.currentTimeMillis() }
                Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(spacing16)) {
                    val defaultName = stringResource(Res.string.signage_default_name, screens.size + 1)
                    ScreensColumn(
                        screens = screens.map { screen ->
                            val link = links[screen.id]
                            val offer = latest?.let { controller.controls.offerFor(screen, link) }
                            ScreenRowState(screen, link, folder, offer, lookingSinceMs)
                        },
                        pendingCards = {
                            HeldScreenCards(controller.holds)
                            pending.forEach { player ->
                                PendingScreenCard(
                                    player = player,
                                    onApprove = { controller.controls.approve(player.playerId, defaultName) },
                                    onDecline = { controller.controls.reject(player.playerId) },
                                )
                            }
                        },
                        actions = actions,
                        modifier = Modifier.weight(SCREENS_WEIGHT).fillMaxSize(),
                    )
                    SignageFolderPanel(
                        state = folder,
                        actions = folderActions,
                        modifier = Modifier.weight(1f).fillMaxSize(),
                    )
                }
            }
        }
        if (writingMessage) {
            ScreenMessageDialog(
                current = folder.settings.message?.takeIf { it.showsAt(System.currentTimeMillis()) },
                screens = messageTargets,
                onShow = controller::setMessage,
                onDismiss = { writingMessage = false },
            )
        }
    }
}

/** The tab's one header: what it is, how the screens stand, and every action that is not a row's own. */
@Composable
private fun SignageHeader(
    summary: String,
    canMessage: Boolean,
    onMessage: () -> Unit,
    addMenu: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing16, vertical = spacing12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing12),
    ) {
        KindTile(TileKind.SCREEN, size = 38.dp)
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(Res.string.tab_signage),
                style = AppTheme.typography.title,
                fontWeight = FontWeight.Bold,
            )
            Text(
                summary,
                style = AppTheme.typography.caption,
                color = AppTheme.colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        SignageHelpButton()
        StandardButton(
            text = stringResource(Res.string.signage_message_button),
            onClick = onMessage,
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
            icon = rememberVectorPainter(Icons.Filled.Campaign),
            enabled = canMessage,
        )
        addMenu()
    }
}

/** What a screen card's controls do, through [controller]; [onPreviewOpen] says which picture is open big. */
private fun screenActions(controller: SignageController, onPreviewOpen: (String?) -> Unit) = ScreenActions(
        onPlay = controller::play,
        onIdentify = { controller.controls.identify(it) },
        onRename = controller.controls::rename,
        onRemove = controller::remove,
        onWipe = controller::wipe,
        onUpdate = controller.controls::update,
        onPreviewOpen = onPreviewOpen,
        onTestWebPages = { controller.controls.testWebPages(it) },
        onSchedule = controller.plans::setSchedule,
        onOrientation = controller.plans::setOrientation,
        onKioskPin = controller.plans::setKioskPin,
        onGesture = controller.plans::setGesture,
        onPower = { id, action -> controller.power.run(id, action) },
        onTv = { id, on -> controller.power.tv(id, on) },
    )

/** What the playlist panel and the Add menu do, through [controller]. */
private fun folderActions(
    controller: SignageController,
    desktop: SignageDesktop,
    smugMugApiKey: String,
    onSmugMugApiKey: (String) -> Unit,
) = FolderActions(
    desktop = desktop,
    onAddLink = controller.added::addLink,
    onAddFile = controller.added::addFile,
    onAddFolder = controller.added::addFolder,
    onRemove = controller.added::remove,
    onAddRotation = controller.added::addRotation,
    onEditRotation = controller.added::updateRotation,
    onEditLink = controller.added::updateLink,
    onEditFile = controller.added::updateFile,
    onEditFolder = controller.added::updateFolder,
    onLocate = controller.added::locate,
    onSaveSmugMug = controller.slideshows::save,
    onPickNewPhotos = controller.slideshows::pickNewPhotos,
    smugMug = SmugMugAccess(smugMugApiKey, onSmugMugApiKey, controller.slideshows::lookUp),
)

/** A paired screen a message can go to; [canShow] is false when its player is too old to show one. */
data class MessageTarget(val id: String, val name: String, val canShow: Boolean)

/** Every paired screen as a message target, and whether its player can show one. */
private fun targets(
    screens: List<PairedScreen>,
    links: Map<String, ScreenLink>,
    controller: SignageController,
): List<MessageTarget> = screens.map { screen ->
    val features = links[screen.id]?.features?.takeIf { it.isNotEmpty() } ?: controller.features.of(screen.id)
    // A screen never heard from yet is offered: it may well be new enough.
    MessageTarget(screen.id, screen.name, canShow = features.isEmpty() || Features.MESSAGE in features)
}

/** One screen as its card shows it: what it is, its connection, and the playlists it can play. */
internal data class ScreenRowState(
    val screen: PairedScreen,
    val link: ScreenLink?,
    val folder: SignageFolderState,
    /** The player release this screen can be updated to now, if any. */
    val offer: LatestRelease? = null,
    /** When ChurchPresenter began looking for its screens: the server started, or the tab opened. */
    val lookingSinceMs: Long = 0L,
)

/** What the folder panel's controls do. */
internal class FolderActions(
    val desktop: SignageDesktop,
    val onAddLink: (NewLink) -> Unit = {},
    val onAddFile: (Path) -> Unit = {},
    val onAddFolder: (Path) -> Unit = {},
    val onRemove: (id: String) -> Unit = {},
    val onAddRotation: (name: String, steps: List<RotationStep>) -> Unit = { _, _ -> },
    val onEditRotation: (id: String, name: String, steps: List<RotationStep>) -> Unit = { _, _, _ -> },
    val onEditLink: (id: String, link: NewLink) -> Unit = { _, _ -> },
    /** Renames a file playlist, and plays a copy of the file chosen, if one was. */
    val onEditFile: (id: String, name: String, file: Path?) -> Unit = { _, _, _ -> },
    /** Renames a folder playlist and sets its seconds per picture; plays the folder chosen instead, if one was. */
    val onEditFolder: (id: String, name: String, pictureSeconds: Int, folder: Path?) -> Unit = { _, _, _, _ -> },
    /** Where a playlist's copy is on this computer, to open it in the file manager. */
    val onLocate: (id: String) -> Path? = { null },
    /** Adds a SmugMug slideshow, or saves one edited under its id. */
    val onSaveSmugMug: (SmugMugPlaylist) -> Unit = {},
    /** Has a SmugMug slideshow pick a new set of photos now. */
    val onPickNewPhotos: (id: String) -> Unit = {},
    val smugMug: SmugMugAccess = SmugMugAccess(),
    /** What a slideshow's "picked at" time is read against: this computer's clock and zone. */
    val clock: Clock = Clock.systemDefaultZone(),
)

/**
 * What the SmugMug dialog needs of the app: this computer's API key and where to save it, a lookup of
 * a site's account, and a way to open SmugMug's page for a key.
 */
internal class SmugMugAccess(
    val apiKey: String = "",
    val onApiKey: (String) -> Unit = {},
    val lookUp: suspend (site: String, key: String) -> SmugMugSite = { _, _ -> throw IOException("No lookup") },
    val openUrl: (String) -> Unit = { UrlOpener.launch(it) },
)

/**
 * What the tab asks of the computer itself: the chooser for a file or a folder, the file manager,
 * and whether it has a Trash. Kept apart so a test can answer instead. Each blocking call is made
 * off the event thread.
 */
class SignageDesktop(
    val fileChooser: FileChooser = FileChooser.platformInstance,
    val openFolder: (Path) -> Unit = { UrlOpener.launch(it.toString()) },
    val canTrash: () -> Boolean = SignageTrash::canTrash,
)

/** What a screen card's controls do, each given the screen's id. */
internal class ScreenActions(
    val onPlay: (String, String) -> Unit,
    val onIdentify: (String) -> Unit,
    val onRename: (String, String) -> Unit,
    /** Factory reset: the screen deletes everything, forgets this ChurchPresenter and leaves the list. */
    val onRemove: (String) -> Unit,
    val onWipe: (String) -> Unit = {},
    val onUpdate: (String) -> Unit = {},
    /** A screen's picture opened big, or null when it is closed: that screen is asked for a sharper one. */
    val onPreviewOpen: (String?) -> Unit = {},
    /** Has the screen test how smoothly it shows web pages. */
    val onTestWebPages: (String) -> Unit = {},
    /** Replaces a screen's weekly schedule. */
    val onSchedule: (String, List<ScheduleBlock>) -> Unit = { _, _ -> },
    /** How a screen is mounted. */
    val onOrientation: (String, Orientation) -> Unit = { _, _ -> },
    /** Sets a screen's touchscreen PIN, or removes it with null. */
    val onKioskPin: (String, String?) -> Unit = { _, _ -> },
    /** Whether holding a screen's corner switches to a touch page, and to which playlist. */
    val onGesture: (String, Boolean, String?) -> Unit = { _, _, _ -> },
    /** Restarts or shuts down a screen's machine. */
    val onPower: (String, PowerAction) -> Unit = { _, _ -> },
    /** Turns a screen's TV on or to standby now. */
    val onTv: (String, Boolean) -> Unit = { _, _ -> },
)

@Composable
private fun ScreensColumn(
    screens: List<ScreenRowState>,
    pendingCards: @Composable () -> Unit,
    actions: ScreenActions,
    modifier: Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing08)) {
        CountedHeading(stringResource(Res.string.signage_screens), screens.size.takeIf { it > 0 })
        LazyColumn(verticalArrangement = Arrangement.spacedBy(spacing10), modifier = Modifier.fillMaxSize()) {
            item { Column(verticalArrangement = Arrangement.spacedBy(spacing10)) { pendingCards() } }
            items(screens, key = { it.screen.id }) { row -> ScreenCard(row, actions) }
            if (screens.isEmpty()) item { NoScreens() }
        }
    }
}

@Composable
private fun NoScreens() {
    val shape = AppTheme.shapes.l
    Column(
        modifier = Modifier.fillMaxWidth()
            .dashedBorder(AppTheme.colors.outlineVariant, shape)
            .padding(horizontal = spacing28, vertical = spacing36),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        KindTile(TileKind.SCREEN, size = 56.dp)
        Text(
            stringResource(Res.string.signage_no_screens),
            style = AppTheme.typography.title,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = spacing06),
        )
        Text(
            stringResource(Res.string.signage_no_screens_hint),
            style = AppTheme.typography.body,
            color = AppTheme.colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 420.dp),
        )
    }
}

/** A dashed edge round an empty place: something goes here, nothing is there yet. */
private fun Modifier.dashedBorder(color: Color, shape: Shape): Modifier = drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    drawOutline(
        outline,
        color = color,
        style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH, DASH))),
    )
}

@Composable
private fun ServerOffBanner(onTurnOnServer: () -> Unit) {
    TintedBanner(
        icon = Icons.Filled.CloudOff,
        color = AppTheme.colors.warning,
        title = {
            Text(
                stringResource(Res.string.signage_server_off_title),
                style = AppTheme.typography.body,
                fontWeight = FontWeight.Bold,
            )
        },
        hint = stringResource(Res.string.signage_server_off),
    ) {
        StandardButton(
            text = stringResource(Res.string.signage_turn_on_server),
            onClick = onTurnOnServer,
        )
    }
}

private const val DASH = 10f
private const val SCREENS_WEIGHT = 1.4f
private const val PREVIEW_EVERY_MS = 5_000L
private const val UPDATE_CHECK_MS = 24 * 60 * 60 * 1000L
