package org.churchpresenter.media.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.churchpresenter.diagnostics.CrashReporter
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException

/**
 * Search and download free stock photos/videos from Pexels and Pixabay for use as
 * presentation backgrounds. Each user supplies their own free API key (entered in
 * Background settings) — no key ships with the app, so no shared rate limit.
 */
object StockMediaClient {

    enum class StockSource { PEXELS, PIXABAY }
    enum class StockMediaType { PHOTO, VIDEO }

    data class StockMediaItem(
        val id: String,
        val source: StockSource,
        val isVideo: Boolean,
        val thumbnailUrl: String,
        val downloadUrl: String,
    )

    sealed interface SearchOutcome {
        data class Success(val items: List<StockMediaItem>, val hasMore: Boolean) : SearchOutcome
        data object InvalidKey : SearchOutcome
        data object RateLimited : SearchOutcome
        data object NetworkError : SearchOutcome
        data object Failure : SearchOutcome
    }

    sealed interface DownloadOutcome {
        data class Success(val file: File) : DownloadOutcome
        data object NetworkError : DownloadOutcome
        data object Failure : DownloadOutcome
    }

    private val json = Json { ignoreUnknownKeys = true }

    private val defaultHttp by lazy {
        HttpClient(CIO) {
            install(HttpTimeout) {
                requestTimeoutMillis = 20_000
                connectTimeoutMillis = 8_000
            }
        }
    }

    private val defaultDownloadDir = File(System.getProperty("user.home"), ".churchpresenter/stock-backgrounds")

    // --- Pexels DTOs ---

    @Serializable
    internal data class PexelsPhotoSrc(val original: String, val large2x: String)

    @Serializable
    internal data class PexelsPhoto(val id: Long, val src: PexelsPhotoSrc)

    @Serializable
    internal data class PexelsPhotoResponse(
        val photos: List<PexelsPhoto> = emptyList(),
        @SerialName("next_page") val nextPage: String? = null,
    )

    @Serializable
    internal data class PexelsVideoFile(
        val link: String,
        val quality: String? = null,
        @SerialName("file_type") val fileType: String? = null,
        val width: Int? = null,
    )

    @Serializable
    internal data class PexelsVideo(
        val id: Long,
        val image: String,
        @SerialName("video_files") val videoFiles: List<PexelsVideoFile> = emptyList(),
    )

    @Serializable
    internal data class PexelsVideoResponse(
        val videos: List<PexelsVideo> = emptyList(),
        @SerialName("next_page") val nextPage: String? = null,
    )

    // --- Pixabay DTOs ---

    @Serializable
    internal data class PixabayPhoto(val id: Long, val previewURL: String, val largeImageURL: String)

    @Serializable
    internal data class PixabayPhotoResponse(
        val hits: List<PixabayPhoto> = emptyList(),
        val totalHits: Int = 0,
    )

    @Serializable
    internal data class PixabayVideoFile(val url: String, val thumbnail: String? = null)

    @Serializable
    internal data class PixabayVideoFiles(
        val large: PixabayVideoFile? = null,
        val medium: PixabayVideoFile? = null,
        val small: PixabayVideoFile? = null,
        val tiny: PixabayVideoFile? = null,
    )

    @Serializable
    internal data class PixabayVideo(
        val id: Long,
        val videos: PixabayVideoFiles,
        @SerialName("picture_id") val pictureId: String? = null,
    )

    @Serializable
    internal data class PixabayVideoResponse(
        val hits: List<PixabayVideo> = emptyList(),
        val totalHits: Int = 0,
    )

    suspend fun search(
        source: StockSource,
        apiKey: String,
        mediaType: StockMediaType,
        query: String,
        page: Int,
        http: HttpClient = defaultHttp,
    ): SearchOutcome = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext SearchOutcome.InvalidKey
        try {
            val response = when (source) {
                StockSource.PEXELS -> when (mediaType) {
                    StockMediaType.PHOTO -> http.get("https://api.pexels.com/v1/search") {
                        header("Authorization", apiKey)
                        parameter("query", query)
                        parameter("per_page", PER_PAGE)
                        parameter("page", page)
                        parameter("orientation", "landscape")
                    }
                    StockMediaType.VIDEO -> http.get("https://api.pexels.com/videos/search") {
                        header("Authorization", apiKey)
                        parameter("query", query)
                        parameter("per_page", PER_PAGE)
                        parameter("page", page)
                        parameter("orientation", "landscape")
                    }
                }
                StockSource.PIXABAY -> when (mediaType) {
                    StockMediaType.PHOTO -> http.get("https://pixabay.com/api/") {
                        parameter("key", apiKey)
                        parameter("q", query.take(PIXABAY_QUERY_LIMIT))
                        parameter("image_type", "photo")
                        parameter("orientation", "horizontal")
                        parameter("per_page", PER_PAGE)
                        parameter("page", page)
                    }
                    StockMediaType.VIDEO -> http.get("https://pixabay.com/api/videos/") {
                        parameter("key", apiKey)
                        parameter("q", query.take(PIXABAY_QUERY_LIMIT))
                        parameter("orientation", "horizontal")
                        parameter("per_page", PER_PAGE)
                        parameter("page", page)
                    }
                }
            }

            if (response.status == HttpStatusCode.Unauthorized || response.status == HttpStatusCode.Forbidden) {
                return@withContext SearchOutcome.InvalidKey
            }
            if (response.status == HttpStatusCode.TooManyRequests) {
                return@withContext SearchOutcome.RateLimited
            }
            if (response.status.value !in 200..299) {
                CrashReporter.reportWarning(
                    "Stock media search returned HTTP ${response.status.value} (${source.name.lowercase()})",
                    tags = mapOf(
                        "subsystem" to "stock_media",
                        "source" to source.name.lowercase(),
                        "media_type" to mediaType.name.lowercase(),
                    ),
                )
                return@withContext SearchOutcome.Failure
            }

            parseSearchResponse(source, mediaType, page, response)
        } catch (e: IOException) {
            // Ktor's connect and request timeouts are IOExceptions too.
            searchFailed(source, mediaType, e)
        } catch (e: GeneralSecurityException) {
            // A certificate the JVM will not trust — an HTTPS-inspecting proxy or antivirus. ktor
            // CIO's own TLS raises it raw rather than as an SSLException; uncaught, it ends the app.
            searchFailed(source, mediaType, e)
        } catch (e: IllegalArgumentException) {
            // A reply that is not the JSON this source sends.
            searchFailed(source, mediaType, e)
        }
    }

    private suspend fun parseSearchResponse(
        source: StockSource,
        mediaType: StockMediaType,
        page: Int,
        response: HttpResponse,
    ): SearchOutcome {
        val body: String = response.body()
        return when (source) {
            StockSource.PEXELS -> when (mediaType) {
                StockMediaType.PHOTO -> {
                    val parsed = json.decodeFromString(PexelsPhotoResponse.serializer(), body)
                    SearchOutcome.Success(
                        items = parsed.photos.map {
                            StockMediaItem(
                                id = it.id.toString(),
                                source = source,
                                isVideo = false,
                                thumbnailUrl = it.src.large2x,
                                downloadUrl = it.src.original,
                            )
                        },
                        hasMore = parsed.nextPage != null,
                    )
                }
                StockMediaType.VIDEO -> {
                    val parsed = json.decodeFromString(PexelsVideoResponse.serializer(), body)
                    SearchOutcome.Success(
                        items = parsed.videos.mapNotNull { video ->
                            val file = video.videoFiles.firstOrNull { it.quality == "hd" }
                                ?: video.videoFiles.firstOrNull { it.fileType == "video/mp4" }
                                ?: video.videoFiles.firstOrNull()
                            file?.let {
                                StockMediaItem(
                                    id = video.id.toString(),
                                    source = source,
                                    isVideo = true,
                                    thumbnailUrl = video.image,
                                    downloadUrl = it.link,
                                )
                            }
                        },
                        hasMore = parsed.nextPage != null,
                    )
                }
            }
            StockSource.PIXABAY -> when (mediaType) {
                StockMediaType.PHOTO -> {
                    val parsed = json.decodeFromString(PixabayPhotoResponse.serializer(), body)
                    SearchOutcome.Success(
                        items = parsed.hits.map {
                            StockMediaItem(
                                id = it.id.toString(),
                                source = source,
                                isVideo = false,
                                thumbnailUrl = it.previewURL,
                                downloadUrl = it.largeImageURL,
                            )
                        },
                        hasMore = pixabayHasMore(page, parsed.totalHits),
                    )
                }
                StockMediaType.VIDEO -> {
                    val parsed = json.decodeFromString(PixabayVideoResponse.serializer(), body)
                    SearchOutcome.Success(
                        items = parsed.hits.mapNotNull { video ->
                            val file = video.videos.medium ?: video.videos.small ?: video.videos.large
                                ?: video.videos.tiny
                            file?.let {
                                StockMediaItem(
                                    id = video.id.toString(),
                                    source = source,
                                    isVideo = true,
                                    thumbnailUrl = it.thumbnail ?: it.url,
                                    downloadUrl = it.url,
                                )
                            }
                        },
                        hasMore = pixabayHasMore(page, parsed.totalHits),
                    )
                }
            }
        }
    }

    /**
     * Whether Pixabay has a page after [page]. It sends no link to one, and answers 400 to a page past
     * [totalHits] (the results it will serve), so a full last page is not enough to go by.
     */
    private fun pixabayHasMore(page: Int, totalHits: Int): Boolean = page * PER_PAGE < totalHits

    /** Fetches raw bytes for a thumbnail preview; returns null on any failure. */
    suspend fun fetchThumbnailBytes(
        url: String,
        http: HttpClient = defaultHttp,
    ): ByteArray? = withContext(Dispatchers.IO) {
        try {
            val response = http.get(url)
            if (response.status.value in 200..299) response.body() else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun download(
        item: StockMediaItem,
        http: HttpClient = defaultHttp,
        downloadDir: File = defaultDownloadDir,
    ): DownloadOutcome = withContext(Dispatchers.IO) {
        try {
            // The client's 20 s cap suits a search and a thumbnail, not a whole video over a slow link
            // (CHURCH-PRESENTER-DESKTOP-50): a download gets minutes in all, and is cut off only if
            // the connection goes quiet.
            val response = http.get(item.downloadUrl) {
                timeout {
                    requestTimeoutMillis = DOWNLOAD_TIMEOUT_MS
                    socketTimeoutMillis = DOWNLOAD_IDLE_TIMEOUT_MS
                }
            }
            if (response.status.value !in 200..299) {
                CrashReporter.reportWarning(
                    "Stock media download returned HTTP ${response.status.value} (${item.source.name.lowercase()})",
                    tags = mapOf("subsystem" to "stock_media", "source" to item.source.name.lowercase()),
                )
                return@withContext DownloadOutcome.Failure
            }
            val bytes: ByteArray = response.body()
            val extension = if (item.isVideo) "mp4" else "jpg"
            downloadDir.mkdirs()
            val destFile = File(downloadDir, "${item.source.name.lowercase()}_${item.id}.$extension")
            destFile.writeBytes(bytes)
            DownloadOutcome.Success(destFile)
        } catch (e: IOException) {
            downloadFailed(item, e)
        } catch (e: GeneralSecurityException) {
            // See search: ktor CIO raises an untrusted certificate raw, not as an SSLException.
            downloadFailed(item, e)
        }
    }

    private fun downloadFailed(item: StockMediaItem, e: Exception): DownloadOutcome {
        CrashReporter.reportWarning(
            "Stock media download failed (${item.source.name.lowercase()})",
            throwable = e,
            tags = mapOf("subsystem" to "stock_media", "source" to item.source.name.lowercase()),
        )
        return DownloadOutcome.NetworkError
    }

    private fun searchFailed(source: StockSource, mediaType: StockMediaType, e: Exception): SearchOutcome {
        CrashReporter.reportWarning(
            "Stock media search failed (${source.name.lowercase()})",
            throwable = e,
            tags = mapOf(
                "subsystem" to "stock_media",
                "source" to source.name.lowercase(),
                "media_type" to mediaType.name.lowercase(),
            ),
        )
        return SearchOutcome.NetworkError
    }

    private const val PER_PAGE = 24

    /** Pixabay answers 400 to a longer search. */
    private const val PIXABAY_QUERY_LIMIT = 100
    private const val DOWNLOAD_TIMEOUT_MS = 300_000L
    private const val DOWNLOAD_IDLE_TIMEOUT_MS = 30_000L
}
