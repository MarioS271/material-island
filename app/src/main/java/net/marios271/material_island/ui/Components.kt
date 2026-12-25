package net.marios271.material_island.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.IconButton
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import net.marios271.material_island.R
import kotlin.math.roundToInt

/**
 * A page with a large title that stays at the top while the content scrolls below it. [onBack] adds
 * a back button for detail pages.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Page(
    title: String,
    onBack: (() -> Unit)? = null,
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    val bars = WindowInsets.systemBars.asPaddingValues()
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = bars.calculateTopPadding() + 12.dp, bottom = 8.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                FilledTonalIconButton(
                    onBack,
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                }
            }
            Text(title, Modifier.padding(start = 4.dp), style = MaterialTheme.typography.headlineMediumEmphasized)
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            state = state,
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = 8.dp, bottom = bars.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            content = content,
        )
    }
}

@Composable
fun SectionTitle(text: String) = Text(
    text,
    Modifier.padding(start = 8.dp, top = 18.dp, bottom = 6.dp),
    color = MaterialTheme.colorScheme.primary,
    style = MaterialTheme.typography.titleSmall,
)

/** Neighbouring rows form one block: big corners outside, small corners inside. */
fun groupShape(index: Int, count: Int): Shape {
    val top = if (index == 0) 24.dp else 6.dp
    val bottom = if (index == count - 1) 24.dp else 6.dp
    return RoundedCornerShape(top, top, bottom, bottom)
}

@Composable
fun IconTile(
    @DrawableRes icon: Int,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    content: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Box(Modifier.size(42.dp).clip(RoundedCornerShape(15.dp)).background(container), Alignment.Center) {
        Icon(painterResource(icon), null, Modifier.size(22.dp), content)
    }
}

@Composable
fun GroupRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    shape: Shape = groupShape(0, 1),
    container: Color = MaterialTheme.colorScheme.surfaceBright,
    leading: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().clip(shape).background(container)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .then(modifier)
            .heightIn(min = 68.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f).padding(start = if (leading != null) 16.dp else 0.dp, end = 12.dp)) {
            val color = contentColorFor(container)
            Text(title, color = color, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) {
                Text(subtitle, color = color.copy(alpha = 0.75f), style = MaterialTheme.typography.bodyMedium)
            }
        }
        trailing()
    }
}

@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    shape: Shape,
    subtitle: String? = null,
    container: Color = MaterialTheme.colorScheme.surfaceBright,
    leading: (@Composable () -> Unit)? = null,
    onChange: (Boolean) -> Unit,
) = GroupRow(
    title = title,
    modifier = Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange),
    subtitle = subtitle,
    shape = shape,
    container = container,
    leading = leading,
) {
    Switch(
        checked = checked,
        onCheckedChange = null,
        // The default icon color has hardly any contrast on the dark thumb of some system palettes.
        colors = SwitchDefaults.colors(checkedIconColor = MaterialTheme.colorScheme.primary),
        thumbContent = {
            Icon(
                painterResource(if (checked) R.drawable.ic_check else R.drawable.ic_close), null,
                Modifier.size(SwitchDefaults.IconSize),
            )
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    label: String,
    shape: Shape,
    @DrawableRes icon: Int,
    onChange: (Float) -> Unit,
) {
    fun snap(v: Float) = ((v / step).roundToInt() * step).coerceIn(range)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceBright)
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), null, Modifier.size(22.dp), MaterialTheme.colorScheme.onSurfaceVariant)
            Text(title, Modifier.weight(1f).padding(start = 14.dp), style = MaterialTheme.typography.titleMedium)
            Text(label, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLargeEmphasized)
        }
        Row(Modifier.padding(top = 4.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            IconButton({ onChange(snap(value - step)) }, shapes = IconButtonDefaults.shapes()) {
                Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.decrease, title))
            }
            Slider(value, { onChange(snap(it)) }, Modifier.weight(1f), valueRange = range)
            IconButton({ onChange(snap(value + step)) }, shapes = IconButtonDefaults.shapes()) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.increase, title))
            }
        }
    }
}

/** A row that shows the chosen option and opens the list of them. */
@Composable
fun <T> ChoiceRow(
    title: String,
    @DrawableRes icon: Int,
    current: T,
    options: List<T>,
    label: (T) -> Int,
    shape: Shape,
    choose: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    GroupRow(
        title = title,
        subtitle = stringResource(label(current)),
        shape = shape,
        leading = { IconTile(icon) },
        onClick = { open = true },
    ) {
        DropdownMenu(open, { open = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(label(option))) },
                    onClick = {
                        open = false
                        choose(option)
                    },
                )
            }
        }
    }
}
