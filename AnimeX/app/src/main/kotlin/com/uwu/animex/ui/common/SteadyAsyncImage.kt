package com.uwu.animex.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.crossfade

/**
 * Image composable that retains the previously rendered memory-cache bitmap as placeholder
 * while a new [url] loads, preventing visual blinks when upgrading cover/poster/avatar URLs.
 */
@Composable
fun SteadyAsyncImage(
    url: String?,
    contentDescription: String?,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    modifier: Modifier = Modifier,
) {
    val context = LocalPlatformContext.current
    var shown by remember { mutableStateOf<MemoryCache.Key?>(null) }
    val request =
        remember(url, context) {
            ImageRequest
                .Builder(context)
                .data(url)
                .placeholderMemoryCacheKey(Snapshot.withoutReadObservation { shown })
                .crossfade(AppMotion.IMAGE_CROSSFADE_MS)
                .build()
        }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = contentScale,
        alignment = alignment,
        modifier = modifier,
        onSuccess = { shown = it.result.memoryCacheKey },
    )
}
