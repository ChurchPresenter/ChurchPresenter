package org.churchpresenter.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.bible.defaultTranslationAbbreviation
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_arrow_down
import org.churchpresenter.icons.generated.resources.ic_arrow_up
import org.churchpresenter.icons.generated.resources.ic_delete
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleTranslationSettings
import org.churchpresenter.settings.moveBibleTranslation
import org.churchpresenter.settings.removeBibleTranslation
import org.churchpresenter.settings.replaceBibleTranslation
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.composables.DropdownSettingsField
import org.churchpresenter.sharedui.composables.LabeledCheckbox
import org.churchpresenter.sharedui.composables.ScanningRow
import org.churchpresenter.sharedui.composables.SettingsScrollbar
import org.churchpresenter.sharedui.composables.SettingsScrollbarGutter
import org.churchpresenter.sharedui.composables.SettingsSection
import org.churchpresenter.sharedui.composables.rememberDropdownWidthFor
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.add_bible_translation
import org.churchpresenter.strings.generated.resources.bible_abbreviation_short
import org.churchpresenter.strings.generated.resources.bible_cross_references_enable
import org.churchpresenter.strings.generated.resources.bible_custom_name
import org.churchpresenter.strings.generated.resources.bible_italic_brackets
import org.churchpresenter.strings.generated.resources.bible_left_off_show
import org.churchpresenter.strings.generated.resources.bible_list_show
import org.churchpresenter.strings.generated.resources.bible_miscellaneous
import org.churchpresenter.strings.generated.resources.bible_search_in_enable
import org.churchpresenter.strings.generated.resources.bible_search_show_match_only
import org.churchpresenter.strings.generated.resources.bible_split_browse_mode
import org.churchpresenter.strings.generated.resources.bible_translation
import org.churchpresenter.strings.generated.resources.bible_translations
import org.churchpresenter.strings.generated.resources.bible_verse_auto_scroll
import org.churchpresenter.strings.generated.resources.book_names_hint
import org.churchpresenter.strings.generated.resources.move_translation_down
import org.churchpresenter.strings.generated.resources.move_translation_up
import org.churchpresenter.strings.generated.resources.none
import org.churchpresenter.strings.generated.resources.remove
import org.churchpresenter.strings.generated.resources.scanning_directory
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

/** [RowIconButton]'s size, which the picker's width leaves room for. */
private val REORDER_BUTTON_SIZE = 34.dp

/** Up, down and remove: every row's buttons once there is more than one translation. */
private const val ROW_BUTTONS_WITH_ARROWS = 3

/** A picker narrower than this is not worth showing a name in. */
private val PICKER_MIN_WIDTH = 120.dp

/** The gap between a slot's picker and the buttons beside it. */
private val ROW_GAP = spacing06

/**
 * The Bible tab of the settings dialog.
 *
 * Content only: which Bibles are in the stack and in what order, and the two flags
 * ([org.churchpresenter.settings.BibleSettings.splitBrowseMode]/
 * [org.churchpresenter.settings.BibleSettings.crossReferencesEnabled]) that decide what the live
 * Bible tab itself offers, rather than how anything looks. Everything about how a translation is
 * styled -- font, colour, margins, transitions, bilingual layout and the rest -- moved to the
 * Profiles tab with the rest of an output's appearance; a profile styles the stack this tab builds,
 * it does not choose what is in it.
 */
@Composable
fun BibleSettingsTab(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    // Null while the folder is still being read. Walking it and reading a header out of every module
    // used to happen inline here, so the whole dialog waited on it before painting once per open.
    val listing = rememberBibleFolderListing(settings.bibleSettings.storageDirectory)
    val bibleFilesInDirectory = listing?.files.orEmpty()
    // The renames are applied over the scan rather than baked into it, so typing in a name field
    // re-labels every picker on the next frame without walking the Bible folder again.
    val bibleFileDisplayNames = listing?.namesWith(settings.bibleSettings.customNames()).orEmpty()

    val scrollState = rememberScrollState()
    Box(
        modifier = Modifier.fillMaxSize().background(AppTheme.colors.surfaceVariant).padding(spacing12),
    ) {
        Box(modifier = Modifier.widthIn(max = 420.dp).fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(end = SettingsScrollbarGutter),
                verticalArrangement = Arrangement.spacedBy(spacing08),
            ) {
                TranslationsSection(
                    settings = settings,
                    onSettingsChange = onSettingsChange,
                    bibleFilesInDirectory = bibleFilesInDirectory,
                    bibleFileDisplayNames = bibleFileDisplayNames,
                    moduleTitles = listing?.titles.orEmpty(),
                    scanning = listing == null,
                )
                Text(
                    text = stringResource(Res.string.book_names_hint),
                    style = AppTheme.typography.caption,
                    color = AppTheme.colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = spacing04),
                )
                MiscellaneousSection(settings, onSettingsChange)
            }
            SettingsScrollbar(scrollState)
        }
    }
}

/** Which Bibles are in the stack, in what order, and the picker that adds the next one. */
@Composable
private fun TranslationsSection(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    bibleFilesInDirectory: List<String>,
    bibleFileDisplayNames: Map<String, String>,
    /** Each module's own header title, with no rename applied -- what a blank name box falls back to. */
    moduleTitles: Map<String, String>,
    scanning: Boolean,
) {
    val noneStr = stringResource(Res.string.none)
    val translations = settings.bibleSettings.translationList()
    val addTranslationLabel = stringResource(Res.string.add_bible_translation)
    val bibleDisplayOptions = listOf(noneStr) + bibleFilesInDirectory.map { fileName ->
        bibleFileDisplayNames[fileName] ?: fileName
    }
    SettingsSection(
        title = stringResource(Res.string.bible_translations),
        headerTrailing = {
            Text(
                text = translations.size.toString(),
                style = AppTheme.typography.captionSemiBold,
                color = AppTheme.colors.onSurfaceVariant,
                modifier = Modifier.padding(end = spacing10),
            )
        },
    ) {
        // One width for every picker in the stack, so the reorder and delete buttons beside them
        // form a straight column instead of stepping in and out with each Bible's name length.
        val measured = rememberDropdownWidthFor(bibleDisplayOptions + addTranslationLabel)
        val buttonSlots = if (translations.size > 1) ROW_BUTTONS_WITH_ARROWS else 1
        val damaged = rememberDamagedCounts(settings.bibleSettings.storageDirectory, translations.map { it.fileName })
        val markRoom = if (damaged.isEmpty()) 0.dp else DamagedMarkSize + ROW_GAP
        val reserved = (REORDER_BUTTON_SIZE + ROW_GAP) * buttonSlots + markRoom
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val pickerWidth = minOf(measured, (maxWidth - reserved).coerceAtLeast(PICKER_MIN_WIDTH))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing10),
            ) {
                translations.forEachIndexed { index, translation ->
                    TranslationRow(
                        index = index,
                        translation = translation,
                        translations = translations,
                        bibleFilesInDirectory = bibleFilesInDirectory,
                        bibleFileDisplayNames = bibleFileDisplayNames,
                        moduleTitle = moduleTitles[translation.fileName].orEmpty(),
                        damagedCount = damaged[translation.fileName] ?: 0,
                        storageDirectory = settings.bibleSettings.storageDirectory,
                        pickerWidth = pickerWidth,
                        noneStr = noneStr,
                        onSettingsChange = onSettingsChange,
                    )
                }
                val unselectedFiles = bibleFilesInDirectory.filter { candidate ->
                    translations.none { it.fileName == candidate }
                }
                // Hidden at the cap as well as when nothing is left to add: `addTranslation` refuses
                // past it, and a picker that answers a selection by doing nothing is worse than no
                // picker. Until the folder has been read there is nothing to offer yet — say so,
                // because an absent picker otherwise reads as "this folder holds no other translations".
                if (scanning) {
                    ScanningRow(stringResource(Res.string.scanning_directory))
                } else if (unselectedFiles.isNotEmpty() && translations.size < Constants.MAX_BIBLE_TRANSLATIONS) {
                    DropdownSettingsField(
                        modifier = Modifier.guideTarget(GuideTargets.BIBLE_ADD_TRANSLATION),
                        width = pickerWidth,
                        label = addTranslationLabel,
                        value = addTranslationLabel,
                        options = listOf(addTranslationLabel) +
                            unselectedFiles.map { bibleFileDisplayNames[it] ?: it },
                        onValueChange = { displayName ->
                            if (displayName != addTranslationLabel) {
                                val fileName = bibleFileDisplayNames.entries
                                    .find { it.value == displayName }?.key ?: displayName
                                onSettingsChange { app ->
                                    app.copy(bibleSettings = app.bibleSettings.addTranslation(fileName))
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

/** One slot: which Bible it holds, where it sits in the order, and the way to take it out. */
@Composable
private fun TranslationRow(
    index: Int,
    translation: BibleTranslationSettings,
    translations: List<BibleTranslationSettings>,
    bibleFilesInDirectory: List<String>,
    bibleFileDisplayNames: Map<String, String>,
    moduleTitle: String,
    damagedCount: Int,
    storageDirectory: String,
    pickerWidth: Dp,
    noneStr: String,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    // Every Bible except the ones other slots already hold. The stack is keyed by file name, so
    // picking a duplicate used to collapse two slots into one and take the other's fonts and colors
    // with it, silently and with no undo.
    val slotOptions = listOf(noneStr) + bibleFilesInDirectory
        .filter { candidate ->
            candidate == translation.fileName || translations.none { it.fileName == candidate }
        }
        .map { fileName -> bibleFileDisplayNames[fileName] ?: fileName }
    Column(verticalArrangement = Arrangement.spacedBy(spacing04)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ROW_GAP)) {
            DropdownSettingsField(
                width = pickerWidth,
                label = stringResource(Res.string.bible_translation, index + 1),
                value = bibleFileDisplayNames[translation.fileName] ?: translation.fileName,
                options = slotOptions,
                onValueChange = { displayName ->
                    val fileName = if (displayName == noneStr) {
                        ""
                    } else {
                        bibleFileDisplayNames.entries.find { it.value == displayName }?.key ?: displayName
                    }
                    onSettingsChange { app ->
                        // Setting a slot to None takes a translation out of the stack, so it has to
                        // carry the output selections with it exactly as the delete button does.
                        // Swapping which bible a slot holds does not: the positions are unchanged.
                        if (fileName.isEmpty()) {
                            app.removeBibleTranslation(index)
                        } else {
                            app.replaceBibleTranslation(index, fileName)
                        }
                    }
                },
            )
            // Every row shows both arrows, the end ones disabled, so the buttons form one straight
            // column; a single translation has nothing to move and shows neither.
            if (translations.size > 1) {
                RowIconButton(
                    onClick = { onSettingsChange { app -> app.moveBibleTranslation(index, -1) } },
                    text = stringResource(Res.string.move_translation_up),
                    icon = painterResource(IconRes.drawable.ic_arrow_up),
                    intent = ButtonIntent.Subtle,
                    enabled = index > 0,
                )
                RowIconButton(
                    onClick = { onSettingsChange { app -> app.moveBibleTranslation(index, 1) } },
                    text = stringResource(Res.string.move_translation_down),
                    icon = painterResource(IconRes.drawable.ic_arrow_down),
                    intent = ButtonIntent.Subtle,
                    enabled = index < translations.lastIndex,
                )
            }
            RowIconButton(
                onClick = { onSettingsChange { app -> app.removeBibleTranslation(index) } },
                text = stringResource(Res.string.remove),
                icon = painterResource(IconRes.drawable.ic_delete),
                intent = ButtonIntent.Critical,
            )
            if (damagedCount > 0) DamagedVersesMark(damagedCount)
        }
        TranslationIdentityRow(
            index = index,
            translation = translation,
            moduleTitle = moduleTitle,
            storageDirectory = storageDirectory,
            onSettingsChange = onSettingsChange,
        )
    }
}

/**
 * What this church calls the translation, as against what its `.spb` header calls it.
 *
 * Here rather than on the Profiles tab because these two are **global**: `withSparseBibleOverride`
 * pins them to the document, so a profile could never carry its own. They had drifted into the
 * styling panel's header and became unreachable when that header stopped being drawn -- which left
 * no way at all to rename a module or fix the abbreviation printed beside a verse.
 *
 * Both boxes stand empty until something is typed, and both show the module's own value as their
 * placeholder: blank means "keep using that", so the placeholder is the live value rather than a
 * hint about one.
 */
@Composable
private fun TranslationIdentityRow(
    index: Int,
    translation: BibleTranslationSettings,
    moduleTitle: String,
    storageDirectory: String,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    fun edit(transform: (BibleTranslationSettings) -> BibleTranslationSettings) {
        onSettingsChange { app ->
            app.copy(bibleSettings = app.bibleSettings.updateTranslation(index, transform))
        }
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(ROW_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextField(
            value = translation.customName,
            onValueChange = { typed -> edit { it.copy(customName = typed) } },
            label = stringResource(Res.string.bible_custom_name),
            placeholder = moduleTitle.ifBlank { translation.fileName.substringBeforeLast('.') },
            modifier = Modifier.weight(1f),
        )
        TextField(
            value = translation.customAbbreviation,
            onValueChange = { typed -> edit { it.copy(customAbbreviation = typed) } },
            label = stringResource(Res.string.bible_abbreviation_short),
            // The module's own abbreviation, which is exactly what a blank box falls back to on
            // screen -- so the placeholder is the live value rather than a hint about one.
            placeholder = defaultTranslationAbbreviation(moduleTitle, translation.fileName),
            modifier = Modifier.width(ABBREVIATION_FIELD_WIDTH),
        )
        BookNamesButton(
            translationName = translation.customName.ifBlank {
                moduleTitle.ifBlank { translation.fileName.substringBeforeLast('.') }
            },
            abbreviation = translation.customAbbreviation.ifBlank {
                defaultTranslationAbbreviation(moduleTitle, translation.fileName)
            },
            storageDirectory = storageDirectory,
            fileName = translation.fileName,
            overrides = translation.bookNameOverrides,
            onSave = { saved -> edit { it.copy(bookNameOverrides = saved) } },
            modifier = Modifier.width(BOOK_NAMES_KEY_WIDTH),
        )
    }
}

/** Wide enough for the longest abbreviation anyone writes; the name beside it takes the rest. */
private val ABBREVIATION_FIELD_WIDTH = 80.dp

private val BOOK_NAMES_KEY_WIDTH = 128.dp

/**
 * The two flags that decide what the live Bible tab itself offers -- content, not appearance, so
 * they stay here rather than moving to the Profiles tab with everything else this section used to
 * carry (translation spacing, bilingual layout, long-verse splitting, the divider -- all styling,
 * now on the Profiles tab's Bible pane).
 */
@Composable
private fun MiscellaneousSection(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    SettingsSection(title = stringResource(Res.string.bible_miscellaneous)) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing04)) {
            LabeledCheckbox(
                checked = settings.bibleSettings.splitBrowseMode,
                onCheckedChange = { enabled ->
                    onSettingsChange { s -> s.copy(bibleSettings = s.bibleSettings.copy(splitBrowseMode = enabled)) }
                },
                label = stringResource(Res.string.bible_split_browse_mode),
                modifier = Modifier.fillMaxWidth().padding(vertical = spacing02),
            )
            LabeledCheckbox(
                checked = settings.bibleSettings.crossReferencesEnabled,
                onCheckedChange = { enabled ->
                    onSettingsChange { s ->
                        s.copy(bibleSettings = s.bibleSettings.copy(crossReferencesEnabled = enabled))
                    }
                },
                label = stringResource(Res.string.bible_cross_references_enable),
                modifier = Modifier.fillMaxWidth().padding(vertical = spacing02),
            )
            LabeledCheckbox(
                checked = settings.bibleSettings.verseAutoScroll,
                onCheckedChange = { enabled ->
                    onSettingsChange { s -> s.copy(bibleSettings = s.bibleSettings.copy(verseAutoScroll = enabled)) }
                },
                label = stringResource(Res.string.bible_verse_auto_scroll),
                modifier = Modifier.fillMaxWidth().padding(vertical = spacing02),
            )
            LabeledCheckbox(
                checked = settings.bibleSettings.showLeftOffNote,
                onCheckedChange = { enabled ->
                    onSettingsChange { s -> s.copy(bibleSettings = s.bibleSettings.copy(showLeftOffNote = enabled)) }
                },
                label = stringResource(Res.string.bible_left_off_show),
                modifier = Modifier.fillMaxWidth().padding(vertical = spacing02),
            )
            LabeledCheckbox(
                checked = settings.bibleSettings.italicBrackets,
                onCheckedChange = { enabled ->
                    onSettingsChange { s -> s.copy(bibleSettings = s.bibleSettings.copy(italicBrackets = enabled)) }
                },
                label = stringResource(Res.string.bible_italic_brackets),
                modifier = Modifier.fillMaxWidth().padding(vertical = spacing02),
            )
            LabeledCheckbox(
                checked = settings.bibleSettings.searchInEnabled,
                onCheckedChange = { enabled ->
                    onSettingsChange { s -> s.copy(bibleSettings = s.bibleSettings.copy(searchInEnabled = enabled)) }
                },
                label = stringResource(Res.string.bible_search_in_enable),
                modifier = Modifier.fillMaxWidth().padding(vertical = spacing02),
            )
            LabeledCheckbox(
                checked = settings.bibleSettings.searchResultsShowMatchOnly,
                enabled = settings.bibleSettings.searchInEnabled,
                onCheckedChange = { enabled ->
                    onSettingsChange { s ->
                        s.copy(bibleSettings = s.bibleSettings.copy(searchResultsShowMatchOnly = enabled))
                    }
                },
                label = stringResource(Res.string.bible_search_show_match_only),
                modifier = Modifier.fillMaxWidth().padding(vertical = spacing02),
            )
            LabeledCheckbox(
                checked = settings.bibleSettings.showBiblesList,
                onCheckedChange = { enabled ->
                    onSettingsChange { s -> s.copy(bibleSettings = s.bibleSettings.copy(showBiblesList = enabled)) }
                },
                label = stringResource(Res.string.bible_list_show),
                modifier = Modifier.fillMaxWidth().padding(vertical = spacing02),
            )
        }
    }
}

@Composable
private fun RowIconButton(
    onClick: () -> Unit,
    text: String,
    icon: Painter,
    intent: ButtonIntent,
    enabled: Boolean = true,
) {
    Tooltip(text = text) {
        IconButton(
            icon = icon,
            contentDescription = text,
            onClick = onClick,
            size = IconButtonSize.Medium,
            hierarchy = ButtonHierarchy.Primary,
            intent = intent,
            enabled = enabled,
        )
    }
}
