package net.marios271.material_island.island

import net.marios271.material_island.core.SettingsRepository
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.marios271.material_island.R
import net.marios271.material_island.core.BudPart
import net.marios271.material_island.core.BudsItem
import java.text.NumberFormat

private val Body = Color(0xFF565B63)
private val CaseWhite = Color(0xFFF4F1EC)

private enum class Part { Left, Case, Right }

@Composable
fun BudsCard(item: BudsItem, accent: Color, padding: PaddingValues) {
    Column(Modifier.fillMaxWidth().padding(padding), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            item.name, color = Color.White, style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            BudColumn(Part.Left, item.battery.left, stringResource(R.string.buds_left), accent, 0)
            BudColumn(Part.Case, item.battery.case, stringResource(R.string.buds_case), accent, 1)
            BudColumn(Part.Right, item.battery.right, stringResource(R.string.buds_right), accent, 2)
        }
    }
}

/** The three levels in one line, for the menu. */
@Composable
fun BudsSummary(item: BudsItem) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf(
            Triple(Part.Left, item.battery.left, R.string.buds_left),
            Triple(Part.Case, item.battery.case, R.string.buds_case),
            Triple(Part.Right, item.battery.right, R.string.buds_right),
        ).forEach { (part, battery, label) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Artwork(part, 28.dp)
                Column {
                    Text(percent(battery.level) + if (battery.charging) " ⚡" else "", color = Color.White, style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(label), color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun percent(level: Int?): String {
    if (level == null) return "–"
    return NumberFormat.getPercentInstance(LocalConfiguration.current.locales[0]).format(level / 100.0)
}

@Composable
private fun BudColumn(part: Part, battery: BudPart, label: String, accent: Color, index: Int) {
    // The parts drop in one after the other, turning to face the front, and then float.
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 180f - index * 30f))
    }
    val float by rememberInfiniteTransition(label = "float").animateFloat(
        -1f, 1f,
        infiniteRepeatable(tween(1800 + index * 150, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "float",
    )
    val level by animateFloatAsState(
        (battery.level ?: 0) / 100f * entrance.value.coerceIn(0f, 1f), spring(stiffness = 120f), label = "level",
    )
    val color = if ((battery.level ?: 100) <= 20) MaterialTheme.colorScheme.error else accent
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(92.dp), Alignment.Center) {
            Canvas(Modifier.size(92.dp)) {
                val stroke = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
                val inset = stroke.width / 2
                val arc = Size(size.width - stroke.width, size.height - stroke.width)
                drawArc(color.copy(alpha = 0.2f), 0f, 360f, false, Offset(inset, inset), arc, style = stroke)
                drawArc(color, -90f, 360f * level, false, Offset(inset, inset), arc, style = stroke)
            }
            Artwork(
                part, 60.dp,
                Modifier.graphicsLayer {
                    val scale = 0.4f + 0.6f * entrance.value
                    scaleX = scale
                    scaleY = scale
                    rotationY = (1f - entrance.value) * (if (index == 2) 70f else -70f) + float * 14f
                    rotationX = float * 5f
                    translationY = float * 2.dp.toPx()
                    cameraDistance = 8f * density
                },
            )
            if (battery.charging) {
                Box(
                    Modifier.align(Alignment.TopCenter).size(20.dp).background(color, CircleShape),
                    Alignment.Center,
                ) { TintedIcon(R.drawable.ic_bolt, Color.Black, 14.dp) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(percent(battery.level), color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun Artwork(part: Part, size: Dp, modifier: Modifier = Modifier) {
    val settings by SettingsRepository.settings.collectAsStateWithLifecycle()
    val shell = Color(settings.budsColor.argb)
    Canvas(modifier.size(size)) {
        when (part) {
            Part.Left -> earbud(shell, mirrored = false)
            Part.Right -> earbud(shell, mirrored = true)
            Part.Case -> case()
        }
    }
}

/** A ball lit from the top left. */
private fun DrawScope.sphere(color: Color, center: Offset, radius: Float) = drawCircle(
    Brush.radialGradient(
        0f to lerp(color, Color.White, 0.45f), 0.55f to color, 1f to lerp(color, Color.Black, 0.45f),
        center = center - Offset(radius * 0.4f, radius * 0.45f), radius = radius * 1.8f,
    ),
    radius, center,
)

private fun DrawScope.shadow() = drawOval(
    Color.Black.copy(alpha = 0.35f), Offset(size.width * 0.18f, size.height * 0.87f),
    Size(size.width * 0.64f, size.height * 0.11f),
)

private fun DrawScope.earbud(shell: Color, mirrored: Boolean) {
    val w = size.width
    fun x(value: Float) = w * if (mirrored) 1f - value else value
    shadow()
    // Ear tip, body and the round outer side, back to front.
    rotate(if (mirrored) -30f else 30f, Offset(x(0.72f), w * 0.62f)) {
        drawOval(
            Brush.linearGradient(listOf(Color(0xFF9AA0A8), Color(0xFF3C4046))),
            Offset(x(0.72f) - w * 0.14f, w * 0.46f), Size(w * 0.28f, w * 0.34f),
        )
    }
    sphere(Body, Offset(x(0.55f), w * 0.52f), w * 0.31f)
    sphere(shell, Offset(x(0.39f), w * 0.43f), w * 0.29f)
    drawCircle(Color.White.copy(alpha = 0.18f), w * 0.2f, Offset(x(0.39f), w * 0.43f), style = Stroke(w * 0.012f))
    drawOval(Color.White.copy(alpha = 0.55f), Offset(x(0.39f) - w * 0.15f, w * 0.23f), Size(w * 0.14f, w * 0.08f))
}

private fun DrawScope.case() {
    val w = size.width
    shadow()
    val topLeft = Offset(w * 0.16f, w * 0.08f)
    val body = Size(w * 0.68f, w * 0.80f)
    drawRoundRect(
        Brush.radialGradient(
            0f to Color.White, 0.6f to CaseWhite, 1f to Color(0xFFA9A49C),
            center = Offset(w * 0.36f, w * 0.28f), radius = w * 0.75f,
        ),
        topLeft, body, CornerRadius(w * 0.32f, w * 0.38f),
    )
    // Seam of the lid and the status light.
    drawLine(Color(0x55000000), Offset(w * 0.17f, w * 0.40f), Offset(w * 0.83f, w * 0.40f), w * 0.016f)
    drawCircle(Color(0xFF4CD964), w * 0.028f, Offset(w * 0.5f, w * 0.52f))
    drawOval(Color.White.copy(alpha = 0.8f), Offset(w * 0.27f, w * 0.14f), Size(w * 0.2f, w * 0.09f))
}
