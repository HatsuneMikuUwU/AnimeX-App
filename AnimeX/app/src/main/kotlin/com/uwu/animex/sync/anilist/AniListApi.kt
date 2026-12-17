package com.uwu.animex.sync.anilist

import android.net.Uri
import com.apollographql.apollo.api.Optional
import com.apollographql.cache.normalized.FetchPolicy
import com.google.gson.Gson
import com.uwu.animex.R
import com.uwu.animex.core.security.Secrets
import com.uwu.animex.data.anilist.AniFavorite
import com.uwu.animex.data.anilist.AniListUser
import com.uwu.animex.data.anilist.AniProfileFavItem
import com.uwu.animex.data.anilist.AniProfileFavourites
import com.uwu.animex.data.history.HISTORY_TODAY
import com.uwu.animex.data.history.ProfileHistoryItem
import com.uwu.animex.data.history.historyGroup
import com.uwu.animex.data.history.historyTimeId
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.tracker.ListRank
import com.uwu.animex.data.tracker.ListRankings
import com.uwu.animex.data.tracker.ListStat
import com.uwu.animex.data.tracker.ListStats
import com.uwu.animex.graphql.DeleteMediaListEntryMutation
import com.uwu.animex.graphql.GetLibraryChunkQuery
import com.uwu.animex.graphql.GetMediaEditDataQuery
import com.uwu.animex.graphql.GetMediaEntryIdQuery
import com.uwu.animex.graphql.GetMediaForSyncQuery
import com.uwu.animex.graphql.GetMediaIsFavouriteQuery
import com.uwu.animex.graphql.GetMediaLoadWithEditQuery
import com.uwu.animex.graphql.GetRewatchChunkQuery
import com.uwu.animex.graphql.GetUserFavoritesQuery
import com.uwu.animex.graphql.GetUserHistoryQuery
import com.uwu.animex.graphql.GetViewerOverviewQuery
import com.uwu.animex.graphql.GetViewerQuery
import com.uwu.animex.graphql.GetViewerRankingsQuery
import com.uwu.animex.graphql.SaveMediaListEntryBasicMutation
import com.uwu.animex.graphql.SaveMediaListEntryFullMutation
import com.uwu.animex.graphql.SearchAnimeQuery
import com.uwu.animex.graphql.ToggleFavouriteAnimeMutation
import com.uwu.animex.graphql.fragment.EditEntryFields
import com.uwu.animex.graphql.fragment.FuzzyDateFields
import com.uwu.animex.graphql.fragment.MediaTitleFields
import com.uwu.animex.graphql.fragment.ViewerOptionsFields
import com.uwu.animex.graphql.type.MediaListStatus
import com.uwu.animex.graphql.type.MediaType
import com.uwu.animex.sync.AuthAPI
import com.uwu.animex.sync.AuthData
import com.uwu.animex.sync.AuthLoginPage
import com.uwu.animex.sync.AuthToken
import com.uwu.animex.sync.AuthUser
import com.uwu.animex.sync.HttpException
import com.uwu.animex.sync.LibraryItem
import com.uwu.animex.sync.LibraryList
import com.uwu.animex.sync.LibraryMetadata
import com.uwu.animex.sync.ListSorting
import com.uwu.animex.sync.SyncAPI
import com.uwu.animex.sync.SyncResult
import com.uwu.animex.sync.SyncSearchResult
import com.uwu.animex.sync.SyncStatus
import com.uwu.animex.sync.SyncWatchType
import com.uwu.animex.sync.isAnimexRedirect
import com.uwu.animex.sync.unixTime
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

class AniListApi : SyncAPI() {
    override val name = "AniList"
    override val idPrefix = "anilist"
    override val redirectUrlIdentifier: String? = "anilist-auth"
    override val mainUrl = "https://anilist.co"

    override val supportedWatchTypes =
        setOf(
            SyncWatchType.WATCHING,
            SyncWatchType.COMPLETED,
            SyncWatchType.ONHOLD,
            SyncWatchType.DROPPED,
            SyncWatchType.PLANTOWATCH,
            SyncWatchType.NONE,
        )

    companion object {
        val CLIENT_ID: String get() = Secrets.anilistClientId
        const val REDIRECT_URI = "animex://anilist-auth"
        const val PROFILE_URL = "https://anilist.co/user/"
        private const val LIST_CHUNK_SIZE = 500
        private const val MAX_CHUNKS = 40
        private const val FAVORITE_PAGE_SIZE = 25
        private const val MAX_FAVORITE_PAGES = 40

        data class PublicTag(
            val name: String,
            val rank: Int,
            val description: String? = null,
            val category: String? = null,
            val isSpoiler: Boolean = false,
        )

        data class PublicStaff(
            val name: String,
            val role: String,
            val imageUrl: String? = null,
        )

        data class PublicExternalLink(
            val site: String,
            val url: String,
            val type: String? = null,
            val language: String? = null,
        )

        data class PublicAiring(
            val episode: Int,
            val airingAt: Long,
        )

        data class PublicRanking(
            val rank: Int,
            val type: String,
            val context: String,
            val year: Int? = null,
            val season: String? = null,
            val allTime: Boolean = false,
        )

        data class PublicRelation(
            val id: Int,
            val title: String,
            val relationType: String,
            val format: String? = null,
            val status: String? = null,
            val episodes: Int? = null,
            val coverUrl: String? = null,
            val siteUrl: String? = null,
        )

        data class PublicRecommendation(
            val id: Int,
            val title: String,
            val format: String? = null,
            val score: Int? = null,
            val rating: Int = 0,
            val coverUrl: String? = null,
            val siteUrl: String? = null,
        )

        data class PublicScoreBucket(
            val score: Int,
            val amount: Int,
        )

        data class PublicStatusBucket(
            val status: String,
            val amount: Int,
        )

        data class PublicStreamingEpisode(
            val title: String,
            val url: String,
            val site: String? = null,
            val thumbnail: String? = null,
        )

        data class PublicAnimeInfo(
            val aniId: Int? = null,
            val malId: Int? = null,
            val siteUrl: String? = null,
            val countryOfOrigin: String? = null,
            val source: String? = null,
            val hashtag: String? = null,
            val isAdult: Boolean = false,
            val isLicensed: Boolean? = null,
            val score: Int? = null,
            val meanScore: Int? = null,
            val rank: Int? = null,
            val popularityRank: Int? = null,
            val members: Int? = null,
            val favourites: Int? = null,
            val trending: Int? = null,
            val producers: List<String> = emptyList(),
            val nextAiring: PublicAiring? = null,
            val rankings: List<PublicRanking> = emptyList(),
            val tags: List<PublicTag> = emptyList(),
            val staff: List<PublicStaff> = emptyList(),
            val relations: List<PublicRelation> = emptyList(),
            val recommendations: List<PublicRecommendation> = emptyList(),
            val scoreDistribution: List<PublicScoreBucket> = emptyList(),
            val statusDistribution: List<PublicStatusBucket> = emptyList(),
            val externalLinks: List<PublicExternalLink> = emptyList(),
            val streamingEpisodes: List<PublicStreamingEpisode> = emptyList(),
        )

        suspend fun fetchPublicInfo(
            aniId: Int?,
            malId: Int?,
        ): PublicAnimeInfo? = fetchAniListPublicInfo(aniId, malId)
    }

    private val gson = Gson()
    private val entryIds = ConcurrentHashMap<Int, Int>()

    @Volatile
    private var scoreFormat: String? = null

    private fun scoreToUi(score: Double?): Int? = score?.let { aniScoreToTen(scoreFormat, it) }

    private fun buildSyncResult(
        id: Int,
        episodes: Int?,
        weightedScore: Int?,
        description: String?,
        title: MediaTitleFields?,
        posterExtraLarge: String?,
        posterLarge: String?,
        entryId: Int?,
        entryStatus: MediaListStatus?,
        entryScore: Double?,
        entryProgress: Int?,
        entryRepeat: Int?,
        entryNotes: String?,
        entryStartedAt: FuzzyDateFields?,
        entryCompletedAt: FuzzyDateFields?,
    ): SyncResult {
        if (entryId != null && entryId > 0) entryIds[id] = entryId
        return SyncResult(
            id = id.toString(),
            title = title.displayEnglishFirst(),
            totalEpisodes = episodes?.takeIf { it > 0 },
            synonyms = title.allTitles(),
            posterUrl = posterExtraLarge ?: posterLarge,
            publicScore = weightedScore?.toDouble(),
            synopsis = description,
            myStatus =
                if (entryId != null) {
                    SyncStatus(
                        status = watchType(entryStatus),
                        score = scoreToUi(entryScore),
                        watchedEpisodes = entryProgress,
                        maxEpisodes = episodes?.takeIf { it > 0 },
                        startDate = entryStartedAt.toIso(),
                        finishDate = entryCompletedAt.toIso(),
                        isRewatching = entryStatus == MediaListStatus.REPEATING,
                        rewatchCount = entryRepeat,
                        comments = entryNotes,
                    )
                } else {
                    null
                },
        )
    }

    override fun loginRequest(): AuthLoginPage? {
        if (CLIENT_ID.isBlank()) return null
        val state = AuthAPI.generateCodeVerifier().take(32)
        val url =
            "https://anilist.co/api/v2/oauth/authorize"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("client_id", CLIENT_ID)
                .addQueryParameter("response_type", "token")
                .addQueryParameter("state", state)
                .build()
                .toString()
        return AuthLoginPage(url, gson.toJson(OAuthPayload(state)))
    }

    override fun isValidRedirectUrl(url: String): Boolean = isAnimexRedirect(url, "anilist-auth")

    override suspend fun login(
        redirectUrl: String,
        payload: String?,
    ): AuthToken? {
        val expected = payload?.let { runCatching { gson.fromJson(it, OAuthPayload::class.java) }.getOrNull() }?.state
        val uri = Uri.parse(redirectUrl)
        val fragment = Uri.parse("https://callback.invalid/?${uri.encodedFragment.orEmpty()}")
        val token = uri.getQueryParameter("access_token") ?: fragment.getQueryParameter("access_token")
        val returnedState = uri.getQueryParameter("state") ?: fragment.getQueryParameter("state")
        if (token.isNullOrBlank() || !isAniListOAuthStateValid(expected, returnedState)) return null
        val expires = (uri.getQueryParameter("expires_in") ?: fragment.getQueryParameter("expires_in"))?.toLongOrNull()
        return AuthToken(accessToken = token, accessTokenLifetime = expires?.let { unixTime() + it })
    }

    override suspend fun refreshToken(token: AuthToken): AuthToken? {
        throw HttpException(401)
    }

    private suspend fun viewer(token: String?): GetViewerQuery.Viewer? =
        AniListApolloClient.query(GetViewerQuery(), token = token).Viewer

    override suspend fun user(token: AuthToken?): AuthUser? {
        val viewer = viewer(token?.accessToken) ?: return null
        scoreFormat = viewer.mediaListOptions?.scoreFormat?.rawValue ?: "POINT_100"
        return AuthUser(viewer.name, viewer.id, viewer.avatar?.large)
    }

    private suspend fun totalAnimeRewatches(
        userId: Int,
        token: String?,
    ): Int {
        var chunk = 1
        var total = 0
        val seenEntryIds = HashSet<Int>()

        while (true) {
            val collection =
                AniListApolloClient
                    .query(
                        GetRewatchChunkQuery(
                            userId = Optional.present(userId),
                            chunk = Optional.present(chunk),
                            perChunk = Optional.present(LIST_CHUNK_SIZE),
                        ),
                        token = token,
                    ).MediaListCollection
                    ?: throw IllegalStateException(AppStrings.get(R.string.str_anilist_list_data_is_empty))

            collection.lists
                .orEmpty()
                .filterNotNull()
                .flatMap { it.entries.orEmpty() }
                .filterNotNull()
                .forEach { entry ->
                    if (entry.id > 0 && seenEntryIds.add(entry.id)) {
                        total += entry.repeat ?: 0
                    }
                }

            if (collection.hasNextChunk != true || chunk >= MAX_CHUNKS) break
            chunk++
        }

        return total
    }

    private fun cleanAniListBio(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned =
            raw
                .replace(Regex("~!([\\s\\S]*?)!~"), "")
                .replace(Regex("!\\[[^\\]]*]\\([^)]*\\)"), "")
                .replace(Regex("img\\d*%?\\([^)]*\\)", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\[([^\\]]+)]\\([^)]*\\)"), "$1")
                .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("<[^>]+>"), "")
                .replace(Regex("[*_~`#]+"), "")
                .replace(Regex("\\n{3,}"), "\n\n")
                .trim()
        return cleaned.takeIf { it.isNotBlank() }
    }

    private fun lengthOrder(key: String?): Int = key?.takeWhile { it.isDigit() }?.toIntOrNull() ?: Int.MAX_VALUE

    suspend fun profile(
        auth: AuthData?,
        previous: ListStats? = null,
    ): AniListUser {
        val token = auth?.token?.accessToken
        return coroutineScope {
            val rankingsJob =
                async {
                    runCatching {
                        AniListApolloClient
                            .query(GetViewerRankingsQuery(), token = token)
                            .Viewer
                            ?.statistics
                            ?.anime
                    }.getOrNull()
                }
            val viewer =
                AniListApolloClient
                    .query(GetViewerOverviewQuery(), token = token)
                    .Viewer
                    ?: throw IllegalStateException(AppStrings.get(R.string.str_empty_anilist_response))
            val rewatchJob = async { runCatching { totalAnimeRewatches(viewer.id, token) }.getOrNull() }
            val anime = viewer.statistics?.anime
            val rankings = rankingsJob.await()
            val totalRewatches = rewatchJob.await() ?: previous?.totalRewatches

            val statuses =
                anime
                    ?.statuses
                    .orEmpty()
                    .filterNotNull()
                    .map { ListStat(it.status?.rawValue, it.count, it.minutesWatched, it.meanScore) }
            val scores =
                anime
                    ?.scores
                    .orEmpty()
                    .filterNotNull()
                    .map { ListStat(it.score?.toString(), it.count, it.minutesWatched, it.meanScore) }
                    .filter { it.key != null }
                    .sortedBy { it.key?.toDoubleOrNull() ?: 0.0 }
            val lengths =
                anime
                    ?.lengths
                    .orEmpty()
                    .filterNotNull()
                    .map { ListStat(it.length, it.count, it.minutesWatched, it.meanScore) }
                    .sortedBy { lengthOrder(it.key) }
            val formats =
                anime
                    ?.formats
                    .orEmpty()
                    .filterNotNull()
                    .map { ListStat(it.format?.rawValue, it.count, it.minutesWatched, it.meanScore) }
                    .filter { it.key != null }
            val countries =
                anime
                    ?.countries
                    .orEmpty()
                    .filterNotNull()
                    .map { ListStat(it.country, it.count, it.minutesWatched, it.meanScore) }
                    .filter { it.key != null }
            val releaseYears =
                anime
                    ?.releaseYears
                    .orEmpty()
                    .filterNotNull()
                    .map { ListStat(it.releaseYear?.toString(), it.count, it.minutesWatched, it.meanScore) }
                    .filter { it.key != null }
                    .sortedByDescending { it.key?.toIntOrNull() ?: 0 }
            val startYears =
                anime
                    ?.startYears
                    .orEmpty()
                    .filterNotNull()
                    .map { ListStat(it.startYear?.toString(), it.count, it.minutesWatched, it.meanScore) }
                    .filter { it.key != null }
                    .sortedByDescending { it.key?.toIntOrNull() ?: 0 }

            val favs = viewer.favourites
            val profileFavourites =
                AniProfileFavourites(
                    anime =
                        favs?.anime?.nodes.orEmpty().filterNotNull().mapNotNull { n ->
                            val title = n.title
                                ?.mediaTitleFields
                                .displayRomajiFirst()
                                .ifBlank { return@mapNotNull null }
                            AniProfileFavItem(
                                id = n.id,
                                name = title,
                                imageUrl = n.coverImage?.large,
                                siteUrl = n.siteUrl ?: "$mainUrl/anime/${n.id}",
                            )
                        },
                    characters =
                        favs?.characters?.nodes.orEmpty().filterNotNull().mapNotNull { n ->
                            val name = n.name?.userPreferred?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                            AniProfileFavItem(
                                id = n.id,
                                name = name,
                                imageUrl = n.image?.large,
                                siteUrl = n.siteUrl ?: "$mainUrl/character/${n.id}",
                            )
                        },
                    staff =
                        favs?.staff?.nodes.orEmpty().filterNotNull().mapNotNull { n ->
                            val name = n.name?.userPreferred?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                            AniProfileFavItem(
                                id = n.id,
                                name = name,
                                imageUrl = n.image?.large,
                                siteUrl = n.siteUrl ?: "$mainUrl/staff/${n.id}",
                            )
                        },
                    studios =
                        favs?.studios?.nodes.orEmpty().filterNotNull().mapNotNull { n ->
                            val name = n.name.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                            AniProfileFavItem(
                                id = n.id,
                                name = name,
                                siteUrl = n.siteUrl ?: "$mainUrl/studio/${n.id}",
                            )
                        },
                )

            AniListUser(
                id = viewer.id,
                name = viewer.name,
                avatar = viewer.avatar?.large,
                bannerImage = viewer.bannerImage?.takeIf { it.isNotBlank() },
                about = cleanAniListBio(viewer.about),
                donatorTier = viewer.donatorTier?.takeIf { it > 0 },
                donatorBadge = viewer.donatorBadge?.takeIf { it.isNotBlank() },
                moderatorRoles =
                    viewer.moderatorRoles
                        .orEmpty()
                        .filterNotNull()
                        .map { it.rawValue }
                        .filter { it.isNotBlank() },
                previousNames =
                    viewer.previousNames
                        .orEmpty()
                        .mapNotNull { it?.name?.trim()?.takeIf { n -> n.isNotBlank() } }
                        .distinct(),
                favourites = profileFavourites.takeUnless { it.isEmpty },
                createdAt = viewer.createdAt?.toLong(),
                stats =
                    ListStats(
                        count = anime?.count ?: 0,
                        episodes = anime?.episodesWatched ?: 0,
                        totalRewatches = totalRewatches,
                        minutes = anime?.minutesWatched ?: 0,
                        plannedMinutes = statuses.firstOrNull { it.key == "PLANNING" }?.minutes ?: 0,
                        meanScore = anime?.meanScore ?: 0.0,
                        standardDeviation = anime?.standardDeviation ?: 0.0,
                        scores = scores,
                        lengths = lengths,
                        statuses = statuses.filter { it.key != null },
                        formats = formats,
                        countries = countries,
                        releaseYears = releaseYears,
                        startYears = startYears,
                        genres =
                            rankings?.let { r ->
                                ListRankings(
                                    byCount =
                                        r.genresC.orEmpty().filterNotNull().map {
                                            ListRank(it.genre, null, it.count, it.minutesWatched, it.meanScore)
                                        },
                                    byTime =
                                        r.genresT.orEmpty().filterNotNull().map {
                                            ListRank(it.genre, null, it.count, it.minutesWatched, it.meanScore)
                                        },
                                    byScore =
                                        r.genresS.orEmpty().filterNotNull().map {
                                            ListRank(it.genre, null, it.count, it.minutesWatched, it.meanScore)
                                        },
                                )
                            } ?: previous?.genres ?: ListRankings(),
                        tags =
                            rankings?.let { r ->
                                ListRankings(
                                    byCount =
                                        r.tagsC.orEmpty().filterNotNull().map {
                                            ListRank(it.tag?.name, null, it.count, it.minutesWatched, it.meanScore)
                                        },
                                    byTime =
                                        r.tagsT.orEmpty().filterNotNull().map {
                                            ListRank(it.tag?.name, null, it.count, it.minutesWatched, it.meanScore)
                                        },
                                    byScore =
                                        r.tagsS.orEmpty().filterNotNull().map {
                                            ListRank(it.tag?.name, null, it.count, it.minutesWatched, it.meanScore)
                                        },
                                )
                            } ?: previous?.tags ?: ListRankings(),
                        studios =
                            rankings?.let { r ->
                                ListRankings(
                                    byCount =
                                        r.studiosC.orEmpty().filterNotNull().map {
                                            ListRank(it.studio?.name, null, it.count, it.minutesWatched, it.meanScore)
                                        },
                                    byTime =
                                        r.studiosT.orEmpty().filterNotNull().map {
                                            ListRank(it.studio?.name, null, it.count, it.minutesWatched, it.meanScore)
                                        },
                                    byScore =
                                        r.studiosS.orEmpty().filterNotNull().map {
                                            ListRank(it.studio?.name, null, it.count, it.minutesWatched, it.meanScore)
                                        },
                                )
                            } ?: previous?.studios ?: ListRankings(),
                        staff =
                            rankings?.let { r ->
                                ListRankings(
                                    byCount =
                                        r.staffC.orEmpty().filterNotNull().map {
                                            ListRank(
                                                it.staff?.name?.userPreferred,
                                                it.staff?.image?.medium,
                                                it.count,
                                                it.minutesWatched,
                                                it.meanScore,
                                            )
                                        },
                                    byTime =
                                        r.staffT.orEmpty().filterNotNull().map {
                                            ListRank(
                                                it.staff?.name?.userPreferred,
                                                it.staff?.image?.medium,
                                                it.count,
                                                it.minutesWatched,
                                                it.meanScore,
                                            )
                                        },
                                    byScore =
                                        r.staffS.orEmpty().filterNotNull().map {
                                            ListRank(
                                                it.staff?.name?.userPreferred,
                                                it.staff?.image?.medium,
                                                it.count,
                                                it.minutesWatched,
                                                it.meanScore,
                                            )
                                        },
                                )
                            } ?: previous?.staff ?: ListRankings(),
                        voiceActors =
                            rankings?.let { r ->
                                ListRankings(
                                    byCount =
                                        r.voiceActorsC.orEmpty().filterNotNull().map {
                                            ListRank(
                                                it.voiceActor?.name?.userPreferred,
                                                it.voiceActor?.image?.medium,
                                                it.count,
                                                it.minutesWatched,
                                                it.meanScore,
                                            )
                                        },
                                    byTime =
                                        r.voiceActorsT.orEmpty().filterNotNull().map {
                                            ListRank(
                                                it.voiceActor?.name?.userPreferred,
                                                it.voiceActor?.image?.medium,
                                                it.count,
                                                it.minutesWatched,
                                                it.meanScore,
                                            )
                                        },
                                    byScore =
                                        r.voiceActorsS.orEmpty().filterNotNull().map {
                                            ListRank(
                                                it.voiceActor?.name?.userPreferred,
                                                it.voiceActor?.image?.medium,
                                                it.count,
                                                it.minutesWatched,
                                                it.meanScore,
                                            )
                                        },
                                )
                            } ?: previous?.voiceActors ?: ListRankings(),
                    ),
            )
        }
    }

    override suspend fun search(
        auth: AuthData?,
        query: String,
    ): List<SyncSearchResult>? {
        val data =
            AniListApolloClient.query(
                SearchAnimeQuery(search = Optional.present(query.take(64))),
                token = auth?.token?.accessToken,
                fetchPolicy = FetchPolicy.CacheFirst,
            )
        return data.Page?.media.orEmpty().filterNotNull().map { media ->
            val title = media.title?.mediaTitleFields
            SyncSearchResult(
                name = title.displayEnglishFirst(),
                syncId = media.id.toString(),
                url = "$mainUrl/anime/${media.id}",
                posterUrl = media.coverImage?.extraLarge ?: media.coverImage?.large,
                synonyms = title.allTitles(),
                type = media.format?.rawValue,
                year = (media.seasonYear ?: media.startDate?.year)?.takeIf { it in 1900..2100 },
                episodes = media.episodes?.takeIf { it > 0 },
            )
        }
    }

    override suspend fun load(
        auth: AuthData?,
        id: String,
    ): SyncResult? {
        if (scoreFormat == null && auth?.token?.accessToken != null) {
            scoreFormat = viewer(auth.token.accessToken)?.mediaListOptions?.scoreFormat?.rawValue ?: "POINT_100"
        }
        val mediaId = id.toIntOrNull() ?: return null
        val media =
            AniListApolloClient
                .query(
                    GetMediaForSyncQuery(id = Optional.present(mediaId)),
                    token = auth?.token?.accessToken,
                ).Media ?: return null
        val entry = media.mediaListEntry
        return buildSyncResult(
            id = media.id,
            episodes = media.episodes,
            weightedScore = media.weightedScore,
            description = media.description,
            title = media.title?.mediaTitleFields,
            posterExtraLarge = media.coverImage?.extraLarge,
            posterLarge = media.coverImage?.large,
            entryId = entry?.id,
            entryStatus = entry?.status,
            entryScore = entry?.score,
            entryProgress = entry?.progress,
            entryRepeat = entry?.repeat,
            entryNotes = entry?.notes,
            entryStartedAt = entry?.startedAt?.fuzzyDateFields,
            entryCompletedAt = entry?.completedAt?.fuzzyDateFields,
        )
    }

    override suspend fun status(
        auth: AuthData?,
        id: String,
    ): SyncStatus? = load(auth, id)?.myStatus

    override suspend fun updateStatus(
        auth: AuthData?,
        id: String,
        newStatus: SyncStatus,
    ): Boolean {
        if (newStatus.status == SyncWatchType.NONE) return removeStatus(auth, id)
        val mediaId = id.toIntOrNull() ?: return false
        val mappedStatus =
            newStatus.status?.let { status ->
                if (newStatus.isRewatching == true &&
                    (status == SyncWatchType.WATCHING || status == SyncWatchType.COMPLETED)
                ) {
                    MediaListStatus.REPEATING
                } else {
                    listStatusEnum(status)
                }
            }
        val mutation =
            SaveMediaListEntryBasicMutation(
                mediaId = Optional.present(mediaId),
                status = Optional.presentIfNotNull(mappedStatus),
                progress = Optional.presentIfNotNull(newStatus.watchedEpisodes),
                scoreRaw = Optional.presentIfNotNull(newStatus.score?.let { it.coerceIn(0, 10) * 10 }),
                repeat = Optional.presentIfNotNull(newStatus.rewatchCount),
                notes = Optional.presentIfNotNull(newStatus.comments),
                startedAt = Optional.presentIfNotNull(newStatus.startDate.toFuzzyInput()),
                completedAt = Optional.presentIfNotNull(newStatus.finishDate.toFuzzyInput()),
            )
        return AniListApolloClient.mutate(mutation, token = auth?.token?.accessToken).SaveMediaListEntry != null
    }

    suspend fun editData(
        auth: AuthData?,
        id: Int,
    ): AniListEditData? {
        val data =
            AniListApolloClient.query(
                GetMediaEditDataQuery(id = Optional.present(id)),
                token = auth?.token?.accessToken,
            )
        val media = data.Media ?: return null
        return buildEditData(
            mediaId = media.id,
            episodes = media.episodes,
            entry = media.mediaListEntry?.editEntryFields,
            viewer = data.Viewer?.viewerOptionsFields,
        )
    }

    suspend fun loadWithEdit(
        auth: AuthData?,
        id: Int,
    ): Pair<SyncResult, AniListEditData>? {
        val data =
            AniListApolloClient.query(
                GetMediaLoadWithEditQuery(id = Optional.present(id)),
                token = auth?.token?.accessToken,
            )
        val media = data.Media ?: return null
        val entry = media.mediaListEntry?.editEntryFields
        val edit =
            buildEditData(
                mediaId = media.id,
                episodes = media.episodes,
                entry = entry,
                viewer = data.Viewer?.viewerOptionsFields,
            )
        val result =
            buildSyncResult(
                id = media.id,
                episodes = media.episodes,
                weightedScore = media.weightedScore,
                description = media.description,
                title = media.title?.mediaTitleFields,
                posterExtraLarge = media.coverImage?.extraLarge,
                posterLarge = media.coverImage?.large,
                entryId = entry?.id,
                entryStatus = entry?.status,
                entryScore = entry?.score,
                entryProgress = entry?.progress,
                entryRepeat = entry?.repeat,
                entryNotes = entry?.notes,
                entryStartedAt = entry?.startedAt?.fuzzyDateFields,
                entryCompletedAt = entry?.completedAt?.fuzzyDateFields,
            )
        return result to edit
    }

    private fun buildEditData(
        mediaId: Int,
        episodes: Int?,
        entry: EditEntryFields?,
        viewer: ViewerOptionsFields?,
    ): AniListEditData {
        val listOptions = viewer?.mediaListOptions
        val format = listOptions?.scoreFormat?.rawValue ?: "POINT_100"
        scoreFormat = format
        val anime = listOptions?.animeList
        val parsedCustomLists = parseCustomListsMap(entry?.customLists)
        return AniListEditData(
            mediaId = mediaId,
            totalEpisodes = episodes?.takeIf { it > 0 },
            entry =
                entry?.let {
                    AniListEditEntry(
                        status = it.status?.rawValue,
                        score = it.score,
                        progress = it.progress,
                        startedAt = it.startedAt?.fuzzyDateFields.toIso(),
                        completedAt = it.completedAt?.fuzzyDateFields.toIso(),
                        repeat = it.repeat,
                        priority = it.priority,
                        isPrivate = it.private,
                        hiddenFromStatusLists = it.hiddenFromStatusLists,
                        notes = it.notes,
                        advancedScores = parseAdvancedScores(it.advancedScores),
                        customLists = parsedCustomLists.filterValues { on -> on }.keys,
                    )
                },
            options =
                AniListEditOptions(
                    scoreFormat = format,
                    advancedScoringEnabled = anime?.advancedScoringEnabled == true,
                    advancedScoring = anime?.advancedScoring.orEmpty().filterNotNull(),
                    customLists =
                        (anime?.customLists.orEmpty().filterNotNull() + parsedCustomLists.keys).distinct(),
                ),
        )
    }

    suspend fun saveEntry(
        auth: AuthData?,
        id: Int,
        update: AniListEditUpdate,
    ): Boolean {
        val mutation =
            SaveMediaListEntryFullMutation(
                mediaId = Optional.present(id),
                status = Optional.presentIfNotNull(update.status?.let { MediaListStatus.safeValueOf(it) }),
                score = Optional.presentIfNotNull(update.score),
                progress = Optional.presentIfNotNull(update.progress),
                startedAt = Optional.present(update.startedAt.toFuzzyOrClear()),
                completedAt = Optional.present(update.completedAt.toFuzzyOrClear()),
                repeat = Optional.presentIfNotNull(update.repeat),
                priority = Optional.presentIfNotNull(update.priority),
                private = Optional.presentIfNotNull(update.isPrivate),
                hiddenFromStatusLists = Optional.presentIfNotNull(update.hiddenFromStatusLists),
                notes = Optional.presentIfNotNull(update.notes),
                advancedScores = Optional.presentIfNotNull(update.advancedScores),
                customLists = Optional.presentIfNotNull(update.customLists),
            )
        return AniListApolloClient.mutate(mutation, token = auth?.token?.accessToken).SaveMediaListEntry != null
    }

    override suspend fun removeStatus(
        auth: AuthData?,
        id: String,
    ): Boolean {
        val mediaId = id.toIntOrNull() ?: return false
        val token = auth?.token?.accessToken
        val cached = entryIds[mediaId]
        if (cached != null) {
            val done =
                runCatching {
                    AniListApolloClient
                        .mutate(DeleteMediaListEntryMutation(id = Optional.present(cached)), token = token)
                        .DeleteMediaListEntry
                        ?.deleted == true
                }.getOrDefault(false)
            if (done) {
                entryIds.remove(mediaId)
                return true
            }
        }
        val entryId =
            AniListApolloClient
                .query(
                    GetMediaEntryIdQuery(id = Optional.present(mediaId)),
                    token = token,
                    fetchPolicy = FetchPolicy.NetworkOnly,
                ).Media
                ?.mediaListEntry
                ?.id
        entryIds.remove(mediaId)
        if (entryId == null) return true
        return AniListApolloClient
            .mutate(DeleteMediaListEntryMutation(id = Optional.present(entryId)), token = token)
            .DeleteMediaListEntry
            ?.deleted == true
    }

    suspend fun history(auth: AuthData?): List<ProfileHistoryItem> {
        val token = auth?.token?.accessToken ?: return emptyList()
        val userId = auth.user.id
        return AniListApolloClient
            .query(
                GetUserHistoryQuery(userId = Optional.present(userId)),
                token = token,
            ).Page
            ?.activities
            .orEmpty()
            .mapNotNull { activity ->
                val listAct = activity?.onListActivity ?: return@mapNotNull null
                val media = listAct.media ?: return@mapNotNull null
                if (media.type != MediaType.ANIME) return@mapNotNull null
                val mediaId = media.id.takeIf { it > 0 } ?: return@mapNotNull null
                val name = media.title?.mediaTitleFields.displayRomajiFirst()
                val status = listAct.status.orEmpty()
                val progress = listAct.progress?.takeIf { it.isNotBlank() }

                val action =
                    if (progress != null && status.contains("episode", ignoreCase = true)) {
                        "ep. $progress"
                    } else {
                        listOfNotNull(
                            status.replaceFirstChar { it.uppercase() }.takeIf { it.isNotBlank() },
                            progress,
                        ).joinToString(" ")
                            .ifBlank { AppStrings.get(R.string.str_updated) }
                    }
                val epoch = listAct.createdAt.toLong()
                ProfileHistoryItem(
                    key = "${listAct.id}",
                    mediaId = mediaId,
                    title = name,
                    action = action,
                    time = if (epoch > 0) historyTimeId(epoch * 1000) else "",
                    group = if (epoch > 0) historyGroup(epoch * 1000) else HISTORY_TODAY,
                    url = "https://anilist.co/anime/$mediaId",
                )
            }
    }

    suspend fun favorites(auth: AuthData?): List<AniFavorite> {
        val token = auth?.token?.accessToken ?: return emptyList()
        val userId = auth.user.id
        val seen = HashSet<Int>()
        val out = ArrayList<AniFavorite>()
        var page = 1
        while (page <= MAX_FAVORITE_PAGES) {
            val anime =
                AniListApolloClient
                    .query(
                        GetUserFavoritesQuery(
                            userId = Optional.present(userId),
                            page = Optional.present(page),
                            perPage = Optional.present(FAVORITE_PAGE_SIZE),
                        ),
                        token = token,
                    ).User
                    ?.favourites
                    ?.anime
            anime?.nodes.orEmpty().filterNotNull().forEach { node ->
                val id = node.id.takeIf { it > 0 } ?: return@forEach
                if (!seen.add(id)) return@forEach
                val title = node.title?.mediaTitleFields
                out.add(
                    AniFavorite(
                        id = id,
                        name = title.displayRomajiFirst(),
                        posterUrl = node.coverImage?.extraLarge ?: node.coverImage?.large,
                        synonyms =
                            (title.allTitles() + node.synonyms.orEmpty().filterNotNull()).distinct(),
                    ),
                )
            }
            if (anime?.pageInfo?.hasNextPage != true) break
            page++
        }
        return out
    }

    suspend fun isFavourite(
        auth: AuthData?,
        id: Int,
    ): Boolean =
        AniListApolloClient
            .query(
                GetMediaIsFavouriteQuery(id = Optional.present(id)),
                token = auth?.token?.accessToken,
                fetchPolicy = FetchPolicy.NetworkOnly,
            ).Media
            ?.isFavourite == true

    suspend fun setFavourite(
        auth: AuthData?,
        id: Int,
        favorite: Boolean,
    ): Boolean {
        if (isFavourite(auth, id) == favorite) return true
        val _ =
            AniListApolloClient.mutate(
                ToggleFavouriteAnimeMutation(animeId = Optional.present(id)),
                token = auth?.token?.accessToken,
            )
        return true
    }

    override suspend fun library(auth: AuthData?): LibraryMetadata? {
        val token = auth?.token?.accessToken ?: return null
        val userId = auth.user.id
        val seen = HashSet<String>()
        val items = ArrayList<LibraryItem>()

        var chunk = 1
        while (true) {
            val collection =
                AniListApolloClient
                    .query(
                        GetLibraryChunkQuery(
                            userId = Optional.present(userId),
                            chunk = Optional.present(chunk),
                            perChunk = Optional.present(LIST_CHUNK_SIZE),
                        ),
                        token = token,
                    ).MediaListCollection
            val lists =
                collection
                    ?.lists
                    .orEmpty()
                    .filterNotNull()
                    .filter { it.isCustomList != true }
            lists.flatMap { it.entries.orEmpty() }.filterNotNull().forEach { e ->
                val media = e.media ?: return@forEach
                val id = media.id.takeIf { it > 0 } ?: return@forEach
                val type = watchType(e.status) ?: return@forEach
                if (!seen.add(id.toString())) return@forEach
                e.id.takeIf { it > 0 }?.let { entryIds[id] = it }
                val title = media.title?.mediaTitleFields
                items.add(
                    LibraryItem(
                        name = title.displayRomajiFirst(),
                        url = "$mainUrl/anime/$id",
                        syncId = id.toString(),
                        status = type,
                        episodesCompleted = e.progress ?: 0,
                        episodesTotal = media.episodes?.takeIf { it > 0 },
                        personalRating = e.score?.roundToInt()?.takeIf { it > 0 },
                        lastUpdatedUnixTime = e.updatedAt?.toLong(),
                        posterUrl = media.coverImage?.extraLarge ?: media.coverImage?.large,
                        releaseDate = media.startDate?.fuzzyDateFields.toUtcEpochMs(),
                        synonyms = (title.allTitles() + media.synonyms.orEmpty().filterNotNull()).distinct(),
                        startDate = e.startedAt?.fuzzyDateFields.toIso(),
                        finishDate = e.completedAt?.fuzzyDateFields.toIso(),
                        crossMalId = media.idMal?.takeIf { it > 0 },
                        rewatching = e.status == MediaListStatus.REPEATING,
                        rewatchCount = e.repeat ?: 0,
                    ),
                )
            }
            if (collection?.hasNextChunk != true || chunk >= MAX_CHUNKS) break
            chunk++
        }
        val grouped = items.groupBy { it.status }
        val result =
            SyncWatchType.entries
                .filter { it != SyncWatchType.NONE && it in supportedWatchTypes }
                .map { LibraryList(it.label, it, grouped[it].orEmpty()) }
        return LibraryMetadata(result, ListSorting.entries.toSet())
    }
}
