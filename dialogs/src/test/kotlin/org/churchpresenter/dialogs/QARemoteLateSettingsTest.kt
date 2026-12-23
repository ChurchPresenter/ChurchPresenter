@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.dialogs

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.server.TunnelStatus
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.QASettings
import kotlin.test.Test
import kotlin.test.assertEquals

/** Typing in the Q&A remote window while the settings come back from the main window a frame late. */
class QARemoteLateSettingsTest {

    private companion object {
        const val COOLDOWN = 77
    }

    private val isPassword = SemanticsMatcher.keyIsDefined(SemanticsProperties.Password)

    /** The third text field is the cooldown, told apart by the number it holds. */
    private val isQrMessage = !isPassword and !hasText("$COOLDOWN")

    private class LateSettings(initial: QASettings) {
        var saved = AppSettings(qaSettings = initial.copy(rateLimitCooldownSeconds = COOLDOWN))
        var shown by mutableStateOf(saved)
    }

    private fun lateRemote(
        initial: QASettings = QASettings(),
        block: ComposeUiTest.(LateSettings) -> Unit,
    ) = runComposeUiTest {
        val settings = LateSettings(initial)
        setContent {
            MaterialTheme {
                QARemoteContent(
                    serverUrl = "http://192.168.1.50:8080",
                    qaDisplayUrl = "",
                    onQaDisplayUrlChanged = {},
                    apiKeyEnabled = false,
                    apiKey = "",
                    tunnelStatus = TunnelStatus.Idle,
                    tunnelUrl = "",
                    onStartTunnel = {},
                    onStopTunnel = {},
                    qaSettings = settings.shown.qaSettings,
                    onSettingsChange = { settings.saved = it(settings.saved) },
                    copyText = {},
                    onDismiss = {},
                )
            }
        }
        block(settings)
    }

    /** Types [text] a key at a time, the window drawing once before each saved value reaches it. */
    private fun ComposeUiTest.typeSlowly(field: SemanticsMatcher, text: String, settings: LateSettings) {
        text.forEach { key ->
            onNode(hasSetTextAction() and field).performTextInput(key.toString())
            waitForIdle()
            settings.shown = settings.saved
            waitForIdle()
        }
    }

    @Test
    fun `an admin password keeps the order it was typed in`() = lateRemote { settings ->
        typeSlowly(isPassword, "12345", settings)
        assertEquals("12345", settings.saved.qaSettings.adminPassword)
    }

    @Test
    fun `a QR message keeps the order it was typed in`() = lateRemote { settings ->
        typeSlowly(isQrMessage, "Ask 123", settings)
        assertEquals("Ask 123", settings.saved.qaSettings.qrCodeMessage)
    }

    @Test
    fun `resetting the QR message empties the field and what is typed next starts afresh`() =
        lateRemote(QASettings(qrCodeMessage = "Custom message")) { settings ->
            onNodeWithContentDescription("Reset to default").performClick()
            waitForIdle()
            onNode(hasText("Custom message")).assertDoesNotExist()
            assertEquals("", settings.saved.qaSettings.qrCodeMessage)

            typeSlowly(isQrMessage, "New", settings)
            assertEquals("New", settings.saved.qaSettings.qrCodeMessage)
        }
}
