package org.churchpresenter.media.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.churchpresenter.diagnostics.Log
import org.churchpresenter.media.utils.VideoFirstFrame
import org.churchpresenter.settings.utils.Constants
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import java.io.IOException
import javax.imageio.ImageIO

/** The library's video stills, made a few at a time and kept small in memory. */
internal object LibraryThumbnails {
    private val gate = Semaphore(CONCURRENT)
    private val memory = object : LinkedHashMap<String, ImageBitmap>(CAPACITY, LOAD_FACTOR, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>) = size > CAPACITY
    }

    fun known(path: String): ImageBitmap? = synchronized(memory) { memory[path] }

    suspend fun load(path: String): ImageBitmap? = known(path) ?: gate.withPermit {
        withContext(Dispatchers.IO) { VideoFirstFrame.extract(File(path))?.let(::scaled) }
            ?.also { synchronized(memory) { memory[path] = it } }
    }

    private fun scaled(still: File): ImageBitmap? = try {
        ImageIO.read(still)?.let { image ->
            val height = (image.height * WIDTH / image.width).coerceAtLeast(1)
            val small = BufferedImage(WIDTH, height, BufferedImage.TYPE_INT_RGB)
            val graphics = small.createGraphics()
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            graphics.drawImage(image, 0, 0, WIDTH, height, null)
            graphics.dispose()
            small.toComposeImageBitmap()
        }
    } catch (e: IOException) {
        Log.warn("media", "Could not read a video still: ${e.message}")
        null
    }

    private const val CONCURRENT = 2
    private const val CAPACITY = 200
    private const val LOAD_FACTOR = 0.75f
    private const val WIDTH = 480
}

@Composable
internal fun rememberLibraryStill(item: LibraryItem?): ImageBitmap? {
    val path = item?.path?.takeIf { item.type == Constants.MEDIA_TYPE_LOCAL }
    var still by remember(path) { mutableStateOf(path?.let(LibraryThumbnails::known)) }
    LaunchedEffect(path) { if (path != null && still == null) still = LibraryThumbnails.load(path) }
    return still
}
