package com.uwu.animex.core.cache

import android.content.ComponentCallbacks2
import android.content.Context
import coil3.imageLoader
import com.uwu.animex.core.network.DohDns
import com.uwu.animex.data.api.AniSkip
import com.uwu.animex.data.api.AniZip
import com.uwu.animex.data.api.AnimeNewsApi
import com.uwu.animex.data.api.AnimeThemesApi
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.api.CharacterRepo
import com.uwu.animex.data.api.MalIdLookup
import com.uwu.animex.data.api.SimilarRepo
import com.uwu.animex.data.api.TenraiApi
import com.uwu.animex.data.api.TmdbLogoApi
import com.uwu.animex.data.api.Translator
import com.uwu.animex.data.local.db.DbMaintenance
import com.uwu.animex.data.manra.ManraApi
import com.uwu.animex.data.update.AppUpdate
import com.uwu.animex.data.user.AnimeinProfileCache
import com.uwu.animex.data.user.ArtworkGalleryCache
import com.uwu.animex.data.user.ManraCache
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserDiskCache
import com.uwu.animex.sync.anilist.AniListApolloClient
import com.uwu.animex.sync.anilist.clearAniListPublicCache
import com.uwu.animex.sync.anilist.initAniListPublicCache
import com.uwu.animex.sync.anilist.trimAniListPublicCache
import com.uwu.animex.sync.mal.MalClient
import com.uwu.animex.ui.viewmodel.AnimeScoreCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object AppCache {
    private const val MAX_UPDATE_APK_AGE_MS = 3L * 24 * 60 * 60 * 1000
    const val ANIMEIN_CACHE_DIR = "animein_cache"
    private const val IMAGE_CACHE_DIR = "image_cache"
    private val SQLITE_SUFFIXES = listOf("", "-journal", "-wal", "-shm")

    fun init(context: Context) {
        val app = context.applicationContext
        FreshnessStore.init(app)
        AniListApolloClient.init(app)
        MalClient.init(app)
        Api.init(app)
        initAniListPublicCache(app)
        MalIdLookup.init(app)
        AniZip.init(app)
        AniSkip.init(app)
        TenraiApi.init(app)
        CharacterRepo.init(app)
        SimilarRepo.init(app)
        AnimeScoreCache.init(app)
        ArtworkGalleryCache.init(app)
        AnimeinProfileCache.init(app)
        UserDiskCache.init(app)
        ManraCache.init(app)
        Translator.init(app)
        AnimeThemesApi.init(app)
        AnimeNewsApi.init(app)
        TmdbLogoApi.init(app)
    }

    fun trimMemory(
        context: Context,
        level: Int,
    ) {
        if (level < ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) return
        val _ = runCatching {
            context.applicationContext.imageLoader.memoryCache
                ?.clear()
        }
        Api.trimMemory()
        MalClient.trimMemory()
        UserDiskCache.trimMemory()
        ArtworkGalleryCache.trimMemory()
        AnimeinProfileCache.trimMemory()
        ManraApi.trimMemory()
    }

    data class StorageBreakdown(
        val imageBytes: Long,
        val clipBytes: Long,
        val updateBytes: Long,
        val apiAndOtherBytes: Long,
    ) {
        val totalBytes: Long
            get() = imageBytes + clipBytes + updateBytes + apiAndOtherBytes
    }

    suspend fun sizeBytes(context: Context): Long =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            dirSize(app.cacheDir) + dirSize(app.externalCacheDir)
        }

    suspend fun breakdown(context: Context): StorageBreakdown =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val imageBytes = dirSize(File(app.cacheDir, IMAGE_CACHE_DIR))
            val clipBytes = dirSize(File(app.cacheDir, ClipMediaCache.DIR))
            val updateBytes = dirSize(File(app.cacheDir, "updates"))
            val total = dirSize(app.cacheDir) + dirSize(app.externalCacheDir)
            val apiAndOther = (total - imageBytes - clipBytes - updateBytes).coerceAtLeast(0L)
            StorageBreakdown(
                imageBytes = imageBytes,
                clipBytes = clipBytes,
                updateBytes = updateBytes,
                apiAndOtherBytes = apiAndOther,
            )
        }

    suspend fun maintain(context: Context) =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val _ = runCatching { AniListApolloClient.maintain() }
            val _ = runCatching { MalClient.maintain() }
            val _ = runCatching { Api.trimCache() }
            val _ = runCatching { AniZip.trim() }
            val _ = runCatching { AniSkip.trim() }
            val _ = runCatching { TenraiApi.trim() }
            val _ = runCatching { CharacterRepo.trim() }
            val _ = runCatching { SimilarRepo.trim() }
            val _ = runCatching { AnimeScoreCache.trim() }
            val _ = runCatching { ArtworkGalleryCache.trim() }
            val _ = runCatching { UserDiskCache.trim() }
            val _ = runCatching { AnimeinProfileCache.trim() }
            val _ = runCatching { ManraCache.trim() }
            val _ = runCatching { FreshnessStore.trim() }
            val _ = runCatching { MalIdLookup.trim() }
            val _ = runCatching { Translator.trim() }
            val _ = runCatching { AnimeThemesApi.trim() }
            val _ = runCatching { AnimeNewsApi.trim() }
            val _ = runCatching { TmdbLogoApi.trim() }
            val _ = runCatching { ClipMediaCache.trim(app) }
            val _ = runCatching { trimAniListPublicCache() }
            val _ = runCatching { trimStaleUpdates(app) }
            val _ = runCatching { DbMaintenance.run(app) }
        }

    suspend fun clearAll(context: Context): Long =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val before = dirSize(app.cacheDir) + dirSize(app.externalCacheDir)

            // Bersihkan setiap cache terkelola lewat API-nya sendiri agar journal/SQLite/index tetap konsisten.
            val loader = app.imageLoader
            loader.memoryCache?.clear()
            loader.diskCache?.clear()

            AniListApolloClient.clearCache()
            MalClient.clearCache()
            Api.clearCache()
            AniZip.clearCache()
            ArtworkGalleryCache.clearCache()
            AnimeinProfileCache.clear()
            UserApi.clearProfileCaches()
            UserDiskCache.clearAll()
            ManraApi.clearCache()
            clearAniListPublicCache()
            FreshnessStore.forgetAll()
            Translator.clearCache()
            AnimeThemesApi.clearCache()
            AnimeNewsApi.clearCache()
            TmdbLogoApi.clearCache()
            SimilarRepo.clearCache()
            AnimeScoreCache.clearCache()
            TenraiApi.clearCache()
            CharacterRepo.clearCache()
            MalIdLookup.clearCache()
            AniSkip.clearCache()
            val _ = runCatching { ClipMediaCache.clear(app) }
            DohDns.clearAnswers()
            File(app.cacheDir, "updates").deleteRecursively()
            AppUpdate.onCacheCleared()

            // Sapu file sisa tak terlacak di cacheDir & externalCacheDir tanpa menyentuh store yang handle-nya aktif.
            val managedNames = managedCacheNames()
            app.cacheDir
                .listFiles()
                .orEmpty()
                .filterNot { it.name in managedNames }
                .forEach { val _ = runCatching { it.deleteRecursively() } }
            app.externalCacheDir
                ?.listFiles()
                .orEmpty()
                .forEach { val _ = runCatching { it.deleteRecursively() } }

            (before - (dirSize(app.cacheDir) + dirSize(app.externalCacheDir))).coerceAtLeast(0L)
        }

    private fun managedCacheNames(): Set<String> =
        setOf(
            IMAGE_CACHE_DIR,
            ClipMediaCache.DIR,
        ) +
            SQLITE_SUFFIXES.flatMap { suffix ->
                listOf(
                    AniListApolloClient.CACHE_DB_NAME + suffix,
                    MalClient.CACHE_DB_NAME + suffix,
                    ClipMediaCache.INDEX_DB + suffix,
                )
            }

    private fun trimStaleUpdates(app: Context) {
        val dir = File(app.cacheDir, "updates")
        if (!dir.isDirectory) return
        val now = System.currentTimeMillis()
        dir.listFiles()?.forEach { f ->
            if (f.isFile && (f.name.endsWith(".tmp") || now - f.lastModified() > MAX_UPDATE_APK_AGE_MS)) {
                f.delete()
            }
        }
    }

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        return dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
    }
}
