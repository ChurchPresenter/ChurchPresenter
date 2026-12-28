package org.churchpresenter.bibleformats.catalog

import io.ktor.client.HttpClient
import org.churchpresenter.bibleformats.ParsedBible
import org.churchpresenter.bibleformats.XmlToSpbConverter
import org.churchpresenter.diagnostics.CrashReporter
import org.xml.sax.SAXException
import java.io.File
import java.io.IOException
import java.nio.channels.UnresolvedAddressException

/** What a step of an install came to: its value, or the outcome that ends the install there. */
internal sealed interface InstallStep<out T> {
    data class Done<T>(val value: T) : InstallStep<T>
    data class Stopped(val outcome: BibleInstallOutcome) : InstallStep<Nothing>
}

/**
 * The steps every catalog's install shares: download, check, parse, and convert into place.
 *
 * [archive] names the catalog in what is reported ("eBible", "Zefania").
 */
internal class ModuleInstall(
    private val archive: String,
    private val module: BibleModule,
    private val onProgress: (InstallProgress) -> Unit,
) {
    private val tags = mapOf("subsystem" to "bible_install", "module" to module.fileStem)

    /** Streams [url] to [destination]. Cancelling is the user closing the dialog, and passes through. */
    suspend fun download(
        url: String,
        destination: File,
        http: HttpClient,
        retryFloorMs: Long,
    ): InstallStep<BibleInstallSupport.DownloadResult> {
        val step = try {
            InstallStep.Done(
                BibleInstallSupport.downloadTo(
                    url = url,
                    destination = destination,
                    http = http,
                    expectedBytes = module.sizeBytes,
                    retryFloorMs = retryFloorMs,
                ) { onProgress(InstallProgress(InstallPhase.DOWNLOADING, it)) },
            )
        } catch (e: BibleInstallSupport.DownloadStalledException) {
            InstallStep.Stopped(stalled(e))
        } catch (e: IOException) {
            InstallStep.Stopped(downloadFailed(e))
        } catch (e: UnresolvedAddressException) {
            InstallStep.Stopped(downloadFailed(e))
        }
        return if (step is InstallStep.Done && step.value.status !in 200..299) {
            InstallStep.Stopped(refused(step.value.status))
        } else {
            step
        }
    }

    /**
     * Whether [file] is the one the catalog listed, by size and by git blob hash.
     *
     * The hash comes free with the listing, so integrity is checked end to end without the archive
     * publishing a checksum of its own. It also rejects the two bodies a file host hands back
     * instead of a module: a 404 page and an LFS pointer.
     */
    fun isAsListed(file: File, bytesWritten: Long): Boolean {
        if (module.sizeBytes > 0 && bytesWritten != module.sizeBytes) return false
        return module.checksum.isBlank() ||
            BibleInstallSupport.gitBlobSha1(file).equals(module.checksum, ignoreCase = true)
    }

    /** What [read] makes of the module, stopping when it cannot be read or holds no verses. */
    fun parse(read: () -> ParsedBible): InstallStep<ParsedBible> {
        val step = try {
            InstallStep.Done(read())
        } catch (e: IOException) {
            InstallStep.Stopped(parseFailed(e))
        } catch (e: SAXException) {
            InstallStep.Stopped(parseFailed(e))
        } catch (e: IllegalArgumentException) {
            InstallStep.Stopped(parseFailed(e))
        }
        return if (step is InstallStep.Done && !step.value.hasVerses) {
            InstallStep.Stopped(BibleInstallOutcome.ConversionFailed)
        } else {
            step
        }
    }

    /** Writes [parsed] to [spbPart] and moves it into [targetDir]; the progress bar starts at [from]. */
    fun convertIntoPlace(parsed: ParsedBible, spbPart: File, targetDir: File, from: Float): BibleInstallOutcome {
        XmlToSpbConverter.write(parsed, spbPart) { fraction ->
            onProgress(
                InstallProgress(
                    InstallPhase.CONVERTING,
                    from + (BibleInstallSupport.CONVERT_END - from) * fraction,
                ),
            )
        }
        if (!BibleInstallSupport.looksLikeModule(spbPart)) return BibleInstallOutcome.ConversionFailed

        onProgress(InstallProgress(InstallPhase.INSTALLING, BibleInstallSupport.CONVERT_END))
        val destination = File(targetDir, module.fileName)
        return try {
            BibleInstallSupport.moveIntoPlace(spbPart, destination)
            onProgress(InstallProgress(InstallPhase.INSTALLING, 1f))
            BibleInstallOutcome.Success(destination, parsed.name, parsed.books.size, parsed.rights)
        } catch (e: IOException) {
            writeFailed(e)
        } catch (e: SecurityException) {
            writeFailed(e)
        }
    }

    private fun refused(status: Int): BibleInstallOutcome {
        CrashReporter.reportWarning(
            "$archive download returned HTTP $status (${module.fileStem})",
            tags = tags,
        )
        return BibleInstallOutcome.HttpError(status)
    }

    private fun stalled(e: BibleInstallSupport.DownloadStalledException) = BibleInstallSupport.reportedStall(
        "$archive download stalled",
        e,
        tags + mapOf(
            "reason" to "stalled",
            "attempts" to e.attempts.toString(),
            "bytes_written" to e.bytesWritten.toString(),
            "expected_bytes" to module.sizeBytes.toString(),
        ),
        BibleInstallOutcome.DownloadStalled,
    )

    private fun downloadFailed(e: Exception) = BibleInstallSupport.reported(
        "$archive download failed (${module.fileStem})",
        e,
        tags,
        BibleInstallOutcome.NetworkError,
    )

    private fun parseFailed(e: Exception) = BibleInstallSupport.reported(
        "$archive module could not be parsed (${module.fileStem})",
        e,
        tags,
        BibleInstallOutcome.ConversionFailed,
    )

    private fun writeFailed(e: Exception) = BibleInstallSupport.reported(
        "Could not write Bible into place (${module.fileStem})",
        e,
        tags,
        BibleInstallOutcome.WriteFailed,
    )
}
