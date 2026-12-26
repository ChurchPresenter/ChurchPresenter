package org.churchpresenter.diagnostics

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val EDITABLE_TEXT =
    "androidx.compose.ui.platform.a11y.ComposeAccessible\$ComposeAccessibleComponent\$ComposeAccessibleEditableText"
private const val TEXT_CHECK = "androidx.compose.ui.text.internal.InlineClassHelperKt"
private const val MAC_ACCESSIBLE_TEXT = "sun.lwawt.macosx.CAccessibleText\$3"
private const val PIPE_OPEN = "sun.nio.ch.PipeImpl\$Initializer"
private const val KTOR_SELECTOR_LAUNCH = "io.ktor.network.selector.ActorSelectorManager\$2"
private const val APP_CALLBACK = "org.churchpresenter.songs.SongsTabKt"

class RecoverableInteractionTest {

    private fun <T : Throwable> T.thrownAt(vararg classNames: String): T = apply {
        stackTrace = classNames.map { StackTraceElement(it, "run", null, -1) }.toTypedArray()
    }

    private fun recovers(throwable: Throwable) = CrashReporter.isRecoverableInteraction(throwable)

    @Test
    fun `an assistive tool editing an empty text field is recovered`() {
        assertTrue(recovers(IllegalArgumentException().thrownAt(TEXT_CHECK, EDITABLE_TEXT, MAC_ACCESSIBLE_TEXT)))
    }

    @Test
    fun `an assistive edit under one of our dialogs is still recovered`() {
        assertTrue(recovers(IllegalArgumentException().thrownAt(TEXT_CHECK, EDITABLE_TEXT, APP_CALLBACK)))
    }

    @Test
    fun `our own callback failing during an assistive edit is still a crash`() {
        assertFalse(recovers(IllegalArgumentException().thrownAt(TEXT_CHECK, APP_CALLBACK, EDITABLE_TEXT)))
    }

    @Test
    fun `the same text range error outside the accessibility bridge is still a crash`() {
        assertFalse(recovers(IllegalArgumentException().thrownAt(TEXT_CHECK, APP_CALLBACK)))
    }

    @Test
    fun `another exception type from the accessibility bridge is still a crash`() {
        assertFalse(recovers(IllegalStateException().thrownAt(EDITABLE_TEXT)))
    }

    @Test
    fun `Windows refusing Ktor's selector its loopback connection is recovered`() {
        assertTrue(recovers(IOException().thrownAt(PIPE_OPEN, KTOR_SELECTOR_LAUNCH)))
    }

    @Test
    fun `a loopback connection refused outside Ktor is still a crash`() {
        assertFalse(recovers(IOException().thrownAt(PIPE_OPEN, APP_CALLBACK)))
    }

    @Test
    fun `another IO failure inside Ktor's selector is still a crash`() {
        assertFalse(recovers(IOException().thrownAt(KTOR_SELECTOR_LAUNCH)))
    }
}
