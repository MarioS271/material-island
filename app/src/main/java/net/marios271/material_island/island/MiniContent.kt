package net.marios271.material_island.island

import net.marios271.material_island.core.BudsItem
import net.marios271.material_island.core.LiveKind
import net.marios271.material_island.core.LiveItem
import androidx.compose.runtime.mutableLongStateOf
import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import net.marios271.material_island.R
import net.marios271.material_island.core.ChargingItem
import net.marios271.material_island.core.EventItem
import net.marios271.material_island.core.IslandItem
import net.marios271.material_island.core.MediaItem
import net.marios271.material_island.core.OverviewItem
import net.marios271.material_island.core.ProgressItem
import net.marios271.material_island.core.Trailing
import kotlin.math.sin

/** Height of the waves in progress indicators. Constant, so that they never flatten out. */
const val WAVE = 0.45f

/** Where the camera sits inside the capsule. */
enum class CameraSide { Start, Center, End }

/** One slot on each side of the camera, or both next to it if the camera is in a corner. */
@Composable
fun MiniContent(item: IslandItem, width: Dp, height: Dp, side: CameraSide, accent: Color) {
    val iconSize = height * 0.56f
    Row(
        Modifier.size(width, height).absolutePadding(
            left = if (side == CameraSide.Start) height * 0.8f else 0.dp,
            right = if (side == CameraSide.End) height * 0.8f else 0.dp,
        ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(height), Alignment.Center) { Leading(item, accent, iconSize) }
        Box(Modifier.size(height), Alignment.Center) { TrailingSlot(item, accent, iconSize) }
    }
}

@Composable
private fun Leading(item: IslandItem, accent: Color, size: Dp) {
    when (item) {
        is MediaItem ->
            if (item.art != null) RoundImage(item.art, size + 4.dp)
            else TintedIcon(R.drawable.ic_music_note, accent, size)
        is ChargingItem -> Box(
            Modifier.size(size + 4.dp).background(accent, CircleShape), Alignment.Center,
        ) { TintedIcon(R.drawable.ic_bolt, Color.Black, size * 0.75f) }
        is ProgressItem -> AppBadge(item.icon, accent, size + 4.dp)
        is EventItem -> TintedIcon(item.icon, accent, size, stringResource(item.label))
        is LiveItem -> Box(Modifier.size(size + 4.dp).background(accent, CircleShape), Alignment.Center) {
            if (item.kind == LiveKind.Recording) Box(Modifier.size(size * 0.4f).background(Color.Black, CircleShape))
            else TintedIcon(R.drawable.ic_timer, Color.Black, size * 0.75f)
        }
        is BudsItem -> TintedIcon(R.drawable.ic_headphones, accent, size)
        OverviewItem -> Unit
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TrailingSlot(item: IslandItem, accent: Color, size: Dp) {
    when (item) {
        is MediaItem -> Equalizer(item.isPlaying, accent, Modifier.size(size))
        is ChargingItem -> PercentText(item.level, accent)
        is ProgressItem ->
            if (item.progress != null) {
                CircularWavyProgressIndicator(
                    progress = { item.progress },
                    amplitude = { WAVE },
                    modifier = Modifier.size(size + 2.dp),
                    color = accent,
                    trackColor = accent.copy(alpha = 0.25f),
                )
            } else {
                CircularWavyProgressIndicator(Modifier.size(size + 2.dp), accent, accent.copy(alpha = 0.25f), amplitude = WAVE)
            }
        is EventItem -> when (val trailing = item.trailing) {
            is Trailing.Icon -> TintedIcon(trailing.icon, accent, size)
            is Trailing.Percent -> PercentText(trailing.value, accent)
            is Trailing.Battery -> BatteryGlyph(trailing.level, accent, size)
        }
        is LiveItem -> {
            val time = liveTime(item)
            if (time != null) {
                Text(time, color = accent, fontSize = if (time.length > 5) 8.sp else 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            } else {
                Box(Modifier.size(8.dp).background(accent, CircleShape))
            }
        }
        is BudsItem -> item.battery.lowest?.let { PercentText(it, accent) }
        OverviewItem -> Unit
    }
}

/** Remaining part of a countdown, 0..1. */
@Composable
fun liveFraction(item: LiveItem): Float? {
    val total = item.totalSeconds?.takeIf { it > 0 } ?: return null
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(item.base) {
        while (true) {
            now = System.currentTimeMillis()
            delay(500)
        }
    }
    return item.seconds(now)?.let { (it.toFloat() / total).coerceIn(0f, 1f) }
}

/** The formatted chronometer of [item], updated while it is on screen. */
@Composable
fun liveTime(item: LiveItem): String? {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(item.base) {
        while (item.base != null) {
            now = System.currentTimeMillis()
            delay(250)
        }
    }
    return item.seconds(now)?.let(DateUtils::formatElapsedTime)
}

@Composable
fun TintedIcon(icon: Int, tint: Color, size: Dp, description: String? = null) =
    Icon(painterResource(icon), description, Modifier.size(size), tint)

@Composable
fun RoundImage(image: ImageBitmap, size: Dp, modifier: Modifier = Modifier) =
    Image(image, null, modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)

/** The monochrome app icon on a coloured circle. */
@Composable
fun AppBadge(icon: ImageBitmap?, accent: Color, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).background(accent, CircleShape), Alignment.Center) {
        val tint = if (accent.luminance() > 0.35f) Color.Black else Color.White
        if (icon != null) Icon(icon, null, Modifier.size(size * 0.62f), tint)
        else TintedIcon(R.drawable.ic_notifications, tint, size * 0.62f)
    }
}

@Composable
private fun PercentText(value: Int, color: Color) = Text(
    "$value%",
    color = color,
    fontSize = if (value >= 100) 9.sp else 11.sp,
    fontWeight = FontWeight.Bold,
    textAlign = TextAlign.Center,
    maxLines = 1,
    softWrap = false,
)

@Composable
private fun BatteryGlyph(level: Int, color: Color, size: Dp) {
    Box(
        Modifier.size(size * 0.62f, size).drawBehind {
            val cap = this.size.height * 0.1f
            val body = Size(this.size.width, this.size.height - cap)
            val radius = CornerRadius(this.size.width * 0.22f)
            drawRoundRect(color.copy(alpha = 0.4f), Offset(this.size.width * 0.28f, 0f), Size(this.size.width * 0.44f, cap * 1.6f), radius)
            drawRoundRect(color.copy(alpha = 0.4f), Offset(0f, cap), body, radius)
            val fill = body.height * (level / 100f).coerceIn(0.08f, 1f)
            drawRoundRect(color, Offset(0f, this.size.height - fill), Size(body.width, fill), radius)
        },
    )
}

/**
 * Bars that move while music plays. The capsule can be visible for hours, so this redraws only
 * a few times per second instead of on every frame.
 */
@Composable
fun Equalizer(playing: Boolean, color: Color, modifier: Modifier = Modifier) {
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(playing) {
        while (playing) {
            delay(110)
            step++
        }
    }
    Box(modifier.padding(1.dp)) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                val bars = 4
                val slot = size.width / bars
                val barWidth = slot * 0.55f
                repeat(bars) { i ->
                    val wave = (sin(step * 0.55f + i * 1.9f) + sin(step * 0.31f + i * 4.1f)) / 4f + 0.5f
                    val barHeight = if (playing) size.height * (0.25f + 0.7f * wave) else barWidth * 1.4f
                    drawRoundRect(
                        color,
                        Offset(slot * i + (slot - barWidth) / 2, (size.height - barHeight) / 2),
                        Size(barWidth, barHeight),
                        CornerRadius(barWidth / 2),
                    )
                }
            },
        )
    }
}
