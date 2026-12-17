package com.uwu.animex.sync.anilist

import android.net.Uri
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName
import com.uwu.animex.R
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.core.security.Secrets
import com.uwu.animex.data.anilist.AniFavorite
import com.uwu.animex.data.anilist.AniListUser
import com.uwu.animex.data.history.HISTORY_TODAY
import com.uwu.animex.data.history.ProfileHistoryItem
import com.uwu.animex.data.history.historyGroup
import com.uwu.animex.data.history.historyTimeId
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.tracker.ListRank
import com.uwu.animex.data.tracker.ListRankings
import com.uwu.animex.data.tracker.ListStat
import com.uwu.animex.data.tracker.ListStats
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
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class AniListEditOptions(
    val scoreFormat: String = "POINT_100",
    val advancedScoringEnabled: Boolean = false,
    val advancedScoring: List<String> = emptyList(),
    val customLists: List<String> = emptyList(),
) {
    fun scoreToTen(value: Double): Int = aniScoreToTen(scoreFormat, value)
}

data class AniListEditEntry(
    val status: String? = null,
    val score: Double? = null,
    val progress: Int? = null,
    val startedAt: String? = null,
    val completedAt: String? = null,
    val repeat: Int? = null,
    val priority: Int? = null,
    val isPrivate: Boolean? = null,
    val hiddenFromStatusLists: Boolean? = null,
    val notes: String? = null,
    val advancedScores: Map<String, Double> = emptyMap(),
    val customLists: Set<String> = emptySet(),
)

data class AniListEditData(
    val mediaId: Int,
    val totalEpisodes: Int?,
    val entry: AniListEditEntry?,
    val options: AniListEditOptions,
)

data class AniListEditUpdate(
    val status: String?,
    val score: Double?,
    val progress: Int?,
    val startedAt: String?,
    val completedAt: String?,
    val repeat: Int?,
    val priority: Int?,
    val isPrivate: Boolean?,
    val hiddenFromStatusLists: Boolean?,
    val notes: String?,
    val advancedScores: List<Double>?,
    val customLists: List<String>?,
)

fun aniScoreToTen(
    format: String?,
    value: Double,
): Int {
    val scaled =
        when (format ?: "POINT_100") {
            "POINT_10_DECIMAL", "POINT_10" -> value
            "POINT_5" -> value * 2
            "POINT_3" -> value * (10.0 / 3.0)
            else -> value / 10.0
        }
    return scaled.roundToInt().coerceIn(0, 10)
}

internal fun isAniListOAuthStateValid(
    expectedState: String?,
    returnedState: String?,
): Boolean = expectedState != null && returnedState == expectedState

class AniListApi : SyncAPI() {
    override val name = "AniList"
    override val idPrefix = "anilist"
    override val redirectUrlIdentifier: String? = "anilist-auth"
    override val mainUrl = "https://anilist.co"

    override val supportedWatchTypes = setOf(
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
        private const val API = "https://graphql.anilist.co"
        private const val LIST_CHUNK_SIZE = 500
        private const val MAX_CHUNKS = 40
        private const val FAVORITE_PAGE_SIZE = 25
        private const val MAX_FAVORITE_PAGES = 40
        private val JSON = "application/json; charset=utf-8".toMediaType()

        private val publicHttp by lazy {
            NetworkModule.client
                .newBuilder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()
        }

        data class PublicTag(
            val name: String,
            val rank: Int,
        )

        data class PublicStaff(
            val name: String,
            val role: String,
        )

        data class PublicExternalLink(
            val site: String,
            val url: String,
        )

        data class PublicAnimeInfo(
            val aniId: Int? = null,
            val malId: Int? = null,
            val score: Int? = null,
            val rank: Int? = null,
            val popularityRank: Int? = null,
            val members: Int? = null,
            val source: String? = null,
            val tags: List<PublicTag> = emptyList(),
            val staff: List<PublicStaff> = emptyList(),
            val externalLinks: List<PublicExternalLink> = emptyList(),
        )

        suspend fun fetchPublicInfo(
            aniId: Int?,
            malId: Int?,
        ): PublicAnimeInfo? =
            withContext(Dispatchers.IO) {
                if ((aniId == null || aniId <= 0) && (malId == null || malId <= 0)) return@withContext null
                try {
                    val fields =
                        "id idMal averageScore meanScore popularity source " +
                            "rankings { rank type allTime } " +
                            "tags { name rank isMediaSpoiler isGeneralSpoiler } " +
                            "staff(sort: [RELEVANCE, ID], perPage: 6) { edges { role node { name { full } } } } " +
                            "externalLinks { site url type }"
                    val query =
                        if (aniId != null && aniId > 0) {
                            "query(\$id: Int) { Media(id: \$id, type: ANIME) { $fields } }"
                        } else {
                            "query(\$idMal: Int) { Media(idMal: \$idMal, type: ANIME) { $fields } }"
                        }
                    val vars = JsonObject()
                    if (aniId != null && aniId > 0) {
                        vars.addProperty("id", aniId)
                    } else if (malId != null && malId > 0) {
                        vars.addProperty("idMal", malId)
                    }
                    val payload =
                        JsonObject().apply {
                            addProperty("query", query)
                            add("variables", vars)
                        }
                    val req =
                        Request
                            .Builder()
                            .url(API)
                            .header("Accept", "application/json")
                            .post(payload.toString().toRequestBody(JSON))
                            .build()
                    publicHttp.newCall(req).execute().use { r ->
                        if (!r.isSuccessful) return@withContext null
                        val rootEl = JsonParser.parseString(r.body.string())
                        val dataEl = if (rootEl.isJsonObject) rootEl.asJsonObject.get("data") else null
                        val mediaEl = if (dataEl != null && dataEl.isJsonObject) dataEl.asJsonObject.get("Media") else null
                        val media =
                            if (mediaEl != null && mediaEl.isJsonObject) {
                                mediaEl.asJsonObject
                            } else {
                                return@withContext null
                            }
                        val resolvedAni = media.get("id")?.takeIf { !it.isJsonNull }?.asInt?.takeIf { it > 0 }
                        val resolvedMal = media.get("idMal")?.takeIf { !it.isJsonNull }?.asInt?.takeIf { it > 0 }
                        val avg = media.get("averageScore")?.takeIf { !it.isJsonNull }?.asInt?.takeIf { it > 0 }
                        val mean = media.get("meanScore")?.takeIf { !it.isJsonNull }?.asInt?.takeIf { it > 0 }
                        val members = media.get("popularity")?.takeIf { !it.isJsonNull }?.asInt?.takeIf { it > 0 }
                        val source = media.get("source")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }

                        var ratedRank: Int? = null
                        var popRank: Int? = null
                        val rankingsEl = media.get("rankings")
                        if (rankingsEl != null && rankingsEl.isJsonArray) {
                            for (el in rankingsEl.asJsonArray) {
                                if (!el.isJsonObject) continue
                                val ro = el.asJsonObject
                                val allTime = ro.get("allTime")?.takeIf { !it.isJsonNull }?.asBoolean == true
                                if (!allTime) continue
                                val rType = ro.get("type")?.takeIf { !it.isJsonNull }?.asString
                                val rVal = ro.get("rank")?.takeIf { !it.isJsonNull }?.asInt?.takeIf { it > 0 }
                                if (rType == "RATED" && ratedRank == null) ratedRank = rVal
                                if (rType == "POPULAR" && popRank == null) popRank = rVal
                            }
                        }

                        val tags = mutableListOf<PublicTag>()
                        val tagsEl = media.get("tags")
                        if (tagsEl != null && tagsEl.isJsonArray) {
                            for (el in tagsEl.asJsonArray) {
                                if (!el.isJsonObject) continue
                                val to = el.asJsonObject
                                val mediaSpoiler = to.get("isMediaSpoiler")?.takeIf { !it.isJsonNull }?.asBoolean == true
                                val genSpoiler = to.get("isGeneralSpoiler")?.takeIf { !it.isJsonNull }?.asBoolean == true
                                if (mediaSpoiler || genSpoiler) continue
                                val name = to.get("name")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                                val rank = to.get("rank")?.takeIf { !it.isJsonNull }?.asInt ?: 0
                                if (name.isNotBlank() && rank > 0) {
                                    tags.add(PublicTag(name = name, rank = rank))
                                }
                            }
                        }
                        val topTags = tags.sortedByDescending { it.rank }.take(10)

                        val staffList = mutableListOf<PublicStaff>()
                        val staffEl = media.get("staff")
                        val edgesEl = if (staffEl != null && staffEl.isJsonObject) staffEl.asJsonObject.get("edges") else null
                        if (edgesEl != null && edgesEl.isJsonArray) {
                            for (el in edgesEl.asJsonArray) {
                                if (!el.isJsonObject) continue
                                val eo = el.asJsonObject
                                val role = eo.get("role")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                                val nodeEl = eo.get("node")
                                val nameEl = if (nodeEl != null && nodeEl.isJsonObject) nodeEl.asJsonObject.get("name") else null
                                val full =
                                    if (nameEl != null && nameEl.isJsonObject) {
                                        nameEl.asJsonObject.get("full")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                                    } else {
                                        ""
                                    }
                                if (full.isNotBlank() && role.isNotBlank()) {
                                    staffList.add(PublicStaff(name = full, role = role))
                                }
                            }
                        }
                        val topStaff = staffList.distinctBy { it.name to it.role }.take(6)

                        val extLinks = mutableListOf<PublicExternalLink>()
                        val linksEl = media.get("externalLinks")
                        if (linksEl != null && linksEl.isJsonArray) {
                            for (el in linksEl.asJsonArray) {
                                if (!el.isJsonObject) continue
                                val lo = el.asJsonObject
                                val lType = lo.get("type")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
                                if (lType != "INFO" && lType != "SOCIAL") continue
                                val site = lo.get("site")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                                val url = lo.get("url")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                                if (site.isNotBlank() && (url.startsWith("https://") || url.startsWith("http://"))) {
                                    extLinks.add(PublicExternalLink(site = site, url = url))
                                }
                            }
                        }
                        val topLinks = extLinks.distinctBy { it.url }.take(6)

                        PublicAnimeInfo(
                            aniId = resolvedAni,
                            malId = resolvedMal,
                            score = avg ?: mean,
                            rank = ratedRank,
                            popularityRank = popRank,
                            members = members,
                            source = source,
                            tags = topTags,
                            staff = topStaff,
                            externalLinks = topLinks,
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
    }

    private val gson = Gson()
    private val http = NetworkModule.client
        .newBuilder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private data class AniTitle(
        val romaji: String? = null,
        val english: String? = null,
        val native: String? = null,
    )

    private data class AniCover(
        val large: String? = null,
        val extraLarge: String? = null,
    )

    private data class AniEntry(
        val id: Int? = null,
        val status: String? = null,
        val score: Double? = null,
        val progress: Int? = null,
        val repeat: Int? = null,
        val notes: String? = null,
        val startedAt: AniDate? = null,
        val completedAt: AniDate? = null,
        val priority: Int? = null,
        @SerializedName("private") val isPrivate: Boolean? = null,
        val hiddenFromStatusLists: Boolean? = null,
        val advancedScores: Map<String, Double>? = null,
        val customLists: Map<String, Boolean>? = null,
    )

    private data class AniDate(
        val year: Int? = null,
        val month: Int? = null,
        val day: Int? = null,
    )

    private data class AniMedia(
        val id: Int = 0,
        val idMal: Int? = null,
        val title: AniTitle? = null,
        val episodes: Int? = null,
        val averageScore: Int? = null,
        val description: String? = null,
        val coverImage: AniCover? = null,
        val mediaListEntry: AniEntry? = null,
        val format: String? = null,
        val seasonYear: Int? = null,
        val startDate: AniDate? = null,
    )

    private data class AniPage(
        val media: List<AniMedia>? = null,
    )

    private data class AniData(
        val Viewer: AniViewer? = null,
        val Page: AniPage? = null,
        val Media: AniMedia? = null,
        val SaveMediaListEntry: AniEntry? = null,
        val DeleteMediaListEntry: AniDeleted? = null,
    )

    private data class AniViewer(
        val id: Int = 0,
        val name: String? = null,
        val avatar: AniCover? = null,
        val mediaListOptions: AniMediaListOptions? = null,
    )

    private data class AniMediaListOptions(
        val scoreFormat: String? = null,
        val animeList: AniTypeOptions? = null,
    )

    private data class AniTypeOptions(
        val advancedScoringEnabled: Boolean? = null,
        val advancedScoring: List<String>? = null,
        val customLists: List<String>? = null,
    )

    private data class AniDeleted(
        val deleted: Boolean = false,
    )

    private data class AniEnvelope(
        val data: AniData? = null,
        val errors: List<AniError>? = null,
    )

    private data class AniError(
        val message: String? = null,
    )

    private data class OAuthPayload(
        val state: String,
    )

    @Volatile private var scoreFormat: String? = null

    private fun scoreToUi(score: Double?): Int? = score?.let { aniScoreToTen(scoreFormat, it) }

    private fun displayTitle(media: AniMedia): String =
        media.title?.english?.takeIf { it.isNotBlank() }
            ?: media.title?.romaji?.takeIf { it.isNotBlank() }
            ?: media.title?.native.orEmpty()

    private fun AniMedia.toResult(): SyncResult {
        mediaListEntry?.id?.let { entryIds[id] = it }
        return buildResult()
    }

    private fun AniMedia.buildResult(): SyncResult =
        SyncResult(
            id = id.toString(),
            title = displayTitle(this),
            totalEpisodes = episodes?.takeIf { it > 0 },
            synonyms = listOfNotNull(title?.romaji, title?.english, title?.native).distinct(),
            posterUrl = coverImage?.extraLarge ?: coverImage?.large,
            publicScore = averageScore?.toDouble(),
            synopsis = description,
            myStatus = mediaListEntry?.let { entry ->
                SyncStatus(
                    status = watchType(entry.status),
                    score = scoreToUi(entry.score),
                    watchedEpisodes = entry.progress,
                    maxEpisodes = episodes?.takeIf { it > 0 },
                    startDate = entry.startedAt.toIso(),
                    finishDate = entry.completedAt.toIso(),
                    isRewatching = entry.status == "REPEATING",
                    rewatchCount = entry.repeat,
                    comments = entry.notes,
                )
            },
        )

    private fun AniDate?.toIso(): String? {
        val y = this?.year?.takeIf { it > 0 } ?: return null
        val m = month?.takeIf { it > 0 } ?: return "%04d".format(y)
        val d = day?.takeIf { it > 0 } ?: return "%04d-%02d".format(y, m)
        return "%04d-%02d-%02d".format(y, m, d)
    }

    private fun String?.toFuzzyInput(): JsonObject? {
        val parts = this?.split("-")?.mapNotNull { it.toIntOrNull() } ?: return null
        if (parts.size != 3 || parts[0] <= 0) return null
        return JsonObject().apply {
            addProperty("year", parts[0])
            addProperty("month", parts[1])
            addProperty("day", parts[2])
        }
    }

    private fun String?.toFuzzyOrClear(): JsonObject {
        val parts = this?.split("-")?.mapNotNull { it.toIntOrNull() }.orEmpty()
        return JsonObject().apply {
            val names = listOf("year", "month", "day")
            names.forEachIndexed { index, name ->
                val value = parts.getOrNull(index)?.takeIf { parts[0] > 0 }
                if (value == null) add(name, JsonNull.INSTANCE) else addProperty(name, value)
            }
        }
    }

    private fun watchType(status: String?): SyncWatchType? =
        when (status) {
            "CURRENT", "REPEATING" -> SyncWatchType.WATCHING
            "COMPLETED" -> SyncWatchType.COMPLETED
            "PAUSED" -> SyncWatchType.ONHOLD
            "DROPPED" -> SyncWatchType.DROPPED
            "PLANNING" -> SyncWatchType.PLANTOWATCH
            else -> null
        }

    private fun listStatus(status: SyncWatchType?): String? =
        when (status) {
            SyncWatchType.WATCHING -> "CURRENT"
            SyncWatchType.COMPLETED -> "COMPLETED"
            SyncWatchType.ONHOLD -> "PAUSED"
            SyncWatchType.DROPPED -> "DROPPED"
            SyncWatchType.PLANTOWATCH -> "PLANNING"
            else -> null
        }

    override fun loginRequest(): AuthLoginPage? {
        if (CLIENT_ID.isBlank()) return null
        val state = AuthAPI.generateCodeVerifier().take(32)
        val url = "https://anilist.co/api/v2/oauth/authorize"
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

    private suspend fun executeWithRetry(
        request: Request,
        retrySafe: Boolean,
    ): okhttp3.Response {
        var attempt = 0
        var response = http.newCall(request).execute()
        while (retrySafe && response.code == 429 && attempt < 2) {
            val wait = (response.header("Retry-After")?.toLongOrNull() ?: 2L).coerceIn(1L, 15L)
            response.close()
            attempt++
            delay(wait * 1000L)
            response = http.newCall(request).execute()
        }
        return response
    }

    private suspend fun graph(
        query: String,
        variables: JsonObject = JsonObject(),
        token: String? = null,
    ): AniData =
        withContext(Dispatchers.IO) {
            val requestJson = JsonObject().apply {
                addProperty("query", query)
                add("variables", variables)
            }
            val request = Request
                .Builder()
                .url(API)
                .header("Accept", "application/json")
                .apply { if (!token.isNullOrBlank()) header("Authorization", "Bearer $token") }
                .post(requestJson.toString().toRequestBody(JSON))
                .build()
            executeWithRetry(
                request,
                retrySafe = query.trimStart().startsWith("query", ignoreCase = true),
            ).use { response ->
                val body = response.body.string()
                if (!response.isSuccessful) throw HttpException(response.code)
                val envelope = gson.fromJson(body, AniEnvelope::class.java)
                envelope.errors
                    ?.firstOrNull()
                    ?.message
                    ?.let { throw IllegalStateException(it) }
                envelope.data ?: throw IllegalStateException(AppStrings.get(R.string.str_empty_anilist_response))
            }
        }

    private val entryIds = java.util.concurrent.ConcurrentHashMap<Int, Int>()

    private fun variableInt(value: Int): JsonObject = JsonObject().apply { addProperty("id", value) }

    private suspend fun viewer(token: String?): AniViewer? =
        graph("query { Viewer { id name avatar { large } mediaListOptions { scoreFormat } } }", token = token).Viewer

    override suspend fun user(token: AuthToken?): AuthUser? {
        val viewer = viewer(token?.accessToken) ?: return null
        scoreFormat = viewer.mediaListOptions?.scoreFormat ?: "POINT_100"
        return AuthUser(viewer.name, viewer.id, viewer.avatar?.large)
    }

    private fun JsonObject.obj(key: String): JsonObject? = get(key)?.takeIf { it.isJsonObject }?.asJsonObject

    private fun JsonObject.list(key: String): List<JsonObject> =
        get(key)
            ?.takeIf { it.isJsonArray }
            ?.asJsonArray
            ?.mapNotNull { e -> e.takeIf { it.isJsonObject }?.asJsonObject }
            .orEmpty()

    private fun JsonObject.str(key: String): String? =
        get(key)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asString }.getOrNull() }

    private fun JsonObject.int(key: String): Int =
        get(key)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asInt }.getOrNull() } ?: 0

    private fun JsonObject.dbl(key: String): Double =
        get(key)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asDouble }.getOrNull() } ?: 0.0

    private fun JsonObject.toStat(keyField: String) =
        ListStat(str(keyField), int("count"), int("minutesWatched"), dbl("meanScore"))

    private suspend fun graphData(
        query: String,
        token: String?,
        variables: JsonObject = JsonObject(),
    ): JsonObject =
        withContext(Dispatchers.IO) {
            val requestJson = JsonObject().apply {
                addProperty("query", query)
                add("variables", variables)
            }
            val request = Request
                .Builder()
                .url(API)
                .header("Accept", "application/json")
                .apply { if (!token.isNullOrBlank()) header("Authorization", "Bearer $token") }
                .post(requestJson.toString().toRequestBody(JSON))
                .build()
            executeWithRetry(
                request,
                retrySafe = query.trimStart().startsWith("query", ignoreCase = true),
            ).use { response ->
                val body = response.body.string()
                if (!response.isSuccessful) throw HttpException(response.code)
                val root = gson.fromJson(body, JsonObject::class.java)
                root
                    .list("errors")
                    .firstOrNull()
                    ?.str("message")
                    ?.let { throw IllegalStateException(it) }
                root.obj("data") ?: throw IllegalStateException(AppStrings.get(R.string.str_empty_anilist_response))
            }
        }

    private fun overviewQuery(): String {
        fun dist(
            field: String,
            key: String,
        ) = "$field { $key count minutesWatched meanScore }"
        return "query { Viewer { id name avatar { large } createdAt statistics { anime { " +
            "count episodesWatched minutesWatched meanScore standardDeviation " +
            dist("scores(sort: MEAN_SCORE)", "score") + " " +
            dist("lengths", "length") + " " +
            dist("formats", "format") + " " +
            dist("statuses", "status") + " " +
            dist("countries", "country") + " " +
            dist("releaseYears", "releaseYear") + " " +
            dist("startYears", "startYear") +
            " } } } }"
    }

    private fun rankingsQuery(): String {
        val sorts = listOf("C" to "COUNT_DESC", "T" to "PROGRESS_DESC", "S" to "MEAN_SCORE_DESC")

        fun ranked(
            field: String,
            inner: String,
        ) = sorts.joinToString(" ") { (suffix, sort) ->
            "$field$suffix: $field(sort: $sort, limit: 10) { $inner count minutesWatched meanScore }"
        }
        val person = "name { userPreferred } image { medium }"
        return "query { Viewer { statistics { anime { " +
            ranked("genres", "genre") + " " +
            ranked("tags", "tag { name }") + " " +
            ranked("studios", "studio { name }") + " " +
            ranked("staff", "staff { $person }") + " " +
            ranked("voiceActors", "voiceActor { $person }") +
            " } } } }"
    }

    private suspend fun totalAnimeRewatches(
        userId: Int,
        token: String?,
    ): Int {
        var chunk = 1
        var total = 0
        val seenEntryIds = HashSet<Int>()

        val query =
            "query(\$userId: Int, \$chunk: Int, \$perChunk: Int) { " +
                "MediaListCollection(userId: \$userId, type: ANIME, " +
                "sort: UPDATED_TIME_DESC, chunk: \$chunk, perChunk: \$perChunk) { " +
                "hasNextChunk lists { entries { id repeat } } } }"
        while (true) {
            val vars =
                JsonObject().apply {
                    addProperty("userId", userId)
                    addProperty("chunk", chunk)
                    addProperty("perChunk", LIST_CHUNK_SIZE)
                }
            val collection =
                graphData(query, token, vars).obj("MediaListCollection")
                    ?: throw IllegalStateException(AppStrings.get(R.string.str_anilist_list_data_is_empty))

            collection
                .list("lists")
                .flatMap { it.list("entries") }
                .forEach { entry ->
                    val entryId = entry.int("id")
                    if (entryId > 0 && seenEntryIds.add(entryId)) {
                        total += entry.int("repeat")
                    }
                }

            val hasNext =
                collection
                    .get("hasNextChunk")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asBoolean == true
            if (!hasNext || chunk >= MAX_CHUNKS) break
            chunk++
        }

        return total
    }

    private fun JsonObject.toRank(kind: String): ListRank {
        val nested = obj(kind)
        val name =
            when (kind) {
                "genre" -> str("genre")
                "tag", "studio" -> nested?.str("name")
                else -> nested?.obj("name")?.str("userPreferred")
            }
        return ListRank(
            name = name,
            image = nested?.obj("image")?.str("medium"),
            count = int("count"),
            minutes = int("minutesWatched"),
            meanScore = dbl("meanScore"),
        )
    }

    private fun JsonObject.rankings(
        field: String,
        kind: String,
    ): AniListRankingsHolder {
        fun by(suffix: String) = list("$field$suffix").map { it.toRank(kind) }
        return AniListRankingsHolder(by("C"), by("T"), by("S"))
    }

    private class AniListRankingsHolder(
        val c: List<ListRank>,
        val t: List<ListRank>,
        val s: List<ListRank>,
    ) {
        fun toModel() = ListRankings(byCount = c, byTime = t, byScore = s)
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
                        graphData(rankingsQuery(), token).obj("Viewer")?.obj("statistics")?.obj("anime")
                    }.getOrNull()
                }
            val viewer =
                graphData(overviewQuery(), token).obj("Viewer")
                    ?: throw IllegalStateException(AppStrings.get(R.string.str_empty_anilist_response))
            val rewatchJob = async { runCatching { totalAnimeRewatches(viewer.int("id"), token) }.getOrNull() }
            val anime = viewer.obj("statistics")?.obj("anime")
            val rankings = rankingsJob.await()
            val totalRewatches = rewatchJob.await() ?: previous?.totalRewatches

            fun dist(
                field: String,
                key: String,
            ) = anime?.list(field).orEmpty().map { it.toStat(key) }

            val statuses = dist("statuses", "status")
            AniListUser(
                id = viewer.int("id"),
                name = viewer.str("name"),
                avatar = viewer.obj("avatar")?.str("large"),
                createdAt = viewer.get("createdAt")?.takeIf { it.isJsonPrimitive }?.asLong,
                stats =
                    ListStats(
                        count = anime?.int("count") ?: 0,
                        episodes = anime?.int("episodesWatched") ?: 0,
                        totalRewatches = totalRewatches,
                        minutes = anime?.int("minutesWatched") ?: 0,
                        plannedMinutes = statuses.firstOrNull { it.key == "PLANNING" }?.minutes ?: 0,
                        meanScore = anime?.dbl("meanScore") ?: 0.0,
                        standardDeviation = anime?.dbl("standardDeviation") ?: 0.0,
                        scores =
                            dist("scores", "score")
                                .filter { it.key != null }
                                .sortedBy { it.key?.toDoubleOrNull() ?: 0.0 },
                        lengths = dist("lengths", "length").sortedBy { lengthOrder(it.key) },
                        statuses = statuses.filter { it.key != null },
                        formats = dist("formats", "format").filter { it.key != null },
                        countries = dist("countries", "country").filter { it.key != null },
                        releaseYears =
                            dist("releaseYears", "releaseYear")
                                .filter { it.key != null }
                                .sortedByDescending { it.key?.toIntOrNull() ?: 0 },
                        startYears =
                            dist("startYears", "startYear")
                                .filter { it.key != null }
                                .sortedByDescending { it.key?.toIntOrNull() ?: 0 },
                        genres = rankings?.rankings("genres", "genre")?.toModel() ?: previous?.genres ?: ListRankings(),
                        tags = rankings?.rankings("tags", "tag")?.toModel() ?: previous?.tags ?: ListRankings(),
                        studios =
                            rankings?.rankings("studios", "studio")?.toModel() ?: previous?.studios ?: ListRankings(),
                        staff = rankings?.rankings("staff", "staff")?.toModel() ?: previous?.staff ?: ListRankings(),
                        voiceActors =
                            rankings?.rankings("voiceActors", "voiceActor")?.toModel()
                                ?: previous?.voiceActors
                                ?: ListRankings(),
                    ),
            )
        }
    }

    override suspend fun search(
        auth: AuthData?,
        query: String,
    ): List<SyncSearchResult>? {
        val gql =
            "query(\$search: String) { Page(page: 1, perPage: 25) { media(search: \$search, type: ANIME) { " +
                "id format episodes seasonYear startDate { year } title { romaji english native } " +
                "coverImage { large extraLarge } } } }"
        val vars = JsonObject().apply { addProperty("search", query.take(64)) }
        return graph(gql, vars, auth?.token?.accessToken).Page?.media.orEmpty().map { media ->
            SyncSearchResult(
                name = displayTitle(media),
                syncId = media.id.toString(),
                url = "$mainUrl/anime/${media.id}",
                posterUrl = media.coverImage?.extraLarge ?: media.coverImage?.large,
                synonyms = listOfNotNull(media.title?.romaji, media.title?.english, media.title?.native).distinct(),
                type = media.format,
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
            scoreFormat = viewer(auth.token.accessToken)?.mediaListOptions?.scoreFormat ?: "POINT_100"
        }
        val gql =
            "query(\$id: Int) { Media(id: \$id, type: ANIME) { id idMal episodes averageScore description(asHtml: " +
                "false) title { romaji english native } coverImage { large extraLarge } mediaListEntry { id status score " +
                "progress repeat notes startedAt { year month day } completedAt { year month day } } } }"
        val data = graph(gql, variableInt(id.toIntOrNull() ?: return null), auth?.token?.accessToken)
        return data.Media?.toResult()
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

        val mutation = "mutation(\$mediaId: Int, \$status: MediaListStatus, \$progress: Int, \$scoreRaw: Int, " +
            "\$repeat: Int, \$notes: String, \$startedAt: FuzzyDateInput, \$completedAt: FuzzyDateInput) { " +
            "SaveMediaListEntry(mediaId: \$mediaId, status: \$status, progress: \$progress, scoreRaw: \$scoreRaw, " +
            "repeat: \$repeat, notes: \$notes, startedAt: \$startedAt, completedAt: \$completedAt) { id status " +
            "progress score } }"
        val mediaId = id.toIntOrNull() ?: return false
        val vars = JsonObject().apply {
            addProperty("mediaId", mediaId)
            newStatus.status?.let { status ->
                addProperty(
                    "status",
                    if (newStatus.isRewatching == true &&
                        (status == SyncWatchType.WATCHING || status == SyncWatchType.COMPLETED)
                    ) {
                        "REPEATING"
                    } else {
                        listStatus(status)
                    },
                )
            }
            newStatus.watchedEpisodes?.let { addProperty("progress", it) }
            newStatus.score?.let { addProperty("scoreRaw", it.coerceIn(0, 10) * 10) }
            newStatus.rewatchCount?.let { addProperty("repeat", it) }
            newStatus.comments?.let { addProperty("notes", it) }
            newStatus.startDate.toFuzzyInput()?.let { add("startedAt", it) }
            newStatus.finishDate.toFuzzyInput()?.let { add("completedAt", it) }
        }
        return graph(mutation, vars, auth?.token?.accessToken).SaveMediaListEntry != null
    }

    private val editEntryFields =
        "id status score progress repeat priority private hiddenFromStatusLists notes " +
            "advancedScores customLists startedAt { year month day } completedAt { year month day }"
    private val viewerOptionsFields =
        "Viewer { mediaListOptions { scoreFormat animeList { advancedScoringEnabled advancedScoring customLists } } }"

    suspend fun editData(
        auth: AuthData?,
        id: Int,
    ): AniListEditData? {
        val gql = "query(\$id: Int) { $viewerOptionsFields " +
            "Media(id: \$id, type: ANIME) { id episodes mediaListEntry { $editEntryFields } } }"
        return buildEditData(graph(gql, variableInt(id), auth?.token?.accessToken))
    }

    suspend fun loadWithEdit(
        auth: AuthData?,
        id: Int,
    ): Pair<SyncResult, AniListEditData>? {
        val gql = "query(\$id: Int) { $viewerOptionsFields " +
            "Media(id: \$id, type: ANIME) { id idMal episodes averageScore description(asHtml: false) " +
            "title { romaji english native } coverImage { large extraLarge } mediaListEntry { $editEntryFields } } }"
        val data = graph(gql, variableInt(id), auth?.token?.accessToken)
        val edit = buildEditData(data) ?: return null
        val result = data.Media?.toResult() ?: return null
        return result to edit
    }

    private fun buildEditData(data: AniData): AniListEditData? {
        val media = data.Media ?: return null
        val listOptions = data.Viewer?.mediaListOptions
        val format = listOptions?.scoreFormat ?: "POINT_100"
        scoreFormat = format
        val anime = listOptions?.animeList
        val entry = media.mediaListEntry
        return AniListEditData(
            mediaId = media.id,
            totalEpisodes = media.episodes?.takeIf { it > 0 },
            entry =
                entry?.let {
                    AniListEditEntry(
                        status = it.status,
                        score = it.score,
                        progress = it.progress,
                        startedAt = it.startedAt.toIso(),
                        completedAt = it.completedAt.toIso(),
                        repeat = it.repeat,
                        priority = it.priority,
                        isPrivate = it.isPrivate,
                        hiddenFromStatusLists = it.hiddenFromStatusLists,
                        notes = it.notes,
                        advancedScores = it.advancedScores.orEmpty(),
                        customLists = it.customLists
                            .orEmpty()
                            .filterValues { on -> on }
                            .keys,
                    )
                },
            options =
                AniListEditOptions(
                    scoreFormat = format,
                    advancedScoringEnabled = anime?.advancedScoringEnabled == true,
                    advancedScoring = anime?.advancedScoring.orEmpty(),
                    customLists = (anime?.customLists.orEmpty() + entry?.customLists?.keys.orEmpty()).distinct(),
                ),
        )
    }

    suspend fun saveEntry(
        auth: AuthData?,
        id: Int,
        update: AniListEditUpdate,
    ): Boolean {
        val mutation = "mutation(\$mediaId: Int, \$status: MediaListStatus, \$score: Float, \$progress: Int, " +
            "\$startedAt: FuzzyDateInput, \$completedAt: FuzzyDateInput, \$repeat: Int, \$priority: Int, " +
            "\$private: Boolean, \$hiddenFromStatusLists: Boolean, \$notes: String, \$advancedScores: [Float], " +
            "\$customLists: [String]) { SaveMediaListEntry(mediaId: \$mediaId, status: \$status, score: \$score, " +
            "progress: \$progress, startedAt: \$startedAt, completedAt: \$completedAt, repeat: \$repeat, " +
            "priority: \$priority, private: \$private, hiddenFromStatusLists: \$hiddenFromStatusLists, notes: " +
            "\$notes, advancedScores: \$advancedScores, customLists: \$customLists) { id status progress score } " +
            "}"
        val vars = JsonObject().apply {
            addProperty("mediaId", id)
            update.status?.let { addProperty("status", it) }
            update.score?.let { addProperty("score", it) }
            update.progress?.let { addProperty("progress", it) }
            add("startedAt", update.startedAt.toFuzzyOrClear())
            add("completedAt", update.completedAt.toFuzzyOrClear())
            update.repeat?.let { addProperty("repeat", it) }
            update.priority?.let { addProperty("priority", it) }
            update.isPrivate?.let { addProperty("private", it) }
            update.hiddenFromStatusLists?.let { addProperty("hiddenFromStatusLists", it) }
            update.notes?.let { addProperty("notes", it) }
            update.advancedScores?.let { list -> add("advancedScores", JsonArray().apply { list.forEach { add(it) } }) }
            update.customLists?.let { list -> add("customLists", JsonArray().apply { list.forEach { add(it) } }) }
        }
        return graph(mutation, vars, auth?.token?.accessToken).SaveMediaListEntry != null
    }

    override suspend fun removeStatus(
        auth: AuthData?,
        id: String,
    ): Boolean {
        val mediaId = id.toIntOrNull() ?: return false
        val token = auth?.token?.accessToken
        val mutation = "mutation(\$id: Int) { DeleteMediaListEntry(id: \$id) { deleted } }"
        val cached = entryIds[mediaId]
        if (cached != null) {
            val done =
                runCatching {
                    graph(mutation, variableInt(cached), token).DeleteMediaListEntry?.deleted == true
                }.getOrDefault(false)
            if (done) {
                entryIds.remove(mediaId)
                return true
            }
        }
        val query = "query(\$id: Int) { Media(id: \$id, type: ANIME) { mediaListEntry { id } } }"
        val entryId = graph(query, variableInt(mediaId), token).Media?.mediaListEntry?.id
        entryIds.remove(mediaId)
        if (entryId == null) return true
        return graph(mutation, variableInt(entryId), token).DeleteMediaListEntry?.deleted == true
    }

    suspend fun history(auth: AuthData?): List<ProfileHistoryItem> {
        val token = auth?.token?.accessToken ?: return emptyList()
        val userId = auth.user.id
        val query =
            "query(\$userId: Int) { Page(page: 1, perPage: 50) { activities(userId: \$userId, type: MEDIA_LIST, sort: ID_DESC) { " +
                "... on ListActivity { id status progress createdAt media { id type title { romaji english native } } } } } }"
        val vars = JsonObject().apply { addProperty("userId", userId) }
        return graphData(query, token, vars)
            .obj("Page")
            ?.list("activities")
            .orEmpty()
            .mapNotNull { a ->
                val media = a.obj("media") ?: return@mapNotNull null
                if (media.str("type") != "ANIME") return@mapNotNull null
                val mediaId = media.int("id").takeIf { it > 0 } ?: return@mapNotNull null
                val title = media.obj("title")
                val name =
                    title?.str("romaji")?.takeIf { it.isNotBlank() }
                        ?: title?.str("english")?.takeIf { it.isNotBlank() }
                        ?: title?.str("native").orEmpty()
                val status = a.str("status").orEmpty()
                val progress = a.str("progress")?.takeIf { it.isNotBlank() }

                val action =
                    if (progress != null && status.contains("episode", ignoreCase = true)) {
                        "ep. $progress"
                    } else {
                        listOfNotNull(status.replaceFirstChar { it.uppercase() }.takeIf { it.isNotBlank() }, progress)
                            .joinToString(" ")
                            .ifBlank { AppStrings.get(R.string.str_updated) }
                    }
                val epoch = a.get("createdAt")?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L
                ProfileHistoryItem(
                    key = "${a.int("id")}",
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
        val query =
            "query(\$userId: Int, \$page: Int, \$perPage: Int) { " +
                "User(id: \$userId) { favourites { anime(page: \$page, perPage: \$perPage) { " +
                "pageInfo { hasNextPage } nodes { id title { romaji english native } synonyms " +
                "coverImage { large extraLarge } } } } } }"
        var page = 1
        while (page <= MAX_FAVORITE_PAGES) {
            val vars =
                JsonObject().apply {
                    addProperty("userId", userId)
                    addProperty("page", page)
                    addProperty("perPage", FAVORITE_PAGE_SIZE)
                }
            val anime = graphData(query, token, vars).obj("User")?.obj("favourites")?.obj("anime")
            anime?.list("nodes").orEmpty().forEach { node ->
                val id = node.int("id").takeIf { it > 0 } ?: return@forEach
                if (!seen.add(id)) return@forEach
                val title = node.obj("title")
                val romaji = title?.str("romaji")
                val english = title?.str("english")
                val native = title?.str("native")
                val cover = node.obj("coverImage")
                out.add(
                    AniFavorite(
                        id = id,
                        name =
                            romaji?.takeIf { it.isNotBlank() }
                                ?: english?.takeIf { it.isNotBlank() }
                                ?: native.orEmpty(),
                        posterUrl = cover?.str("extraLarge") ?: cover?.str("large"),
                        synonyms =
                            (
                                listOfNotNull(romaji, english, native) +
                                    (
                                        node
                                            .get("synonyms")
                                            ?.takeIf { it.isJsonArray }
                                            ?.asJsonArray
                                            ?.mapNotNull { e -> e.takeIf { it.isJsonPrimitive }?.asString }
                                            .orEmpty()
                                    )
                            ).distinct(),
                    ),
                )
            }
            val hasNext =
                anime
                    ?.obj("pageInfo")
                    ?.get("hasNextPage")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asBoolean == true
            if (!hasNext) break
            page++
        }
        return out
    }

    suspend fun isFavourite(
        auth: AuthData?,
        id: Int,
    ): Boolean =
        graphData(
            "query(\$id: Int) { Media(id: \$id, type: ANIME) { isFavourite } }",
            auth?.token?.accessToken,
            variableInt(id),
        ).obj("Media")
            ?.get("isFavourite")
            ?.takeIf { it.isJsonPrimitive }
            ?.asBoolean == true

    suspend fun setFavourite(
        auth: AuthData?,
        id: Int,
        favorite: Boolean,
    ): Boolean {
        if (isFavourite(auth, id) == favorite) return true
        val vars = JsonObject().apply { addProperty("animeId", id) }
        graphData(
            "mutation(\$animeId: Int) { ToggleFavourite(animeId: \$animeId) { anime { pageInfo { currentPage } } } }",
            auth?.token?.accessToken,
            vars,
        )
        return true
    }

    private fun JsonObject.fuzzyDate(key: String): String? {
        val d = obj(key) ?: return null
        val y = d.int("year").takeIf { it > 0 } ?: return null
        val m = d.int("month").takeIf { it > 0 } ?: return "%04d".format(y)
        val day = d.int("day").takeIf { it > 0 } ?: return "%04d-%02d".format(y, m)
        return "%04d-%02d-%02d".format(y, m, day)
    }

    private fun JsonObject.fuzzyEpoch(key: String): Long? {
        val d = obj(key) ?: return null
        val y = d.int("year").takeIf { it > 0 } ?: return null
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        cal.clear()
        cal.set(y, (d.int("month").takeIf { it > 0 } ?: 1) - 1, d.int("day").takeIf { it > 0 } ?: 1)
        return cal.timeInMillis
    }

    override suspend fun library(auth: AuthData?): LibraryMetadata? {
        val token = auth?.token?.accessToken ?: return null
        val userId = auth.user.id
        val date = "{ year month day }"
        val seen = HashSet<String>()
        val items = ArrayList<LibraryItem>()

        val query =
            "query(\$userId: Int, \$chunk: Int, \$perChunk: Int) { " +
                "MediaListCollection(userId: \$userId, type: ANIME, sort: UPDATED_TIME_DESC, " +
                "chunk: \$chunk, perChunk: \$perChunk) { hasNextChunk lists { isCustomList entries { " +
                "id status score(format: POINT_10) progress repeat updatedAt startedAt $date completedAt $date " +
                "media { id idMal episodes title { romaji english native } synonyms " +
                "coverImage { large extraLarge } startDate $date } } } } }"
        var chunk = 1
        while (true) {
            val vars =
                JsonObject().apply {
                    addProperty("userId", userId)
                    addProperty("chunk", chunk)
                    addProperty("perChunk", LIST_CHUNK_SIZE)
                }
            val collection = graphData(query, token, vars).obj("MediaListCollection")
            val lists =
                collection
                    ?.list("lists")
                    .orEmpty()
                    .filter { it.get("isCustomList")?.takeIf { v -> v.isJsonPrimitive }?.asBoolean != true }
            lists.flatMap { it.list("entries") }.forEach { e ->
                val media = e.obj("media") ?: return@forEach
                val id = media.int("id").takeIf { it > 0 } ?: return@forEach
                val type = watchType(e.str("status")) ?: return@forEach
                if (!seen.add(id.toString())) return@forEach
                e.int("id").takeIf { it > 0 }?.let { entryIds[id] = it }
                val title = media.obj("title")
                val romaji = title?.str("romaji")
                val english = title?.str("english")
                val native = title?.str("native")
                val cover = media.obj("coverImage")
                items.add(
                    LibraryItem(
                        name =
                            romaji?.takeIf { it.isNotBlank() }
                                ?: english?.takeIf { it.isNotBlank() }
                                ?: native.orEmpty(),
                        url = "$mainUrl/anime/$id",
                        syncId = id.toString(),
                        status = type,
                        episodesCompleted = e.int("progress"),
                        episodesTotal = media.int("episodes").takeIf { it > 0 },
                        personalRating = e.dbl("score").roundToInt().takeIf { it > 0 },
                        lastUpdatedUnixTime = e.get("updatedAt")?.takeIf { it.isJsonPrimitive }?.asLong,
                        posterUrl = cover?.str("extraLarge") ?: cover?.str("large"),
                        releaseDate = media.fuzzyEpoch("startDate"),
                        synonyms =
                            (
                                listOfNotNull(romaji, english, native) +
                                    media
                                        .get("synonyms")
                                        ?.takeIf { it.isJsonArray }
                                        ?.asJsonArray
                                        ?.mapNotNull { it.takeIf { x -> x.isJsonPrimitive }?.asString }
                                        .orEmpty()
                            ).distinct(),
                        startDate = e.fuzzyDate("startedAt"),
                        finishDate = e.fuzzyDate("completedAt"),
                        crossMalId = media.int("idMal").takeIf { it > 0 },
                        rewatching = e.str("status") == "REPEATING",
                        rewatchCount = e.int("repeat"),
                    ),
                )
            }
            val hasNext = collection?.get("hasNextChunk")?.takeIf { it.isJsonPrimitive }?.asBoolean == true
            if (!hasNext || chunk >= MAX_CHUNKS) break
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
