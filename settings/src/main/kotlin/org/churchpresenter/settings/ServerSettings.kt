package org.churchpresenter.settings

import kotlinx.serialization.Serializable
import org.churchpresenter.settings.utils.Constants

@Serializable
data class ServerSettings(
    val enabled: Boolean = false,
    val port: Int = Constants.SERVER_DEFAULT_PORT,
    val apiKeyEnabled: Boolean = false,
    val apiKey: String = "",
    /** Optional fixed hostname/IP shown in the Server URL.
     *  Leave blank to auto-detect from the active network interface. */
    val serverHost: String = "",
    /** When false, POST /api/presentations/upload and POST /api/pictures/upload
     *  return 403 and no files are written to disk. */
    val fileUploadEnabled: Boolean = false,
    /**
     * Open the Presentation tab on this computer when a phone uploads a deck; off leaves the
     * operator where they are.
     */
    val openTabOnDeckUpload: Boolean = false,
    /** Serves the read-only schedule page at /schedule/view to the local network. */
    val scheduleViewEnabled: Boolean = false,
    /** Serves the web planner at /planner to the local network, for planning Calendar services. */
    val webPlannerEnabled: Boolean = false,
    /** Serves the verse on screen as XML at /api/live/bible.xml, for vMix titles. */
    val bibleXmlEnabled: Boolean = false,
    /** Maximum media-file upload size (in MB) accepted from companion devices. */
    val maxMediaUploadMb: Int = Constants.DEFAULT_MAX_MEDIA_UPLOAD_MB,
)

/** The ports a TCP server can listen on. */
val SERVER_PORTS = 1..65_535

/**
 * [text] as a port the companion server can listen on, or null when it is not one -- blank, or
 * past 65535, which the five-digit port field lets through and `ServerSocket` throws on.
 */
fun serverPortOrNull(text: String): Int? = text.toIntOrNull()?.takeIf { it in SERVER_PORTS }
