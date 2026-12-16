package com.example.bookstoremanager.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.bookstoremanager.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// ============================================================
// Debounce: avoids re-filtering on every keystroke.
// Clearing the field applies immediately; typing waits [delayMillis].
// ============================================================
@Composable
fun rememberDebouncedValue(value: String, delayMillis: Long = 250L): String {
    var debounced by remember { mutableStateOf(value) }
    LaunchedEffect(value) {
        if (value.isEmpty()) {
            debounced = value
        } else {
            delay(delayMillis)
            debounced = value
        }
    }
    return debounced
}

// ============================================================
// Async, down-sampled image loading with an in-memory LRU cache.
// Replaces main-thread full-size decoding inside composition.
// ============================================================
private object ProductBitmapCache {
    // Cache size is expressed in KB: 1/8 of the app heap.
    private val cache = object : LruCache<String, Bitmap>(
        maxOf(1024, (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt())
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount / 1024
    }

    fun get(key: String): Bitmap? = cache.get(key)
    fun put(key: String, bitmap: Bitmap) { cache.put(key, bitmap) }
}

private fun exifRotationDegrees(context: Context, uri: Uri): Int {
    if (Build.VERSION.SDK_INT < 24) return 0
    return try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0
    } catch (_: Throwable) {
        0
    }
}

private fun decodeSampledBitmap(context: Context, uriString: String, maxSidePx: Int): Bitmap? {
    val resolver = context.contentResolver
    val uri = Uri.parse(uriString)

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    while (bounds.outWidth / (sample * 2) >= maxSidePx && bounds.outHeight / (sample * 2) >= maxSidePx) {
        sample *= 2
    }

    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null

    val rotation = exifRotationDegrees(context, uri)
    if (rotation == 0) return decoded
    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
    return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
}

/** Returns null while loading / when there is no image; never blocks the main thread. */
@Composable
fun rememberProductBitmap(imageUrl: String, maxSidePx: Int = 480): ImageBitmap? {
    val appContext = LocalContext.current.applicationContext
    val state = produceState<ImageBitmap?>(
        initialValue = if (imageUrl.isBlank()) null else ProductBitmapCache.get(imageUrl)?.asImageBitmap(),
        key1 = imageUrl
    ) {
        if (imageUrl.isBlank()) {
            value = null
            return@produceState
        }
        val cached = ProductBitmapCache.get(imageUrl)
        if (cached != null) {
            value = cached.asImageBitmap()
            return@produceState
        }
        val bitmap = withContext(Dispatchers.IO) {
            try {
                decodeSampledBitmap(appContext, imageUrl, maxSidePx)
            } catch (_: Throwable) {
                null
            }
        }
        if (bitmap != null) ProductBitmapCache.put(imageUrl, bitmap)
        value = bitmap?.asImageBitmap()
    }
    return state.value
}

// ============================================================
// Skeleton placeholders (alpha pulse, animated in the draw phase only).
// ============================================================
@Composable
private fun rememberSkeletonAlpha(): State<Float> {
    val transition = rememberInfiniteTransition(label = "skeleton")
    return transition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "skeletonAlpha"
    )
}

@Composable
private fun SkeletonBlock(modifier: Modifier, isDark: Boolean, alpha: State<Float>, corner: Dp = 12.dp) {
    val base = AppTheme.subText(isDark)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .drawBehind { drawRect(base.copy(alpha = alpha.value)) }
    )
}

/** Two-column product-card placeholder shown while the shop catalogue loads. */
@Composable
fun ProductGridSkeleton(isDark: Boolean, modifier: Modifier = Modifier, rows: Int = 3) {
    val alpha = rememberSkeletonAlpha()
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        repeat(rows) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(2) {
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SkeletonBlock(Modifier.fillMaxWidth().height(110.dp), isDark, alpha, 16.dp)
                        SkeletonBlock(Modifier.fillMaxWidth(0.8f).height(14.dp), isDark, alpha, 6.dp)
                        SkeletonBlock(Modifier.fillMaxWidth(0.4f).height(14.dp), isDark, alpha, 6.dp)
                    }
                }
            }
        }
    }
}

/** Generic list-row placeholder (orders, invoices, customers). */
@Composable
fun ListSkeleton(isDark: Boolean, modifier: Modifier = Modifier, rows: Int = 5) {
    val alpha = rememberSkeletonAlpha()
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(rows) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SkeletonBlock(Modifier.size(48.dp), isDark, alpha, 24.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBlock(Modifier.fillMaxWidth(0.7f).height(14.dp), isDark, alpha, 6.dp)
                    SkeletonBlock(Modifier.fillMaxWidth(0.4f).height(12.dp), isDark, alpha, 6.dp)
                }
            }
        }
    }
}
