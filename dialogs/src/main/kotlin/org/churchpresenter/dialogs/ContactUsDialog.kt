package org.churchpresenter.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.churchpresenter.hosanna.composables.chip.FilterChip
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.sharedui.utils.SystemClipboard
import org.churchpresenter.sharedui.utils.UrlOpener
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.contact_email_invalid
import org.churchpresenter.strings.generated.resources.contact_email_label
import org.churchpresenter.strings.generated.resources.contact_error
import org.churchpresenter.strings.generated.resources.contact_message_label
import org.churchpresenter.strings.generated.resources.contact_name_label
import org.churchpresenter.strings.generated.resources.contact_network_error
import org.churchpresenter.strings.generated.resources.contact_rate_limited_browser
import org.churchpresenter.strings.generated.resources.contact_sent
import org.churchpresenter.strings.generated.resources.contact_type_bug
import org.churchpresenter.strings.generated.resources.contact_type_feature
import org.churchpresenter.strings.generated.resources.contact_type_feedback
import org.churchpresenter.strings.generated.resources.contact_type_label
import org.churchpresenter.strings.generated.resources.contact_type_testimonial
import org.churchpresenter.strings.generated.resources.contact_us_title
import org.churchpresenter.telemetry.ContactReporter
import org.churchpresenter.telemetry.TelemetryIdentity
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.ProvideUiScale
import org.jetbrains.compose.resources.stringResource

private const val SENT_CONFIRMATION_MS = 1500L

const val CONTACT_TYPE_TESTIMONIAL = "testimonial"

/** The shape the website and the mobile app check too, so change all three together. */
private val EMAIL_PATTERN = Regex("""[^\s@]+@[^\s@.]+(\.[^\s@.]+)*\.[^\s@.]{2,}""")

/** Whether [email] may stand in the optional email field: blank, or a well-formed address. */
internal fun isAcceptableContactEmail(email: String): Boolean =
    email.isBlank() || EMAIL_PATTERN.matches(email.trim())

internal fun initialContactType(
    types: List<Pair<String, String>>,
    initialTypeKey: String?,
): Pair<String, String> = types.firstOrNull { it.second == initialTypeKey } ?: types.first()

/**
 * Builds the submit request from the dialog's current field state, trimming free-text
 * fields the way the server expects. Split out from the [onSend][ContactUsDialog] closure
 * — which lives inside a real [DialogWindow] and can't run headless — so this decision is
 * directly testable. See [statusForOutcome] for the matching answer-side decision.
 */
internal fun buildContactRequest(
    type: String,
    name: String,
    email: String,
    message: String,
    versionDisplay: String,
): ContactReporter.ContactRequest = ContactReporter.ContactRequest(
    type = type,
    name = name.trim(),
    message = message.trim(),
    email = email.trim(),
    context = ContactReporter.defaultContext(versionDisplay),
)

/** What the dialog says when a send fails: in general, for want of a network, and when throttled. */
data class ContactFailureTexts(val error: String, val network: String, val rateLimited: String)

/** Sends one message of a type, from a name and an email, and says how it went. */
typealias ContactSubmit =
    suspend (type: String, name: String, email: String, message: String, texts: ContactFailureTexts) -> SendStatus

/**
 * Turns a [ContactReporter.submit] outcome into the status the dialog should show, using
 * the caller-supplied fallback texts. Split out for the same reason as [buildContactRequest].
 */
internal fun statusForOutcome(outcome: ContactReporter.Outcome, texts: ContactFailureTexts): SendStatus =
    when (outcome) {
        ContactReporter.Outcome.Success -> SendStatus.Sent
        ContactReporter.Outcome.RateLimited -> SendStatus.Error(texts.rateLimited)
        is ContactReporter.Outcome.Invalid -> SendStatus.Error(outcome.error ?: texts.error)
        ContactReporter.Outcome.NetworkError -> SendStatus.Error(texts.network)
        ContactReporter.Outcome.Failure -> SendStatus.Error(texts.error)
    }

/**
 * Submits the contact form and turns the result into the status the dialog should show. Split out
 * from [ContactUsDialog]'s `onSend` closure — same reason as [buildContactRequest] — so the
 * submit-then-map sequence is directly testable, leaving only the coroutine launch and the
 * send-then-dismiss glue inside the real [DialogWindow].
 */
internal suspend fun TelemetryIdentity.submitContactRequest(
    type: String,
    name: String,
    email: String,
    message: String,
    texts: ContactFailureTexts,
): SendStatus {
    val outcome = ContactReporter.submit(
        buildContactRequest(type, name, email, message, versionDisplay),
        appVersion,
    )
    return statusForOutcome(outcome, texts)
}

@Composable
fun ContactUsDialog(
    isVisible: Boolean,
    onDismiss: () -> Unit,
    initialTypeKey: String? = null,
    /** This build, as the message's context names it. */
    identity: TelemetryIdentity,
    /** The window it opens in -- see [DialogFrame]. */
    frame: DialogFrame = appDialogFrame,
    /** How a message is sent: to the contact form, unless a test answers it instead. */
    submit: ContactSubmit = identity::submitContactRequest,
) {
    if (!isVisible) return

    // Localized type labels paired with the API's type keys.
    val types = listOf(
        stringResource(Res.string.contact_type_feature) to "featureRequest",
        stringResource(Res.string.contact_type_feedback) to "feedback",
        stringResource(Res.string.contact_type_testimonial) to CONTACT_TYPE_TESTIMONIAL,
        stringResource(Res.string.contact_type_bug) to "bugReport",
    )

    var selectedType by remember { mutableStateOf(initialContactType(types, initialTypeKey)) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<SendStatus>(SendStatus.Idle) }

    // Captured here (composable scope) so the coroutine can use them without stringResource.
    val sentText = stringResource(Res.string.contact_sent)
    val failureTexts = ContactFailureTexts(
        error = stringResource(Res.string.contact_error),
        network = stringResource(Res.string.contact_network_error),
        rateLimited = stringResource(Res.string.contact_rate_limited_browser),
    )

    val scope = rememberCoroutineScope()
    val mainWindowState = LocalMainWindowState.current

    frame(
        DialogFrameSpec(
            onClose = onDismiss,
            state = rememberCenteredDialogState(mainWindowState, 520.dp, 660.dp),
            title = stringResource(Res.string.contact_us_title),
            resizable = false,
        ),
    ) {
        ProvideUiScale {
            ContactUsDialogContent(
                onDismiss = onDismiss,
                types = types,
                selectedType = selectedType,
                onSelectedTypeChange = { selectedType = it },
                name = name,
                onNameChange = { name = it },
                email = email,
                onEmailChange = { email = it },
                message = message,
                onMessageChange = { message = it },
                status = status,
                onSend = {
                    status = SendStatus.Sending
                    scope.launch {
                        status = submit(selectedType.second, name, email, message, failureTexts)
                        if (status == SendStatus.Sent) {
                            delay(SENT_CONFIRMATION_MS)
                            onDismiss()
                        }
                    }
                },
                sentText = sentText,
            )
        }
    }
}

@Composable
fun ContactUsDialogContent(
    onDismiss: () -> Unit,
    types: List<Pair<String, String>>,
    selectedType: Pair<String, String>,
    onSelectedTypeChange: (Pair<String, String>) -> Unit,
    name: String,
    onNameChange: (String) -> Unit,
    email: String,
    onEmailChange: (String) -> Unit,
    message: String,
    onMessageChange: (String) -> Unit,
    status: SendStatus,
    onSend: () -> Unit,
    sentText: String,
    // A parameter so a test can watch it rather than launch the machine's browser -- UrlOpener
    // falls back to the OS's own open command, which a headless test JVM does not stop.
    openUrl: (String) -> Unit = { UrlOpener.launch(it) },
    // Same reason as openUrl: a test watches the copy instead of taking the real clipboard.
    copyText: (String) -> Unit = { SystemClipboard.copy(it) },
) {
    // Set once the address has been finished with, so nobody is told it is wrong while typing it.
    var emailChecked by remember { mutableStateOf(false) }

    Panel(
        modifier = Modifier.fillMaxWidth(),
        color = AppTheme.colors.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(24.dp)) {
            Text(
                text = stringResource(Res.string.contact_us_title),
                style = AppTheme.typography.headline,
                color = AppTheme.colors.onSurface,
            )

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(20.dp))

            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Type selector — pill chips that wrap, mirroring the website's
                // contact form (a native dropdown here felt out of place).
                Column {
                    FieldLabel(stringResource(Res.string.contact_type_label))
                    Spacer(modifier = Modifier.height(6.dp))
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        types.forEach { type ->
                            TypePill(
                                label = type.first,
                                selected = selectedType == type,
                                onClick = { onSelectedTypeChange(type) },
                            )
                        }
                    }
                }

                TextField(
                    value = name,
                    onValueChange = onNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(Res.string.contact_name_label),
                )

                EmailField(email, onEmailChange, checked = emailChecked, onLeft = { emailChecked = true })

                TextField(
                    value = message,
                    onValueChange = onMessageChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(Res.string.contact_message_label),
                    multiline = true,
                )
            }

            ContactUsStatus(status, sentText)

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(16.dp))

            ContactUsActions(
                canSend = name.isNotBlank() && message.isNotBlank() && status != SendStatus.Sending,
                onOpenInBrowser = { runCatching { openUrl(ContactReporter.WEB_CONTACT_URL) } },
                onCopyLink = copyText,
                onDismiss = onDismiss,
                onSend = { if (isAcceptableContactEmail(email)) onSend() else emailChecked = true },
            )
        }
    }
}

/** The optional address. Once [checked], one that is not well formed is marked until it is put right. */
@Composable
private fun EmailField(email: String, onEmailChange: (String) -> Unit, checked: Boolean, onLeft: () -> Unit) {
    TextField(
        value = email,
        onValueChange = onEmailChange,
        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.hasFocus && email.isNotBlank()) onLeft() },
        label = stringResource(Res.string.contact_email_label),
        error = stringResource(Res.string.contact_email_invalid)
            .takeIf { checked && !isAcceptableContactEmail(email) },
    )
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        style = AppTheme.typography.caption,
        color = AppTheme.colors.onSurfaceVariant,
    )
}

@Composable
private fun TypePill(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(label = label, selected = selected, onSelectedChange = { onClick() })
}
