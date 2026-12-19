package org.churchpresenter.media.viewmodel

import org.jetbrains.skia.Image as SkiaImage
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.churchpresenter.media.data.StockMediaClient

enum class StockSearchError { INVALID_KEY, RATE_LIMITED, NETWORK_ERROR, FAILURE }
enum class StockDownloadError { NETWORK_ERROR, FAILURE }

/**
 * Owned by [org.churchpresenter.app.churchpresenter.dialogs.StockMediaBrowserDialog] only —
 * one instance per source tab (Pexels/Pixabay), created fresh each time the dialog opens and
 * disposed when it closes. The API key is passed in at call time (not held in the constructor)
 * since the dialog lets the user edit the key live while it's open.
 */
class StockMediaViewModel(
    private val mediaType: StockMediaClient.StockMediaType,
    private val source: StockMediaClient.StockSource,
) {
    private val viewModelScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    var query by mutableStateOf("")
    var isLoading by mutableStateOf(false)
        private set
    var items: List<StockMediaClient.StockMediaItem> by mutableStateOf(emptyList())
        private set
    var searchError by mutableStateOf<StockSearchError?>(null)
        private set
    var downloadingId by mutableStateOf<String?>(null)
        private set
    var downloadError by mutableStateOf<StockDownloadError?>(null)
        private set

    // Decoded thumbnails by URL, kept for the dialog's life: the grid drops a tile that scrolls
    // away, and without this every scroll back downloaded and decoded it again.
    private val thumbnails = mutableStateMapOf<String, ImageBitmap>()

    /** The decoded thumbnail at [url], or null until [loadThumbnail] has fetched it. */
    fun thumbnail(url: String): ImageBitmap? = thumbnails[url]

    /** Fetches and decodes the thumbnail at [url] off the event thread, once. */
    suspend fun loadThumbnail(url: String) {
        if (url in thumbnails) return
        val bytes = StockMediaClient.fetchThumbnailBytes(url) ?: return
        val bitmap = withContext(Dispatchers.IO) {
            try {
                SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
            } catch (_: Exception) {
                null
            }
        } ?: return
        thumbnails[url] = bitmap
    }

    private var currentPage = 1
    var hasMore by mutableStateOf(false)
        private set

    // Guards against overlapping searches: without cancelling the prior job, submitting a new
    // query while an older one is still in flight lets whichever network response arrives last
    // win, regardless of which query is actually current — a fast second search can be overwritten
    // by a slow first one that resolves after it.
    private var searchJob: Job? = null

    fun search(apiKey: String) {
        if (apiKey.isBlank() || query.isBlank()) return
        currentPage = 1
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            isLoading = true
            searchError = null
            when (val outcome = StockMediaClient.search(source, apiKey, mediaType, query, currentPage)) {
                is StockMediaClient.SearchOutcome.Success -> {
                    items = outcome.items.distinctBy { it.id }
                    hasMore = outcome.hasMore
                }
                StockMediaClient.SearchOutcome.InvalidKey -> searchError = StockSearchError.INVALID_KEY
                StockMediaClient.SearchOutcome.RateLimited -> searchError = StockSearchError.RATE_LIMITED
                StockMediaClient.SearchOutcome.NetworkError -> searchError = StockSearchError.NETWORK_ERROR
                StockMediaClient.SearchOutcome.Failure -> searchError = StockSearchError.FAILURE
            }
            isLoading = false
        }
    }

    fun loadMore(apiKey: String) {
        val missingInput = apiKey.isBlank() || query.isBlank()
        if (missingInput || isLoading || !hasMore) return
        val nextPage = currentPage + 1
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            isLoading = true
            when (val outcome = StockMediaClient.search(source, apiKey, mediaType, query, nextPage)) {
                is StockMediaClient.SearchOutcome.Success -> {
                    currentPage = nextPage
                    items = (items + outcome.items).distinctBy { it.id }
                    hasMore = outcome.hasMore
                }
                else -> hasMore = false
            }
            isLoading = false
        }
    }

    fun download(item: StockMediaClient.StockMediaItem, onDownloaded: (String) -> Unit) {
        viewModelScope.launch {
            downloadingId = item.id
            downloadError = null
            when (val outcome = StockMediaClient.download(item)) {
                is StockMediaClient.DownloadOutcome.Success -> onDownloaded(outcome.file.absolutePath)
                StockMediaClient.DownloadOutcome.NetworkError -> downloadError = StockDownloadError.NETWORK_ERROR
                StockMediaClient.DownloadOutcome.Failure -> downloadError = StockDownloadError.FAILURE
            }
            downloadingId = null
        }
    }

    fun dispose() {
        viewModelScope.cancel()
    }
}
