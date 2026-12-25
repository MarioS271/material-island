package net.marios271.material_island.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.marios271.material_island.R
import net.marios271.material_island.core.EventItem
import net.marios271.material_island.core.EventType
import net.marios271.material_island.core.IslandController
import net.marios271.material_island.core.IslandSettings
import net.marios271.material_island.core.SettingsRepository
import net.marios271.material_island.core.Tone
import net.marios271.material_island.core.Trailing
import net.marios271.material_island.ui.Page
import net.marios271.material_island.ui.SectionTitle
import net.marios271.material_island.ui.SliderRow
import net.marios271.material_island.ui.SwitchRow
import net.marios271.material_island.ui.groupShape

fun Modifier.padding8() = padding(horizontal = 8.dp, vertical = 12.dp)

/** Changes the look and shows the capsule, so the effect is visible right away. */
private fun changeLook(transform: (IslandSettings) -> IslandSettings) {
    SettingsRepository.update(transform)
    IslandController.preview(EventItem(EventType.Wifi, R.drawable.ic_palette, Trailing.Icon(R.drawable.ic_check_circle), Tone.Accent))
}

@Composable
fun LookScreen(onBack: () -> Unit) {
    val s by SettingsRepository.settings.collectAsStateWithLifecycle()
    fun dp(value: Float) = if (value > 0) "+%.0f dp".format(value) else "%.0f dp".format(value)
    Page(stringResource(R.string.tab_look), onBack) {
        item {
            Text(
                stringResource(R.string.look_hint), Modifier.padding8(),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
            )
        }
        item { SectionTitle(stringResource(R.string.look_size)) }
        item {
            SliderRow(stringResource(R.string.look_width), s.widthAdjust, -10f..80f, 1f, dp(s.widthAdjust), groupShape(0, 4), R.drawable.ic_width) { v ->
                changeLook { it.copy(widthAdjust = v) }
            }
        }
        item {
            SliderRow(stringResource(R.string.look_height), s.heightAdjust, -6f..16f, 1f, dp(s.heightAdjust), groupShape(1, 4), R.drawable.ic_height) { v ->
                changeLook { it.copy(heightAdjust = v) }
            }
        }
        item {
            SliderRow(stringResource(R.string.look_offset_x), s.offsetX, -40f..40f, 1f, dp(s.offsetX), groupShape(2, 4), R.drawable.ic_swipe_right) { v ->
                changeLook { it.copy(offsetX = v) }
            }
        }
        item {
            SliderRow(stringResource(R.string.look_offset_y), s.offsetY, -20f..40f, 1f, dp(s.offsetY), groupShape(3, 4), R.drawable.ic_swipe_up) { v ->
                changeLook { it.copy(offsetY = v) }
            }
        }
        item { SectionTitle(stringResource(R.string.look_style)) }
        item {
            SliderRow(stringResource(R.string.look_opacity), s.opacity, 0.4f..1f, 0.05f, "%.0f%%".format(s.opacity * 100), groupShape(0, 4), R.drawable.ic_opacity) { v ->
                changeLook { it.copy(opacity = v) }
            }
        }
        item {
            SliderRow(stringResource(R.string.look_border), s.borderWidth, 0f..4f, 0.5f, "%.1f dp".format(s.borderWidth), groupShape(1, 4), R.drawable.ic_aspect_ratio) { v ->
                changeLook { it.copy(borderWidth = v) }
            }
        }
        item {
            SliderRow(stringResource(R.string.look_corner), s.cornerRadius, 16f..56f, 1f, "%.0f dp".format(s.cornerRadius), groupShape(2, 4), R.drawable.ic_rounded_corner) { v ->
                SettingsRepository.update { it.copy(cornerRadius = v) }
            }
        }
        item {
            SwitchRow(stringResource(R.string.look_content_colors), s.contentColors, groupShape(3, 4), stringResource(R.string.look_content_colors_text)) { on ->
                SettingsRepository.update { it.copy(contentColors = on) }
            }
        }
        item {
            OutlinedButton(
                onClick = {
                    val d = IslandSettings()
                    changeLook {
                        it.copy(
                            widthAdjust = d.widthAdjust, heightAdjust = d.heightAdjust, offsetX = d.offsetX, offsetY = d.offsetY,
                            opacity = d.opacity, borderWidth = d.borderWidth, cornerRadius = d.cornerRadius,
                            contentColors = d.contentColors,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            ) {
                Icon(painterResource(R.drawable.ic_restart_alt), null)
                Text(stringResource(R.string.look_reset), Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
fun BehaviorScreen(onBack: () -> Unit) {
    val s by SettingsRepository.settings.collectAsStateWithLifecycle()
    Page(stringResource(R.string.tab_behavior), onBack) {
        item { SectionTitle(stringResource(R.string.behavior_visibility)) }
        item {
            SwitchRow(stringResource(R.string.behavior_always), s.alwaysVisible, groupShape(0, 4), stringResource(R.string.behavior_always_text)) { on ->
                SettingsRepository.update { it.copy(alwaysVisible = on) }
            }
        }
        item {
            SwitchRow(stringResource(R.string.behavior_lockscreen), s.showOnLockscreen, groupShape(1, 4), stringResource(R.string.behavior_lockscreen_text)) { on ->
                SettingsRepository.update { it.copy(showOnLockscreen = on) }
            }
        }
        item {
            SwitchRow(stringResource(R.string.behavior_landscape), s.hideInLandscape, groupShape(2, 4)) { on ->
                SettingsRepository.update { it.copy(hideInLandscape = on) }
            }
        }
        item {
            SwitchRow(stringResource(R.string.behavior_fullscreen), s.hideInFullscreen, groupShape(3, 4), stringResource(R.string.behavior_fullscreen_text)) { on ->
                SettingsRepository.update { it.copy(hideInFullscreen = on) }
            }
        }
        item { SectionTitle(stringResource(R.string.behavior_feedback)) }
        item {
            SwitchRow(stringResource(R.string.behavior_haptics), s.haptics, groupShape(0, 1), stringResource(R.string.behavior_haptics_text)) { on ->
                SettingsRepository.update { it.copy(haptics = on) }
            }
        }
        item { SectionTitle(stringResource(R.string.privacy_title)) }
        item {
            Text(
                stringResource(R.string.privacy_text), Modifier.padding8(),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
