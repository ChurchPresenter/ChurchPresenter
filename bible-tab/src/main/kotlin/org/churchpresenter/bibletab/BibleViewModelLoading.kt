package org.churchpresenter.bibletab

import androidx.compose.runtime.MutableState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.bible.Bible
import org.churchpresenter.bible.BibleLoadError
import org.churchpresenter.bibleedits.BibleEditsStore
import org.churchpresenter.bibleedits.applySavedEdits
import org.churchpresenter.bibleformats.catalog.BibleInstallSupport
import org.churchpresenter.diagnostics.Log
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.BibleSyncMode
import org.churchpresenter.settings.BibleTranslationSettings
import org.churchpresenter.settings.operatorBibleSettings
import java.io.File
import java.io.IOException

/**
 * Reading modules off disk, following a settings change, and mirroring a linked instance.
 */

internal fun BibleViewModel.updateSettings(newSettings: AppSettings) {
    // The app's settings are already what newSettings says; a view model built on a fixed value is
    // handed the new one here.
    if (settings is MutableState<AppSettings> && settings.value != newSettings) settings.value = newSettings
    val previous = followed
    followed = newSettings
    if (translationReloadRequired(previous.bibleSettings, newSettings.bibleSettings)) {
        loadBibles()
        return
    }
    applyTranslationOrder()
    if (previous.bibleSettings.searchTarget() != newSettings.bibleSettings.searchTarget() && _isSearchMode.value) {
        performSearch()
    }

    // Turning splitting on or off -- or moving the threshold across what is on screen -- re-cuts
    // whatever is already up, from its first page.
    if (previous.operatorBibleSettings().splitLongVerses != newSettings.operatorBibleSettings().splitLongVerses ||
        previous.operatorBibleSettings().longVerseWordCount != newSettings.operatorBibleSettings().longVerseWordCount
    ) {
        publishVersePage(VERSE_PAGE_FIRST)
    }

    // A rename reads no file, so it is applied to the modules already in memory rather than by
    // re-reading a folder of them for a label. It has to be applied to the *loaded* module and not
    // only to the pickers: the verse on screen carries a copy of the name and abbreviation it was
    // built with, which is why the selection is pushed again below -- without that, clearing a
    // rename would take effect in every dropdown and in none of the output.
    if (previous.bibleSettings.customNameKey() == newSettings.bibleSettings.customNameKey()) return
    val settings = newSettings.bibleSettings
    _loadedTranslations.value.forEach { translation ->
        val (name, abbreviation) = settings.customNameOf(translation.fileName)
        translation.bible.applyNameOverride(name, abbreviation)
        translation.bible.applyBookNameOverrides(settings.bookNameOverridesOf(translation.fileName))
    }
    _primaryBible.value?.let { primary ->
        // The books-only module shown while the full parse is still running is not in that list.
        if (_loadedTranslations.value.none { it.bible === primary }) {
            val fileName = settings.translationList().firstOrNull()?.fileName.orEmpty()
            val (name, abbreviation) = settings.customNameOf(fileName)
            primary.applyNameOverride(name, abbreviation)
            primary.applyBookNameOverrides(settings.bookNameOverridesOf(fileName))
        }
        _books.value = primary.getCanonicalBooks()
        refreshFilteredLists()
    }
    if (_verses.value.isNotEmpty()) _verseSelectionToken.value++
}

internal fun BibleViewModel.translationReloadRequired(previous: BibleSettings, next: BibleSettings): Boolean {
    if (previous.storageDirectory != next.storageDirectory) return true
    val before = previous.translationSelectionKey()
    val after = next.translationSelectionKey()
    if (before.firstOrNull() != after.firstOrNull()) return true
    return before.toSet() != after.toSet()
}

internal fun BibleViewModel.applyTranslationOrder() {
    val current = _loadedTranslations.value
    if (current.isEmpty()) return
    val desired = appSettings.bibleSettings.translationSelectionKey()
    val reordered = desired.mapNotNull { fileName -> current.firstOrNull { it.fileName == fileName } }
    if (reordered.size != current.size) {
        loadBibles()
        return
    }
    if (reordered == current) return
    _loadedTranslations.value = reordered
    _loadedBibles.value = reordered.map { it.bible }

    _secondaryBible.value = reordered.getOrNull(1)?.bible

    if (_verses.value.isNotEmpty()) bumpSelectionForStackChange()
}

private val cacheFileMoveLock = Any()

/**
 * Writes a cached module by building it beside its destination and moving it into place.
 *
 * `writeBytes` truncates the existing file first, so anything reading it at that moment — this
 * instance's own server handing the module to a downstream follower, or a load already under way —
 * sees a file that is briefly empty and then partly written. A move swaps whole files instead.
 *
 * Each write builds in a part file of its own: a reconnect can deliver the same translations again
 * while the last delivery is still being written, and two writers sharing one part file left the
 * second moving a file the first had already moved away.
 *
 * The moves themselves take turns. On Windows the fallback in `moveIntoPlace` deletes the destination
 * and then renames onto it, so a second writer landing between those steps fails the first with
 * `FileAlreadyExistsException`.
 *
 * A write that fails keeps the copy already cached. On Windows a module this instance has open
 * cannot be replaced ("being used by another process"), and that must not end the sync.
 */
internal fun writeCacheFile(cacheFile: File, bytes: ByteArray) {
    try {
        val part = File.createTempFile("${cacheFile.name}.", ".part", cacheFile.parentFile)
        try {
            part.writeBytes(bytes)
            synchronized(cacheFileMoveLock) {
                BibleInstallSupport.moveIntoPlace(part, cacheFile)
            }
        } finally {
            part.delete()
        }
    } catch (e: IOException) {
        Log.warn("bible-sync", "could not update ${cacheFile.name}, keeping the cached copy: ${e.message}")
    }
}

fun BibleViewModel.invalidateInstanceLinkBibleCache() {
    val primary = File(remoteBibleCacheDir, "primary.spb")
    val secondary = File(remoteBibleCacheDir, "secondary.spb")
    val dynamicDeleted = remoteTranslationCacheFiles.fold(false) { deleted, (_, file) -> file.delete() or deleted }
    val deleted = primary.delete() or secondary.delete() or dynamicDeleted
    remoteTranslationCacheFiles = emptyList()
    remoteSyncLog(
        "cache_invalidated",
        mapOf("kind" to "bible", "deleted" to deleted),
    )
}

fun BibleViewModel.setInstanceLinkSource(
    active: Boolean,
    mode: BibleSyncMode,
    fetchBibleFile: (suspend () -> ByteArray?)?,
    fetchSecondaryBibleFile: (suspend () -> ByteArray?)?,
    fetchBibleTranslations: (suspend () -> List<Pair<String, ByteArray>>)? = null,
) {
    if (!active) {
        if (remoteModeActive) {
            remoteModeActive = false
            syncMode = BibleSyncMode.FULL_REPLICA
            remoteBibleCacheFile = null
            remoteSecondaryBibleCacheFile = null
            remoteTranslationCacheFiles = emptyList()
            loadBibles()
        }
        return
    }
    remoteModeActive = true
    syncMode = mode
    if (mode == BibleSyncMode.REFERENCE_ONLY) {
        remoteBibleCacheFile = null
        remoteSecondaryBibleCacheFile = null
        remoteTranslationCacheFiles = emptyList()
        remoteSyncLog(
            "bible_sync_result",
            mapOf("mode" to mode.name, "primaryDownloaded" to false, "secondaryDownloaded" to false),
        )
        loadBibles()
        return
    }
    viewModelScope.launch {
        val translations = fetchBibleTranslations?.invoke().orEmpty()
        if (translations.isNotEmpty()) {
            remoteTranslationCacheFiles = withContext(Dispatchers.IO) {
                remoteBibleCacheDir.mkdirs()
                translations.mapIndexed { index, (fileName, bytes) ->
                    val cacheFile = File(remoteBibleCacheDir, "translation-$index.spb")
                    writeCacheFile(cacheFile, bytes)
                    fileName to cacheFile
                }
            }
            remoteBibleCacheFile = remoteTranslationCacheFiles.firstOrNull()?.second
            remoteSecondaryBibleCacheFile = remoteTranslationCacheFiles.getOrNull(1)?.second
            loadBibles()
            return@launch
        }
        val cacheFile = File(remoteBibleCacheDir, "primary.spb")
        var primaryDownloaded = cacheFile.exists()
        if (!cacheFile.exists()) {
            val bytes = fetchBibleFile?.invoke()
            if (bytes == null) {
                remoteSyncLog(
                    "bible_sync_result",
                    mapOf(
                        "mode" to mode.name,
                        "primaryDownloaded" to false,
                        "secondaryDownloaded" to false,
                        "reason" to "primary_fetch_failed",
                    ),
                )
                return@launch
            }
            withContext(ioDispatcher) {
                remoteBibleCacheDir.mkdirs()
                writeCacheFile(cacheFile, bytes)
            }
            primaryDownloaded = true
        }
        remoteBibleCacheFile = cacheFile

        val secondaryCacheFile = File(remoteBibleCacheDir, "secondary.spb")
        var secondaryDownloaded = secondaryCacheFile.exists()
        if (!secondaryCacheFile.exists()) {
            val bytes = fetchSecondaryBibleFile?.invoke()
            if (bytes != null) {
                withContext(ioDispatcher) {
                    remoteBibleCacheDir.mkdirs()
                    writeCacheFile(secondaryCacheFile, bytes)
                }
                secondaryDownloaded = true
            }
        }
        remoteSecondaryBibleCacheFile = secondaryCacheFile.takeIf { it.exists() }

        remoteSyncLog(
            "bible_sync_result",
            mapOf(
                "mode" to mode.name,
                "primaryDownloaded" to primaryDownloaded,
                "secondaryDownloaded" to secondaryDownloaded,
            ),
        )
        loadBibles()
    }
}

internal fun BibleViewModel.loadBibles() {
    loadChapterJob?.cancel()
    loadChapterJob = null
    // A module kept for the search box may be the one that changed on disk; read it again when next searched.
    searchOnlyTranslations.clear()
    val previousBookId = _primaryBible.value?.getBookId(_selectedBookIndex.value)
    watchModules()
    viewModelScope.launch {
        _isLoading.value = true
        _isFullyLoadedFlow.value = false

        _loadErrors.value = emptyList()
        _loadWarnings.value = emptyList()
        try {
            val useReplica = remoteModeActive && syncMode == BibleSyncMode.FULL_REPLICA
            val configuredTranslations = appSettings.bibleSettings.translationList()
            val sources = resolveTranslationSources(useReplica, configuredTranslations)
            val primaryPath = sources.primaryPath
            val secondaryPath = sources.secondaryPath
            val translationSources = sources.files
            val missingTranslations = sources.missing

            val bookNameMappingDeferred = async(ioDispatcher) {
                try { BibleBookNames.getBookNameMapping() } catch (_: Exception) { emptyMap() }
            }
            val englishBookNamesDeferred = async(ioDispatcher) {
                try { BibleBookNames.getEnglishBookNames() } catch (_: Exception) { emptyList() }
            }
            val quickPrimary = primaryPath?.let { path ->
                val rename = configuredTranslations.firstOrNull()
                async(ioDispatcher) {
                    try {
                        Bible().apply {
                            loadBooksOnly(path.absolutePath)
                            applyNameOverride(rename?.customName, rename?.customAbbreviation)
                            applyBookNameOverrides(rename?.bookNameOverrides.orEmpty())
                        }
                    } catch (_: Exception) { null }
                }
            }

            val booksOnlyBible = quickPrimary?.await()
            _bookNameMapping.value = bookNameMappingDeferred.await()
            _englishBookNames.value = englishBookNamesDeferred.await()

            if (booksOnlyBible != null && booksOnlyBible.getBookCount() > 0) {
                _primaryBible.value = booksOnlyBible
                _books.value = booksOnlyBible.getCanonicalBooks()
                refreshFilteredLists()
            }

            val modules = loadModules(useReplica, configuredTranslations, translationSources)
            val loaded = modules.loaded
            val primary = modules.primary
            val secondary = modules.secondary

            _loadErrors.value = missingTranslations + modules.errors
            // A linked instance's copies are the primary's to repair, not this machine's.
            _loadWarnings.value = if (remoteModeActive) emptyList() else rowWarningsFor(translationSources, loaded)

            if (remoteModeActive) {
                remoteSyncLog(
                    "bible_load_result",
                    mapOf(
                        "primaryPath" to primaryPath?.absolutePath,
                        "secondaryPath" to secondaryPath?.absolutePath,
                        "primaryLoaded" to (primary != null),
                        "secondaryLoaded" to (secondary != null),
                    ),
                )
            }

            _primaryBible.value = primary
            _secondaryBible.value = secondary
            _loadedTranslations.value = loaded
            _loadedBibles.value = loaded.map { it.bible }
            onBibleFilePathsChanged?.invoke(translationSources.map { it.second.absolutePath })
            if (secondary != null) {
                secondaryPath?.let {
                    onSecondaryBibleFilePathChanged?.invoke(it.absolutePath)
                }
            }

            if (primary != null) {
                applyLoadedPrimary(primary, previousBookId)
                onBibleLoaded?.invoke(primary, configuredTranslations.firstOrNull()?.fileName.orEmpty())
            } else if (booksOnlyBible == null) {
                _books.value = emptyList()
                _verses.value = emptyList()
                refreshFilteredLists()
            }
        } finally {
            _isLoading.value = false
            _isFullyLoadedFlow.value = true
        }
    }
}

/** Where each configured translation's module actually is, and which ones are missing. */
private class TranslationSources(
    val primaryPath: File?,
    val secondaryPath: File?,
    val files: List<Pair<String, File>>,
    val missing: List<BibleLoadError>,
)

private fun BibleViewModel.resolveTranslationSources(
    useReplica: Boolean,
    configuredTranslations: List<BibleTranslationSettings>,
): TranslationSources {
    val storageDirectory = appSettings.bibleSettings.storageDirectory
    fun configuredFile(index: Int): File? = configuredTranslations.getOrNull(index)
        ?.fileName?.takeIf { it.isNotEmpty() }
        ?.let { name -> storageDirectory.takeIf { it.isNotEmpty() }?.let { File(it, name) } }
        ?.takeIf { it.exists() }

    val primaryPath = if (useReplica) remoteBibleCacheFile?.takeIf { it.exists() } else configuredFile(0)
    val secondaryPath =
        if (useReplica) remoteSecondaryBibleCacheFile?.takeIf { it.exists() } else configuredFile(1)

    val files = when {
        useReplica && remoteTranslationCacheFiles.isNotEmpty() -> remoteTranslationCacheFiles
        useReplica -> listOfNotNull(primaryPath, secondaryPath).mapIndexed { index, path ->
            (configuredTranslations.getOrNull(index)?.fileName ?: path.name) to path
        }
        else -> configuredTranslations.mapNotNull { translation ->
            File(storageDirectory, translation.fileName)
                .takeIf { it.exists() }
                ?.let { translation.fileName to it }
        }
    }

    val present = files.map { it.first }.toSet()
    val missing = if (useReplica) {
        emptyList()
    } else {
        configuredTranslations
            .filter { it.fileName.isNotEmpty() && it.fileName !in present }
            .map {
                BibleLoadError(
                    resourcePath = File(storageDirectory, it.fileName).absolutePath,
                    reason = BibleViewModel.MODULE_FILE_MISSING,
                    partial = false,
                )
            }
    }
    return TranslationSources(primaryPath, secondaryPath, files, missing)
}

/** Points the book list, selection and verses at a freshly loaded primary module. */
private suspend fun BibleViewModel.applyLoadedPrimary(primary: Bible, previousBookId: Int?) {
    _books.value = primary.getCanonicalBooks()
    placeDetectionsIn(primary)

    val bookCount = minOf(primary.getBookCount(), BibleViewModel.CANONICAL_BOOK_COUNT)
    val fallbackIndex = _selectedBookIndex.value.coerceIn(0, (bookCount - 1).coerceAtLeast(0))
    val clampedBookIndex = if (previousBookId != null) {
        (0 until bookCount).firstOrNull { primary.getBookId(it) == previousBookId } ?: fallbackIndex
    } else {
        fallbackIndex
    }
    _selectedBookIndex.value = clampedBookIndex
    val bookId = primary.getBookId(clampedBookIndex)
    val chapterResult = withContext(ioDispatcher) { primary.getChapter(bookId, _selectedChapter.value) }
    _verses.value = chapterResult.verses
    _selectedVerseIndex.value =
        _selectedVerseIndex.value.coerceIn(0, (chapterResult.verses.size - 1).coerceAtLeast(0))
    refreshFilteredLists()

    if (previousBookId != null && _verses.value.isNotEmpty()) bumpSelectionForStackChange()
}

/** Every configured module read off disk, with the primary/secondary picked out of them. */
private class LoadedModules(
    val loaded: List<BibleViewModel.LoadedTranslation>,
    val primary: Bible?,
    val secondary: Bible?,
    val errors: List<BibleLoadError>,
)

private suspend fun BibleViewModel.loadModules(
    useReplica: Boolean,
    configuredTranslations: List<BibleTranslationSettings>,
    translationSources: List<Pair<String, File>>,
): LoadedModules = coroutineScope {
    val englishNames = _englishBookNames.value
    // An Instance Link replica is the primary's text, so this machine's corrections stay off it.
    val editsStore = if (useReplica) null else verseEditsFolder()?.let(::BibleEditsStore)
    val bibleDeferred = translationSources.map { (identity, path) ->
        val rename = configuredTranslations.firstOrNull { it.fileName == identity }
        identity to async(ioDispatcher) {
            // No try: loadFromSpb reports a bad module through loadError instead of throwing, and
            // the rename only trims two strings.
            Bible().apply {
                loadFromSpb(path.absolutePath, englishNames)
                applyNameOverride(rename?.customName, rename?.customAbbreviation)
                applyBookNameOverrides(rename?.bookNameOverrides.orEmpty())
                editsStore?.let { applySavedEdits(it, identity) }
            }
        }
    }
    val loadedByFile = bibleDeferred.associate { (fileName, deferred) -> fileName to deferred.await() }
    val orderedIdentities = bibleDeferred.map { it.first }
    val loaded = orderedIdentities.mapNotNull { fileName ->
        loadedByFile[fileName]?.let { BibleViewModel.LoadedTranslation(fileName, it) }
    }
    val useRemoteIdentities = useReplica && remoteTranslationCacheFiles.isNotEmpty()
    val primaryIdentity = if (useRemoteIdentities) {
        orderedIdentities.firstOrNull()
    } else {
        configuredTranslations.firstOrNull()?.fileName ?: orderedIdentities.firstOrNull()
    }
    val secondaryIdentity = if (useRemoteIdentities) {
        orderedIdentities.getOrNull(1)
    } else {
        configuredTranslations.getOrNull(1)?.fileName ?: orderedIdentities.getOrNull(1)
    }

    // A module that threw is reported as such; one that read is reported by its own loadError,
    // which is null — and so dropped — when it read cleanly.
    val errors = orderedIdentities.mapNotNull { identity ->
        val path = translationSources.first { it.first == identity }.second
        val bible = loadedByFile[identity]
        if (bible == null) {
            BibleLoadError(path.absolutePath, BibleViewModel.MODULE_LOAD_THREW, partial = false)
        } else {
            bible.loadError
        }
    }
    LoadedModules(
        loaded = loaded,
        primary = primaryIdentity?.let { loadedByFile[it] },
        secondary = secondaryIdentity?.let { loadedByFile[it] },
        errors = errors,
    )
}
