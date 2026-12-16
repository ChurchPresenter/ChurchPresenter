package org.churchpresenter.app.churchpresenter

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.web_back
import org.churchpresenter.web.presenter.CefManager
import org.churchpresenter.web.presenter.EmbeddedWebView
import org.churchpresenter.web.presenter.rememberWebNavController
import org.jetbrains.compose.resources.stringResource

/**
 * What the Bible tab's web search shows a Google or Bible Gateway page in: the built-in browser,
 * once it is ready, or null until then -- the panel then opens the operator's own browser.
 */
internal val bibleWebPageView: (@Composable (url: String, modifier: Modifier) -> Unit)?
    @Composable get() = if (CefManager.initialized) BibleWebPage else null

private val BibleWebPage: @Composable (String, Modifier) -> Unit = { url, modifier ->
    val nav = rememberWebNavController()
    Column(modifier) {
        IconButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(Res.string.web_back),
            onClick = { nav.goBack() },
            size = IconButtonSize.Small,
            hierarchy = ButtonHierarchy.Tertiary,
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            // An off-screen page loads each new address itself; a windowed one is opened on its first.
            if (CefManager.offscreen) {
                EmbeddedWebView(url = url, modifier = Modifier.fillMaxSize(), navController = nav)
            } else {
                key(url) { EmbeddedWebView(url = url, modifier = Modifier.fillMaxSize(), navController = nav) }
            }
        }
    }
}
