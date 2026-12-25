package net.marios271.material_island.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.scale
import androidx.palette.graphics.Palette

private const val MAX_IMAGE_PX = 256

fun Drawable.toImage(size: Int = 96): ImageBitmap? =
    runCatching { toBitmap(size, size, Bitmap.Config.ARGB_8888).asImageBitmap() }.getOrNull()

fun Icon.toImage(context: Context, size: Int = 96): ImageBitmap? =
    runCatching { loadDrawable(context) }.getOrNull()?.toImage(size)

/** Copies the bitmap at a size that is large enough for the card, so big covers do not stay in memory. */
fun Bitmap.toCover(): Bitmap? = runCatching {
    val factor = MAX_IMAGE_PX / maxOf(width, height).toFloat()
    val software = if (config == Bitmap.Config.HARDWARE) copy(Bitmap.Config.ARGB_8888, false) else this
    if (factor < 1f) software.scale((width * factor).toInt().coerceAtLeast(1), (height * factor).toInt().coerceAtLeast(1))
    else software
}.getOrNull()

/** The most characteristic colour of the image, bright enough to be readable on black. */
fun Bitmap.accentColor(): Color? = runCatching {
    val palette = Palette.from(this).generate()
    val swatch = palette.vibrantSwatch ?: palette.lightVibrantSwatch ?: palette.mutedSwatch ?: palette.dominantSwatch
    swatch?.rgb?.let(::readableOnBlack)
}.getOrNull()

fun readableOnBlack(argb: Int): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(argb or 0xFF000000.toInt(), hsl)
    hsl[2] = hsl[2].coerceAtLeast(0.62f)
    return Color(ColorUtils.HSLToColor(hsl))
}
