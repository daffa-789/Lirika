package com.music.bitchord.desktop

import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.ui.graphics.forPixelAccess
import com.music.bitchord.ui.graphics.toImageBitmap

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Artwork loaded through Coil so non-composable callers (palette and mesh extraction) share the
 * same cache and OkHttp connection pool instead of keeping a second bitmap cache and raw
 * `HttpURLConnection` stack.
 */
internal object DesktopArtworkCache {
    suspend fun load(context: PlatformContext, url: String?, px: Int? = null): ImageBitmap? {
        if (url.isNullOrBlank()) return null
        val request = ImageRequest.Builder(context)
            .data(url)
            .apply { if (px != null) size(px) }
            .forPixelAccess()
            .build()
        val result = runCatching { SingletonImageLoader.get(context).execute(request) }.getOrNull()
            as? SuccessResult ?: return null
        return result.image.toImageBitmap()
    }

    fun clear(context: PlatformContext) {
        val loader = SingletonImageLoader.get(context)
        loader.memoryCache?.clear()
        // DiskCache.clear() touches the filesystem, so run it off the click (UI) thread.
        clearScope.launch { loader.diskCache?.clear() }
    }

    private val clearScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}

/** Coil's in-memory artwork budget, shared by every caller of the singleton loader. */
internal fun artworkMemoryBudgetBytes(): Long =
    (Runtime.getRuntime().maxMemory() / 16).coerceIn(16L * 1024 * 1024, 32L * 1024 * 1024)

/** Artwork, fetched at the size the surface drawing it actually needs. */
@Composable
fun DesktopArtwork(
    url: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    contentDescription: String? = null,
    px: Int? = null,
) {
    val context = LocalPlatformContext.current
    val sized = if (px != null) url.artworkAt(px) else url
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = sized, key2 = px) {
        value = withContext(Dispatchers.IO) {
            DesktopArtworkCache.load(context, sized, px)
        }
    }
    if (bitmap == null) {
        Box(modifier.background(Color(0xFF2B2B35)))
    } else {
        Image(
            painter = BitmapPainter(bitmap!!),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
    }
}
