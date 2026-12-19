package org.churchpresenter.appsettings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_check
import org.churchpresenter.icons.generated.resources.ic_download
import org.churchpresenter.icons.generated.resources.ic_error
import org.churchpresenter.icons.generated.resources.ic_refresh
import org.churchpresenter.icons.generated.resources.ic_warning
import org.churchpresenter.media.composables.isVlcArchMismatch
import org.churchpresenter.media.composables.isVlcAvailable
import org.churchpresenter.media.composables.isVlcLoadFailed
import org.churchpresenter.media.composables.recheckVlcAvailability
import org.churchpresenter.sharedui.composables.CopyLinkIconButton
import org.churchpresenter.sharedui.utils.SystemClipboard
import org.churchpresenter.sharedui.utils.UrlOpener
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.setup_media_failed_title
import org.churchpresenter.strings.generated.resources.setup_media_get_vlc
import org.churchpresenter.strings.generated.resources.setup_media_missing_body
import org.churchpresenter.strings.generated.resources.setup_media_missing_title
import org.churchpresenter.strings.generated.resources.setup_media_pick_mac
import org.churchpresenter.strings.generated.resources.setup_media_ready_body
import org.churchpresenter.strings.generated.resources.setup_media_recheck_hint
import org.churchpresenter.strings.generated.resources.setup_media_reinstall
import org.churchpresenter.strings.generated.resources.setup_media_right_version
import org.churchpresenter.strings.generated.resources.setup_media_title
import org.churchpresenter.strings.generated.resources.setup_media_why_body
import org.churchpresenter.strings.generated.resources.setup_media_why_title
import org.churchpresenter.strings.generated.resources.setup_media_wrong_arch_title
import org.churchpresenter.strings.generated.resources.setup_step5_download
import org.churchpresenter.strings.generated.resources.setup_step5_download_intel
import org.churchpresenter.strings.generated.resources.setup_step5_download_silicon
import org.churchpresenter.strings.generated.resources.setup_step5_linux_tip
import org.churchpresenter.strings.generated.resources.setup_step5_recheck
import org.churchpresenter.strings.generated.resources.setup_step5_subtitle
import org.churchpresenter.strings.generated.resources.setup_step5_vlc_load_failed_detail
import org.churchpresenter.strings.generated.resources.setup_step5_vlc_ok
import org.churchpresenter.strings.generated.resources.setup_step5_vlc_wrong_arch_detail
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

/** The real probe: re-runs [recheckVlcAvailability] and reads the two detail flags it leaves behind. */
private fun vlcCheckResultFromRecheck(): VlcCheckResult =
    VlcCheckResult(recheckVlcAvailability(), isVlcArchMismatch, isVlcLoadFailed)

/** Which of the four VLC states a check landed in. */
private enum class VlcState { READY, MISSING, WRONG_ARCH, FAILED }

private fun VlcCheckResult.state(): VlcState = when {
    available -> VlcState.READY
    archMismatch -> VlcState.WRONG_ARCH
    loadFailed -> VlcState.FAILED
    else -> VlcState.MISSING
}

/**
 * Step 7: whether VLC is ready, and how to get it when it is not.
 */
@Composable
internal fun VlcStep(
    initial: VlcCheckResult = VlcCheckResult(isVlcAvailable, isVlcArchMismatch, isVlcLoadFailed),
    osName: String = System.getProperty("os.name", "").lowercase(),
    arch: String = System.getProperty("os.arch", "").lowercase(),
    onRecheck: suspend () -> VlcCheckResult = { vlcCheckResultFromRecheck() },
    onOpenDownloadPage: (String) -> Unit = { UrlOpener.launch(it) },
    /**
     * How the download address is copied.
     *
     * The wizard is where a machine whose browser cannot be reached is most likely to be met — and
     * where it opens is the operating system's choice, not the app's, so on a two-screen setup the
     * page can land on the projection output. A parameter for the same reason
     * [onOpenDownloadPage] is one: a test observes the copy rather than taking the real clipboard.
     */
    copyText: (String) -> Unit = { SystemClipboard.copy(it) },
) {
    val isMac = remember { "mac" in osName || "darwin" in osName }
    val isWin = remember { "win" in osName }
    val isArm = remember { "aarch64" in arch || "arm" in arch }
    val isLinux = remember { !isMac && !isWin }

    var check by remember { mutableStateOf(initial) }
    var rechecking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val state = check.state()

    val downloadUrl = remember {
        when {
            isWin -> "https://www.videolan.org/vlc/download-windows.html"
            isMac -> "https://www.videolan.org/vlc/download-macosx.html"
            else -> "https://www.videolan.org/vlc/download-linux.html"
        }
    }

    WizardPanelHeader(
        icon = Icons.Filled.OndemandVideo,
        title = stringResource(Res.string.setup_media_title),
        subtitle = stringResource(Res.string.setup_step5_subtitle),
    )
    VlcStatusCard(state)
    if (state != VlcState.READY) {
        WizardCard {
            Text(
                text = stringResource(fixLabel(state, isMac)),
                style = AppTheme.typography.caption,
                fontWeight = FontWeight.SemiBold,
                color = AppTheme.colors.onSurfaceVariant,
            )
            DownloadButtons(
                isMac = isMac,
                isArm = isArm,
                // A wrong build has one right answer; otherwise the person picks their Mac.
                offerBoth = state != VlcState.WRONG_ARCH,
                onDownload = { onOpenDownloadPage(downloadUrl) },
                copyLink = { CopyLinkIconButton(url = downloadUrl, onCopy = copyText) },
            )
            WizardCardRule()
            Row(
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing12),
            ) {
                WizardCardText(stringResource(Res.string.setup_media_recheck_hint), Modifier.weight(1f))
                StandardButton(
                    text = stringResource(Res.string.setup_step5_recheck),
                    icon = painterResource(IconRes.drawable.ic_refresh),
                    onClick = {
                        scope.launch {
                            rechecking = true
                            check = withContext(Dispatchers.IO) { onRecheck() }
                            rechecking = false
                        }
                    },
                    hierarchy = ButtonHierarchy.Secondary,
                    intent = ButtonIntent.Neutral,
                    enabled = !rechecking,
                )
            }
        }
        if (isLinux) {
            LaterNote(stringResource(Res.string.setup_step5_linux_tip))
        }
    }
    InfoCard(
        title = stringResource(Res.string.setup_media_why_title),
        body = stringResource(Res.string.setup_media_why_body),
    )
}

/** The line over the download buttons: what the person is choosing between. */
private fun fixLabel(state: VlcState, isMac: Boolean): StringResource = when (state) {
    VlcState.WRONG_ARCH -> Res.string.setup_media_right_version
    VlcState.FAILED -> Res.string.setup_media_reinstall
    else -> if (isMac) Res.string.setup_media_pick_mac else Res.string.setup_media_get_vlc
}

/**
 * The download button, or on a Mac both builds with this Mac's first and raised.
 *
 * @param offerBoth whether a Mac sees the other build as well as its own.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DownloadButtons(
    isMac: Boolean,
    isArm: Boolean,
    offerBoth: Boolean,
    onDownload: () -> Unit,
    copyLink: @Composable () -> Unit,
) {
    val own = when {
        !isMac -> Res.string.setup_step5_download
        isArm -> Res.string.setup_step5_download_silicon
        else -> Res.string.setup_step5_download_intel
    }
    val other = if (isArm) Res.string.setup_step5_download_intel else Res.string.setup_step5_download_silicon
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(spacing08),
        verticalArrangement = Arrangement.spacedBy(spacing08),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        StandardButton(
            text = stringResource(own),
            icon = painterResource(IconRes.drawable.ic_download),
            onClick = onDownload,
        )
        if (isMac && offerBoth) {
            StandardButton(
                text = stringResource(other),
                onClick = onDownload,
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
            )
        }
        copyLink()
    }
}

/** The tinted card at the top: one of the four VLC states, with what it means. */
@Composable
private fun VlcStatusCard(state: VlcState) {
    val colors = AppTheme.colors
    val look = when (state) {
        VlcState.READY -> StatusLook(colors.successContainer, colors.success, IconRes.drawable.ic_check)
        VlcState.MISSING, VlcState.WRONG_ARCH ->
            StatusLook(colors.warningContainer, colors.warning, IconRes.drawable.ic_warning)
        VlcState.FAILED -> StatusLook(colors.errorContainer, colors.error, IconRes.drawable.ic_error)
    }
    val (title, body) = when (state) {
        VlcState.READY -> Res.string.setup_step5_vlc_ok to Res.string.setup_media_ready_body
        VlcState.MISSING -> Res.string.setup_media_missing_title to Res.string.setup_media_missing_body
        VlcState.WRONG_ARCH -> Res.string.setup_media_wrong_arch_title to Res.string.setup_step5_vlc_wrong_arch_detail
        VlcState.FAILED -> Res.string.setup_media_failed_title to Res.string.setup_step5_vlc_load_failed_detail
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppTheme.shapes.card)
            .background(look.container)
            .padding(spacing16),
        horizontalArrangement = Arrangement.spacedBy(spacing12),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(CircleShape).background(look.accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(look.icon),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = look.container,
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing04)) {
            Text(
                text = stringResource(title),
                style = AppTheme.typography.reading,
                fontWeight = FontWeight.Bold,
                color = look.accent,
            )
            Text(
                text = stringResource(body),
                style = AppTheme.typography.body,
                color = colors.onSurface,
            )
        }
    }
}

private class StatusLook(val container: Color, val accent: Color, val icon: DrawableResource)
