package com.uwu.animex.ui.viewmodel

import com.uwu.animex.data.api.AniZip
import com.uwu.animex.data.api.AniZipInfo
import com.uwu.animex.data.api.MalIdLookup
import com.uwu.animex.data.api.TenraiApi
import com.uwu.animex.data.api.TenraiEpisodeFlags
import com.uwu.animex.data.api.mergeWithTenrai
import com.uwu.animex.data.mal.Mal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

internal suspend fun loadAniZipWithTenrai(
    movieId: String,
    force: Boolean = false,
    onUpdate: (AniZipInfo?) -> Unit,
) {
    val (loadedZip, tenraiEps) =
        coroutineScope {
            val z =
                async {
                    try {
                        AniZip.load(movieId)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                }
            val t =
                async {
                    try {
                        val malId = Mal.malIdFor(movieId) ?: MalIdLookup.find(movieId)
                        if (malId != null) {
                            TenraiApi.episodes(malId, forceRefresh = force).episodes
                        } else {
                            emptyMap()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        emptyMap()
                    }
                }
            z.await() to t.await()
        }
    onUpdate(loadedZip.mergeWithTenrai(tenraiEps))
    try {
        AniZip.refresh(movieId, force)?.let { refreshed ->
            onUpdate(refreshed.mergeWithTenrai(tenraiEps))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
    }
}

internal suspend fun fetchTenraiEpisodeFlags(movieId: String): TenraiEpisodeFlags =
    try {
        val malId = Mal.malIdFor(movieId) ?: MalIdLookup.find(movieId)
        if (malId != null) TenraiApi.episodeFlags(malId) else TenraiEpisodeFlags()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        TenraiEpisodeFlags()
    }
