package net.marios271.material_island.island

import net.marios271.material_island.core.BudsItem
import net.marios271.material_island.core.formatTemperature
import net.marios271.material_island.core.SettingsRepository
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.marios271.material_island.core.LiveKind
import net.marios271.material_island.core.LiveItem
import android.text.format.DateUtils
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import net.marios271.material_island.R
import net.marios271.material_island.core.ChargingItem
import net.marios271.material_island.core.EventItem
import net.marios271.material_island.core.IslandController
import net.marios271.material_island.core.IslandItem
import net.marios271.material_island.core.MediaItem
import net.marios271.material_island.core.NotificationAction
import net.marios271.material_island.core.OverviewItem
import net.marios271.material_island.core.ProgressItem
import java.util.Locale
import androidx.compose.foundation.clickable as foundationClickable

private val SidePadding = 22.dp

@Composable
fun CardContent(
    item: IslandItem,
    accent: Color,
    topPadding: Dp,
    actions: IslandActions,
) {
    val padding = PaddingValues(start = SidePadding, end = SidePadding, top = topPadding, bottom = 20.dp)
    when (item) {
        is MediaItem -> MediaCard(item, accent, padding, actions)
        is ProgressItem -> ProgressCard(item, accent, padding, actions)
        is ChargingItem -> ChargingCard(item, accent, padding, actions)
        OverviewItem -> MenuCard(accent, padding, actions)
        is LiveItem -> LiveCard(item, accent, padding, actions)
        is EventItem -> Unit
        is BudsItem -> BudsCard(item, accent, padding)
    }
}

// region Media

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MediaCard(item: MediaItem, accent: Color, padding: PaddingValues, actions: IslandActions) {
    val surface = MaterialTheme.colorScheme.surfaceContainerLow
    val glow = Brush.verticalGradient(0.35f to surface, 1f to lerp(surface, accent, 0.4f))
    Column(Modifier.fillMaxWidth().background(glow).padding(padding)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val artShape = RoundedCornerShape(18.dp)
            Box(
                Modifier.size(60.dp).border(2.dp, accent, artShape).padding(4.dp).clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.2f)),
                Alignment.Center,
            ) {
                if (item.art != null) {
                    androidx.compose.foundation.Image(item.art, null, Modifier.size(52.dp), contentScale = ContentScale.Crop)
                } else {
                    TintedIcon(R.drawable.ic_music_note, accent, 28.dp)
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(
                    item.title, color = accent, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    item.artist, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Equalizer(item.isPlaying, Color.White, Modifier.size(20.dp))
        }
        SeekBar(item, accent, actions, Modifier.padding(vertical = 12.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CustomAction(item, 0, accent, actions)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                val light = lerp(Color.White, accent, 0.15f)
                ShapeButton(
                    R.drawable.ic_skip_previous, stringResource(R.string.action_previous_track), 46.dp, light,
                    MaterialShapes.Cookie9Sided.toShape(),
                ) { actions.previousTrack() }
                val turn by animateFloatAsState(
                    if (item.isPlaying) 90f else 0f, MaterialTheme.motionScheme.slowSpatialSpec(), label = "turn",
                )
                ShapeButton(
                    if (item.isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow,
                    stringResource(R.string.action_play_pause), 58.dp, light,
                    MaterialShapes.Cookie12Sided.toShape(), turn,
                ) { actions.playPause() }
                ShapeButton(
                    R.drawable.ic_skip_next, stringResource(R.string.action_next_track), 46.dp, light,
                    MaterialShapes.Cookie9Sided.toShape(),
                ) { actions.nextTrack() }
            }
            CustomAction(item, 1, accent, actions)
        }
    }
}

@Composable
private fun ShapeButton(
    icon: Int,
    description: String,
    size: Dp,
    color: Color,
    shape: Shape,
    rotation: Float = 0f,
    onClick: () -> Unit,
) {
    Box(Modifier.size(size), Alignment.Center) {
        Box(Modifier.size(size).rotate(rotation).clip(shape).background(color).clickable(onClick))
        TintedIcon(icon, Color.Black, size * 0.5f, description)
    }
}

/** Shuffle, like and similar buttons that the player itself offers. */
@Composable
private fun CustomAction(item: MediaItem, index: Int, accent: Color, actions: IslandActions) {
    val action = item.customActions.getOrNull(index)
    Box(Modifier.size(40.dp), Alignment.Center) {
        if (action?.icon != null) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable { actions.customMediaAction(action.id) },
                Alignment.Center,
            ) { Icon(action.icon, action.name, Modifier.size(22.dp), accent) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SeekBar(item: MediaItem, accent: Color, actions: IslandActions, modifier: Modifier = Modifier) {
    val current by rememberUpdatedState(item)
    var position by remember { mutableLongStateOf(item.currentPosition()) }
    var dragged by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(item) {
        position = item.currentPosition()
        while (item.isPlaying) {
            delay(500)
            position = item.currentPosition()
        }
    }
    val fraction = dragged ?: if (item.durationMs > 0) position / item.durationMs.toFloat() else 0f
    val shown = dragged?.let { (it * item.durationMs).toLong() } ?: position
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(formatTime(shown), Modifier.width(48.dp), style = MaterialTheme.typography.labelLarge)
        // The touch target is taller than the wave.
        Box(
            Modifier
                .weight(1f)
                .height(28.dp)
                .pointerInput(Unit) {
                    fun at(x: Float) = (x / size.width).coerceIn(0f, 1f)
                    detectTapGestures { if (current.canSeek) actions.seekTo((at(it.x) * current.durationMs).toLong()) }
                }
                .pointerInput(Unit) {
                    fun at(x: Float) = (x / size.width).coerceIn(0f, 1f)
                    detectHorizontalDragGestures(
                        onDragStart = { if (current.canSeek) dragged = at(it.x) },
                        onDragCancel = { dragged = null },
                        onDragEnd = {
                            dragged?.let {
                                val target = (it * current.durationMs).toLong()
                                position = target
                                actions.seekTo(target)
                            }
                            dragged = null
                        },
                    ) { change, _ -> if (current.canSeek) dragged = at(change.position.x) }
                },
            Alignment.Center,
        ) {
            LinearWavyProgressIndicator(
                progress = { fraction.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = accent,
                trackColor = accent.copy(alpha = 0.3f),
                amplitude = { if (item.isPlaying) WAVE else 0f },
            )
        }
        val remaining = (item.durationMs - shown).coerceAtLeast(0)
        Text(
            if (item.durationMs > 0) "-${formatTime(remaining)}" else "",
            Modifier.width(52.dp).padding(start = 8.dp),
            style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false,
        )
    }
}

private fun formatTime(ms: Long): String {
    val seconds = ms / 1_000
    return if (seconds >= 3_600) String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3_600, seconds / 60 % 60, seconds % 60)
    else String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60)
}

// endregion

@Composable
private fun relativeTime(time: Long): String {
    val now = System.currentTimeMillis()
    return if (now - time < 60_000) stringResource(R.string.time_now)
    else DateUtils.getRelativeTimeSpanString(time, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString()
}

// endregion

// region Progress and charging

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LiveCard(item: LiveItem, accent: Color, padding: PaddingValues, actions: IslandActions) {
    Column(Modifier.fillMaxWidth().padding(padding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val time = liveTime(item)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp), Alignment.Center) {
                liveFraction(item)?.let { fraction ->
                    CircularWavyProgressIndicator(
                        { fraction }, Modifier.size(64.dp), color = accent, trackColor = accent.copy(alpha = 0.25f), amplitude = { WAVE },
                    )
                }
                Box(Modifier.size(44.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(accent), Alignment.Center) {
                    val icon = if (item.kind == LiveKind.Recording) R.drawable.ic_screenshot_region else R.drawable.ic_timer
                    TintedIcon(icon, MaterialTheme.colorScheme.surface, 24.dp)
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(item.title, color = accent, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (time != null) {
                    Text(time, style = MaterialTheme.typography.displaySmallEmphasized, maxLines = 1)
                } else if (item.text.isNotBlank()) {
                    Text(item.text, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            OpenPill(accent) { actions.open(item) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item.actions.forEach { action ->
                Button(
                    onClick = { actions.run(action) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = MaterialTheme.colorScheme.surface),
                ) { Text(action.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ProgressCard(item: ProgressItem, accent: Color, padding: PaddingValues, actions: IslandActions) {
    Row(Modifier.fillMaxWidth().padding(padding), verticalAlignment = Alignment.CenterVertically) {
        AppBadge(item.icon, accent, 52.dp)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Row {
                Text(
                    item.title.ifBlank { item.appName }, Modifier.weight(1f), color = accent,
                    style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                item.progress?.let {
                    Text("${(it * 100).toInt()}%", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleSmall)
                }
            }
            if (item.text.isNotBlank()) {
                Text(
                    item.text, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            val bar = Modifier.fillMaxWidth().padding(top = 8.dp)
            val track = accent.copy(alpha = 0.3f)
            if (item.progress != null) {
                val animated by animateFloatAsState(item.progress, MaterialTheme.motionScheme.slowEffectsSpec(), label = "progress")
                LinearWavyProgressIndicator({ animated }, bar, accent, track, amplitude = { WAVE })
            } else {
                LinearWavyProgressIndicator(bar, accent, track, amplitude = WAVE)
            }
        }
        OpenPill(accent) { actions.open(item) }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ChargingCard(item: ChargingItem, accent: Color, padding: PaddingValues, actions: IslandActions) {
    val settings by SettingsRepository.settings.collectAsStateWithLifecycle()
    Row(Modifier.fillMaxWidth().padding(padding), verticalAlignment = Alignment.CenterVertically) {
        Box(contentAlignment = Alignment.Center) {
            CircularWavyProgressIndicator(
                { item.level / 100f }, Modifier.size(56.dp), color = accent, trackColor = accent.copy(alpha = 0.3f), amplitude = { WAVE },
            )
            TintedIcon(R.drawable.ic_bolt, accent, 24.dp)
        }
        Row(Modifier.weight(1f).padding(horizontal = 18.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            val locale = LocalConfiguration.current.locales[0]
            Stat("${item.level}%", item.remainingMs?.let { remainingTime(it) } ?: stringResource(R.string.charging_plugged), accent)
            Stat(String.format(locale, "%.1f V", item.volts), formatTemperature(item.temperature, settings.temperatureUnit, locale), accent)
            Stat(String.format(locale, "%.2f A", item.amps), String.format(locale, "%.1f W", item.watts), accent)
        }
        OpenPill(accent) { actions.open(item) }
    }
}

@Composable
private fun remainingTime(ms: Long): String {
    val minutes = ms / 60_000
    return if (minutes >= 60) stringResource(R.string.time_hours_minutes, minutes / 60, minutes % 60)
    else stringResource(R.string.time_minutes, minutes)
}

@Composable
private fun Stat(first: String, second: String, accent: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(first, color = accent, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        Text(second, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
    }
}

@Composable
private fun OpenPill(accent: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(24.dp, 40.dp).clip(CircleShape).background(accent).clickable(onClick), Alignment.Center,
    ) { TintedIcon(R.drawable.ic_chevron_right, Color.Black, 18.dp, stringResource(R.string.action_open_app)) }
}

// endregion


/** Every tap inside a card also keeps it open. */
@Composable
private fun Modifier.clickable(onClick: () -> Unit): Modifier = foundationClickable(role = Role.Button) {
    IslandController.holdOpen()
    onClick()
}
