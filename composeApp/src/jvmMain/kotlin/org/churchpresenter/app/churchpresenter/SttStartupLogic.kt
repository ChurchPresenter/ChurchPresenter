package org.churchpresenter.app.churchpresenter

import org.churchpresenter.settings.STTSettings

/** Whether the captions server should be dialed on its own at startup: switched on, and an address to dial. */
internal fun shouldConnectSttOnStartup(stt: STTSettings): Boolean =
    stt.connectOnStartup && stt.serverUrl.isNotBlank() && stt.serverUrl != "http://" && stt.serverUrl != "https://"

/**
 * Whether captions should go on air now: the startup connection is set to, it is up, captions are not
 * already live, and this run has not done it before. Once only, so an operator who takes captions down
 * is not overruled by the next reconnect.
 */
internal fun shouldGoLiveOnStartup(
    stt: STTSettings,
    connected: Boolean,
    captionsLive: Boolean,
    alreadyDone: Boolean,
): Boolean =
    shouldConnectSttOnStartup(stt) && stt.goLiveOnStartup && connected && !captionsLive && !alreadyDone
