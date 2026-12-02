package org.churchpresenter.songlibrary

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.io.File
import org.churchpresenter.theme.AppThemeWrapper
import org.churchpresenter.theme.ThemeMode
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.songlibrary.generated.resources.Res
import org.churchpresenter.songlibrary.generated.resources.window_title
import org.churchpresenter.songlibrary.ui.SongLibraryApp

/**
 * The library on its own, for working on a folder of songs without opening the app.
 *
 * The folder is the first argument, or `~/ChurchPresenter/Songs` — which is where the app puts one
 * by default — so `./gradlew :songlibrary:run` opens something real.
 */
fun main(args: Array<String>) = application {
    val folder = File(args.firstOrNull() ?: defaultLibraryFolder())
    Window(
        onCloseRequest = ::exitApplication,
        title = stringResource(Res.string.window_title),
        state = rememberWindowState(placement = WindowPlacement.Maximized, width = 1420.dp, height = 880.dp),
    ) {
        // The same wrapper the app opens this window in, so the standalone build and the hosted
        // one are the same window -- and so `MaterialTheme.semantic` is provided either way.
        AppThemeWrapper(theme = ThemeMode.SYSTEM) {
            SongLibraryApp(libraryFolder = folder)
        }
    }
}

private fun defaultLibraryFolder(): String =
    File(System.getProperty("user.home"), "ChurchPresenter/Songs").absolutePath
