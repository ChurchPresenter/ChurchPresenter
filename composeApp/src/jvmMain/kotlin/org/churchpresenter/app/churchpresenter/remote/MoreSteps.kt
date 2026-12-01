package org.churchpresenter.app.churchpresenter.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.bibletab.BibleStep
import org.churchpresenter.showcontrol.Action
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.nio.file.Path
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.FloatControl
import javax.sound.sampled.LineEvent
import javax.sound.sampled.LineUnavailableException
import javax.sound.sampled.UnsupportedAudioFileException
import kotlin.math.log10

/** What the Bible, schedule, sound and event steps ask of the app, wired by it. */
data class MoreSteps(
    /** Steps the Bible tab as its arrow keys do. */
    val bibleStep: (BibleStep) -> Unit = {},
    /** Moves the Browser Source outputs' chords by semitones; false when there are none. */
    val transpose: (steps: Int) -> Boolean = { false },
    /** Adds a song, file, web page or label row; false when there is nothing by that name. */
    val addToSchedule: suspend (kind: String, value: String) -> Boolean = { _, _ -> false },
    /** Loads a saved schedule; false when it cannot be read. */
    val loadSchedule: suspend (Path) -> Boolean = { false },
    /** Plays a sound file at a volume percent, without waiting for it. */
    val playSound: suspend (File, Int) -> Unit = ::playSoundFile,
    /** Returns once `row`, `live` or `clear` has happened. */
    val awaitEvent: suspend (String) -> Unit = {},
)

/** The vMix web API call [action] makes: `http://host/api/?Function=...`, with its input and value when set. */
internal fun vmixUrl(action: Action.VmixFunction): String {
    val host = action.host.trim().removeSuffix("/").ifBlank { "localhost:8088" }
    val base = if (host.contains("://")) host else "http://$host"
    val query = listOf("Function" to action.function, "Input" to action.input, "Value" to action.value)
        .filter { it.second.isNotBlank() }
        .joinToString("&") { (key, value) -> "$key=${URLEncoder.encode(value.trim(), Charsets.UTF_8)}" }
    return "$base/api/?$query"
}

/** The ATEM's number for the transition [style] names -- 0 mix to 4 sting -- or null for none it has. */
internal fun atemTransitionStyle(style: String): Int? =
    listOf("MIX", "DIP", "WIPE", "DVE", "STING").indexOf(style.trim().uppercase()).takeIf { it >= 0 }

/** Opens [file] off the event thread and starts it at [volume] percent; the clip closes itself when done. */
internal suspend fun playSoundFile(file: File, volume: Int) = withContext(Dispatchers.IO) {
    val clip = AudioSystem.getClip()
    try {
        AudioSystem.getAudioInputStream(file).use { clip.open(it) }
    } catch (e: UnsupportedAudioFileException) {
        clip.close()
        throw IllegalArgumentException("${file.name} is not a WAV, AIFF or AU sound", e)
    } catch (e: IOException) {
        clip.close()
        throw IllegalArgumentException("Cannot read ${file.name}: ${e.message}", e)
    } catch (e: LineUnavailableException) {
        clip.close()
        throw IllegalStateException("No sound output to play ${file.name} on", e)
    }
    (clip.getControl(FloatControl.Type.MASTER_GAIN) as? FloatControl)?.let { gain ->
        gain.value = gainDb(volume).coerceIn(gain.minimum, gain.maximum)
    }
    clip.addLineListener { event -> if (event.type == LineEvent.Type.STOP) clip.close() }
    clip.start()
}

/** [volume] percent as decibels of gain: 100 is 0 dB, and silence the line's floor. */
internal fun gainDb(volume: Int): Float = if (volume <= 0) {
    Float.NEGATIVE_INFINITY
} else {
    (DB_PER_DECADE * log10(volume.coerceAtMost(PERCENT) / PERCENT.toDouble())).toFloat()
}

private const val DB_PER_DECADE = 20.0
private const val PERCENT = 100
