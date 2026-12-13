package com.uwu.animex.ui.viewmodel

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.api.AniZip
import com.uwu.animex.data.api.AniZipInfo
import com.uwu.animex.data.api.AnimeCharacter
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.api.CharacterRepo
import com.uwu.animex.data.api.MalIdLookup
import com.uwu.animex.data.api.TenraiApi
import com.uwu.animex.data.api.TenraiEpisodeFlags
import com.uwu.animex.data.api.TenraiEpisodes
import com.uwu.animex.data.api.mergeWithTenrai
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.model.Episode
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.model.Trailer
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.ui.common.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class DetailPayload(
    val movie: Movie?,
    val episodes: List<Episode>,
    val seasons: List<Movie> = emptyList(),
    val firstEpisode: Episode? = null,
    val isFav: Boolean = false,
    val aniZip: AniZipInfo? = null,
    val aniZipResolved: Boolean = false,
    val episodeFlags: TenraiEpisodeFlags = TenraiEpisodeFlags(),
    val episodeFlagsResolved: Boolean = false,
)

data class EpisodeListUi(
    val episodes: List<Episode> = emptyList(),
    val nextPage: Int = 1,
    val loadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val oldestEps: List<Episode> = emptyList(),
    val oldestNextPage: Int = -1,
    val oldestHasMore: Boolean = true,
    val oldestLoading: Boolean = false,
    val latestNow: Int = 0,
)

data class SideContentUi(
    val characters: List<AnimeCharacter> = emptyList(),
    val charactersLoading: Boolean = false,
    val trailers: List<Trailer> = emptyList(),
    val trailersLoading: Boolean = false,
)

class DetailViewModel(
    private val animeId: String,
) : LoadViewModel<DetailPayload>(
        loader = { force ->
            coroutineScope {
                val m = async { Api.detailFull(animeId, force) }
                val e = async { Api.episodes(animeId, force = force) }
                val z =
                    async {
                        try {
                            if (force) AniZip.refresh(animeId, true) ?: AniZip.load(animeId) else AniZip.load(animeId)
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Exception) {
                            null
                        }
                    }
                val t =
                    async {
                        try {
                            val malId = Mal.malIdFor(animeId) ?: MalIdLookup.find(animeId)
                            if (malId != null) {
                                val epRes = TenraiApi.episodes(malId, forceRefresh = force)
                                val flags =
                                    if (epRes.complete) {
                                        epRes.flags
                                    } else {
                                        TenraiApi.episodeFlags(malId)
                                    }
                                epRes.copy(flags = flags)
                            } else {
                                TenraiEpisodes()
                            }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Exception) {
                            TenraiEpisodes()
                        }
                    }
                val detail = m.await()
                UserApi.rememberFavorite(animeId, detail.isFav)
                val episodes = e.await()
                val extraDeadline = System.currentTimeMillis() + EXTRA_SYNC_TIMEOUT_MS
                var aniZipResolved = false
                val aniZipRaw =
                    withTimeoutOrNull((extraDeadline - System.currentTimeMillis()).coerceAtLeast(1L)) {
                        z.await().also { aniZipResolved = true }
                    }
                if (!aniZipResolved) z.cancel()
                var tenraiResolved = false
                val tenraiRem = extraDeadline - System.currentTimeMillis()
                val tenrai =
                    if (tenraiRem > 0L) {
                        withTimeoutOrNull(tenraiRem) {
                            t.await().also { tenraiResolved = true }
                        } ?: TenraiEpisodes()
                    } else {
                        TenraiEpisodes()
                    }
                if (!tenraiResolved) t.cancel()
                val mergedAniZip = aniZipRaw.mergeWithTenrai(tenrai.episodes)
                buildPayload(
                    full = detail,
                    episodes = episodes,
                    aniZip = mergedAniZip,
                    aniZipResolved = aniZipResolved && tenraiResolved,
                    episodeFlags = tenrai.flags,
                    episodeFlagsResolved = tenraiResolved,
                )
            }
        },
        initial = {
            val full = Api.peekDetail(animeId)
            val episodes = Api.peekEpisodes(animeId)
            if (full != null && episodes != null) buildPayload(full, episodes) else null
        },
    ) {
    val id: String get() = animeId

    private val _episodeList = MutableStateFlow(EpisodeListUi())
    val episodeList: StateFlow<EpisodeListUi> = _episodeList.asStateFlow()

    private val _side = MutableStateFlow(SideContentUi())
    val side: StateFlow<SideContentUi> = _side.asStateFlow()

    private val _aniZip = MutableStateFlow<AniZipInfo?>(null)
    val aniZip: StateFlow<AniZipInfo?> = _aniZip.asStateFlow()

    private val _episodeFlags = MutableStateFlow(TenraiEpisodeFlags())
    val episodeFlags: StateFlow<TenraiEpisodeFlags> = _episodeFlags.asStateFlow()

    private val _animeinFavOverride = MutableStateFlow<Boolean?>(null)
    val animeinFavOverride: StateFlow<Boolean?> = _animeinFavOverride.asStateFlow()

    fun setAnimeinFavorite(favorite: Boolean) {
        _animeinFavOverride.value = favorite
        UserApi.rememberFavorite(animeId, favorite)
        val cur = (state.value as? UiState.Ready)?.value ?: return
        updateReadyValue(cur.copy(isFav = favorite))
    }

    fun clearAnimeinFavoriteOverride() {
        _animeinFavOverride.value = null
    }

    private var aniZipJob: Job? = null
    private var episodeFlagsJob: Job? = null
    private var aniZipLoadedId: String? = null
    private var flagsLoadedId: String? = null
    private var episodeGeneration = 0
    private var loadMoreJob: Job? = null
    private var mergeJob: Job? = null
    private var charactersJob: Job? = null
    private var trailersJob: Job? = null

    init {
        viewModelScope.launch {
            var lastReady: DetailPayload? = null
            state.collect { s ->
                if (s is UiState.Ready && s.value !== lastReady) {
                    lastReady = s.value
                    seedFromPayload(s.value)
                }
            }
        }
    }

    private var seeded = false

    private fun seedFromPayload(payload: DetailPayload) {
        val initial = payload.episodes
        val cur = _episodeList.value
        val keepLoaded = seeded && initial.isNotEmpty() && cur.episodes.size > initial.size
        if (!keepLoaded) {
            episodeGeneration++
            loadMoreJob?.cancel()
            mergeJob?.cancel()
        }
        seeded = true
        val latestNow =
            initial.mapNotNull { it.index?.toIntOrNull() }.maxOrNull() ?: initial.size
        applyExtraMetadata(payload)
        if (keepLoaded) {
            val freshIds = initial.mapNotNull { it.id }.toHashSet()
            val merged = initial + cur.episodes.filter { it.id == null || it.id !in freshIds }
            _episodeList.update { it.copy(episodes = merged, latestNow = latestNow) }
            payload.movie?.let { loadCharacters(it) }
            return
        }
        val cached =
            Api.cachedOldestEpisodes(animeId)?.takeIf {
                !it.hasMore || latestNow == 0 || it.latest == latestNow
            }
        _episodeList.value =
            EpisodeListUi(
                episodes = initial,
                nextPage = 1,
                hasMore = initial.size >= MIN_FULL_PAGE,
                oldestEps = cached?.episodes.orEmpty(),
                oldestNextPage = cached?.nextPage ?: -1,
                oldestHasMore = cached?.hasMore ?: true,
                latestNow = latestNow,
            )
        payload.movie?.let { loadCharacters(it) }
    }

    fun loadMoreEpisodes() {
        val s = _episodeList.value
        if (s.loadingMore || !s.hasMore) return
        loadMoreJob?.cancel()
        loadMoreJob =
            viewModelScope.launch {
                _episodeList.update { it.copy(loadingMore = true) }
                try {
                    val page = s.nextPage
                    val more = Api.episodes(animeId, page = page)
                    _episodeList.update { cur ->
                        if (more.isEmpty()) {
                            cur.copy(hasMore = false, loadingMore = false)
                        } else {
                            val seen = cur.episodes.mapNotNull { it.id }.toHashSet()
                            val fresh = more.filter { it.id != null && it.id !in seen }
                            if (fresh.isEmpty()) {
                                cur.copy(hasMore = false, loadingMore = false)
                            } else {
                                cur.copy(
                                    episodes = cur.episodes + fresh,
                                    nextPage = page + 1,
                                    hasMore = more.size >= MIN_FULL_PAGE,
                                    loadingMore = false,
                                )
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    _episodeList.update { it.copy(loadingMore = false) }
                }
            }
    }

    suspend fun loadMoreOldest(): Boolean {
        val s = _episodeList.value
        if (s.oldestLoading || !s.oldestHasMore) return true
        val gen = episodeGeneration
        _episodeList.update { it.copy(oldestLoading = true) }
        return try {
            val page = if (s.oldestNextPage >= 0) s.oldestNextPage else Api.lastEpisodePage(animeId)
            val batch =
                Api
                    .episodesPage(animeId, page)
                    .sortedBy { it.index?.toDoubleOrNull() ?: Double.MAX_VALUE }
            if (gen != episodeGeneration) return true
            val next =
                _episodeList.updateAndGet { cur ->
                    val seen = cur.oldestEps.mapNotNull { it.id }.toHashSet()
                    val fresh = batch.filter { it.id == null || it.id !in seen }
                    val merged = cur.oldestEps + fresh
                    val hasMore = !(page <= 0 || (fresh.isEmpty() && merged.isNotEmpty()))
                    cur.copy(
                        oldestEps = merged,
                        oldestNextPage = page - 1,
                        oldestHasMore = hasMore,
                        oldestLoading = false,
                    )
                }
            Api.cacheOldestEpisodes(
                animeId,
                Api.OldestEpisodes(next.oldestEps, next.oldestNextPage, next.oldestHasMore, next.latestNow),
            )
            true
        } catch (e: CancellationException) {
            if (gen == episodeGeneration) _episodeList.update { it.copy(oldestLoading = false) }
            throw e
        } catch (_: Exception) {
            if (gen == episodeGeneration) _episodeList.update { it.copy(oldestLoading = false) }
            false
        }
    }

    fun mergeNewerIntoOldest(initialEpisodes: List<Episode>) {
        val s = _episodeList.value
        if (s.oldestHasMore || s.oldestEps.isEmpty()) return
        mergeJob?.cancel()
        mergeJob =
            viewModelScope.launch {
                try {
                    val seen = s.oldestEps.mapNotNull { it.id }.toHashSet()
                    val added = mutableListOf<Episode>()
                    var page = 0
                    while (page < 8) {
                        val batch =
                            if (page == 0) {
                                runSuspendCatching { Api.episodes(animeId, page = 0, force = true) }
                                    .getOrNull()
                                    .orEmpty()
                                    .ifEmpty { initialEpisodes }
                            } else {
                                Api.episodes(animeId, page = page)
                            }
                        if (batch.isEmpty()) break
                        val fresh = batch.filter { it.id != null && it.id !in seen }
                        added += fresh
                        seen += fresh.mapNotNull { it.id }
                        if (fresh.size < batch.size) break
                        page++
                    }
                    if (added.isNotEmpty()) {
                        val next =
                            _episodeList.updateAndGet { cur ->
                                val merged =
                                    cur.oldestEps +
                                        added.sortedBy { it.index?.toDoubleOrNull() ?: Double.MAX_VALUE }
                                cur.copy(oldestEps = merged)
                            }
                        val latest = next.oldestEps.mapNotNull { it.index?.toIntOrNull() }.maxOrNull() ?: 0
                        Api.cacheOldestEpisodes(
                            animeId,
                            Api.OldestEpisodes(
                                next.oldestEps,
                                next.oldestNextPage,
                                false,
                                maxOf(latest, next.latestNow),
                            ),
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            }
    }

    private fun applyExtraMetadata(payload: DetailPayload) {
        val targetId = payload.movie?.id ?: animeId
        if (payload.aniZipResolved && targetId == animeId) {
            aniZipJob?.cancel()
            aniZipLoadedId = targetId
            _aniZip.value = payload.aniZip
            aniZipJob =
                viewModelScope.launch {
                    try {
                        AniZip.refresh(targetId, false)?.let { refreshed ->
                            val malId = Mal.malIdFor(targetId) ?: MalIdLookup.find(targetId)
                            val tenraiEps = malId?.let { TenraiApi.episodes(it).episodes }.orEmpty()
                            _aniZip.value = refreshed.mergeWithTenrai(tenraiEps)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                    }
                }
        } else {
            loadAniZip(targetId)
        }
        if (payload.episodeFlagsResolved && targetId == animeId) {
            episodeFlagsJob?.cancel()
            flagsLoadedId = targetId
            _episodeFlags.value = payload.episodeFlags
        } else {
            loadEpisodeFlags(targetId)
        }
    }

    fun loadAniZip(
        movieId: String?,
        force: Boolean = false,
    ) {
        if (movieId.isNullOrBlank()) {
            aniZipJob?.cancel()
            aniZipLoadedId = null
            _aniZip.value = null
            return
        }
        if (!force && aniZipLoadedId == movieId) return
        aniZipLoadedId = movieId
        aniZipJob?.cancel()
        aniZipJob =
            viewModelScope.launch {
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
                _aniZip.value = loadedZip.mergeWithTenrai(tenraiEps)
                try {
                    AniZip.refresh(movieId, force)?.let { refreshed ->
                        _aniZip.value = refreshed.mergeWithTenrai(tenraiEps)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            }
    }

    fun loadEpisodeFlags(
        movieId: String?,
        force: Boolean = false,
    ) {
        if (movieId.isNullOrBlank()) {
            episodeFlagsJob?.cancel()
            flagsLoadedId = null
            _episodeFlags.value = TenraiEpisodeFlags()
            return
        }
        if (!force && flagsLoadedId == movieId) return
        flagsLoadedId = movieId
        episodeFlagsJob?.cancel()
        episodeFlagsJob =
            viewModelScope.launch {
                val flags =
                    try {
                        val malId = Mal.malIdFor(movieId) ?: MalIdLookup.find(movieId)
                        if (malId != null) TenraiApi.episodeFlags(malId) else TenraiEpisodeFlags()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        TenraiEpisodeFlags()
                    }
                _episodeFlags.value = flags
            }
    }

    fun loadCharacters(movie: Movie) {
        charactersJob?.cancel()
        charactersJob =
            viewModelScope.launch {
                _side.update { it.copy(charactersLoading = true) }
                val list =
                    try {
                        CharacterRepo.load(movie)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        emptyList()
                    }
                _side.update { it.copy(characters = list, charactersLoading = false) }
            }
    }

    fun refreshAll() {
        _animeinFavOverride.value = null
        refresh()
        val movieId = (state.value as? UiState.Ready)?.value?.movie?.id ?: animeId
        loadTrailers(movieId, force = true)
        loadAniZip(movieId, force = true)
        loadEpisodeFlags(movieId, force = true)
    }

    fun loadTrailers(
        movieId: String?,
        force: Boolean = false,
    ) {
        if (movieId.isNullOrBlank()) {
            _side.update { it.copy(trailers = emptyList(), trailersLoading = false) }
            return
        }
        trailersJob?.cancel()
        trailersJob =
            viewModelScope.launch {
                _side.update { it.copy(trailers = emptyList(), trailersLoading = true) }
                val list =
                    try {
                        Api.trailers(movieId, force)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        emptyList()
                    }
                _side.update { it.copy(trailers = list, trailersLoading = false) }
            }
    }

    fun appendEpisodeIfMissing(ep: Episode) {
        val eid = ep.id ?: return
        _episodeList.update { cur ->
            if (cur.episodes.any { it.id == eid }) {
                cur
            } else {
                cur.copy(episodes = cur.episodes + ep)
            }
        }
    }

    companion object {
        private const val MIN_FULL_PAGE = 20
        private const val EXTRA_SYNC_TIMEOUT_MS = 1_500L

        private fun buildPayload(
            full: Api.DetailResult,
            episodes: List<Episode>,
            aniZip: AniZipInfo? = null,
            aniZipResolved: Boolean = false,
            episodeFlags: TenraiEpisodeFlags = TenraiEpisodeFlags(),
            episodeFlagsResolved: Boolean = false,
        ): DetailPayload {
            val apiEpisode = full.episode
            val fallbackFirst =
                if (apiEpisode == null) {
                    episodes
                        .minByOrNull { it.index?.toDoubleOrNull() ?: Double.MAX_VALUE }
                        ?.takeIf { (it.index?.toDoubleOrNull() ?: Double.MAX_VALUE) <= 1.0 }
                } else {
                    null
                }
            return DetailPayload(
                movie = full.movie,
                episodes = episodes,
                seasons = full.seasons,
                firstEpisode = apiEpisode ?: fallbackFirst,
                isFav = full.isFav,
                aniZip = aniZip,
                aniZipResolved = aniZipResolved,
                episodeFlags = episodeFlags,
                episodeFlagsResolved = episodeFlagsResolved,
            )
        }

        fun factory(animeId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    DetailViewModel(animeId)
                }
            }
    }
}
