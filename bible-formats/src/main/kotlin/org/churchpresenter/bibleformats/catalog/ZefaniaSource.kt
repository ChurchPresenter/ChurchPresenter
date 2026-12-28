package org.churchpresenter.bibleformats.catalog

import io.ktor.client.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.bibleformats.XmlToSpbConverter
import java.io.File

/**
 * The Zefania XML archive: a preservation mirror of the SourceForge Zefania project.
 *
 * Smaller and less consistently licensed than [EBibleSource], but it carries translations eBible
 * doesn't, so it stays on offer as a second tab. Each module is one XML file inside a zip, and the
 * copyright is only visible once that file has been parsed — which is why it is reported after the
 * install rather than in the list.
 */
object ZefaniaSource : BibleSource {

    override val sourceId = BibleSourceId.ZEFANIA

    override suspend fun catalog(nowMillis: Long): BibleCatalogOutcome =
        when (val outcome = ZefaniaRepositoryIndex.fetch(nowMillis = nowMillis)) {
            is ZefaniaRepositoryIndex.IndexOutcome.Success -> {
                // The archive names its folders by code alone, so the names come from elsewhere.
                val languageNames = BibleLanguageNames.table()
                BibleCatalogOutcome.Success(
                    outcome.index.modules.map { it.toBibleModule(languageNames) },
                    outcome.stale,
                )
            }
            is ZefaniaRepositoryIndex.IndexOutcome.RateLimited ->
                BibleCatalogOutcome.RateLimited(outcome.resetEpochSeconds)
            ZefaniaRepositoryIndex.IndexOutcome.NetworkError -> BibleCatalogOutcome.NetworkError
            ZefaniaRepositoryIndex.IndexOutcome.Failure -> BibleCatalogOutcome.Failure
        }

    internal fun ZefaniaRepositoryIndex.Module.toBibleModule(
        languageNames: Map<String, LanguageNaming> = emptyMap(),
    ) = BibleModule(
        sourceId = BibleSourceId.ZEFANIA,
        downloadKey = path,
        checksum = blobSha,
        sizeBytes = sizeBytes,
        language = language,
        languageName = languageNames[language]?.english.orEmpty(),
        languageNativeName = languageNames[language]?.native.orEmpty(),
        identifier = identifier,
        displayName = displayName,
        releaseDate = releaseDate,
        fileStem = fileStem,
    )

    override suspend fun install(
        module: BibleModule,
        targetDir: File,
        onProgress: (InstallProgress) -> Unit,
    ): BibleInstallOutcome =
        installZefania(module, targetDir, BibleInstallSupport.defaultHttp, onProgress = onProgress)

    internal suspend fun installZefania(
        module: BibleModule,
        targetDir: File,
        http: HttpClient,
        retryFloorMs: Long = BibleInstallSupport.DEFAULT_DOWNLOAD_RETRY_FLOOR_MS,
        onProgress: (InstallProgress) -> Unit,
    ): BibleInstallOutcome = withContext(Dispatchers.IO) {
        val scratch = BibleInstallSupport.prepareInstall(targetDir)
            ?: return@withContext BibleInstallOutcome.NoDirectory

        try {
            val install = ModuleInstall("Zefania", module, onProgress)
            val zipFile = File(scratch, "module.zip")
            val spbPart = BibleInstallSupport.partFileIn(scratch, module.fileName)

            val url = ZefaniaRepositoryIndex.rawUrlFor(module.downloadKey)
            val downloaded = when (val step = install.download(url, zipFile, http, retryFloorMs)) {
                is InstallStep.Stopped -> return@withContext step.outcome
                is InstallStep.Done -> step.value
            }
            if (!install.isAsListed(zipFile, downloaded.bytesWritten)) {
                return@withContext BibleInstallOutcome.ChecksumMismatch
            }

            onProgress(InstallProgress(InstallPhase.EXTRACTING, BibleInstallSupport.DOWNLOAD_END))
            val xmlFile = BibleInstallSupport
                .extractEntries(zipFile, scratch) { it.endsWith(".xml", ignoreCase = true) }
                .values.maxByOrNull { it.length() }
                ?: return@withContext BibleInstallOutcome.CorruptArchive
            onProgress(InstallProgress(InstallPhase.EXTRACTING, BibleInstallSupport.EXTRACT_END))

            val parsing = install.parse { XmlToSpbConverter.parse(xmlFile) }
            when (parsing) {
                is InstallStep.Stopped -> parsing.outcome
                is InstallStep.Done ->
                    install.convertIntoPlace(parsing.value, spbPart, targetDir, from = BibleInstallSupport.EXTRACT_END)
            }
        } finally {
            scratch.deleteRecursively()
        }
    }
}
