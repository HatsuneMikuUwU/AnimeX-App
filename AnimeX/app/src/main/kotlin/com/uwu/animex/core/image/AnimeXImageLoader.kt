package com.uwu.animex.core.image

import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.disk.DiskCache
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.ui.common.AppMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import okio.Path.Companion.toOkioPath
import java.io.File

object AnimeXImageLoader {
    private const val MEMORY_PERCENT = 0.25
    private const val DISK_PERCENT = 0.02
    private const val DISK_MIN_BYTES = 32L * 1024 * 1024
    private const val DISK_MAX_BYTES = 128L * 1024 * 1024
    private const val FETCH_PARALLELISM = 12
    private const val DECODE_PARALLELISM = 6

    @OptIn(ExperimentalCoroutinesApi::class)
    fun create(context: PlatformContext): ImageLoader =
        ImageLoader
            .Builder(context)
            .fetcherCoroutineContext(Dispatchers.IO.limitedParallelism(FETCH_PARALLELISM))
            .decoderCoroutineContext(Dispatchers.Default.limitedParallelism(DECODE_PARALLELISM))
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { NetworkModule.imageClient }))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(AnimatedImageDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
                add(SvgDecoder.Factory())
            }.allowHardware(true)
            .memoryCache {
                MemoryCache
                    .Builder()
                    .maxSizePercent(context, MEMORY_PERCENT)
                    .build()
            }.diskCache {
                DiskCache
                    .Builder()
                    .directory(File(context.cacheDir, "image_cache").toOkioPath())
                    .maxSizePercent(DISK_PERCENT)
                    .minimumMaxSizeBytes(DISK_MIN_BYTES)
                    .maximumMaxSizeBytes(DISK_MAX_BYTES)
                    .build()
            }.crossfade(AppMotion.IMAGE_CROSSFADE_MS)
            .build()
}
