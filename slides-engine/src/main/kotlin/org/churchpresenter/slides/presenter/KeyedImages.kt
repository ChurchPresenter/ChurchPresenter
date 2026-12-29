package org.churchpresenter.slides.presenter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import org.churchpresenter.settings.ColorKey

/**
 * Pictures and slides with their transparent color already taken out, worked out once each on a
 * background thread and shared by every output showing them.
 *
 * The color key as a live effect runs on every pixel of every frame. On an output drawn without a
 * graphics card (NDI, OMT, Browser Source) that is most of a frame's time, and a clip playing behind
 * a still slide would pay it over and over for the same result.
 *
 * Only the last [limit] are kept: the slide going out and the one coming in, for two kinds of content.
 */
internal class KeyedImages(private val limit: Int = KEPT) {
    private class Entry(val work: Deferred<ImageBitmap?>) {
        @Volatile
        var image: ImageBitmap? = null
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val entries = LinkedHashMap<Pair<Any, ColorKey>, Entry>()

    /** What [of] worked out for [source] and [key], or null when it has not finished. */
    @Synchronized
    fun ready(source: Any, key: ColorKey): ImageBitmap? = entries[source to key]?.image

    /** [source], drawn by [picture], keyed by [key]; null when this machine cannot run the shader. */
    suspend fun of(source: Any, key: ColorKey, picture: () -> ImageBitmap): ImageBitmap? {
        val entry = entryFor(source, key, picture)
        return entry.work.await().also { entry.image = it }
    }

    @Synchronized
    private fun entryFor(source: Any, key: ColorKey, picture: () -> ImageBitmap): Entry {
        val at = source to key
        // Taken out and put back, so the oldest in the map is the one longest unused.
        val entry = entries.remove(at) ?: Entry(scope.async { keyedCopy(picture(), key) })
        entries[at] = entry
        while (entries.size > limit) entries.remove(entries.keys.first())
        return entry
    }

    companion object {
        private const val KEPT = 4

        /** The one every output shares. */
        val shared = KeyedImages()
    }
}

/**
 * [source] with [key] taken out, once that has been worked out; null until then, and with no key.
 * [settleMs] is how long [source] has to stay the same first, for one that may be mid-animation.
 */
@Composable
internal fun rememberKeyed(
    source: Any,
    key: ColorKey?,
    settleMs: Long = 0,
    picture: () -> ImageBitmap,
): ImageBitmap? {
    if (key == null) return null
    var keyed by remember(source, key) { mutableStateOf(KeyedImages.shared.ready(source, key)) }
    LaunchedEffect(source, key) {
        if (keyed == null) {
            delay(settleMs)
            keyed = KeyedImages.shared.of(source, key, picture)
        }
    }
    return keyed
}
