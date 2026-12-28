package com.uwu.animex.ui.viewmodel

import android.content.Context
import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.cache.JsonDiskCache
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.anilist.AniList
import com.uwu.animex.data.api.AniZip
import com.uwu.animex.data.api.AniZipInfo
import com.uwu.animex.data.api.AnimeCharacter
import com.uwu.animex.data.api.AnimeThemeEntry
import com.uwu.animex.data.api.AnimeThemesApi
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.api.CharacterRepo
import com.uwu.animex.data.api.MalIdLookup
import com.uwu.animex.data.api.TenraiApi
import com.uwu.animex.data.api.TenraiEpisodeFlags
import com.uwu.animex.data.api.TmdbLogoApi
import com.uwu.animex.data.api.mergeWithTenrai
import com.uwu.animex.data.local.ArtworkOverrides
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.model.Episode
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.model.Trailer
import com.uwu.animex.data.tracker.SyncSource
import com.uwu.animex.data.tracker.SyncSourcePref
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.sync.anilist.AniListApi
import com.uwu.animex.sync.mal.MALApi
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
import kotlin.math.roundToInt

@Keep
data class TrackerTag(
    val name: String,
    val rank: Int,
    val description: String? = null,
    val category: String? = null,
    val isSpoiler: Boolean = false,
)

@Keep
data class TrackerStaff(
    val name: String,
    val role: String,
    val imageUrl: String? = null,
)

@Keep
data class TrackerLink(
    val site: String,
    val url: String,
    val type: String? = null,
    val language: String? = null,
)

@Keep
data class TrackerAiring(
    val episode: Int,
    val airingAt: Long,
)

@Keep
data class TrackerRanking(
    val rank: Int,
    val type: String,
    val context: String,
    val year: Int? = null,
    val season: String? = null,
    val allTime: Boolean = false,
)

@Keep
data class TrackerRelation(
    val id: Int,
    val title: String,
    val relationType: String,
    val format: String? = null,
    val status: String? = null,
    val episodes: Int? = null,
    val coverUrl: String? = null,
    val siteUrl: String? = null,
)

@Keep
data class TrackerRecommendation(
    val id: Int,
    val title: String,
    val format: String? = null,
    val score: Int? = null,
    val rating: Int = 0,
    val coverUrl: String? = null,
    val siteUrl: String? = null,
)

@Keep
data class TrackerScoreBucket(
    val score: Int,
    val amount: Int,
)

@Keep
data class TrackerStatusBucket(
    val status: String,
    val amount: Int,
)

@Keep
data class TrackerStreamingEpisode(
    val title: String,
    val url: String,
    val site: String? = null,
    val thumbnail: String? = null,
)

@Keep
data class AnimeScoreInfo(
    val malId: Int? = null,
    val malScore: Double? = null,
    val malRank: Int? = null,
    val malPopularity: Int? = null,
    val malMembers: Int? = null,
    val malScoringUsers: Int? = null,
    val malSource: String? = null,
    val malRating: String? = null,
    val malNsfw: String? = null,
    val malBackground: String? = null,
    val malRelations: List<TrackerRelation> = emptyList(),
    val malRecommendations: List<TrackerRecommendation> = emptyList(),
    val malStatusDistribution: List<TrackerStatusBucket> = emptyList(),
    val malLoaded: Boolean = false,
    val aniListId: Int? = null,
    val aniListSiteUrl: String? = null,
    val aniListCountry: String? = null,
    val aniListHashtag: String? = null,
    val aniListIsAdult: Boolean = false,
    val aniListIsLicensed: Boolean? = null,
    val aniListScore: Int? = null,
    val aniListMeanScore: Int? = null,
    val aniListRank: Int? = null,
    val aniListPopularityRank: Int? = null,
    val aniListMembers: Int? = null,
    val aniListFavourites: Int? = null,
    val aniListTrending: Int? = null,
    val aniListSource: String? = null,
    val aniListProducers: List<String> = emptyList(),
    val nextAiring: TrackerAiring? = null,
    val rankings: List<TrackerRanking> = emptyList(),
    val tags: List<TrackerTag> = emptyList(),
    val staff: List<TrackerStaff> = emptyList(),
    val relations: List<TrackerRelation> = emptyList(),
    val recommendations: List<TrackerRecommendation> = emptyList(),
    val scoreDistribution: List<TrackerScoreBucket> = emptyList(),
    val statusDistribution: List<TrackerStatusBucket> = emptyList(),
    val externalLinks: List<TrackerLink> = emptyList(),
    val streamingEpisodes: List<TrackerStreamingEpisode> = emptyList(),
    val aniListLoaded: Boolean = false,
)

object AnimeScoreCache {
    private val ram =
        TtlCache<String, AnimeScoreInfo>(maxEntries = 256, ttlMs = { CachePolicy.ttlMs(CacheKind.DETAIL) })
    private val disk = JsonDiskCache(dirName = "tracker_info_cache_v4", maxFiles = 1024)

    private fun freshTtlMs(): Long = CachePolicy.ttlMs(CacheKind.DETAIL)

    private fun maxAgeMs(): Long =
        CachePolicy.ttlMs(CacheKind.DETAIL) + CachePolicy.staleWhileRevalidateMs(CacheKind.DETAIL)

    fun init(context: Context) {
        disk.init(context)
    }

    fun trim() {
        disk.trim(maxAgeMs())
    }

    fun clearCache() {
        ram.clear()
        disk.clear()
    }

    fun isFresh(vararg keys: String?): Boolean {
        val valid = keys.filterNotNull().filter { it.isNotBlank() }.distinct()
        val ttl = freshTtlMs()
        return valid.any { k -> ram.get(k) != null || disk.isFresh(k, ttl) }
    }

    fun peek(vararg keys: String?): AnimeScoreInfo? {
        val valid = keys.filterNotNull().filter { it.isNotBlank() }.distinct()
        if (valid.isEmpty()) return null
        var cached: AnimeScoreInfo? = null
        val freshTtl = freshTtlMs()
        val maxAge = maxAgeMs()
        for (k in valid) {
            cached = ram.get(k)
            if (cached != null) break
            val fromDisk = disk.peek<AnimeScoreInfo>(k, AnimeScoreInfo::class.java, maxAge)
            if (fromDisk != null) {
                if (disk.isFresh(k, freshTtl)) {
                    valid.forEach { ram.put(it, fromDisk) }
                }
                cached = fromDisk
                break
            }
        }
        val preloadedMal = valid.firstNotNullOfOrNull { Mal.preloaded(it)?.publicScore?.takeIf { s -> s > 0.0 } }
        val preloadedAni = valid.firstNotNullOfOrNull {
            AniList.preloaded(it)?.publicScore?.roundToInt()?.takeIf { s ->
                s >
                    0
            }
        }
        if (cached == null && preloadedMal == null && preloadedAni == null) return null
        val base = cached ?: AnimeScoreInfo()
        return base.copy(
            malScore = base.malScore ?: preloadedMal,
            aniListScore = base.aniListScore ?: preloadedAni,
            malRelations = base.malRelations.orEmpty(),
            malRecommendations = base.malRecommendations.orEmpty(),
            malStatusDistribution = base.malStatusDistribution.orEmpty(),
            aniListProducers = base.aniListProducers.orEmpty(),
            rankings = base.rankings.orEmpty(),
            tags = base.tags.orEmpty(),
            staff = base.staff.orEmpty(),
            relations = base.relations.orEmpty(),
            recommendations = base.recommendations.orEmpty(),
            scoreDistribution = base.scoreDistribution.orEmpty(),
            statusDistribution = base.statusDistribution.orEmpty(),
            externalLinks = base.externalLinks.orEmpty(),
            streamingEpisodes = base.streamingEpisodes.orEmpty(),
        )
    }

    suspend fun put(
        info: AnimeScoreInfo,
        vararg keys: String?,
    ) {
        val valid = keys.filterNotNull().filter { it.isNotBlank() }.distinct()
        for (k in valid) {
            ram.put(k, info)
            disk.write(k, info)
        }
    }
}

data class DetailPayload(
    val movie: Movie?,
    val episodes: List<Episode>,
    val seasons: List<Movie> = emptyList(),
    val firstEpisode: Episode? = null,
    val isFav: Boolean = false,
    val scores: AnimeScoreInfo = AnimeScoreInfo(),
    val trailers: List<Trailer> = emptyList(),
    val aniZip: AniZipInfo? = null,
    val aniZipResolved: Boolean = false,
    val clearLogoUrl: String? = null,
    val episodeFlags: TenraiEpisodeFlags = TenraiEpisodeFlags(),
    val episodeFlagsResolved: Boolean = false,
)

@Immutable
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

@Immutable
data class SideContentUi(
    val characters: List<AnimeCharacter> = emptyList(),
    val charactersLoading: Boolean = false,
    val trailers: List<Trailer> = emptyList(),
    val trailersLoading: Boolean = false,
    val themes: List<AnimeThemeEntry> = emptyList(),
    val themesLoading: Boolean = false,
)

class DetailViewModel(
    private val animeId: String,
) : LoadViewModel<DetailPayload>(
        loader = { force ->
            coroutineScope {
                val syncSource =
                    SyncSourcePref.effective(
                        SyncSourcePref.source.value,
                        Mal.loggedIn.value,
                        AniList.loggedIn.value,
                    )
                val cachedInitialScores = AnimeScoreCache.peek(animeId) ?: AnimeScoreInfo()
                val m = async { Api.detailFull(animeId, force) }
                val e = async { Api.episodes(animeId, force = force) }
                val az =
                    async {
                        withTimeoutOrNull(INFO_EXTRA_TIMEOUT_MS) {
                            runCatching { AniZip.load(animeId) }.getOrNull()
                        } ?: AniZip.peek(animeId)
                    }
                val t =
                    async {
                        withTimeoutOrNull(INFO_EXTRA_TIMEOUT_MS) {
                            runCatching { Api.trailers(animeId, force) }.getOrDefault(emptyList())
                        } ?: Api.peekTrailers(animeId).orEmpty()
                    }
                val s =
                    async {
                        withTimeoutOrNull(INFO_EXTRA_TIMEOUT_MS) {
                            fetchTrackerInfo(
                                animeId = animeId,
                                target = animeId,
                                source = syncSource,
                                aniZip = null,
                                force = force,
                                fallback = cachedInitialScores,
                            )
                        } ?: cachedInitialScores
                    }
                val detail = m.await()
                UserApi.rememberFavorite(animeId, detail.isFav)
                val episodes = e.await()
                val movieId = detail.movie?.id?.takeIf { it.isNotBlank() } ?: animeId
                val trailers =
                    if (movieId == animeId) {
                        t.await()
                    } else {
                        t.cancel()
                        withTimeoutOrNull(INFO_EXTRA_TIMEOUT_MS) {
                            runCatching { Api.trailers(movieId, force) }.getOrDefault(emptyList())
                        } ?: Api.peekTrailers(movieId).orEmpty()
                    }
                val scores =
                    if (movieId == animeId) {
                        s.await()
                    } else {
                        s.cancel()
                        val fb = AnimeScoreCache.peek(movieId, animeId) ?: cachedInitialScores
                        withTimeoutOrNull(INFO_EXTRA_TIMEOUT_MS) {
                            fetchTrackerInfo(
                                animeId = animeId,
                                target = movieId,
                                source = syncSource,
                                aniZip = null,
                                force = force,
                                fallback = fb,
                            )
                        } ?: fb
                    }
                val aniZipInfo =
                    if (movieId == animeId) {
                        az.await()
                    } else {
                        az.cancel()
                        withTimeoutOrNull(INFO_EXTRA_TIMEOUT_MS) {
                            runCatching { AniZip.load(movieId) }.getOrNull()
                        } ?: AniZip.peek(movieId)
                    }
                val isMovieType = detail.movie?.type.equals("Movie", ignoreCase = true)
                val tmdbId = aniZipInfo?.mappings?.tmdbId
                val logoMode = ArtworkOverrides.logoModeFor(movieId)
                val clearLogo =
                    if (logoMode.isEnabled && !tmdbId.isNullOrBlank()) {
                        TmdbLogoApi.peek(tmdbId, isMovieType, logoMode.code)
                            ?: withTimeoutOrNull(INFO_EXTRA_TIMEOUT_MS) {
                                runCatching { TmdbLogoApi.load(tmdbId, isMovieType, logoMode.code) }.getOrNull()
                            }
                    } else {
                        null
                    }
                buildPayload(
                    full = detail,
                    episodes = episodes,
                    scores = scores,
                    trailers = trailers,
                    aniZip = aniZipInfo,
                    aniZipResolved = aniZipInfo != null,
                    clearLogoUrl = clearLogo,
                )
            }
        },
        initial = {
            val full = Api.peekDetail(animeId)
            val episodes = Api.peekEpisodes(animeId)
            if (full != null && episodes != null) {
                val movieId = full.movie?.id?.takeIf { it.isNotBlank() } ?: animeId
                val cachedAniZip = AniZip.peek(movieId) ?: AniZip.peek(animeId)
                val isMovieType = full.movie?.type.equals("Movie", ignoreCase = true)
                val logoMode = ArtworkOverrides.logoModeFor(movieId)
                val cachedLogo =
                    if (logoMode.isEnabled) {
                        TmdbLogoApi.peek(
                            cachedAniZip?.mappings?.tmdbId,
                            isMovieType,
                            logoMode.code,
                        )
                    } else {
                        null
                    }
                buildPayload(
                    full = full,
                    episodes = episodes,
                    scores = AnimeScoreCache.peek(movieId, animeId) ?: AnimeScoreInfo(),
                    trailers = Api.peekTrailers(movieId) ?: Api.peekTrailers(animeId).orEmpty(),
                    aniZip = cachedAniZip,
                    aniZipResolved = cachedAniZip != null,
                    clearLogoUrl = cachedLogo,
                )
            } else {
                null
            }
        },
    ) {
    val id: String get() = animeId

    private val _episodeList = MutableStateFlow(EpisodeListUi())
    val episodeList: StateFlow<EpisodeListUi> = _episodeList.asStateFlow()

    private val _side =
        MutableStateFlow(
            SideContentUi(
                trailers = Api.peekTrailers(animeId).orEmpty(),
                themes = AnimeThemesApi.peek(animeId).orEmpty(),
            ),
        )
    val side: StateFlow<SideContentUi> = _side.asStateFlow()

    private val _aniZip = MutableStateFlow(AniZip.peek(animeId))
    val aniZip: StateFlow<AniZipInfo?> = _aniZip.asStateFlow()

    private val _clearLogoUrl =
        MutableStateFlow(
            ArtworkOverrides.logoModeFor(animeId).takeIf { it.isEnabled }?.let { mode ->
                TmdbLogoApi.peek(
                    AniZip.peek(animeId)?.mappings?.tmdbId,
                    Api
                        .peekDetail(animeId)
                        ?.movie
                        ?.type
                        .equals("Movie", ignoreCase = true),
                    mode.code,
                )
            },
        )
    val clearLogoUrl: StateFlow<String?> = _clearLogoUrl.asStateFlow()

    private val _episodeFlags = MutableStateFlow(TenraiEpisodeFlags())
    val episodeFlags: StateFlow<TenraiEpisodeFlags> = _episodeFlags.asStateFlow()

    private val _scores = MutableStateFlow(AnimeScoreCache.peek(animeId) ?: AnimeScoreInfo())
    val scores: StateFlow<AnimeScoreInfo> = _scores.asStateFlow()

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
    private var clearLogoJob: Job? = null
    private var clearLogoLoadedLang: String? =
        if (_clearLogoUrl.value != null) ArtworkOverrides.logoModeFor(animeId).code else null
    private var episodeFlagsJob: Job? = null
    private var aniZipLoadedId: String? = null
    private var flagsLoadedId: String? = null
    private var episodeGeneration = 0
    private var loadMoreJob: Job? = null
    private var mergeJob: Job? = null
    private var charactersJob: Job? = null
    private var trailersJob: Job? = null
    private var themesJob: Job? = null
    private var themesLoadedId: String? = null
    private var scoresJob: Job? = null
    private var scoresLoadedKey: String? = null
    private var lastScoresSource: SyncSource? = null

    init {
        loadAniZip(animeId)
        loadEpisodeFlags(animeId)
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
        if (!payload.clearLogoUrl.isNullOrBlank()) {
            val modeId = payload.movie?.id?.takeIf { it.isNotBlank() } ?: animeId
            clearLogoLoadedLang = ArtworkOverrides.logoModeFor(modeId).code
            _clearLogoUrl.value = payload.clearLogoUrl
        }
        applyExtraMetadata(payload)
        resolveClearLogo(payload.aniZip ?: _aniZip.value, payload.movie?.type)
        if (payload.scores.malLoaded || payload.scores.aniListLoaded) {
            _scores.value = payload.scores
        }
        _side.update { it.copy(trailers = payload.trailers, trailersLoading = false) }
        if (keepLoaded) {
            val freshIds = initial.mapNotNull { it.id }.toHashSet()
            val merged = initial + cur.episodes.filter { it.id == null || it.id !in freshIds }
            _episodeList.update { it.copy(episodes = merged, latestNow = latestNow) }
            payload.movie?.let {
                loadCharacters(it)
                loadThemes(it)
            }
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
        payload.movie?.let {
            loadCharacters(it)
            loadThemes(it)
        }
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
                loadAniZipWithTenrai(movieId, force = force) { info ->
                    if (info != null || _aniZip.value == null) {
                        _aniZip.value = info
                    }
                    val movieType = (state.value as? UiState.Ready)?.value?.movie?.type
                    resolveClearLogo(info, movieType)
                }
            }
    }

    fun ensureClearLogo() {
        val movieType = (state.value as? UiState.Ready)?.value?.movie?.type
        resolveClearLogo(_aniZip.value, movieType)
    }

    private fun resolveClearLogo(
        info: AniZipInfo?,
        movieType: String?,
    ) {
        val targetId = (state.value as? UiState.Ready)
            ?.value
            ?.movie
            ?.id
            ?.takeIf { it.isNotBlank() } ?: animeId
        val logoMode = ArtworkOverrides.logoModeFor(targetId)
        if (!logoMode.isEnabled) {
            clearLogoJob?.cancel()
            clearLogoLoadedLang = null
            _clearLogoUrl.value = null
            return
        }
        val tmdbId = info?.mappings?.tmdbId?.takeIf { it.isNotBlank() } ?: return
        val isMovie = movieType.equals("Movie", ignoreCase = true)
        val lang = logoMode.code
        TmdbLogoApi.peek(tmdbId, isMovie, lang)?.let {
            clearLogoLoadedLang = lang
            _clearLogoUrl.value = it
            return
        }
        if (clearLogoLoadedLang == lang && !_clearLogoUrl.value.isNullOrBlank()) return
        clearLogoJob?.cancel()
        clearLogoJob =
            viewModelScope.launch {
                val url = runCatching { TmdbLogoApi.load(tmdbId, isMovie, lang) }.getOrNull()
                clearLogoLoadedLang = lang
                if (!url.isNullOrBlank()) {
                    _clearLogoUrl.value = url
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
                _episodeFlags.value = fetchTenraiEpisodeFlags(movieId)
            }
    }

    fun loadThemes(
        movie: Movie,
        force: Boolean = false,
    ) {
        val targetId = movie.id?.trim()?.takeIf { it.isNotEmpty() } ?: movie.title?.trim().orEmpty()
        if (targetId.isEmpty()) return
        if (!force && themesLoadedId == targetId) return
        themesLoadedId = targetId
        themesJob?.cancel()
        val cached = if (force) null else AnimeThemesApi.peek(movie.id)
        if (cached != null) {
            _side.update { it.copy(themes = cached, themesLoading = false) }
            return
        }
        themesJob =
            viewModelScope.launch {
                _side.update { it.copy(themesLoading = true) }
                val list =
                    try {
                        AnimeThemesApi.load(movie, force = force)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        emptyList()
                    }
                _side.update { it.copy(themes = list, themesLoading = false) }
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

    fun loadScores(
        movieId: String?,
        source: SyncSource,
        force: Boolean = false,
    ) {
        val target = movieId?.takeIf { it.isNotBlank() } ?: animeId
        lastScoresSource = source
        val aniZipInfo = _aniZip.value
        val mappings = aniZipInfo?.mappings
        val key = "$target:${source.name}:${mappings?.malId ?: 0}:${mappings?.aniListId ?: 0}"
        if (!force && scoresLoadedKey == key) return
        scoresLoadedKey = key

        val needMal = source == SyncSource.MAL
        val needAni = source == SyncSource.ANILIST
        if (!needMal && !needAni) {
            scoresJob?.cancel()
            _scores.value = AnimeScoreInfo()
            return
        }
        val syncCached = if (force) null else AnimeScoreCache.peek(target, animeId)
        val fresh = !force && AnimeScoreCache.isFresh(target, animeId)
        if (syncCached != null) {
            _scores.value = syncCached
        }
        val fetchMal = needMal && (!fresh || syncCached?.malLoaded != true)
        val fetchAni = needAni && (!fresh || syncCached?.aniListLoaded != true)
        if (!fetchMal && !fetchAni && syncCached != null) {
            scoresJob?.cancel()
            return
        }

        scoresJob?.cancel()
        scoresJob =
            viewModelScope.launch {
                val info =
                    try {
                        fetchTrackerInfo(
                            animeId = animeId,
                            target = target,
                            source = source,
                            aniZip = aniZipInfo,
                            force = force,
                            fallback = syncCached ?: _scores.value,
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        _scores.value
                    }
                _scores.value = info
            }
    }

    fun refreshAll() {
        _animeinFavOverride.value = null
        scoresLoadedKey = null
        refresh()
        val movieId = (state.value as? UiState.Ready)?.value?.movie?.id ?: animeId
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
        private const val INFO_EXTRA_TIMEOUT_MS = 2_500L

        private suspend fun fetchTrackerInfo(
            animeId: String,
            target: String,
            source: SyncSource,
            aniZip: AniZipInfo?,
            force: Boolean,
            fallback: AnimeScoreInfo,
        ): AnimeScoreInfo {
            val needMal = source == SyncSource.MAL
            val needAni = source == SyncSource.ANILIST
            if (!needMal && !needAni) return AnimeScoreInfo()
            val cached = if (force) null else AnimeScoreCache.peek(target, animeId)
            val fresh = !force && AnimeScoreCache.isFresh(target, animeId)
            val base = cached ?: fallback
            val fetchMal = needMal && (!fresh || !base.malLoaded)
            val fetchAni = needAni && (!fresh || !base.aniListLoaded)
            if (!fetchMal && !fetchAni) return base

            val preloadedMal = if (force) null else Mal.preloaded(target)?.publicScore?.takeIf { it > 0.0 }
            val preloadedAni = if (force) {
                null
            } else {
                AniList.preloaded(target)?.publicScore?.roundToInt()?.takeIf {
                    it >
                        0
                }
            }
            val mappings = aniZip?.mappings
            val cachedIds = MalIdLookup.cachedIds(target)
            val initialAniId =
                mappings?.aniListId?.takeIf { it > 0 }
                    ?: AniList.aniListIdFor(target)
                    ?: cachedIds?.aniId
            val initialMalId =
                mappings?.malId?.takeIf { it > 0 }
                    ?: Mal.malIdFor(target)
                    ?: cachedIds?.malId
                    ?: if (fetchMal || (fetchAni && initialAniId == null)) {
                        MalIdLookup.find(target)
                    } else {
                        null
                    }
            var resolvedMalId = initialMalId
            var malInfo: MALApi.Companion.PublicAnimeInfo? = null
            var aniInfo: AniListApi.Companion.PublicAnimeInfo? = null
            coroutineScope {
                val malDeferred =
                    if (fetchMal && initialMalId != null) {
                        async { MALApi.fetchPublicInfo(initialMalId) }
                    } else {
                        null
                    }
                val aniDeferred =
                    if (fetchAni && (initialAniId != null || initialMalId != null)) {
                        async { AniListApi.fetchPublicInfo(aniId = initialAniId, malId = initialMalId) }
                    } else {
                        null
                    }
                aniInfo = aniDeferred?.await()
                val ani = aniInfo
                if (ani != null) {
                    if (ani.aniId != null || ani.malId != null) {
                        MalIdLookup.rememberIds(target, malId = ani.malId, aniId = ani.aniId)
                    }
                    if (resolvedMalId == null && ani.malId != null) {
                        resolvedMalId = ani.malId
                    }
                }
                malInfo = malDeferred?.await()
                val fallbackMalId = resolvedMalId
                if (fetchMal && malInfo == null && fallbackMalId != null && malDeferred == null) {
                    malInfo = MALApi.fetchPublicInfo(fallbackMalId)
                }
            }
            val m = malInfo
            val a = aniInfo
            val merged =
                AnimeScoreInfo(
                    malId = m?.malId ?: resolvedMalId ?: a?.malId ?: base.malId,
                    malScore = m?.score ?: base.malScore ?: preloadedMal,
                    malRank = m?.rank ?: base.malRank,
                    malPopularity = m?.popularity ?: base.malPopularity,
                    malMembers = m?.members ?: base.malMembers,
                    malScoringUsers = m?.scoringUsers ?: base.malScoringUsers,
                    malSource = m?.source ?: base.malSource,
                    malRating = m?.rating ?: base.malRating,
                    malNsfw = m?.nsfw ?: base.malNsfw,
                    malBackground = m?.background ?: base.malBackground,
                    malRelations =
                        m
                            ?.relations
                            ?.map {
                                TrackerRelation(
                                    id = it.id,
                                    title = it.title,
                                    relationType = it.relationType,
                                    format = if (it.isManga) "MANGA" else "ANIME",
                                    coverUrl = it.coverUrl,
                                    siteUrl = it.siteUrl,
                                )
                            }?.takeIf { it.isNotEmpty() } ?: base.malRelations,
                    malRecommendations =
                        m
                            ?.recommendations
                            ?.map {
                                TrackerRecommendation(
                                    id = it.id,
                                    title = it.title,
                                    rating = it.numRecommendations,
                                    coverUrl = it.coverUrl,
                                    siteUrl = it.siteUrl,
                                )
                            }?.takeIf { it.isNotEmpty() } ?: base.malRecommendations,
                    malStatusDistribution =
                        m
                            ?.statusDistribution
                            ?.map { TrackerStatusBucket(it.status, it.amount) }
                            ?.takeIf { it.isNotEmpty() } ?: base.malStatusDistribution,
                    malLoaded = (m != null) || base.malLoaded,
                    aniListId = a?.aniId ?: initialAniId ?: base.aniListId,
                    aniListSiteUrl = a?.siteUrl ?: base.aniListSiteUrl,
                    aniListCountry = a?.countryOfOrigin ?: base.aniListCountry,
                    aniListHashtag = a?.hashtag ?: base.aniListHashtag,
                    aniListIsAdult = a?.isAdult ?: base.aniListIsAdult,
                    aniListIsLicensed = a?.isLicensed ?: base.aniListIsLicensed,
                    aniListScore = a?.score ?: base.aniListScore ?: preloadedAni,
                    aniListMeanScore = a?.meanScore ?: base.aniListMeanScore,
                    aniListRank = a?.rank ?: base.aniListRank,
                    aniListPopularityRank = a?.popularityRank ?: base.aniListPopularityRank,
                    aniListMembers = a?.members ?: base.aniListMembers,
                    aniListFavourites = a?.favourites ?: base.aniListFavourites,
                    aniListTrending = a?.trending ?: base.aniListTrending,
                    aniListSource = a?.source ?: base.aniListSource,
                    aniListProducers = a?.producers?.takeIf { it.isNotEmpty() } ?: base.aniListProducers,
                    nextAiring =
                        a?.nextAiring?.let { TrackerAiring(it.episode, it.airingAt) }
                            ?: base.nextAiring,
                    rankings =
                        a
                            ?.rankings
                            ?.map {
                                TrackerRanking(it.rank, it.type, it.context, it.year, it.season, it.allTime)
                            }?.takeIf { it.isNotEmpty() } ?: base.rankings,
                    tags =
                        a
                            ?.tags
                            ?.map {
                                TrackerTag(it.name, it.rank, it.description, it.category, it.isSpoiler)
                            }?.takeIf { it.isNotEmpty() } ?: base.tags,
                    staff =
                        a?.staff?.map { TrackerStaff(it.name, it.role, it.imageUrl) }?.takeIf { it.isNotEmpty() }
                            ?: base.staff,
                    relations =
                        a
                            ?.relations
                            ?.map {
                                TrackerRelation(
                                    id = it.id,
                                    title = it.title,
                                    relationType = it.relationType,
                                    format = it.format,
                                    status = it.status,
                                    episodes = it.episodes,
                                    coverUrl = it.coverUrl,
                                    siteUrl = it.siteUrl,
                                )
                            }?.takeIf { it.isNotEmpty() } ?: base.relations,
                    recommendations =
                        a
                            ?.recommendations
                            ?.map {
                                TrackerRecommendation(
                                    id = it.id,
                                    title = it.title,
                                    format = it.format,
                                    score = it.score,
                                    rating = it.rating,
                                    coverUrl = it.coverUrl,
                                    siteUrl = it.siteUrl,
                                )
                            }?.takeIf { it.isNotEmpty() } ?: base.recommendations,
                    scoreDistribution =
                        a
                            ?.scoreDistribution
                            ?.map { TrackerScoreBucket(it.score, it.amount) }
                            ?.takeIf { it.isNotEmpty() } ?: base.scoreDistribution,
                    statusDistribution =
                        a
                            ?.statusDistribution
                            ?.map { TrackerStatusBucket(it.status, it.amount) }
                            ?.takeIf { it.isNotEmpty() } ?: base.statusDistribution,
                    externalLinks =
                        a
                            ?.externalLinks
                            ?.map { TrackerLink(it.site, it.url, it.type, it.language) }
                            ?.takeIf { it.isNotEmpty() } ?: base.externalLinks,
                    streamingEpisodes =
                        a
                            ?.streamingEpisodes
                            ?.map {
                                TrackerStreamingEpisode(it.title, it.url, it.site, it.thumbnail)
                            }?.takeIf { it.isNotEmpty() } ?: base.streamingEpisodes,
                    aniListLoaded = (a != null) || base.aniListLoaded,
                )
            if (merged.malLoaded || merged.aniListLoaded) {
                AnimeScoreCache.put(merged, target, animeId)
            }
            return merged
        }

        private fun buildPayload(
            full: Api.DetailResult,
            episodes: List<Episode>,
            scores: AnimeScoreInfo = AnimeScoreInfo(),
            trailers: List<Trailer> = emptyList(),
            aniZip: AniZipInfo? = null,
            aniZipResolved: Boolean = false,
            clearLogoUrl: String? = null,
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
                scores = scores,
                trailers = trailers,
                aniZip = aniZip,
                aniZipResolved = aniZipResolved,
                clearLogoUrl = clearLogoUrl,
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
