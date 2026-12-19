package org.churchpresenter.bibletab.catalog

import org.churchpresenter.hosanna.composables.model.ProgressSpinnerSize
import org.churchpresenter.hosanna.composables.progress.ProgressSpinner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import org.churchpresenter.sharedui.guide.LocalSpotlightHost
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import org.churchpresenter.hosanna.composables.surface.AlertDialog
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.sharedui.utils.OwnedDialogWindow
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_catalog_attribution
import org.churchpresenter.strings.generated.resources.bible_catalog_done
import org.churchpresenter.strings.generated.resources.bible_catalog_empty
import org.churchpresenter.strings.generated.resources.bible_catalog_empty_hint
import org.churchpresenter.strings.generated.resources.bible_catalog_installed
import org.churchpresenter.strings.generated.resources.bible_catalog_installed_summary
import org.churchpresenter.strings.generated.resources.bible_catalog_loading
import org.churchpresenter.strings.generated.resources.bible_catalog_retry
import org.churchpresenter.strings.generated.resources.bible_catalog_rights
import org.churchpresenter.strings.generated.resources.bible_catalog_source_ebible
import org.churchpresenter.strings.generated.resources.bible_catalog_source_zefania
import org.churchpresenter.strings.generated.resources.bible_catalog_title
import org.churchpresenter.strings.generated.resources.bible_catalog_source_beblia
import org.churchpresenter.strings.generated.resources.ok
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.bibleformats.catalog.BebliaSource
import org.churchpresenter.bibleformats.catalog.BibleModule
import org.churchpresenter.bibleformats.catalog.BibleSource
import org.churchpresenter.bibleformats.catalog.EBibleSource
import org.churchpresenter.bibleformats.catalog.ZefaniaSource
import org.churchpresenter.theme.ProvideUiScale
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing20

@Composable
fun BibleCatalogBrowserDialog(
    storageDirectory: String,
    onDismiss: () -> Unit,
    onBibleInstalled: (fileName: String) -> Unit
) {
    val sources: List<Pair<BibleSource, StringResource>> = remember {
        listOf(
            EBibleSource to Res.string.bible_catalog_source_ebible,
            ZefaniaSource to Res.string.bible_catalog_source_zefania,
            BebliaSource to Res.string.bible_catalog_source_beblia,
        )
    }
    val viewModels = remember(storageDirectory) {
        sources.map { (source, _) -> BibleCatalogViewModel(source, storageDirectory) }
    }
    val tabLabels = sources.map { (_, label) -> stringResource(label) }
    DisposableEffect(viewModels) {
        onDispose { viewModels.forEach { it.dispose() } }
    }

    val mainWindowState = LocalMainWindowState.current
    val dialogState = rememberCenteredDialogState(mainWindowState, 860.dp, 780.dp)

    OwnedDialogWindow(
        onCloseRequest = onDismiss,
        state = dialogState,
        title = stringResource(Res.string.bible_catalog_title),
        resizable = true
    ) {
        ProvideUiScale {
            // This window's own spotlight: Wick's "add a Bible translation" tour rings its list.
            LocalSpotlightHost.current(Modifier.fillMaxSize()) {
                BibleCatalogBrowserDialogContent(
                    viewModels = viewModels,
                    tabLabels = tabLabels,
                    onDismiss = onDismiss,
                    onBibleInstalled = onBibleInstalled,
                )
            }
        }
    }
}

@Composable
fun BibleCatalogBrowserDialogContent(
    viewModels: List<BibleCatalogViewModel>,
    tabLabels: List<String>,
    onDismiss: () -> Unit,
    onBibleInstalled: (fileName: String) -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) }
    val viewModel = viewModels[selectedTab]

    LaunchedEffect(viewModels) {
        viewModels.forEach { it.refreshInstalled() }
    }

    LaunchedEffect(viewModel) {
        viewModel.refreshInstalled()
        viewModel.load()
    }

    var pendingInstall by remember { mutableStateOf<BibleModule?>(null) }

    val markInstalledEverywhere: (String) -> Unit = { fileName ->
        viewModels.forEach { it.markInstalled(fileName) }
        onBibleInstalled(fileName)
    }

    Panel(modifier = Modifier.fillMaxSize(), color = AppTheme.colors.surface) {
        Column(modifier = Modifier.fillMaxSize().padding(spacing20)) {
            Header(installedCount = viewModels.first().installedFiles.size)
            Spacer(Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SourceSegmentedControl(
                    tabLabels = tabLabels,
                    selectedTab = selectedTab,
                    onSelect = { selectedTab = it }
                )
                Spacer(Modifier.weight(1f))
                LanguageDropdown(
                    languages = viewModel.languages,
                    selectedLanguage = viewModel.selectedLanguage,
                    onLanguageChange = { viewModel.selectedLanguage = it },
                )
            }
            Spacer(Modifier.height(12.dp))

            SearchField(viewModel)
            Spacer(Modifier.height(12.dp))

            Messages(viewModel, onRetryInstall = { viewModel.retryLastInstall(markInstalledEverywhere) })

            CatalogModuleArea(
                viewModel = viewModel,
                onInstall = { pendingInstall = it },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))
            CatalogFooter(onDismiss)
        }
    }

    pendingInstall?.let { module ->
        LicenceConfirmation(
            module = module,
            isReinstall = viewModel.isInstalled(module),
            onConfirm = {
                pendingInstall = null
                viewModel.install(module, markInstalledEverywhere)
            },
            onDismiss = { pendingInstall = null }
        )
    }

    InstalledNotice(viewModel)
}

/** The catalogue itself, or what stands in for it: loading, a retry, or an empty search. */
@Composable
private fun CatalogModuleArea(
    viewModel: BibleCatalogViewModel,
    onInstall: (BibleModule) -> Unit,
    modifier: Modifier,
) {
    Box(modifier = modifier) {
        when {
            viewModel.isLoading && viewModel.modules.isEmpty() -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ProgressSpinner(size = ProgressSpinnerSize.Regular)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(Res.string.bible_catalog_loading),
                        style = AppTheme.typography.body,
                        color = AppTheme.colors.onSurface.copy(alpha = 0.7f)
                    )
                }
            }
            viewModel.catalogError != null && viewModel.modules.isEmpty() -> {
                StandardButton(
                    text = stringResource(Res.string.bible_catalog_retry),
                    onClick = { viewModel.load() },
                    modifier = Modifier.align(Alignment.Center),
                    hierarchy = ButtonHierarchy.Tertiary,
                )
            }
            viewModel.visibleModules.isEmpty() -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = AppTheme.colors.onSurface.copy(alpha = 0.35f)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(Res.string.bible_catalog_empty),
                        style = AppTheme.typography.body,
                        fontWeight = FontWeight.SemiBold,
                        color = AppTheme.colors.onSurface.copy(alpha = 0.8f)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(Res.string.bible_catalog_empty_hint),
                        style = AppTheme.typography.caption,
                        color = AppTheme.colors.onSurface.copy(alpha = 0.6f)
                    )
                }
            }
            else -> {
                val listState = rememberLazyListState()
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .guideTarget(GuideTargets.BIBLE_CATALOG_LIST)
                        .padding(end = spacing12),
                    verticalArrangement = Arrangement.spacedBy(spacing04)
                ) {
                    items(viewModel.visibleModules, key = { it.key }) { module ->
                        ModuleRow(
                            module = module,
                            showDate = module.displayName.trim().lowercase() in viewModel.duplicateDisplayNames,
                            isInstalled = viewModel.isInstalled(module),
                            isInstalling = viewModel.installingKey == module.key,
                            phase = viewModel.installPhase,
                            progress = viewModel.installProgress,
                            anyInstallRunning = viewModel.installingKey != null,
                            onInstall = { onInstall(module) }
                        )
                    }
                }
                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(listState),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                )
            }
        }
    }
}

/** The sources' attribution and the button that closes the browser. */
@Composable
private fun CatalogFooter(onDismiss: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Filled.Warning,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = AppTheme.colors.onSurface.copy(alpha = 0.6f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(Res.string.bible_catalog_attribution),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))

        StandardButton(text = stringResource(Res.string.bible_catalog_done), onClick = onDismiss)
    }
}

/** What was just installed, and its rights statement, once an install has finished. */
@Composable
private fun InstalledNotice(viewModel: BibleCatalogViewModel) {
    val installed = viewModel.lastInstalled ?: return
    AlertDialog(
        onDismissRequest = { viewModel.dismissInstalledNotice() },
        title = { Text(stringResource(Res.string.bible_catalog_installed)) },
        text = {
            Column {
                Text(stringResource(Res.string.bible_catalog_installed_summary, installed.title, installed.books))
                if (installed.rights.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(Res.string.bible_catalog_rights, installed.rights),
                        style = AppTheme.typography.caption,
                        color = AppTheme.colors.onSurface.copy(alpha = 0.7f)
                    )
                }
            }
        },
        confirmButton = {
            StandardButton(
                text = stringResource(Res.string.ok),
                onClick = { viewModel.dismissInstalledNotice() },
                hierarchy = ButtonHierarchy.Tertiary,
            )
        }
    )
}
