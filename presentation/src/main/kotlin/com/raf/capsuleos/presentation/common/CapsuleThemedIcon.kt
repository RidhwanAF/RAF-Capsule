package com.raf.capsuleos.presentation.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Ambient flag toggling Android 13+ Material You monochrome/duotone app icon tinting
 * across every app icon rendered inside the capsule overlay and live previews.
 * Album artwork must NEVER be tinted by this flag.
 */
val LocalCapsuleThemedAppIcons = staticCompositionLocalOf { false }

private object CapsuleThemedIconCache {
    private val cache = LruCache<String, ImageBitmap>(64)

    fun get(key: String): ImageBitmap? = synchronized(cache) { cache.get(key) }

    fun put(key: String, bitmap: ImageBitmap) {
        synchronized(cache) { cache.put(key, bitmap) }
    }
}

/**
 * Renders an app icon from [iconBytes] and/or [packageName], automatically applying
 * Material You themed tinting ([AdaptiveIconDrawable.getMonochrome] + iconMask, with a
 * clean duotone fallback for non-monochrome icons) when [LocalCapsuleThemedAppIcons] is true.
 *
 * When [clipShape] is `null`, the icon displays in its natural OS shape without any
 * extra background or rectangular clip.
 */
@Composable
fun CapsuleAppIconImage(
    modifier: Modifier = Modifier,
    packageName: String? = null,
    iconBytes: ByteArray? = null,
    contentDescription: String? = null,
    size: Dp = 24.dp,
    clipShape: Shape? = RoundedCornerShape(8.dp),
    fallbackVector: ImageVector = Icons.Rounded.Apps,
    fallbackTint: Color = MaterialTheme.colorScheme.primary,
    contentScale: ContentScale = ContentScale.Fit,
    forceThemed: Boolean? = null,
) {
    val useThemed = forceThemed ?: LocalCapsuleThemedAppIcons.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val sizePx = with(density) { size.roundToPx().coerceIn(24, 192) }
    val fgColorArgb = MaterialTheme.colorScheme.primary.toArgb()
    val bgColorArgb = MaterialTheme.colorScheme.primaryContainer.toArgb()

    val sizedModifier = if (clipShape != null) {
        modifier.size(size).clip(clipShape)
    } else {
        modifier.size(size)
    }

    if (!useThemed) {
        val rawBitmap = rememberCachedImageBitmap(iconBytes)
        val origCacheKey = if (rawBitmap == null && !packageName.isNullOrBlank()) {
            "orig|$packageName|$sizePx"
        } else {
            null
        }
        val origCached = origCacheKey?.let { CapsuleThemedIconCache.get(it) }
        val pkgState by produceState<Pair<Boolean, ImageBitmap?>>(
            initialValue = when {
                rawBitmap != null -> true to rawBitmap
                origCached != null -> true to origCached
                origCacheKey == null -> true to null
                else -> false to null
            },
            key1 = origCacheKey,
            key2 = rawBitmap != null,
        ) {
            if (rawBitmap != null) {
                value = true to rawBitmap
                return@produceState
            }
            if (origCacheKey == null || packageName.isNullOrBlank()) {
                value = true to null
                return@produceState
            }
            CapsuleThemedIconCache.get(origCacheKey)?.let { cached ->
                value = true to cached
                return@produceState
            }
            val loadedBmp = withContext(Dispatchers.IO) {
                loadOriginalAppIconBitmap(context, packageName, sizePx)?.also { bmp ->
                    CapsuleThemedIconCache.put(origCacheKey, bmp)
                }
            }
            value = true to loadedBmp
        }
        val (origLoaded, origResolved) = pkgState
        val effectiveBitmap = rawBitmap ?: origResolved
        when {
            effectiveBitmap != null -> Image(
                bitmap = effectiveBitmap,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = sizedModifier,
            )
            !origLoaded -> Box(modifier = sizedModifier)
            else -> Icon(
                imageVector = fallbackVector,
                contentDescription = contentDescription,
                tint = fallbackTint,
                modifier = modifier.size((size * 0.72f).coerceAtLeast(14.dp)),
            )
        }
        return
    }

    val bytesHash = iconBytes?.contentHashCode() ?: 0
    val cacheKey = "${packageName.orEmpty()}|$bytesHash|$fgColorArgb|$bgColorArgb|$sizePx"
    val cachedInitial = CapsuleThemedIconCache.get(cacheKey)
    val themedState by produceState<Pair<Boolean, ImageBitmap?>>(
        initialValue = if (cachedInitial != null) true to cachedInitial else false to null,
        key1 = cacheKey,
    ) {
        CapsuleThemedIconCache.get(cacheKey)?.let { cached ->
            value = true to cached
            return@produceState
        }
        val rendered = withContext(Dispatchers.IO) {
            renderThemedAppIcon(
                context = context,
                packageName = packageName,
                iconBytes = iconBytes,
                sizePx = sizePx,
                fgColorArgb = fgColorArgb,
                bgColorArgb = bgColorArgb,
            )?.also { bmp ->
                CapsuleThemedIconCache.put(cacheKey, bmp)
            }
        }
        value = true to rendered
    }

    val (loaded, resolvedThemed) = themedState
    when {
        resolvedThemed != null -> Image(
            bitmap = resolvedThemed,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = sizedModifier,
        )
        !loaded -> Box(modifier = sizedModifier)
        else -> Icon(
            imageVector = fallbackVector,
            contentDescription = contentDescription,
            tint = fallbackTint,
            modifier = modifier.size((size * 0.72f).coerceAtLeast(14.dp)),
        )
    }
}

private fun loadOriginalAppIconBitmap(
    context: Context,
    packageName: String,
    sizePx: Int,
): ImageBitmap? = runCatching {
    val drawable = context.packageManager.getApplicationIcon(packageName)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, sizePx, sizePx)
    drawable.draw(canvas)
    bitmap.asImageBitmap()
}.getOrNull()

private fun renderThemedAppIcon(
    context: Context,
    packageName: String?,
    iconBytes: ByteArray?,
    sizePx: Int,
    fgColorArgb: Int,
    bgColorArgb: Int,
): ImageBitmap? {
    val appDrawable: Drawable? = if (!packageName.isNullOrBlank()) {
        runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()
    } else {
        null
    }

    if (appDrawable is AdaptiveIconDrawable) {
        val mono = appDrawable.monochrome
        if (mono != null) {
            return renderAdaptiveThemedBitmap(
                maskSource = appDrawable,
                foregroundLayer = mono.mutate(),
                sizePx = sizePx,
                fgColorArgb = fgColorArgb,
                bgColorArgb = bgColorArgb,
                useMonochromeTint = true,
            )
        }
        val fg = appDrawable.foreground
        if (fg != null) {
            return renderAdaptiveThemedBitmap(
                maskSource = appDrawable,
                foregroundLayer = fg.mutate(),
                sizePx = sizePx,
                fgColorArgb = fgColorArgb,
                bgColorArgb = bgColorArgb,
                useMonochromeTint = false,
            )
        }
    }

    val rawBitmap = if (iconBytes != null && iconBytes.isNotEmpty()) {
        runCatching { BitmapFactory.decodeByteArray(iconBytes, 0, iconBytes.size) }.getOrNull()
    } else {
        appDrawable?.let { d ->
            runCatching {
                val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                val c = Canvas(bmp)
                d.setBounds(0, 0, sizePx, sizePx)
                d.draw(c)
                bmp
            }.getOrNull()
        }
    } ?: return null

    return renderDuotoneBitmap(rawBitmap, sizePx, fgColorArgb, bgColorArgb)
}

private fun renderAdaptiveThemedBitmap(
    maskSource: AdaptiveIconDrawable,
    foregroundLayer: Drawable,
    sizePx: Int,
    fgColorArgb: Int,
    bgColorArgb: Int,
    useMonochromeTint: Boolean,
): ImageBitmap {
    val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val layerSize = sizePx.toFloat()

    maskSource.setBounds(0, 0, sizePx, sizePx)
    val maskPath = Path()
    val rawMask: Path? = runCatching { maskSource.iconMask }.getOrNull()
    if (rawMask != null && !rawMask.isEmpty) {
        maskPath.set(rawMask)
        val maskBounds = android.graphics.RectF()
        maskPath.computeBounds(maskBounds, true)
        if (maskBounds.width() > 0f && maskBounds.height() > 0f) {
            val matrix = android.graphics.Matrix()
            matrix.setRectToRect(
                maskBounds,
                android.graphics.RectF(0f, 0f, layerSize, layerSize),
                android.graphics.Matrix.ScaleToFit.FILL,
            )
            maskPath.transform(matrix)
        } else {
            maskPath.reset()
            maskPath.addCircle(layerSize * 0.5f, layerSize * 0.5f, layerSize * 0.5f, Path.Direction.CW)
        }
    } else {
        maskPath.addCircle(layerSize * 0.5f, layerSize * 0.5f, layerSize * 0.5f, Path.Direction.CW)
    }

    val contentBitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val contentCanvas = Canvas(contentBitmap)
    contentCanvas.drawColor(bgColorArgb)

    // Adaptive foreground layers are 108dp with 18dp safe margin around a 72dp viewport
    val inset = (sizePx * 0.25f).toInt()
    foregroundLayer.setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
    if (useMonochromeTint) {
        foregroundLayer.colorFilter = PorterDuffColorFilter(fgColorArgb, PorterDuff.Mode.SRC_IN)
    } else {
        foregroundLayer.colorFilter = buildDuotoneColorFilter(fgColorArgb)
    }
    foregroundLayer.draw(contentCanvas)

    val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val saveLayer = canvas.saveLayer(0f, 0f, layerSize, layerSize, null)
    canvas.drawPath(maskPath, maskPaint)
    val compositePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    }
    canvas.drawBitmap(contentBitmap, 0f, 0f, compositePaint)
    canvas.restoreToCount(saveLayer)
    contentBitmap.recycle()
    return output.asImageBitmap()
}

private fun renderDuotoneBitmap(
    source: Bitmap,
    sizePx: Int,
    fgColorArgb: Int,
    bgColorArgb: Int,
): ImageBitmap {
    val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val radius = sizePx * 0.5f

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColorArgb }
    canvas.drawCircle(radius, radius, radius, bgPaint)

    val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val saveLayer = canvas.saveLayer(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), null)
    canvas.drawCircle(radius, radius, radius, maskPaint)

    val tintedPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = buildDuotoneColorFilter(fgColorArgb)
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    }
    val inset = sizePx * 0.14f
    val dst = android.graphics.RectF(inset, inset, sizePx - inset, sizePx - inset)
    canvas.drawBitmap(source, null, dst, tintedPaint)
    canvas.restoreToCount(saveLayer)
    return output.asImageBitmap()
}

private fun buildDuotoneColorFilter(fgColorArgb: Int): ColorMatrixColorFilter {
    val r = android.graphics.Color.red(fgColorArgb) / 255f
    val g = android.graphics.Color.green(fgColorArgb) / 255f
    val b = android.graphics.Color.blue(fgColorArgb) / 255f
    // Desaturate to luminance and tint softly toward Material You primary
    val lumR = 0.2126f
    val lumG = 0.7152f
    val lumB = 0.0722f
    val matrix = ColorMatrix(
        floatArrayOf(
            lumR * (0.35f + 0.65f * r), lumG * (0.35f + 0.65f * r), lumB * (0.35f + 0.65f * r), 0f, r * 32f,
            lumR * (0.35f + 0.65f * g), lumG * (0.35f + 0.65f * g), lumB * (0.35f + 0.65f * g), 0f, g * 32f,
            lumR * (0.35f + 0.65f * b), lumG * (0.35f + 0.65f * b), lumB * (0.35f + 0.65f * b), 0f, b * 32f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    return ColorMatrixColorFilter(matrix)
}
