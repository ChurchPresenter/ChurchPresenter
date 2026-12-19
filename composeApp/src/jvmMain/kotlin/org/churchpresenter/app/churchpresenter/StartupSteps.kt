package org.churchpresenter.app.churchpresenter

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.runBlocking
import org.churchpresenter.canvas.CameraDeviceCatalog
import org.churchpresenter.diagnostics.CrashReporter
import org.churchpresenter.web.presenter.CefManager

internal fun refreshCamerasInBackground() {
    Thread {
        runCatching { runBlocking { CameraDeviceCatalog.refresh() } }
    }.apply { isDaemon = true }.start()
}

/** What a report says about the web engine this launch got. */
internal fun tagWebEngine() {
    CrashReporter.setTag("jcef.available", CefManager.initialized.toString())
    CrashReporter.setTag("web.render", if (CefManager.offscreen) "offscreen" else "windowed")
    if (CefManager.macOsUnsupported) CrashReporter.setTag("jcef.macos_unsupported", "true")
    if (CefManager.windowsUnsupported) CrashReporter.setTag("jcef.windows_unsupported", "true")
}
