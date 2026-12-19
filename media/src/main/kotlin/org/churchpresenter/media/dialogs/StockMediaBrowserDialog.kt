package org.churchpresenter.media.dialogs

import org.churchpresenter.hosanna.composables.model.ButtonIntent
import androidx.compose.foundation.layout.BoxScope
import org.churchpresenter.strings.generated.resources.save
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.VerticalScrollbar
import org.churchpresenter.hosanna.composables.navigation.TabRow
import org.churchpresenter.hosanna.composables.model.ProgressSpinnerSize
import org.churchpresenter.hosanna.composables.progress.ProgressSpinner
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.button.IconButton
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import org.churchpresenter.sharedui.utils.OwnedDialogWindow
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.stock_photo_browse_photos_title
import org.churchpresenter.strings.generated.resources.stock_photo_browse_videos_title
import org.churchpresenter.strings.generated.resources.stock_photo_browse_tooltip
import org.churchpresenter.strings.generated.resources.stock_photo_download_error_generic
import org.churchpresenter.strings.generated.resources.stock_photo_download_error_network
import org.churchpresenter.strings.generated.resources.stock_photo_error_generic
import org.churchpresenter.strings.generated.resources.stock_photo_error_invalid_key
import org.churchpresenter.strings.generated.resources.stock_photo_error_network
import org.churchpresenter.strings.generated.resources.stock_photo_error_rate_limited
import org.churchpresenter.strings.generated.resources.stock_photo_get_key
import org.churchpresenter.strings.generated.resources.stock_photo_get_key_hint
import org.churchpresenter.strings.generated.resources.stock_photo_hide_key
import org.churchpresenter.strings.generated.resources.stock_photo_key_required_hint
import org.churchpresenter.strings.generated.resources.stock_photo_load_more
import org.churchpresenter.strings.generated.resources.stock_photo_no_results
import org.churchpresenter.strings.generated.resources.stock_photo_pexels_key_label
import org.churchpresenter.strings.generated.resources.stock_photo_pixabay_key_label
import org.churchpresenter.strings.generated.resources.stock_photo_search_placeholder_photo
import org.churchpresenter.strings.generated.resources.stock_photo_search_placeholder_video
import org.churchpresenter.strings.generated.resources.stock_photo_show_key
import org.churchpresenter.strings.generated.resources.stock_photo_source_pexels
import org.churchpresenter.strings.generated.resources.stock_photo_source_pixabay
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.theme.ProvideUiScale
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.media.data.StockMediaClient
import org.churchpresenter.media.viewmodel.StockDownloadError
import org.churchpresenter.media.viewmodel.StockMediaViewModel
import org.churchpresenter.media.viewmodel.StockSearchError
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.sharedui.composables.CopyLinkIconButton
import org.churchpresenter.sharedui.utils.SystemClipboard
import org.churchpresenter.sharedui.utils.UrlOpener
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing20

private const val HALF_WIDTH = 0.5f
private const val THUMB_ASPECT_W = 4f
private const val THUMB_ASPECT_H = 3f

/** The browser's window title and search placeholder, which name what it browses. */
internal fun stockBrowserText(mediaType: StockMediaClient.StockMediaType): Pair<StringResource, StringResource> =
    if (mediaType == StockMediaClient.StockMediaType.PHOTO) {
        Res.string.stock_photo_browse_photos_title to Res.string.stock_photo_search_placeholder_photo
    } else {
        Res.string.stock_photo_browse_videos_title to Res.string.stock_photo_search_placeholder_video
    }

/**
 * Lets the user search Pexels/Pixabay and download a photo or video directly into
 * the background file pickers. Each source gets its own tab with its own API key
 * field and search results, backed by its own [StockMediaViewModel] so switching
 * tabs preserves each source's search state.
 */
@Composable
fun StockMediaBrowserDialog(
    mediaType: StockMediaClient.StockMediaType,
    pexelsApiKey: String,
    onPexelsApiKeyChange: (String) -> Unit,
    pixabayApiKey: String,
    onPixabayApiKeyChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onMediaDownloaded: (filePath: String) -> Unit
) {
    val pexelsViewModel = remember { StockMediaViewModel(mediaType, StockMediaClient.StockSource.PEXELS) }
    val pixabayViewModel = remember { StockMediaViewModel(mediaType, StockMediaClient.StockSource.PIXABAY) }
    DisposableEffect(Unit) {
        onDispose {
            pexelsViewModel.dispose()
            pixabayViewModel.dispose()
        }
    }

    var selectedTab by remember { mutableStateOf(0) }

    val (titleRes, searchPlaceholderRes) = stockBrowserText(mediaType)

    val onDownloadedAndClose: (String) -> Unit = { path ->
        onMediaDownloaded(path)
        onDismiss()
    }

    val mainWindowState = LocalMainWindowState.current
    val dialogState = rememberCenteredDialogState(mainWindowState, 1100.dp, 800.dp)

    OwnedDialogWindow(
        onCloseRequest = onDismiss,
        state = dialogState,
        title = stringResource(titleRes),
        resizable = true
    ) {
        ProvideUiScale {
            StockMediaBrowserDialogContent(
                titleRes = titleRes,
                searchPlaceholderRes = searchPlaceholderRes,
                pexelsViewModel = pexelsViewModel,
                pixabayViewModel = pixabayViewModel,
                pexelsApiKey = pexelsApiKey,
                onPexelsApiKeyChange = onPexelsApiKeyChange,
                pixabayApiKey = pixabayApiKey,
                onPixabayApiKeyChange = onPixabayApiKeyChange,
                selectedTab = selectedTab,
                onSelectedTabChange = { selectedTab = it },
                onDismiss = onDismiss,
                onDownloadedAndClose = onDownloadedAndClose,
            )
        }
    }
}

@Composable
internal fun StockMediaBrowserDialogContent(
    titleRes: StringResource,
    searchPlaceholderRes: StringResource,
    pexelsViewModel: StockMediaViewModel,
    pixabayViewModel: StockMediaViewModel,
    pexelsApiKey: String,
    onPexelsApiKeyChange: (String) -> Unit,
    pixabayApiKey: String,
    onPixabayApiKeyChange: (String) -> Unit,
    selectedTab: Int,
    onSelectedTabChange: (Int) -> Unit,
    onDismiss: () -> Unit,
    onDownloadedAndClose: (String) -> Unit,
    /**
     * How the "Get a free key" link is opened. A parameter so a test can watch it instead of
     * launching the machine's browser: [UrlOpener.open] falls back to the OS's own open command
     * when AWT declines, which a headless test JVM does not stop -- clicking the link under test
     * really did open pexels.com on macOS.
     */
    openUrl: (String) -> Unit = { UrlOpener.launch(it) },
    /** How the signup address is copied, for the same reason [openUrl] is a parameter. */
    copyText: (String) -> Unit = { SystemClipboard.copy(it) }
) {
        // Typed keys are drafts until Save (or Enter), so a half-typed key never fires a search.
        var pexelsDraft by remember(pexelsApiKey) { mutableStateOf(pexelsApiKey) }
        var pixabayDraft by remember(pixabayApiKey) { mutableStateOf(pixabayApiKey) }
        val unsaved = pexelsDraft.trim() != pexelsApiKey || pixabayDraft.trim() != pixabayApiKey
        val saveKeys = {
            if (pexelsDraft.trim() != pexelsApiKey) onPexelsApiKeyChange(pexelsDraft.trim())
            if (pixabayDraft.trim() != pixabayApiKey) onPixabayApiKeyChange(pixabayDraft.trim())
        }
        Panel(modifier = Modifier.fillMaxSize(), color = AppTheme.colors.surface) {
            Column(modifier = Modifier.fillMaxSize().padding(spacing20)) {
                Text(
                    text = stringResource(titleRes),
                    style = AppTheme.typography.headline,
                    color = AppTheme.colors.onSurface
                )
                Spacer(Modifier.height(12.dp))
                HorizontalDivider()

                TabRow(
                    labels = listOf(
                        stringResource(Res.string.stock_photo_source_pexels),
                        stringResource(Res.string.stock_photo_source_pixabay),
                    ),
                    selectedIndex = selectedTab,
                    onSelect = onSelectedTabChange,
                )
                Spacer(Modifier.height(12.dp))

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (selectedTab == 0) {
                        StockSourcePane(
                            viewModel = pexelsViewModel,
                            apiKey = pexelsApiKey,
                            draftKey = pexelsDraft,
                            onDraftKeyChange = { pexelsDraft = it },
                            onSaveKey = saveKeys,
                            keyLabel = stringResource(Res.string.stock_photo_pexels_key_label),
                            sourceLabel = stringResource(Res.string.stock_photo_source_pexels),
                            signupUrl = "https://www.pexels.com/api/",
                            searchPlaceholder = stringResource(searchPlaceholderRes),
                            openUrl = openUrl,
                            copyText = copyText,
                            onMediaDownloaded = onDownloadedAndClose
                        )
                    } else {
                        StockSourcePane(
                            viewModel = pixabayViewModel,
                            apiKey = pixabayApiKey,
                            draftKey = pixabayDraft,
                            onDraftKeyChange = { pixabayDraft = it },
                            onSaveKey = saveKeys,
                            keyLabel = stringResource(Res.string.stock_photo_pixabay_key_label),
                            sourceLabel = stringResource(Res.string.stock_photo_source_pixabay),
                            signupUrl = "https://pixabay.com/api/docs/",
                            searchPlaceholder = stringResource(searchPlaceholderRes),
                            openUrl = openUrl,
                            copyText = copyText,
                            onMediaDownloaded = onDownloadedAndClose
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing08, Alignment.End),
                ) {
                    StandardButton(
                        text = stringResource(Res.string.cancel),
                        onClick = onDismiss,
                        hierarchy = ButtonHierarchy.Primary,
                        intent = ButtonIntent.Critical,
                    )
                    StandardButton(
                        text = stringResource(Res.string.save),
                        onClick = saveKeys,
                        hierarchy = ButtonHierarchy.Primary,
                        enabled = unsaved,
                    )
                }
            }
        }
    }

@Composable
private fun StockSourcePane(
    viewModel: StockMediaViewModel,
    apiKey: String,
    draftKey: String,
    onDraftKeyChange: (String) -> Unit,
    onSaveKey: () -> Unit,
    keyLabel: String,
    sourceLabel: String,
    signupUrl: String,
    searchPlaceholder: String,
    openUrl: (String) -> Unit,
    copyText: (String) -> Unit,
    onMediaDownloaded: (filePath: String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        ApiKeyField(
            modifier = Modifier.fillMaxWidth(HALF_WIDTH),
            label = keyLabel,
            value = draftKey,
            onValueChange = onDraftKeyChange,
            onSave = onSaveKey,
            signupUrl = signupUrl,
            openUrl = openUrl,
            copyText = copyText,
        )
        Spacer(Modifier.height(12.dp))

        if (apiKey.isBlank()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(Res.string.stock_photo_key_required_hint, sourceLabel),
                    style = AppTheme.typography.body,
                    color = AppTheme.colors.onSurface.copy(alpha = 0.7f)
                )
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                TextField(
                    value = viewModel.query,
                    onValueChange = { viewModel.query = it },
                    placeholder = searchPlaceholder,
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { viewModel.search(apiKey) })
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    icon = Icons.Default.Search,
                    contentDescription = searchPlaceholder,
                    onClick = { viewModel.search(apiKey) },
                    hierarchy = ButtonHierarchy.Tertiary,
                )
            }
            Spacer(Modifier.height(12.dp))

            StockPaneErrors(viewModel)

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    viewModel.isLoading && viewModel.items.isEmpty() -> {
                        ProgressSpinner(modifier = Modifier.align(Alignment.Center), size = ProgressSpinnerSize.Regular)
                    }
                    viewModel.items.isEmpty() && viewModel.query.isNotBlank() && !viewModel.isLoading -> {
                        Text(
                            text = stringResource(Res.string.stock_photo_no_results),
                            modifier = Modifier.align(Alignment.Center),
                            color = AppTheme.colors.onSurface.copy(alpha = 0.6f)
                        )
                    }
                    else -> StockResultsGrid(
                        viewModel = viewModel,
                        onLoadMore = { viewModel.loadMore(apiKey) },
                        onMediaDownloaded = onMediaDownloaded,
                    )
                }
            }
        }
    }
}

/** The results, a thumbnail per item, with Load more under them while the source has more. */
@Composable
private fun BoxScope.StockResultsGrid(
    viewModel: StockMediaViewModel,
    onLoadMore: () -> Unit,
    onMediaDownloaded: (filePath: String) -> Unit,
) {
    val gridState = rememberLazyGridState()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(160.dp),
        horizontalArrangement = Arrangement.spacedBy(spacing08),
        verticalArrangement = Arrangement.spacedBy(spacing08),
        state = gridState,
        modifier = Modifier.fillMaxSize().padding(end = SCROLLBAR_ROOM),
    ) {
        items(viewModel.items, key = { it.id }) { item ->
            StockMediaThumbnail(
                item = item,
                bitmap = viewModel.thumbnail(item.thumbnailUrl),
                loadThumbnail = { viewModel.loadThumbnail(item.thumbnailUrl) },
                isDownloading = viewModel.downloadingId == item.id,
                onDownload = { viewModel.download(item, onMediaDownloaded) },
            )
        }
        if (viewModel.hasMore) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(modifier = Modifier.fillMaxWidth().padding(spacing12), contentAlignment = Alignment.Center) {
                    if (viewModel.isLoading) {
                        ProgressSpinner(size = ProgressSpinnerSize.Inline)
                    } else {
                        StandardButton(
                            text = stringResource(Res.string.stock_photo_load_more),
                            onClick = onLoadMore,
                            hierarchy = ButtonHierarchy.Tertiary,
                        )
                    }
                }
            }
        }
    }
    VerticalScrollbar(
        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
        adapter = rememberScrollbarAdapter(gridState),
    )
}

/** Whatever the last search or download had to say for itself, in the pane's error colour. */
@Composable
private fun StockPaneErrors(viewModel: StockMediaViewModel) {
    viewModel.searchError?.let { error ->
        Text(
            text = stringResource(searchErrorStringRes(error)),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.error
        )
        Spacer(Modifier.height(8.dp))
    }
    viewModel.downloadError?.let { error ->
        val res = if (error == StockDownloadError.NETWORK_ERROR) {
            Res.string.stock_photo_download_error_network
        } else {
            Res.string.stock_photo_download_error_generic
        }
        Text(
            text = stringResource(res),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.error
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun StockMediaThumbnail(
    item: StockMediaClient.StockMediaItem,
    bitmap: ImageBitmap?,
    loadThumbnail: suspend () -> Unit,
    isDownloading: Boolean,
    onDownload: () -> Unit
) {
    LaunchedEffect(item.thumbnailUrl) { loadThumbnail() }

    val downloadTooltip = stringResource(Res.string.stock_photo_browse_tooltip)

    Box(
        modifier = Modifier
            .aspectRatio(THUMB_ASPECT_W / THUMB_ASPECT_H)
            .clip(AppTheme.shapes.chip)
            .background(AppTheme.colors.surfaceVariant)
    ) {
        val loadedBitmap = bitmap
        if (loadedBitmap != null) {
            Image(
                bitmap = loadedBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            ProgressSpinner(modifier = Modifier.align(Alignment.Center), size = ProgressSpinnerSize.Inline)
        }

        if (item.isVideo) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                tint = AppTheme.colors.onScreen,
                modifier = Modifier.align(Alignment.Center).size(32.dp)
            )
        }

        IconButton(
            icon = Icons.Default.Download,
            contentDescription = downloadTooltip,
            onClick = onDownload,
            modifier = Modifier.align(Alignment.BottomEnd).padding(spacing04),
            enabled = !isDownloading,
            loading = isDownloading,
        )
    }
}

private fun searchErrorStringRes(error: StockSearchError): StringResource = when (error) {
    StockSearchError.INVALID_KEY -> Res.string.stock_photo_error_invalid_key
    StockSearchError.RATE_LIMITED -> Res.string.stock_photo_error_rate_limited
    StockSearchError.NETWORK_ERROR -> Res.string.stock_photo_error_network
    StockSearchError.FAILURE -> Res.string.stock_photo_error_generic
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ApiKeyField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onSave: () -> Unit,
    signupUrl: String,
    openUrl: (String) -> Unit,
    copyText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showKey by remember { mutableStateOf(false) }
    val getKeyStr = stringResource(Res.string.stock_photo_get_key)
    val hintStr = stringResource(Res.string.stock_photo_get_key_hint)
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSave() }),
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            trailing = {
                IconButton(
                    icon = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = stringResource(
                            if (showKey) Res.string.stock_photo_hide_key else Res.string.stock_photo_show_key
                        ),
                    onClick = { showKey = !showKey },
                    hierarchy = ButtonHierarchy.Tertiary,
                )
            }
        )
        Spacer(Modifier.width(8.dp))
        Tooltip(text = hintStr) {
            StandardButton(
                text = getKeyStr,
                onClick = { openUrl(signupUrl) },
                hierarchy = ButtonHierarchy.Tertiary,
            )
        }
        // The browser opens on whichever display the OS picks, which on a two-screen setup can be
        // the live output -- so the address is also reachable without it.
        CopyLinkIconButton(url = signupUrl, onCopy = copyText)
    }
}

private val SCROLLBAR_ROOM = 12.dp
