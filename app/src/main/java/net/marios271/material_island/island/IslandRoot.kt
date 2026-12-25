package net.marios271.material_island.island

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import net.marios271.material_island.core.pageOf
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import net.marios271.material_island.core.LiveKind
import net.marios271.material_island.core.LiveItem
import android.graphics.Rect
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import net.marios271.material_island.core.EventItem
import net.marios271.material_island.core.IslandController
import net.marios271.material_island.core.IslandItem
import net.marios271.material_island.core.MediaItem
import net.marios271.material_island.core.SettingsRepository
import net.marios271.material_island.core.Tone
import net.marios271.material_island.ui.theme.MaterialIslandTheme
import kotlin.math.abs

private const val ENVIRONMENT_CHECK_MS = 700L

private enum class Mode { Hidden, Idle, Mini, Expanded }

private data class Content(val item: IslandItem?, val mode: Mode)

@Composable
fun IslandRoot(
    environment: IslandEnvironment,
    actions: IslandActions,
    onRefreshEnvironment: () -> Unit,
    onTouchArea: (Rect) -> Unit,
) {
    val settings by SettingsRepository.settings.collectAsStateWithLifecycle()
    val state by IslandController.state.collectAsStateWithLifecycle()

    val allowed = settings.enabled && environment.screenOn &&
        !(settings.hideInLandscape && environment.landscape) &&
        !(settings.hideInFullscreen && environment.fullscreen) &&
        !(environment.locked && !settings.showOnLockscreen)
    val item = state.item
    val mode = when {
        !allowed -> Mode.Hidden
        item != null && state.expanded -> Mode.Expanded
        item != null -> Mode.Mini
        settings.alwaysVisible -> Mode.Idle
        else -> Mode.Hidden
    }

    // With nothing to show, the camera still opens the menu.
    val tapOnly = allowed && mode == Mode.Hidden
    LaunchedEffect(environment.screenOn) {
        while (environment.screenOn) {
            onRefreshEnvironment()
            delay(ENVIRONMENT_CHECK_MS)
        }
    }

    MaterialIslandTheme(darkTheme = true, systemColors = environment.colors) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val haptics = LocalHapticFeedback.current
            val geometry = environment.geometry
            val camera = with(density) { geometry.diameter.toDp() }
            val cameraX = with(density) { geometry.centerX.toDp() } + settings.offsetX.dp
            val centerY = with(density) { geometry.centerY.toDp() } + settings.offsetY.dp

            val miniHeight = (camera + 10.dp).coerceAtLeast(32.dp) + settings.heightAdjust.dp
            val miniWidth = camera + miniHeight * 2 + settings.widthAdjust.dp
            val side = when {
                cameraX - miniWidth / 2 < 2.dp -> CameraSide.Start
                cameraX + miniWidth / 2 > maxWidth - 2.dp -> CameraSide.End
                else -> CameraSide.Center
            }
            // With the camera in a corner, the capsule grows towards the middle of the screen.
            val cornerShift = if (mode == Mode.Mini) (miniWidth - miniHeight) / 2 else 0.dp
            val centerX by animateDpAsState(
                when (side) {
                    CameraSide.Start -> cameraX + cornerShift
                    CameraSide.Center -> cameraX
                    CameraSide.End -> cameraX - cornerShift
                },
                spring(dampingRatio = 0.72f, stiffness = 420f), label = "centerX",
            )
            val cardWidth = (maxWidth - 32.dp).coerceAtMost(440.dp)
            val top = (centerY - miniHeight / 2).coerceAtLeast(2.dp)
            // Everything in a card starts below the camera.
            val cardTopPadding = (centerY + camera / 2 - top + 2.dp).coerceAtLeast(20.dp)
            val cardHeights = remember { mutableStateMapOf<String, Dp>() }
            var lastHeight by remember { mutableStateOf(150.dp) }
            val cardHeight = cardHeights[item?.key] ?: lastHeight

            val targetWidth = when (mode) {
                Mode.Hidden -> if (tapOnly) miniHeight else camera
                Mode.Idle -> miniHeight
                Mode.Mini -> miniWidth
                Mode.Expanded -> cardWidth
            }
            val targetHeight = when (mode) {
                Mode.Hidden -> if (tapOnly) miniHeight else camera
                Mode.Idle, Mode.Mini -> miniHeight
                Mode.Expanded -> cardHeight
            }
            val spatial = spring<Dp>(dampingRatio = 0.72f, stiffness = 420f)
            val width by animateDpAsState(targetWidth, spatial, label = "width")
            // An open card has to keep up with quick swipes.
            val heightSpec = if (mode == Mode.Expanded) spring<Dp>(dampingRatio = 0.85f, stiffness = 900f) else spatial
            val height by animateDpAsState(targetHeight, heightSpec, label = "height")
            val corner by animateDpAsState(
                if (mode == Mode.Expanded) settings.cornerRadius.dp else miniHeight / 2, spatial, label = "corner",
            )
            val expansion by animateFloatAsState(
                if (mode == Mode.Expanded) 1f else 0f, spring(dampingRatio = 0.9f, stiffness = 420f), label = "expansion",
            )
            val alpha by animateFloatAsState(
                if (mode == Mode.Hidden) 0f else settings.opacity, tween(if (mode == Mode.Hidden) 260 else 90), label = "alpha",
            )

            // On the lock screen the shade window always covers the screen.
            val covered = environment.shadeOpen && !environment.locked
            val shadeAlpha by animateFloatAsState(if (covered) 0f else 1f, tween(180), label = "shade")
            LaunchedEffect(covered) { if (covered) IslandController.collapse() }

            // Only the final position matters for touches, not every frame of the animation.
            val targetCenter = when {
                mode == Mode.Expanded -> maxWidth / 2
                side == CameraSide.Start -> cameraX + cornerShift
                side == CameraSide.End -> cameraX - cornerShift
                else -> cameraX
            }
            // The capsule is small, so fingers may also start a bit next to or below it.
            val slackX = if (mode == Mode.Mini || mode == Mode.Idle) 20.dp else 0.dp
            val slackY = if (mode == Mode.Mini || mode == Mode.Idle) 14.dp else 0.dp
            val touchArea = with(density) {
                if ((mode == Mode.Hidden && !tapOnly) || covered) Rect()
                else Rect(
                    (targetCenter - targetWidth / 2 - slackX).roundToPx(), top.roundToPx(),
                    (targetCenter + targetWidth / 2 + slackX).roundToPx(), (top + targetHeight + slackY).roundToPx(),
                )
            }
            LaunchedEffect(touchArea) { onTouchArea(touchArea) }

            val accent = itemAccent(item, settings.contentColors)
            val surface = MaterialTheme.colorScheme.surfaceContainerLow
            val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp).coerceAtMost(height.coerceAtLeast(0.dp) / 2))
            val currentItem by rememberUpdatedState(item)
            val currentMode by rememberUpdatedState(mode)

            fun swipePage(direction: Int) {
                if (IslandController.swipe(direction) && settings.haptics) {
                    haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                }
            }
            val pageSwipe by rememberUpdatedState(::swipePage)

            fun feedback() {
                if (settings.haptics) haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            }
            val tapFeedback by rememberUpdatedState(::feedback)

            // The outer box takes the gestures, the inner one is what can be seen.
            Box(
                Modifier
                    .layout { measurable, constraints ->
                        val w = (width + slackX * 2).roundToPx().coerceAtLeast(0)
                        val h = (height + slackY).roundToPx().coerceAtLeast(0)
                        val placeable = measurable.measure(Constraints.fixed(w, h))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            val center = lerp(centerX, maxWidth / 2, expansion)
                            placeable.place(center.roundToPx() - w / 2, top.roundToPx())
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onLongPress = {
                                tapFeedback()
                                actions.open(currentItem)
                            },
                            onTap = {
                                when {
                                    currentMode != Mode.Expanded -> {
                                        tapFeedback()
                                        IslandController.openMenu()
                                    }
                                    // Buttons and sliders take their own taps, so this is the free area of a card.
                                    else -> IslandController.collapse()
                                }
                            },
                        )
                    }
                    .pointerInput(Unit) {
                        detectSwipes { drag ->
                            val horizontal = abs(drag.x) > abs(drag.y) * 0.7f
                            val shown = currentItem
                            when {
                                currentMode == Mode.Expanded && !horizontal && drag.y < 0 -> IslandController.collapse()
                                // Swiping sideways always switches between the pages.
                                horizontal -> pageSwipe(if (drag.x < 0) 1 else -1)
                                currentMode != Mode.Expanded && !horizontal && drag.y > 0 -> IslandController.expand()
                            }
                        }
                    },
                contentAlignment = Alignment.TopCenter,
            ) {
            Box(
                Modifier
                    .layout { measurable, _ ->
                        val placeable = measurable.measure(
                            Constraints.fixed(width.roundToPx().coerceAtLeast(0), height.roundToPx().coerceAtLeast(0)),
                        )
                        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                    }
                    .graphicsLayer {
                        this.alpha = alpha * shadeAlpha
                    }
                    .clip(shape)
                    // Black blends in with the camera, an open card takes the surface color of the system theme.
                    .background(lerpColor(Color.Black, surface, expansion.coerceIn(0f, 1f)))
                    .border(
                        settings.borderWidth.dp,
                        if (settings.borderWidth > 0f) accent.copy(alpha = 0.6f) else Color.Transparent,
                        shape,
                    ),
            ) {
                CompositionLocalProvider(LocalContentColor provides Color.White) {
                    AnimatedContent(
                        targetState = Content(item, mode),
                        contentKey = { it.mode to it.item?.key },
                        transitionSpec = {
                            val from = pageOf(initialState.item, state.ongoing)
                            val to = pageOf(targetState.item, state.ongoing)
                            val switched = from >= 0 && to >= 0 && from != to && initialState.mode == targetState.mode
                            if (switched && targetState.mode == Mode.Expanded) {
                                // Cards follow the direction of the swipe.
                                val sign = IslandController.swipeDirection
                                (slideInHorizontally(tween(220, easing = LinearOutSlowInEasing)) { sign * it / 4 } +
                                    fadeIn(tween(160)))
                                    .togetherWith(
                                        slideOutHorizontally(tween(180, easing = LinearOutSlowInEasing)) { -sign * it / 4 } +
                                            fadeOut(tween(80)),
                                    ) using null
                            } else if (switched) {
                                // In the capsule the old content fades out before the next one appears.
                                fadeIn(tween(180, delayMillis = 120)).togetherWith(fadeOut(tween(120))) using null
                            } else {
                                (fadeIn(tween(220, delayMillis = 90)) + scaleIn(tween(260, delayMillis = 60), initialScale = 0.88f))
                                    .togetherWith(fadeOut(tween(110))) using null
                            }
                        },
                        contentAlignment = Alignment.TopCenter,
                        label = "content",
                    ) { (shown, shownMode) ->
                        when (shownMode) {
                            Mode.Hidden, Mode.Idle -> Box(Modifier.fillMaxSize())
                            Mode.Mini -> Box(
                                Modifier.fillMaxSize().wrapContentSize(Alignment.TopCenter, unbounded = true),
                            ) {
                                if (shown != null) MiniContent(shown, miniWidth, miniHeight, side, itemAccent(shown, settings.contentColors))
                            }
                            Mode.Expanded -> Box(
                                Modifier
                                    .fillMaxSize()
                                    .wrapContentHeight(Alignment.Top, unbounded = true)
                                    .requiredWidth(cardWidth)
                                    .onSizeChanged {
                                        val measured = with(density) { it.height.toDp() }
                                        shown?.let { card -> cardHeights[card.key] = measured }
                                        if (shown?.key == currentItem?.key) lastHeight = measured
                                    },
                            ) {
                                if (shown != null) {
                                    CardContent(
                                        item = shown,
                                        accent = itemAccent(shown, settings.contentColors),
                                        topPadding = cardTopPadding,
                                        actions = actions,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

/**
 * Reports a swipe once per gesture, as soon as the finger has moved far enough, without waiting for
 * it to be lifted. Sliders and other children that use the movement themselves come first.
 */
private suspend fun PointerInputScope.detectSwipes(onSwipe: (Offset) -> Unit) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    var drag = Offset.Zero
    var done = false
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
        if (!change.pressed) break
        if (done) {
            change.consume()
            continue
        }
        if (change.isConsumed) break
        drag += change.positionChange()
        if (drag.getDistance() > 14.dp.toPx()) {
            done = true
            change.consume()
            onSwipe(drag)
        }
    }
}

@Composable
private fun itemAccent(item: IslandItem?, contentColors: Boolean): Color {
    val scheme = MaterialTheme.colorScheme
    val target = when (item) {
        is MediaItem -> item.accent.takeIf { contentColors } ?: scheme.primary
        is EventItem -> when (item.tone) {
            Tone.Accent -> scheme.primary
            Tone.Positive -> scheme.primary
            Tone.Warning -> scheme.tertiary
            Tone.Negative -> scheme.error
        }
        is LiveItem -> if (item.kind == LiveKind.Recording) scheme.error else scheme.primary
        else -> scheme.primary
    }
    return animateColorAsState(target, tween(400), label = "accent").value
}
