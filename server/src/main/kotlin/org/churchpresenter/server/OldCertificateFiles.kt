package org.churchpresenter.server

import org.churchpresenter.diagnostics.Log
import java.io.File

/** What versions that served HTTPS left in the app's data folder: two key stores and the CA certificate. */
private val OLD_CERTIFICATE_FILES = listOf("ca.jks", "server.jks", "ca.crt")

/**
 * Deletes the certificate files of the versions that served HTTPS from [dataDir]. Nothing reads them
 * any more, and the key stores hold private keys, so they are not left lying about.
 */
fun deleteOldCertificateFiles(dataDir: File = File(System.getProperty("user.home"), ".churchpresenter")) {
    OLD_CERTIFICATE_FILES.map { File(dataDir, it) }.filter { it.isFile }.forEach { file ->
        if (file.delete()) {
            Log.info("Server", "Deleted the unused ${file.name}")
        } else {
            Log.warn("Server", "Could not delete the unused ${file.name}")
        }
    }
}
