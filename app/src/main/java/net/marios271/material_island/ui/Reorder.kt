package net.marios271.material_island.ui

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import net.marios271.material_island.R
import net.marios271.material_island.core.moved

/**
 * A block of rows that are reordered by dragging their handle. Only the first [movable] entries of
 * [items] take part. [onReorder] receives them in their new order once the finger is lifted.
 */
@Composable
fun <T : Any> ReorderColumn(
    items: List<T>,
    movable: Int,
    listState: LazyListState,
    onReorder: (List<T>) -> Unit,
    row: @Composable (item: T, index: Int, handle: @Composable () -> Unit) -> Unit,
) {
    var dragged by remember { mutableStateOf<T?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    var pointerY by remember { mutableFloatStateOf(0f) }
    var order by remember { mutableStateOf(items) }
    if (dragged == null) order = items
    val heights = remember { mutableMapOf<T, Int>() }
    val currentMovable by rememberUpdatedState(movable)
    val reorder by rememberUpdatedState(onReorder)
    val density = LocalDensity.current
    val spacing = with(density) { 3.dp.toPx() }
    val edge = with(density) { 120.dp.toPx() }
    val speed = with(density) { 6.dp.toPx() }
    val screenHeight = LocalWindowInfo.current.containerSize.height

    /** Swaps the dragged row with a neighbour once it covers more than half of it. */
    fun settle() {
        val item = dragged ?: return
        while (true) {
            val index = order.indexOf(item)
            val direction = if (offset > 0) 1 else -1
            if (index + direction !in 0 until currentMovable) return
            val step = (heights[order[index + direction]] ?: return) + spacing
            if (offset * direction <= step / 2) return
            order = order.moved(item, direction)
            offset -= step * direction
        }
    }

    fun drop() {
        if (dragged == null) return
        reorder(order.take(currentMovable))
        dragged = null
        offset = 0f
    }

    // Scroll the page while the finger is close to its top or bottom.
    LaunchedEffect(dragged) {
        while (dragged != null) {
            withFrameNanos { }
            val direction = when {
                pointerY < edge * 1.7f -> -1
                pointerY > screenHeight - edge -> 1
                else -> continue
            }
            offset += listState.scrollBy(speed * direction)
            settle()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        order.forEachIndexed { index, item ->
            key(item) {
                Box(
                    Modifier
                        .zIndex(if (dragged == item) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (dragged == item) offset else 0f
                            shadowElevation = if (dragged == item) 8.dp.toPx() else 0f
                        }
                        .onSizeChanged { heights[item] = it.height },
                ) {
                    row(item, index) {
                        var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
                        val enabled by rememberUpdatedState(index < movable)
                        Box(
                            Modifier
                                .size(40.dp)
                                .onGloballyPositioned { coordinates = it }
                                .pointerInput(item) {
                                    detectDragGestures(
                                        onDragStart = {
                                            if (enabled) {
                                                pointerY = coordinates?.localToWindow(it)?.y ?: (screenHeight / 2f)
                                                offset = 0f
                                                dragged = item
                                            }
                                        },
                                        onDragEnd = ::drop,
                                        onDragCancel = ::drop,
                                    ) { change, amount ->
                                        change.consume()
                                        if (dragged == item) {
                                            offset += amount.y
                                            pointerY = coordinates?.localToWindow(change.position)?.y ?: pointerY
                                            settle()
                                        }
                                    }
                                },
                            Alignment.Center,
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_drag_handle), stringResource(R.string.drag_handle),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (index < movable) 1f else 0.3f),
                            )
                        }
                    }
                }
            }
        }
    }
}
