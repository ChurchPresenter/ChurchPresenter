package org.churchpresenter.profiles

import org.churchpresenter.hosanna.composables.interaction.rowClick
import org.churchpresenter.hosanna.composables.interaction.linkClick
import org.churchpresenter.hosanna.composables.selection.SwitchControl
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LinkOff
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.content_bible_translations_all
import org.churchpresenter.strings.generated.resources.profile_default_value
import org.churchpresenter.strings.generated.resources.profile_defaults
import org.churchpresenter.strings.generated.resources.profile_different_from
import org.churchpresenter.strings.generated.resources.profile_different_from_masters
import org.churchpresenter.strings.generated.resources.profile_linked_profiles
import org.churchpresenter.strings.generated.resources.profile_no_changes
import org.churchpresenter.strings.generated.resources.profile_show_more
import org.churchpresenter.strings.generated.resources.profile_unlink
import org.churchpresenter.strings.generated.resources.profile_value_off
import org.churchpresenter.strings.generated.resources.profile_value_on
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.defaultBaseline
import org.churchpresenter.settings.defaultChanges
import org.churchpresenter.settings.changesFrom
import org.churchpresenter.settings.valueAt
import org.churchpresenter.settings.withDefaultAt
import org.churchpresenter.settings.withValueAt
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08

/** How many of a linked profile's changes the card lists before "Show N more". */
private const val SHOWN_CHANGES = 6
private val INLINE_NUMBER_RANGE = -10_000..10_000

/**
 * The preview column's card about the profile's link: every setting a linked profile has changed
 * from its master, each with its value to edit in place and Revert; the profiles following a master;
 * or, standalone, the way to General to link it.
 */
@Composable
internal fun LinkContextCard(
    link: ProfileLink,
    actions: ProfileLinkActions,
    onOpenPage: (ProfilePage) -> Unit,
    onValueChange: (path: String, value: JsonElement) -> Unit,
    /** The profile with a setting put back at its default -- see [DefaultsCard]. */
    onProfileChange: (OutputProfile) -> Unit,
) {
    val master = link.master
    when {
        master != null -> DifferencesCard(link, master, actions, onOpenPage, onValueChange)
        link.followers.isNotEmpty() -> {
            PreviewSideCard(Modifier.testTag(CONTEXT_CARD_TAG)) {
                CardTitle(stringResource(Res.string.profile_linked_profiles), link.followers.size)
                link.followers.forEach { follower ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppTheme.shapes.chip)
                            .rowClick { actions.onSelectProfile(follower.id) }
                            .padding(vertical = spacing04),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            followerLabel(follower, link.profile.id),
                            fontSize = AppTheme.typography.caption.fontSize,
                            modifier = Modifier.weight(1f),
                        )
                        val changes = follower.changesFrom(link.profile.id)
                        if (changes > 0) ChangesChip(changes)
                    }
                }
            }
            DefaultsCard(link.profile, onOpenPage, onValueChange, onProfileChange)
        }
        else -> {
            DefaultsCard(link.profile, onOpenPage, onValueChange, onProfileChange)
            StandaloneContextCard(onOpenGeneral = { onOpenPage(ProfilePage.General) })
        }
    }
}

/**
 * Every setting a master or standalone profile holds at other than its default -- as a linked
 * profile's card lists what differs from its master -- each with the default beside it, its own value
 * to edit in place, and Revert to put the default back.
 */
@Composable
private fun DefaultsCard(
    profile: OutputProfile,
    onOpenPage: (ProfilePage) -> Unit,
    onValueChange: (String, JsonElement) -> Unit,
    onProfileChange: (OutputProfile) -> Unit,
) {
    var expanded by remember(profile.id) { mutableStateOf(false) }
    val changes = remember(profile) { groupedAcrossTranslations(defaultChanges(profile), profile) }
    val baseline = remember(profile) { profile.defaultBaseline() }
    val defaults = stringResource(Res.string.profile_defaults)
    val source = stringResource(Res.string.profile_default_value)
    val all = stringResource(Res.string.content_bible_translations_all)
    val names = rememberSettingNames()
    PreviewSideCard(Modifier.testTag(DEFAULTS_CARD_TAG)) {
        CardTitle(stringResource(Res.string.profile_different_from, defaults), changes.size)
        if (changes.isEmpty()) {
            Text(
                stringResource(Res.string.profile_no_changes, defaults),
                fontSize = AppTheme.typography.caption.fontSize,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
        val shown = if (expanded) changes else changes.take(SHOWN_CHANGES)
        shown.forEach { paths ->
            val path = paths.first()
            if (paths.size == 1) {
                ChangeRow(path, profile, source, baseline.valueAt(path), names, onOpenPage, onValueChange) {
                    onProfileChange(profile.withDefaultAt(path))
                }
            } else {
                // One row for every translation: an edit or Revert reaches them all, in one write.
                ChangeRow(
                    path = path,
                    profile = profile,
                    sourceName = source,
                    sourceValue = baseline.valueAt(path),
                    names = names,
                    onOpenPage = onOpenPage,
                    onValueChange = { _, value ->
                        onProfileChange(paths.fold(profile) { p, at -> p.withValueAt(at, value) })
                    },
                    label = "${settingPathLabel(path.replace(TRANSLATION_ENTRY, "translations"), names)} · $all",
                    onRevert = { onProfileChange(paths.fold(profile) { p, at -> p.withDefaultAt(at) }) },
                )
            }
        }
        if (!expanded && changes.size > SHOWN_CHANGES) {
            LinkText(stringResource(Res.string.profile_show_more, changes.size - SHOWN_CHANGES), { expanded = true })
        }
    }
}

/**
 * [changes] as the rows that list them: a setting changed alike on every translation of [profile] is
 * one row of all its paths, and everything else a row of its own. In the order they first appear.
 */
internal fun groupedAcrossTranslations(changes: List<String>, profile: OutputProfile): List<List<String>> {
    val translations = profile.bibleSettings.translations.size
    val byShape = changes.groupBy { it.replace(TRANSLATION_ENTRY, ANY_TRANSLATION) }
    val emitted = mutableSetOf<String>()
    return changes.mapNotNull { path ->
        val shape = path.replace(TRANSLATION_ENTRY, ANY_TRANSLATION)
        val group = byShape.getValue(shape)
        val alike = shape != path && translations > 1 && group.size == translations &&
            group.map { profile.valueAt(it) }.distinct().size == 1
        when {
            !alike -> listOf(path)
            emitted.add(shape) -> group
            else -> null
        }
    }
}

/** One translation's entry in a path -- not a Bible box, which names its translation in its key. */
private val TRANSLATION_ENTRY = Regex("""translations\[(?:\\.|[^]\\])*]""")
private const val ANY_TRANSLATION = "translations[*]"

/** Test handle for the card listing what a profile changes from the defaults. */
internal const val DEFAULTS_CARD_TAG = "profile_defaults_card"

@Composable
private fun DifferencesCard(
    link: ProfileLink,
    master: OutputProfile,
    actions: ProfileLinkActions,
    onOpenPage: (ProfilePage) -> Unit,
    onValueChange: (String, JsonElement) -> Unit,
) {
    var expanded by remember(link.profile.id) { mutableStateOf(false) }
    // Worked out once per profile and masters, not on every frame: each line reads its master's
    // value by path, and the card recomposes with every edit made on the page beside it.
    val changes = remember(link.profile, link.sectionMasters, master) { link.changeLines(master) }
    val names = rememberSettingNames()
    // Named for the master while there is one; a profile following several says so rather than
    // naming one of them for changes made against another.
    val title = if (link.sectionMasters.values.all { it.id == master.id }) {
        stringResource(Res.string.profile_different_from, master.displayName())
    } else {
        stringResource(Res.string.profile_different_from_masters)
    }
    PreviewSideCard(Modifier.testTag(CONTEXT_CARD_TAG)) {
        CardTitle(title, changes.size)
        if (changes.isEmpty()) {
            Text(
                stringResource(Res.string.profile_no_changes, master.displayName()),
                fontSize = AppTheme.typography.caption.fontSize,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
        val shown = if (expanded) changes else changes.take(SHOWN_CHANGES)
        shown.forEach { line ->
            ChangeRow(
                path = line.path,
                profile = link.profile,
                sourceName = line.sourceName,
                sourceValue = line.sourceValue,
                names = names,
                onOpenPage = onOpenPage,
                onValueChange = onValueChange,
                page = line.page,
                onRevert = { link.onRevert(listOf(line.path)) },
            )
        }
        if (!expanded && changes.size > SHOWN_CHANGES) {
            LinkText(stringResource(Res.string.profile_show_more, changes.size - SHOWN_CHANGES), { expanded = true })
        }
        ActionKey(Icons.Filled.LinkOff, stringResource(Res.string.profile_unlink), actions.onUnlink)
    }
}

@Composable
private fun CardTitle(text: String, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing08)) {
        Text(text, fontSize = AppTheme.typography.label.fontSize, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f, fill = false))
        if (count > 0) ChangesChip(count, short = true)
    }
}

/**
 * One changed setting: its name, which opens its page, what it is changed from -- [sourceName]'s
 * [sourceValue], the master's or the default -- then [profile]'s own value to edit, and Revert.
 */
@Composable
private fun ChangeRow(
    path: String,
    profile: OutputProfile,
    sourceName: String,
    sourceValue: JsonElement?,
    names: SettingNames,
    onOpenPage: (ProfilePage) -> Unit,
    onValueChange: (String, JsonElement) -> Unit,
    /** What the row is called -- the setting's own name, unless it stands for several. */
    label: String = settingPathLabel(path, names),
    /** The page [path] is edited on, which its name opens; null for one no page shows. */
    page: ProfilePage? = pageForPath(path),
    onRevert: () -> Unit,
) {
    val on = stringResource(Res.string.profile_value_on)
    val off = stringResource(Res.string.profile_value_off)
    Column(Modifier.fillMaxWidth().testTag(changeRowTag(path)), verticalArrangement = Arrangement.spacedBy(spacing02)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing08)) {
            Text(
                text = label,
                fontSize = AppTheme.typography.caption.fontSize,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .then(if (page != null) Modifier.linkClick { onOpenPage(page) } else Modifier),
            )
            sourceValue?.let { names.value(it, on, off) }
                ?.takeIf { it.isNotBlank() }
                ?.let { MasterValueText(sourceName, it) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing08)) {
            InlineValue(profile, path, names, on, off, onValueChange, Modifier.weight(1f))
            RevertLink(onRevert)
        }
    }
}

/** The value at [path], editable where it is a switch or a whole number, and read out otherwise. */
@Composable
private fun InlineValue(
    profile: OutputProfile,
    path: String,
    names: SettingNames,
    on: String,
    off: String,
    onValueChange: (String, JsonElement) -> Unit,
    modifier: Modifier,
) {
    val value = profile.valueAt(path)
    val primitive = value as? JsonPrimitive
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        when {
            primitive?.booleanOrNull != null -> SwitchControl(
                checked = primitive.booleanOrNull == true,
                onCheckedChange = { onValueChange(path, JsonPrimitive(it)) },
            )
            primitive != null && !primitive.isString && primitive.intOrNull != null -> RowStepper(
                value = primitive.intOrNull ?: 0,
                onValueChange = { onValueChange(path, JsonPrimitive(it)) },
                range = INLINE_NUMBER_RANGE,
            )
            else -> Text(
                value?.let { names.value(it, on, off) }.orEmpty(),
                fontSize = AppTheme.typography.caption.fontSize,
                color = AppTheme.colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Test handle for one change in the card. */
internal fun changeRowTag(path: String): String = "profile_change_$path"
