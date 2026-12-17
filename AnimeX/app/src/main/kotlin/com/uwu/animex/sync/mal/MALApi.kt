package com.uwu.animex.sync.mal

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.uwu.animex.R
import com.uwu.animex.core.security.Secrets
import com.uwu.animex.data.history.ProfileHistoryItem
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.mal.MalUser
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import okhttp3.RequestBody
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class MALApi : SyncAPI() {
    override val name = "MAL"
    override val idPrefix = "mal"
    override val redirectUrlIdentifier: String? = "mal-auth"
    override val mainUrl = "https://myanimelist.net"

    override fun isValidRedirectUrl(url: String): Boolean = isAnimexRedirect(url, "mal-auth")

    override val supportedWatchTypes =
        setOf(
            SyncWatchType.WATCHING,
            SyncWatchType.COMPLETED,
            SyncWatchType.ONHOLD,
            SyncWatchType.DROPPED,
            SyncWatchType.PLANTOWATCH,
            SyncWatchType.NONE,
        )

    private val gson = Gson()
    private val http get() = MalClient.http

    companion object {
        val CLIENT_ID: String get() = Secrets.malClientId
        const val REDIRECT_URI = "animex://mal-auth"
        const val PROFILE_URL = "https://myanimelist.net/profile/"

        private const val API = "https://api.myanimelist.net/v2"

        private const val MAL_MAX_SEARCH_LIMIT = 25
        private const val MAL_MIN_SEARCH_LEN = 3
        private const val MAL_LIBRARY_PAGE_LIMIT = 1000
        private const val HISTORY_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/126.0.0.0 Mobile Safari/537.36"

        private const val ANIME_FIELDS =
            "num_episodes,alternative_titles,main_picture,mean,synopsis,start_date," +
                "my_list_status{start_date,finish_date,num_times_rewatched,is_rewatching," +
                "rewatch_value,priority,tags,comments}"
        private const val LIBRARY_FIELDS =
            "list_status{start_date,finish_date,num_times_rewatched,is_rewatching,rewatch_value," +
                "priority,tags,comments},num_episodes,alternative_titles,main_picture,start_date,mean," +
                "media_type,genres,studios,average_episode_duration"

        data class PublicRelation(
            val id: Int,
            val title: String,
            val relationType: String,
            val isManga: Boolean = false,
            val coverUrl: String? = null,
            val siteUrl: String,
        )

        data class PublicRecommendation(
            val id: Int,
            val title: String,
            val numRecommendations: Int = 0,
            val coverUrl: String? = null,
            val siteUrl: String,
        )

        data class PublicStatusBucket(
            val status: String,
            val amount: Int,
        )

        data class PublicAnimeInfo(
            val malId: Int? = null,
            val score: Double? = null,
            val rank: Int? = null,
            val popularity: Int? = null,
            val members: Int? = null,
            val scoringUsers: Int? = null,
            val source: String? = null,
            val rating: String? = null,
            val nsfw: String? = null,
            val background: String? = null,
            val relations: List<PublicRelation> = emptyList(),
            val recommendations: List<PublicRecommendation> = emptyList(),
            val statusDistribution: List<PublicStatusBucket> = emptyList(),
        )

        suspend fun fetchPublicInfo(malId: Int): PublicAnimeInfo? =
            withContext(Dispatchers.IO) {
                val clientId = CLIENT_ID.trim()
                if (clientId.isEmpty() || malId <= 0) return@withContext null
                try {
                    val fields =
                        "mean,rank,popularity,num_list_users,num_scoring_users,source,rating,nsfw," +
                            "background,related_anime,related_manga,recommendations,statistics"
                    val body =
                        MalClient.getOrNull(
                            url = "$API/anime/$malId?fields=$fields",
                            clientId = clientId,
                            fetchPolicy = MalFetchPolicy.CACHE_FIRST,
                            maxAgeMs = MalClient.PUBLIC_INFO_MAX_AGE_MS,
                        ) ?: return@withContext null
                    run {
                        val root = JsonParser.parseString(body)
                        if (!root.isJsonObject) return@withContext null
                        val obj = root.asJsonObject
                        val score = obj
                            .get("mean")
                            ?.takeIf { !it.isJsonNull }
                            ?.asDouble
                            ?.takeIf { it > 0.0 }
                        val rank = obj
                            .get("rank")
                            ?.takeIf { !it.isJsonNull }
                            ?.asInt
                            ?.takeIf { it > 0 }
                        val popularity = obj
                            .get("popularity")
                            ?.takeIf { !it.isJsonNull }
                            ?.asInt
                            ?.takeIf { it > 0 }
                        val members = obj
                            .get("num_list_users")
                            ?.takeIf { !it.isJsonNull }
                            ?.asInt
                            ?.takeIf { it > 0 }
                        val scoringUsers = obj.get("num_scoring_users")?.takeIf { !it.isJsonNull }?.asInt?.takeIf {
                            it >
                                0
                        }
                        val source = obj
                            .get("source")
                            ?.takeIf { !it.isJsonNull }
                            ?.asString
                            ?.takeIf { it.isNotBlank() }
                        val rating = obj
                            .get("rating")
                            ?.takeIf { !it.isJsonNull }
                            ?.asString
                            ?.takeIf { it.isNotBlank() }
                        val nsfw = obj
                            .get("nsfw")
                            ?.takeIf { !it.isJsonNull }
                            ?.asString
                            ?.takeIf { it.isNotBlank() }
                        val background =
                            obj
                                .get("background")
                                ?.takeIf { !it.isJsonNull }
                                ?.asString
                                ?.trim()
                                ?.takeIf { it.isNotBlank() }

                        fun parseRelations(
                            key: String,
                            isManga: Boolean,
                        ): List<PublicRelation> {
                            val arr = obj.get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()
                            val pathPrefix = if (isManga) "manga" else "anime"
                            return arr.mapNotNull { el ->
                                val item = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                                val node =
                                    item.get("node")?.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                                val rid = node.get("id")?.takeIf { !it.isJsonNull }?.asInt ?: return@mapNotNull null
                                val title = node
                                    .get("title")
                                    ?.takeIf { !it.isJsonNull }
                                    ?.asString
                                    ?.trim()
                                    .orEmpty()
                                val relType =
                                    item
                                        .get("relation_type_formatted")
                                        ?.takeIf { !it.isJsonNull }
                                        ?.asString
                                        ?.trim()
                                        ?.takeIf { it.isNotBlank() }
                                        ?: item
                                            .get(
                                                "relation_type",
                                            )?.takeIf { !it.isJsonNull }
                                            ?.asString
                                            ?.trim()
                                            .orEmpty()
                                if (rid <= 0 || title.isBlank() || relType.isBlank()) return@mapNotNull null
                                val pic = node.get("main_picture")?.takeIf { it.isJsonObject }?.asJsonObject
                                val cover =
                                    pic
                                        ?.get("large")
                                        ?.takeIf { !it.isJsonNull }
                                        ?.asString
                                        ?.takeIf { it.isNotBlank() }
                                        ?: pic
                                            ?.get(
                                                "medium",
                                            )?.takeIf { !it.isJsonNull }
                                            ?.asString
                                            ?.takeIf { it.isNotBlank() }
                                PublicRelation(
                                    id = rid,
                                    title = title,
                                    relationType = relType,
                                    isManga = isManga,
                                    coverUrl = cover,
                                    siteUrl = "https://myanimelist.net/$pathPrefix/$rid",
                                )
                            }
                        }

                        val relations =
                            (parseRelations("related_anime", false) + parseRelations("related_manga", true))
                                .distinctBy { Triple(it.id, it.isManga, it.relationType) }
                                .take(20)

                        val recommendations =
                            obj
                                .get("recommendations")
                                ?.takeIf { it.isJsonArray }
                                ?.asJsonArray
                                ?.mapNotNull { el ->
                                    val item = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                                    val node =
                                        item.get("node")?.takeIf { it.isJsonObject }?.asJsonObject
                                            ?: return@mapNotNull null
                                    val rid = node.get("id")?.takeIf { !it.isJsonNull }?.asInt ?: return@mapNotNull null
                                    val title = node
                                        .get("title")
                                        ?.takeIf { !it.isJsonNull }
                                        ?.asString
                                        ?.trim()
                                        .orEmpty()
                                    if (rid <= 0 || title.isBlank()) return@mapNotNull null
                                    val numRec = item.get("num_recommendations")?.takeIf { !it.isJsonNull }?.asInt ?: 0
                                    val pic = node.get("main_picture")?.takeIf { it.isJsonObject }?.asJsonObject
                                    val cover =
                                        pic
                                            ?.get(
                                                "large",
                                            )?.takeIf { !it.isJsonNull }
                                            ?.asString
                                            ?.takeIf { it.isNotBlank() }
                                            ?: pic
                                                ?.get(
                                                    "medium",
                                                )?.takeIf { !it.isJsonNull }
                                                ?.asString
                                                ?.takeIf { it.isNotBlank() }
                                    PublicRecommendation(
                                        id = rid,
                                        title = title,
                                        numRecommendations = numRec,
                                        coverUrl = cover,
                                        siteUrl = "https://myanimelist.net/anime/$rid",
                                    )
                                }?.sortedByDescending { it.numRecommendations }
                                ?.distinctBy { it.id }
                                ?.take(10)
                                .orEmpty()

                        val statusDist =
                            obj
                                .get("statistics")
                                ?.takeIf { it.isJsonObject }
                                ?.asJsonObject
                                ?.get("status")
                                ?.takeIf { it.isJsonObject }
                                ?.asJsonObject
                                ?.let { st ->
                                    fun parseCount(field: String): Int =
                                        st
                                            .get(field)
                                            ?.takeIf { !it.isJsonNull }
                                            ?.let { el ->
                                                runCatching { el.asInt }.getOrNull()
                                                    ?: el.asString.toIntOrNull()
                                            }
                                            ?: 0
                                    listOf(
                                        "CURRENT" to parseCount("watching"),
                                        "COMPLETED" to parseCount("completed"),
                                        "PLANNING" to parseCount("plan_to_watch"),
                                        "PAUSED" to parseCount("on_hold"),
                                        "DROPPED" to parseCount("dropped"),
                                    ).filter { it.second > 0 }
                                        .map { PublicStatusBucket(status = it.first, amount = it.second) }
                                }.orEmpty()

                        PublicAnimeInfo(
                            malId = malId,
                            score = score,
                            rank = rank,
                            popularity = popularity,
                            members = members,
                            scoringUsers = scoringUsers,
                            source = source,
                            rating = rating,
                            nsfw = nsfw,
                            background = background,
                            relations = relations,
                            recommendations = recommendations,
                            statusDistribution = statusDist,
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }

        private val malStatusAsString =
            arrayOf(
                "watching",
                "completed",
                "on_hold",
                "dropped",
                "plan_to_watch",
            )

        enum class MalStatusType(
            val value: Int,
        ) {
            Watching(0),
            Completed(1),
            OnHold(2),
            Dropped(3),
            PlanToWatch(4),
            None(-1),
            ;

            fun toApiString(): String? = if (value in malStatusAsString.indices) malStatusAsString[value] else null

            companion object {
                fun fromApiString(s: String?): MalStatusType =
                    when (s) {
                        "watching" -> Watching
                        "completed" -> Completed
                        "on_hold" -> OnHold
                        "dropped" -> Dropped
                        "plan_to_watch" -> PlanToWatch
                        else -> None
                    }

                fun fromSync(type: SyncWatchType?): MalStatusType =
                    when (type) {
                        null, SyncWatchType.NONE -> None
                        SyncWatchType.WATCHING -> Watching
                        SyncWatchType.COMPLETED -> Completed
                        SyncWatchType.ONHOLD -> OnHold
                        SyncWatchType.DROPPED -> Dropped
                        SyncWatchType.PLANTOWATCH -> PlanToWatch
                    }
            }

            fun toSync(): SyncWatchType = SyncWatchType.fromInternalId(value)
        }

        data class MalPicture(
            val medium: String? = null,
            val large: String? = null,
        )

        data class MalAltTitles(
            val en: String? = null,
            val ja: String? = null,
            val synonyms: List<String>? = null,
        )

        data class MalListStatus(
            val status: String? = null,
            val score: Int? = null,
            val num_episodes_watched: Int? = null,
            val is_rewatching: Boolean? = null,
            val start_date: String? = null,
            val finish_date: String? = null,
            val priority: Int? = null,
            val num_times_rewatched: Int? = null,
            val rewatch_value: Int? = null,
            val tags: List<String>? = null,
            val comments: String? = null,
            val updated_at: String? = null,
        )

        data class MalNamed(
            val id: Int? = null,
            val name: String? = null,
        )

        data class MalNode(
            val id: Int = 0,
            val title: String? = null,
            val main_picture: MalPicture? = null,
            val alternative_titles: MalAltTitles? = null,
            val num_episodes: Int? = null,
            val start_date: String? = null,
            val mean: Double? = null,
            val synopsis: String? = null,
            val my_list_status: MalListStatus? = null,
            val media_type: String? = null,
            val genres: List<MalNamed>? = null,
            val studios: List<MalNamed>? = null,
            val average_episode_duration: Int? = null,
        )

        data class MalListItem(
            val node: MalNode? = null,
            val list_status: MalListStatus? = null,
        )

        data class MalPaging(
            val next: String? = null,
        )

        data class MalListResponse(
            val data: List<MalListItem>? = null,
            val paging: MalPaging? = null,
        )

        data class MalSearchResponse(
            val data: List<MalListItem>? = null,
        )

        data class ResponseToken(
            val access_token: String? = null,
            val refresh_token: String? = null,
            val expires_in: Long? = null,
        )

        data class Payload(
            val state: String,
            val codeVerifier: String,
        )
    }

    private fun utcFormat(pattern: String) =
        SimpleDateFormat(pattern, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }

    private fun parseTime(value: String?): Long? =
        value?.let { v -> runCatching { utcFormat("yyyy-MM-dd'T'HH:mm:ssXXX").parse(v)?.time?.div(1000L) }.getOrNull() }

    private fun parseRelease(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        val pattern =
            when (value.length) {
                4 -> "yyyy"
                7 -> "yyyy-MM"
                else -> "yyyy-MM-dd"
            }
        return runCatching { utcFormat(pattern).parse(value)?.time }.getOrNull()
    }

    private suspend fun getJson(
        token: String?,
        url: String,
        fetchPolicy: MalFetchPolicy = MalFetchPolicy.NETWORK_FIRST,
    ): String = MalClient.get(url = url, token = token, fetchPolicy = fetchPolicy)

    private suspend fun tokenRequest(body: RequestBody): ResponseToken =
        withContext(Dispatchers.IO) {
            val request =
                Request
                    .Builder()
                    .url("$mainUrl/v1/oauth2/token")
                    .post(body)
                    .build()
            http.newCall(request).execute().use { r ->
                val text = r.body.string()
                if (!r.isSuccessful) throw HttpException(r.code)
                gson.fromJson(text, ResponseToken::class.java)
            }
        }

    private fun toToken(
        t: ResponseToken,
        fallbackRefresh: String? = null,
    ): AuthToken {
        val access = t.access_token ?: throw IllegalStateException(AppStrings.get(R.string.str_token_is_empty))
        val expires = t.expires_in ?: 0L
        return AuthToken(
            accessToken = access,
            refreshToken = t.refresh_token ?: fallbackRefresh,
            accessTokenLifetime = unixTime() + expires,
        )
    }

    private fun MalNode.synonymList(): List<String> =
        listOfNotNull(alternative_titles?.en, alternative_titles?.ja).filter { it.isNotBlank() } +
            alternative_titles?.synonyms.orEmpty()

    private fun MalListStatus.toSync(max: Int?): SyncStatus {
        val st = MalStatusType.fromApiString(status)
        return SyncStatus(
            status = st.toSync().takeIf { it != SyncWatchType.NONE },
            score = score,
            watchedEpisodes = num_episodes_watched,
            maxEpisodes = max,
            startDate = start_date,
            finishDate = finish_date,
            isRewatching = is_rewatching,
            rewatchCount = num_times_rewatched,
            rewatchValue = rewatch_value,
            priority = priority,
            tags = tags,
            comments = comments,
        )
    }

    private fun MalNode.toLibraryItem(listStatus: MalListStatus?): LibraryItem {
        val st = MalStatusType.fromApiString(listStatus?.status)
        return LibraryItem(
            name = title.orEmpty(),
            url = "$mainUrl/anime/$id",
            syncId = id.toString(),
            status = st.toSync(),
            episodesCompleted = listStatus?.num_episodes_watched,
            episodesTotal = num_episodes?.takeIf { it > 0 },
            personalRating = listStatus?.score?.takeIf { it > 0 },
            lastUpdatedUnixTime = parseTime(listStatus?.updated_at),
            posterUrl = main_picture?.large ?: main_picture?.medium,
            releaseDate = parseRelease(start_date),
            synonyms = synonymList(),
            startDate = listStatus?.start_date,
            finishDate = listStatus?.finish_date,
            mediaType = media_type,
            genres = genres?.mapNotNull { it.name },
            studios = studios?.mapNotNull { it.name },
            durationSeconds = average_episode_duration?.takeIf { it > 0 },
            rewatching = listStatus?.is_rewatching == true,
            rewatchCount = listStatus?.num_times_rewatched ?: 0,
        )
    }

    override fun loginRequest(): AuthLoginPage? {
        val codeVerifier = AuthAPI.generateCodeVerifier()
        val state = AuthAPI.generateCodeVerifier().take(32)

        val url =
            "$mainUrl/v1/oauth2/authorize"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("response_type", "code")
                .addQueryParameter("client_id", CLIENT_ID)
                .addQueryParameter("redirect_uri", REDIRECT_URI)
                .addQueryParameter("code_challenge", codeVerifier)
                .addQueryParameter("code_challenge_method", "plain")
                .addQueryParameter("state", state)
                .build()
                .toString()
        return AuthLoginPage(
            url = url,
            payload = gson.toJson(Payload(state, codeVerifier)),
        )
    }

    override suspend fun login(
        redirectUrl: String,
        payload: String?,
    ): AuthToken? {
        val saved =
            payload?.let {
                runCatching { gson.fromJson(it, Payload::class.java) }.getOrNull()
            } ?: return null
        val uri = android.net.Uri.parse(redirectUrl)
        val state = uri.getQueryParameter("state")
        if (state == null || state != saved.state) return null
        val code = uri.getQueryParameter("code") ?: return null
        val body =
            FormBody
                .Builder()
                .add("client_id", CLIENT_ID)
                .add("grant_type", "authorization_code")
                .add("code", code)
                .add("redirect_uri", REDIRECT_URI)
                .add("code_verifier", saved.codeVerifier)
                .build()
        return toToken(tokenRequest(body))
    }

    override suspend fun refreshToken(token: AuthToken): AuthToken? {
        val refresh = token.refreshToken ?: return null
        val body =
            FormBody
                .Builder()
                .add("client_id", CLIENT_ID)
                .add("grant_type", "refresh_token")
                .add("refresh_token", refresh)
                .build()
        return toToken(tokenRequest(body), refresh)
    }

    suspend fun profile(auth: AuthData?): MalUser {
        val url =
            "$API/users/@me"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("fields", "anime_statistics,gender,time_zone,is_supporter")
                .build()
        return gson.fromJson(getJson(auth?.token?.accessToken, url.toString()), MalUser::class.java)
    }

    override suspend fun user(token: AuthToken?): AuthUser? {
        val url = "$API/users/@me".toHttpUrl()
        val u = gson.fromJson(getJson(token?.accessToken, url.toString()), MalUser::class.java)
        return AuthUser(
            name = u.name,
            id = u.id?.toInt() ?: return null,
            profilePicture = u.picture,
        )
    }

    suspend fun history(username: String): List<ProfileHistoryItem> =
        withContext(Dispatchers.IO) {
            val url =
                "$mainUrl/history"
                    .toHttpUrl()
                    .newBuilder()
                    .addPathSegment(username)
                    .addPathSegment("anime")
                    .build()
            val request =
                Request
                    .Builder()
                    .url(url)
                    .header("User-Agent", HISTORY_USER_AGENT)
                    .header("Accept", "text/html,application/xhtml+xml")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw HttpException(response.code)
                MalHistoryParser.parse(response.body.string())
            }
        }

    override suspend fun search(
        auth: AuthData?,
        query: String,
    ): List<SyncSearchResult>? {
        val cleaned = query.trim().take(64).trim()
        if (cleaned.length < MAL_MIN_SEARCH_LEN) return emptyList()
        val url =
            "$API/anime"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("q", cleaned)
                .addQueryParameter("limit", MAL_MAX_SEARCH_LIMIT.toString())
                .addQueryParameter("fields", "alternative_titles,main_picture,media_type,start_date,num_episodes")
                .addQueryParameter("nsfw", "true")
                .build()
        val res = gson.fromJson(getJson(auth?.token?.accessToken, url.toString()), MalSearchResponse::class.java)
        return res.data.orEmpty().mapNotNull { it.node }.map { n ->
            SyncSearchResult(
                name = n.title.orEmpty(),
                syncId = n.id.toString(),
                url = "$mainUrl/anime/${n.id}",
                posterUrl = n.main_picture?.large ?: n.main_picture?.medium,
                synonyms = n.synonymList(),
                type = n.media_type,
                year = n.start_date
                    ?.take(4)
                    ?.toIntOrNull()
                    ?.takeIf { it in 1900..2100 },
                episodes = n.num_episodes?.takeIf { it > 0 },
            )
        }
    }

    override suspend fun load(
        auth: AuthData?,
        id: String,
    ): SyncResult? {
        val url =
            "$API/anime/$id"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("fields", ANIME_FIELDS)
                .build()
        val n = gson.fromJson(getJson(auth?.token?.accessToken, url.toString()), MalNode::class.java) ?: return null
        val total = n.num_episodes?.takeIf { it > 0 }
        return SyncResult(
            id = n.id.toString(),
            title = n.title,
            totalEpisodes = total,
            synonyms = n.synonymList(),
            posterUrl = n.main_picture?.large ?: n.main_picture?.medium,
            publicScore = n.mean,
            synopsis = n.synopsis,
            myStatus = n.my_list_status?.toSync(total),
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
        val malStatus = MalStatusType.fromSync(newStatus.status)
        val body =
            FormBody
                .Builder()
                .apply {
                    malStatus.toApiString()?.let { add("status", it) }
                    newStatus.score?.let { add("score", it.toString()) }
                    newStatus.watchedEpisodes?.let { add("num_watched_episodes", it.toString()) }
                    newStatus.startDate?.let { add("start_date", it) }
                    newStatus.finishDate?.let { add("finish_date", it) }
                    newStatus.isRewatching?.let { add("is_rewatching", it.toString()) }
                    newStatus.rewatchCount?.let { add("num_times_rewatched", it.toString()) }
                    newStatus.rewatchValue?.let { add("rewatch_value", it.toString()) }
                    newStatus.priority?.let { add("priority", it.toString()) }
                    newStatus.tags?.let { add("tags", it.joinToString(",")) }
                    newStatus.comments?.let { add("comments", it) }
                }.build()
        MalClient.mutate(
            url = "$API/anime/$id/my_list_status",
            method = "PATCH",
            token = auth?.token?.accessToken,
            body = body,
            invalidateSubstrings = listOf("/anime/$id", "/users/@me"),
        )
        return true
    }

    override suspend fun removeStatus(
        auth: AuthData?,
        id: String,
    ): Boolean {
        try {
            MalClient.mutate(
                url = "$API/anime/$id/my_list_status",
                method = "DELETE",
                token = auth?.token?.accessToken,
                invalidateSubstrings = listOf("/anime/$id", "/users/@me"),
            )
        } catch (e: HttpException) {
            if (e.code != 404) throw e
        }
        return true
    }

    override suspend fun library(auth: AuthData?): LibraryMetadata? {
        val token = auth?.token?.accessToken ?: return null
        val items = ArrayList<LibraryItem>()

        var url: String =
            "$API/users/@me/animelist"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("fields", LIBRARY_FIELDS)
                .addQueryParameter("sort", "list_updated_at")
                .addQueryParameter("nsfw", "true")
                .addQueryParameter("limit", MAL_LIBRARY_PAGE_LIMIT.toString())
                .build()
                .toString()
        var pages = 0
        while (true) {
            val page = gson.fromJson(getJson(token, url), MalListResponse::class.java)
            page.data.orEmpty().forEach { d ->
                d.node?.let { items.add(it.toLibraryItem(d.list_status ?: it.my_list_status)) }
            }
            url = page.paging?.next?.takeIf { it.startsWith("https://api.myanimelist.net/") } ?: break
            if (++pages >= 200) break
        }
        val grouped = items.groupBy { it.status }
        val lists =
            SyncWatchType.entries
                .filter { it != SyncWatchType.NONE && it in supportedWatchTypes }
                .map { LibraryList(it.label, it, grouped[it].orEmpty()) }
        return LibraryMetadata(lists, ListSorting.entries.toSet())
    }
}
