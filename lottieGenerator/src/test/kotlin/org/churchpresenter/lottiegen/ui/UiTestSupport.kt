@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.lottiegen.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal fun ComposeUiTest.showDark(width: Dp = 1400.dp, height: Dp = 2400.dp, content: @Composable () -> Unit) {
    setContent { LottieGenTheme { Box(Modifier.size(width, height)) { content() } } }
    settle()
}

internal fun ComposeUiTest.node(text: String, substring: Boolean = false): SemanticsNodeInteraction =
    onAllNodesWithText(text, substring = substring, useUnmergedTree = true).onFirst()

internal fun ComposeUiTest.click(text: String, substring: Boolean = false) {
    node(text, substring).performClick()
    settle()
}

/** Clicks the item of an open menu: the last node with [text], since the anchor shows it too. */
internal fun ComposeUiTest.pick(text: String) {
    // A long list composes only the rows in view, so bring the item to the top of its list first.
    if (onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isEmpty()) {
        onAllNodes(hasScrollToNodeAction()).onLast().performScrollToNode(hasText(text))
        waitForIdle()
    }
    val nodes = onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes()
    val item = onAllNodesWithText(text, useUnmergedTree = true)[nodes.size - 1]
    // Only a long list scrolls; a short one has no scrollable parent to bring the item into view.
    runCatching { item.performScrollTo() }
    item.performClick()
    settle()
}

/** Opens the dropdown labelled [label] (shown uppercase) and picks [item]. */
internal fun ComposeUiTest.choose(label: String, item: String, index: Int = 0) {
    onAllNodesWithText(label.uppercase(), useUnmergedTree = true)[index].performClick()
    waitForIdle()
    pick(item)
}

internal fun ComposeUiTest.hasNode(text: String, substring: Boolean = false): Boolean =
    onAllNodesWithText(text, substring = substring, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

/** Types [value] into the text field currently holding [current]. */
internal fun ComposeUiTest.type(current: String, value: String) {
    onAllNodes(hasSetTextAction() and hasText(current)).onFirst().performTextReplacement(value)
    settle()
}

/** Types [value] into the number field showing [current] and presses Enter, which clamps it. */
internal fun ComposeUiTest.typeAndEnter(current: String, value: String) {
    // By position, not by text: the text is gone from the node the moment it is replaced.
    val index = onAllNodes(hasSetTextAction()).fetchSemanticsNodes()
        .indexOfFirst { node -> node.config.getOrNull(SemanticsProperties.EditableText)?.text == current }
    val field = onAllNodes(hasSetTextAction())[index]
    field.performTextReplacement(value)
    field.requestFocus()
    field.performKeyInput { pressKey(Key.Enter) }
    settle()
}

/** Taps [dy] below the bottom of the node showing [text], at [fraction] of its width -- a slider under a label. */
internal fun ComposeUiTest.tapBelow(text: String, dy: Dp, fraction: Float = 0.5f) {
    node(text).performTouchInput {
        val touch = this
        touch.click(Offset(width * fraction, height + dy.toPx()))
    }
    settle()
}

internal fun ComposeUiTest.clickDescription(description: String, index: Int = 0) {
    onAllNodes(hasContentDescription(description), useUnmergedTree = true)[index].performClick()
    settle()
}

/** Types into the last text field holding [current] -- a dialog's, drawn over the panel. */
internal fun ComposeUiTest.typeLast(current: String, value: String) {
    val matcher = hasSetTextAction() and hasText(current)
    val count = onAllNodes(matcher).fetchSemanticsNodes().size
    onAllNodes(matcher)[count - 1].performTextReplacement(value)
    settle()
}

/** Types [value] into every text field on screen, top to bottom, letting each commit land first. */
internal fun ComposeUiTest.fillEveryField(value: String) {
    var i = 0
    while (true) {
        val fields = onAllNodes(hasSetTextAction())
        if (i >= fields.fetchSemanticsNodes().size) break
        fields[i].performTextReplacement(value)
        settle()
        i++
    }
}

/** Taps [dx] to the right of the node showing [text] -- a slider sharing a row with its label. */
internal fun ComposeUiTest.tapRightOf(text: String, dx: Dp, index: Int = 0) {
    onAllNodesWithText(text, useUnmergedTree = true)[index].performTouchInput {
        val touch = this
        touch.click(Offset(width + dx.toPx(), height / 2f))
    }
    settle()
}

/** Bumped after every step; [Hosted] hands its editor a fresh callback each time it moves. */
private object Rebind {
    var tick by mutableIntStateOf(0)
}

/**
 * Lets a step land, then recomposes every [Hosted] editor with the same value and a new callback
 * -- what a real caller does whenever it recomposes for reasons of its own -- and lets that land.
 */
internal fun ComposeUiTest.settle() {
    waitForIdle()
    Rebind.tick++
    waitForIdle()
}

/**
 * Hands [value] and [onChange] to [content] as parameters rather than as state read in place, so
 * the editor under test is called the way its real callers call it: told whether each argument
 * changed since the last composition, and handed a new callback on each [settle].
 */
@Composable
internal fun <T> Hosted(value: T, onChange: (T) -> Unit, content: @Composable (T, (T) -> Unit) -> Unit) {
    val tick = Rebind.tick
    val callback = remember(tick, onChange) { { v: T -> onChange(v) } }
    content(value, callback)
}

/** The current [settle] count, read so a composable is recomposed by each one. */
@Composable
internal fun rebindTick(): Int = Rebind.tick
