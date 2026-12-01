package org.churchpresenter.app.churchpresenter.remote

import kotlinx.coroutines.delay
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.showcontrol.Action
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

/** What the Web, Canvas, Q&A and captions steps put live, wired by the app. */
data class LiveSteps(
    val webPage: (url: String) -> Unit = {},
    /** Puts the saved scene called name live; false when there is none. */
    val scene: (name: String) -> Boolean = { false },
    /** Puts the next approved question live; false when there is none. */
    val nextQuestion: () -> Boolean = { false },
    val clearQuestion: () -> Unit = {},
    val captions: () -> Unit = {},
)

/** A media item for [address] when it is a network stream -- http, https, rtsp, rtmp, udp -- else null. */
internal fun networkMediaAt(address: String): ScheduleItem.MediaItem? {
    val url = address.trim()
    val scheme = url.substringBefore("://", "").lowercase()
    if (scheme !in NETWORK_SCHEMES) return null
    return ScheduleItem.MediaItem(
        id = UUID.randomUUID().toString(),
        mediaUrl = url,
        mediaTitle = url.substringAfterLast('/').ifBlank { url },
        mediaType = Constants.MEDIA_TYPE_URL,
    )
}

/** Steps a value from [from] to [to] over [seconds], handing each step to [set]; [to] last. */
internal suspend fun fadeBetween(from: Int, to: Int, seconds: Double, set: (Int) -> Unit) {
    val millis = (seconds.coerceAtLeast(0.0) * MILLIS_PER_SECOND).toLong()
    val steps = (millis / FADE_STEP_MS).toInt().coerceAtMost(abs(to - from))
    for (step in 1 until steps) {
        set(from + ((to - from) * step / steps.toDouble()).roundToInt())
        delay(millis / steps)
    }
    set(to)
}

/**
 * [this] with output [screen] -- its number, or `all` -- on the profile called [profile]; null when
 * either is missing.
 */
internal fun AppSettings.withOutputProfile(screen: String, profile: String): AppSettings? {
    val projection = projectionSettings
    val id = projection.outputProfiles.firstOrNull { it.name.equals(profile.trim(), ignoreCase = true) }?.id
        ?: return null
    val all = screen.trim().equals("all", ignoreCase = true)
    val index = screen.trim().toIntOrNull()?.minus(1)
    if (!all && (index == null || index !in projection.screenAssignments.indices)) return null
    val screens = projection.screenAssignments.mapIndexed { i, assignment ->
        if (all || i == index) assignment.copy(activeProfileId = id) else assignment
    }
    return copy(projectionSettings = projection.copy(screenAssignments = screens))
}

/** [this] with the outputs [action] names switched; null when there is no such output. */
internal fun AppSettings.withOutputSwitched(action: Action.SwitchOutput): AppSettings? {
    val projection = projectionSettings
    val name = action.name.trim()
    return when (action.kind.trim().lowercase()) {
        "ndi" -> projection.ndiOutputs.switched(name, action.on, { it.ndiName }, { it.ndiEnabled }) { o, on ->
            o.copy(ndiEnabled = on)
        }?.let { copy(projectionSettings = projection.copy(ndiOutputs = it)) }
        "omt" -> projection.omtOutputs.switched(name, action.on, { it.omtName }, { it.omtEnabled }) { o, on ->
            o.copy(omtEnabled = on)
        }?.let { copy(projectionSettings = projection.copy(omtOutputs = it)) }
        "browser" -> projection.browserSourceOutputs.switched(
            name,
            action.on,
            { it.browserSourceName },
            { it.browserSourceEnabled },
        ) { o, on -> o.copy(browserSourceEnabled = on) }
            ?.let { copy(projectionSettings = projection.copy(browserSourceOutputs = it)) }
        else -> null
    }
}

/**
 * [this] with the outputs called [name] -- every one, when blank -- set [on], or toggled when null;
 * null when none is called that.
 */
private fun <T> List<T>.switched(
    name: String,
    on: Boolean?,
    nameOf: (T) -> String,
    enabled: (T) -> Boolean,
    set: (T, Boolean) -> T,
): List<T>? {
    val picked = filter { name.isEmpty() || nameOf(it).equals(name, ignoreCase = true) }
    if (picked.isEmpty()) return null
    // A toggle of several turns them all on unless every one is on already.
    val target = on ?: !picked.all(enabled)
    return map { if (it in picked) set(it, target) else it }
}

private val NETWORK_SCHEMES = setOf("http", "https", "rtsp", "rtmp", "udp", "srt")
private const val FADE_STEP_MS = 50L
private const val MILLIS_PER_SECOND = 1000.0
