package org.churchpresenter.liveoutput

import org.churchpresenter.canvas.liveMerges
import org.churchpresenter.settings.utils.Constants

/**
 * Holds an off-screen output's frames back by the delay its tile of a video wall asks for, so a feed
 * that reaches its screen sooner than the others can be lined up with them.
 *
 * With no delay a frame goes straight through and nothing is copied, so an output that is not part
 * of a wall costs nothing. With one, each frame is copied -- the pump reuses its buffer -- and sent
 * once it is [delayMs] old. The queue holds at most [MAX_FRAMES]; past that the oldest frame is sent
 * early rather than letting a long delay at a high resolution fill the heap.
 */
internal class WallFrameDelay(
    private val delayMs: () -> Int,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private class Held(val at: Long, val argb: IntArray, val width: Int, val height: Int)

    private val queue = ArrayDeque<Held>()
    private var asked: Long? = null
    private var delay = 0

    /** Passes [argb] on through [send], now or later, in order. */
    fun submit(argb: IntArray, width: Int, height: Int, send: (IntArray, Int, Int) -> Unit) {
        val t = now()
        if (asked?.let { t - it >= ASK_EVERY_MS } != false) {
            delay = delayMs().coerceAtLeast(0)
            asked = t
        }
        if (delay == 0 && queue.isEmpty()) {
            send(argb, width, height)
            return
        }
        queue.addLast(Held(t, argb.copyOf(), width, height))
        while (queue.isNotEmpty() && (queue.size > MAX_FRAMES || t - queue.first().at >= delay)) {
            val frame = queue.removeFirst()
            send(frame.argb, frame.width, frame.height)
        }
    }

    companion object {
        /** The most frames held: half a second at 30 fps. */
        const val MAX_FRAMES = 15

        /** How often the delay is read again; resolving the merge on every frame would cost more than it saves. */
        const val ASK_EVERY_MS = 500L

        /** The delay [context]'s output has in its wall, in milliseconds; 0 outside one or with dev mode off. */
        fun delayOf(context: OffscreenOutputContext): Int {
            val key = Constants.previewOutputKey(context.kind.previewKind, context.outputIndex)
            val merge = context.appSettingsState.value.projectionSettings.liveMerges()[key]
            return merge?.draws?.get(key)?.correction?.delayMs ?: 0
        }
    }
}
