package org.churchpresenter.macros

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Church
import androidx.compose.material.icons.outlined.Add
import androidx.compose.ui.graphics.vector.ImageVector
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile

/**
 * The icons a macro's key can show: every outlined Material icon the app ships (the core and the
 * extended sets, about 2,100), each named as Material names it (`Church`, `MusicNote`).
 *
 * The names are read from the icon jars' class list -- one `<Name>Kt` class per icon -- and an
 * icon is fetched by its generated getter. Both are reflection over the jars on the classpath, so
 * [allNames] reads files and is called off the event thread; [icon] only loads one class.
 */
object MacroIcons {

    /** The icons offered first: a church's usual macros, in the order the picker shows them. */
    val suggested: List<String> = listOf(
        "Schedule", "MusicNote", "MenuBook", "Mic", "Person", "FavoriteBorder", "LocalFireDepartment",
        "Campaign", "CardGiftcard", "WaterDrop", "WbTwilight", "PowerSettingsNew", "Church", "Groups",
        "Notifications", "StarBorder", "CalendarMonth", "LocalCafe", "PlayArrow", "Stop", "Videocam",
        "Image", "Tv", "Subtitles", "ClosedCaption", "Timer", "VolumeUp", "VolumeOff", "PhotoCamera",
        "Lightbulb", "Podcasts", "Translate", "Bolt",
    )

    private val cache = ConcurrentHashMap<String, ImageVector>()
    private val missing: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** The icon called [name], or null for a blank name or one the app does not ship. */
    fun icon(name: String): ImageVector? {
        if (name.isBlank() || name in missing) return null
        cache[name]?.let { return it }
        val found = load(name)
        if (found == null) missing += name else cache[name] = found
        return found
    }

    /** Every icon name, sorted, [suggested] first. Reads the jars: call it off the event thread. */
    fun allNames(): List<String> {
        val names = sortedSetOf<String>()
        listOf(Icons.Outlined.Church, Icons.Outlined.Add).forEach { sample ->
            namesInJarOf(sample)?.let(names::addAll)
        }
        return suggested + (names - suggested.toSet())
    }

    private fun namesInJarOf(sample: ImageVector): List<String>? = runCatching {
        // The class that declared the sample's getter lives in the jar that holds the rest of its set.
        val owner = Class.forName("$PACKAGE.${sample.name.substringAfter('.')}Kt")
        val jar = File(owner.protectionDomain.codeSource.location.toURI())
        ZipFile(jar).use { zip ->
            zip.entries().asSequence()
                .map { it.name }
                .filter { it.startsWith(FOLDER) && it.endsWith("Kt.class") && '$' !in it }
                .map { it.removePrefix(FOLDER).removeSuffix("Kt.class") }
                .filter { '/' !in it }
                .toList()
        }
    }.getOrNull()

    private fun load(name: String): ImageVector? = runCatching {
        val owner = Class.forName("$PACKAGE.${name}Kt")
        // By name, not by scanning `owner.methods`: its order is the JVM's to choose, so which side of a
        // filter it reached first varied with what had been loaded before.
        val getter = owner.getMethod("get$name", Icons.Outlined::class.java)
        getter.invoke(null, Icons.Outlined) as ImageVector
    }.getOrNull()

    private const val PACKAGE = "androidx.compose.material.icons.outlined"
    private const val FOLDER = "androidx/compose/material/icons/outlined/"
}

/**
 * [name], a Material icon's name in its code form, as a person reads it: `MusicNote` → `Music note`,
 * `PowerSettingsNew` → `Power settings new`, `_3dRotation` → `3d rotation`.
 */
fun iconLabel(name: String): String {
    val words = WORD.findAll(name.trimStart('_')).map { it.value }.toList()
    if (words.isEmpty()) return name
    return words.joinToString(" ") { it.lowercase() }.replaceFirstChar { it.uppercase() }
}

/** One word of an icon's code name: a capitalised word, a number with its unit, or a run of capitals. */
private val WORD = Regex("[A-Z]?[a-z]+|[0-9]+[a-z]*|[A-Z]+(?![a-z])")
