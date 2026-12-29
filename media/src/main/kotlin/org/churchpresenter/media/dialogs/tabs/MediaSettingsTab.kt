package org.churchpresenter.media.dialogs.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.presentation.AnimationType
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.selection.CheckboxControl
import org.churchpresenter.hosanna.composables.selection.Slider
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.animation_crossfade
import org.churchpresenter.strings.generated.resources.animation_fade
import org.churchpresenter.strings.generated.resources.animation_none
import org.churchpresenter.strings.generated.resources.animation_slide_left
import org.churchpresenter.strings.generated.resources.animation_slide_right
import org.churchpresenter.strings.generated.resources.animation_type
import org.churchpresenter.strings.generated.resources.auto_scroll_interval
import org.churchpresenter.strings.generated.resources.loop
import org.churchpresenter.strings.generated.resources.presentation_animate_keynote
import org.churchpresenter.strings.generated.resources.seconds_suffix
import org.churchpresenter.strings.generated.resources.slideshow_settings
import org.churchpresenter.strings.generated.resources.transition_duration
import org.churchpresenter.strings.generated.resources.transition_settings
import org.churchpresenter.strings.generated.resources.unit_ms
import org.churchpresenter.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private val AUTO_SCROLL_SECONDS = NumberRange(min = 1.0, max = 30.0)

/** A transition's length, in 50 ms steps. */
private val TRANSITION_MILLIS = NumberRange(min = 100.0, max = 2000.0, step = 50.0)

@Composable
fun MediaSettingsTab(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.surfaceVariant)
            .padding(8.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .background(AppTheme.colors.surface, AppTheme.shapes.card)
                .border(1.dp, AppTheme.colors.outline.copy(alpha = 0.3f), AppTheme.shapes.card)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SlideshowSection(settings, onSettingsChange)
            TransitionSection(settings, onSettingsChange)
        }
    }
}

@Composable
private fun ColumnScope.SlideshowSection(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    SectionHeader(stringResource(Res.string.slideshow_settings))

    Spacer(modifier = Modifier.height(4.dp))

    // Auto-scroll interval with Loop checkbox
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.auto_scroll_interval),
            style = AppTheme.typography.body,
            color = AppTheme.colors.onSurface,
            modifier = Modifier.width(140.dp),
        )
        Slider(
            value = settings.pictureSettings.autoScrollInterval.toDouble(),
            onValueChange = { value ->
                onSettingsChange { s ->
                    s.copy(pictureSettings = s.pictureSettings.copy(autoScrollInterval = value.toFloat()))
                }
            },
            contentDescription = stringResource(Res.string.auto_scroll_interval),
            range = AUTO_SCROLL_SECONDS,
            modifier = Modifier.weight(1f),
            valueText = "${settings.pictureSettings.autoScrollInterval.toInt()}" +
                stringResource(Res.string.seconds_suffix),
        )
    }

    // Loop checkbox
    SettingRow(stringResource(Res.string.loop)) {
        CheckboxControl(
            checked = settings.pictureSettings.isLooping,
            onCheckedChange = { value ->
                onSettingsChange { s ->
                    s.copy(pictureSettings = s.pictureSettings.copy(isLooping = value))
                }
            },
            modifier = Modifier.size(24.dp),
        )
    }

    // Keynote animated playback (the parser is reverse-engineered — this is the
    // one-click escape hatch back to static slides if a .key renders wrong)
    SettingRow(stringResource(Res.string.presentation_animate_keynote)) {
        CheckboxControl(
            checked = settings.presentationSettings.animateKeynote,
            onCheckedChange = { value ->
                onSettingsChange { s ->
                    s.copy(presentationSettings = s.presentationSettings.copy(animateKeynote = value))
                }
            },
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun ColumnScope.TransitionSection(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    Spacer(modifier = Modifier.height(8.dp))

    SectionHeader(stringResource(Res.string.transition_settings))

    Spacer(modifier = Modifier.height(4.dp))

    // Transition duration slider with 50ms snap
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.transition_duration),
            style = AppTheme.typography.body,
            color = AppTheme.colors.onSurface,
            modifier = Modifier.width(140.dp),
        )
        Slider(
            value = settings.pictureSettings.transitionDuration.toDouble(),
            onValueChange = { picked ->
                val snappedValue = picked.toFloat()
                onSettingsChange { s ->
                    s.copy(pictureSettings = s.pictureSettings.copy(transitionDuration = snappedValue))
                }
            },
            contentDescription = stringResource(Res.string.transition_duration),
            range = TRANSITION_MILLIS,
            modifier = Modifier.weight(1f),
            valueText = settings.pictureSettings.transitionDuration.toInt().toString() +
                stringResource(Res.string.unit_ms),
        )
    }

    Spacer(modifier = Modifier.height(4.dp))

    // Animation type DropdownSelector
    SettingRow(stringResource(Res.string.animation_type)) {
        val crossfadeText = stringResource(Res.string.animation_crossfade)
        val fadeText = stringResource(Res.string.animation_fade)
        val slideLeftText = stringResource(Res.string.animation_slide_left)
        val slideRightText = stringResource(Res.string.animation_slide_right)
        val noneText = stringResource(Res.string.animation_none)

        val animationTypeString = settings.pictureSettings.animationType
        val animationType = when (animationTypeString) {
            Constants.ANIMATION_FADE -> AnimationType.FADE
            Constants.ANIMATION_SLIDE_LEFT -> AnimationType.SLIDE_LEFT
            Constants.ANIMATION_SLIDE_RIGHT -> AnimationType.SLIDE_RIGHT
            Constants.ANIMATION_NONE -> AnimationType.NONE
            else -> AnimationType.CROSSFADE
        }

        Dropdown(
            entries = listOf(
                crossfadeText,
                fadeText,
                slideLeftText,
                slideRightText,
                noneText,
            ).map { MenuEntry.Item(key = it, label = it) },
            selectedKey = when (animationType) {
                AnimationType.CROSSFADE -> crossfadeText
                AnimationType.FADE -> fadeText
                AnimationType.SLIDE_LEFT -> slideLeftText
                AnimationType.SLIDE_RIGHT -> slideRightText
                AnimationType.NONE -> noneText
            },
            onSelect = { selected ->
                val newTypeString = when (selected) {
                    fadeText -> Constants.ANIMATION_FADE
                    slideLeftText -> Constants.ANIMATION_SLIDE_LEFT
                    slideRightText -> Constants.ANIMATION_SLIDE_RIGHT
                    noneText -> Constants.ANIMATION_NONE
                    else -> Constants.ANIMATION_CROSSFADE
                }
                onSettingsChange { s ->
                    s.copy(pictureSettings = s.pictureSettings.copy(animationType = newTypeString))
                }
            },
            modifier = Modifier.width(200.dp),
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(18.dp)
                    .background(AppTheme.colors.primary, AppTheme.shapes.mark),
            )
            Text(
                text = text,
                style = AppTheme.typography.title,
                color = AppTheme.colors.onSurface,
            )
        }
        HorizontalDivider(
            color = AppTheme.colors.outlineVariant.copy(alpha = 0.5f),
            thickness = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SettingRow(
    label: String,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = AppTheme.typography.body,
            color = AppTheme.colors.onSurfaceVariant,
            modifier = Modifier.width(140.dp),
        )
        content()
    }
}
