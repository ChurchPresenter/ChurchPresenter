package org.churchpresenter.songs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import java.awt.Window
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent

/**
 * Makes sure a song editor's window has the keyboard: when it opens, and whenever it is clicked
 * without it. The editors do not block the main window, so on some systems the main window can keep
 * -- or take back -- the keys while the editor is being typed into, which reads as an editor that
 * will not edit.
 */
@Composable
internal fun TakesKeyboard(window: Window) {
    DisposableEffect(window) {
        window.toFront()
        window.requestFocus()
        val clicks = object : MouseAdapter() {
            override fun mousePressed(e: MouseEvent) {
                if (!window.isFocused) window.requestFocus()
            }
        }
        // On the content's AWT parts, which receive the presses; the window itself does not.
        val parts = generateSequence(listOf<java.awt.Component>(window)) { level ->
            level.flatMap { (it as? java.awt.Container)?.components?.toList().orEmpty() }.takeIf { it.isNotEmpty() }
        }.flatten().toList()
        parts.forEach { it.addMouseListener(clicks) }
        onDispose { parts.forEach { it.removeMouseListener(clicks) } }
    }
}
