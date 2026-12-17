package com.uwu.animex.sync.anilist

import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName
import android.content.Context
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.cache.JsonDiskCache
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.data.tracker.ListStat
import com.uwu.animex.sync.SyncWatchType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private val ANILIST_JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

private val aniListPublicHttp by lazy {
    NetworkModule.client
        .newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
}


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


internal data class AniTitle(
    val romaji: String? = null,
    val english: String? = null,
    val native: String? = null,
)

internal data class AniCover(
    val large: String? = null,
    val extraLarge: String? = null,
)

internal data class AniEntry(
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

internal data class AniDate(
    val year: Int? = null,
    val month: Int? = null,
    val day: Int? = null,
)

internal data class AniMedia(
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

internal data class AniPage(
    val media: List<AniMedia>? = null,
)

internal data class AniData(
    val Viewer: AniViewer? = null,
    val Page: AniPage? = null,
    val Media: AniMedia? = null,
    val SaveMediaListEntry: AniEntry? = null,
    val DeleteMediaListEntry: AniDeleted? = null,
)

internal data class AniViewer(
    val id: Int = 0,
    val name: String? = null,
    val avatar: AniCover? = null,
    val mediaListOptions: AniMediaListOptions? = null,
)

internal data class AniMediaListOptions(
    val scoreFormat: String? = null,
    val animeList: AniTypeOptions? = null,
)

internal data class AniTypeOptions(
    val advancedScoringEnabled: Boolean? = null,
    val advancedScoring: List<String>? = null,
    val customLists: List<String>? = null,
)

internal data class AniDeleted(
    val deleted: Boolean = false,
)

internal data class AniEnvelope(
    val data: AniData? = null,
    val errors: List<AniError>? = null,
)

internal data class AniError(
    val message: String? = null,
)

internal data class OAuthPayload(
    val state: String,
)


internal fun AniDate?.toIso(): String? {
    val y = this?.year?.takeIf { it > 0 } ?: return null
    val m = month?.takeIf { it > 0 } ?: return "%04d".format(y)
    val d = day?.takeIf { it > 0 } ?: return "%04d-%02d".format(y, m)
    return "%04d-%02d-%02d".format(y, m, d)
}

internal fun String?.toFuzzyInput(): JsonObject? {
    val parts = this?.split("-")?.mapNotNull { it.toIntOrNull() } ?: return null
    if (parts.size != 3 || parts[0] <= 0) return null
    return JsonObject().apply {
        addProperty("year", parts[0])
        addProperty("month", parts[1])
        addProperty("day", parts[2])
    }
}

internal fun String?.toFuzzyOrClear(): JsonObject {
    val parts = this?.split("-")?.mapNotNull { it.toIntOrNull() }.orEmpty()
    return JsonObject().apply {
        val names = listOf("year", "month", "day")
        names.forEachIndexed { index, name ->
            val value = parts.getOrNull(index)?.takeIf { parts[0] > 0 }
            if (value == null) add(name, JsonNull.INSTANCE) else addProperty(name, value)
        }
    }
}

internal fun watchType(status: String?): SyncWatchType? =
    when (status) {
        "CURRENT", "REPEATING" -> SyncWatchType.WATCHING
        "COMPLETED" -> SyncWatchType.COMPLETED
        "PAUSED" -> SyncWatchType.ONHOLD
        "DROPPED" -> SyncWatchType.DROPPED
        "PLANNING" -> SyncWatchType.PLANTOWATCH
        else -> null
    }

internal fun listStatus(status: SyncWatchType?): String? =
    when (status) {
        SyncWatchType.WATCHING -> "CURRENT"
        SyncWatchType.COMPLETED -> "COMPLETED"
        SyncWatchType.ONHOLD -> "PAUSED"
        SyncWatchType.DROPPED -> "DROPPED"
        SyncWatchType.PLANTOWATCH -> "PLANNING"
        else -> null
    }


internal fun JsonObject.obj(key: String): JsonObject? = get(key)?.takeIf { it.isJsonObject }?.asJsonObject

internal fun JsonObject.list(key: String): List<JsonObject> =
    get(key)
        ?.takeIf { it.isJsonArray }
        ?.asJsonArray
        ?.mapNotNull { e -> e.takeIf { it.isJsonObject }?.asJsonObject }
        .orEmpty()

internal fun JsonObject.str(key: String): String? =
    get(key)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asString }.getOrNull() }

internal fun JsonObject.int(key: String): Int =
    get(key)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asInt }.getOrNull() } ?: 0

internal fun JsonObject.dbl(key: String): Double =
    get(key)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asDouble }.getOrNull() } ?: 0.0

internal fun JsonObject.toStat(keyField: String) =
    ListStat(str(keyField), int("count"), int("minutesWatched"), dbl("meanScore"))


internal fun JsonObject.fuzzyDate(key: String): String? {
    val d = obj(key) ?: return null
    val y = d.int("year").takeIf { it > 0 } ?: return null
    val m = d.int("month").takeIf { it > 0 } ?: return "%04d".format(y)
    val day = d.int("day").takeIf { it > 0 } ?: return "%04d-%02d".format(y, m)
    return "%04d-%02d-%02d".format(y, m, day)
}

internal fun JsonObject.fuzzyEpoch(key: String): Long? {
    val d = obj(key) ?: return null
    val y = d.int("year").takeIf { it > 0 } ?: return null
    val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
    cal.clear()
    cal.set(y, (d.int("month").takeIf { it > 0 } ?: 1) - 1, d.int("day").takeIf { it > 0 } ?: 1)
    return cal.timeInMillis
}


private val aniListPublicCache =
    TtlCache<String, AniListApi.Companion.PublicAnimeInfo>(
        maxEntries = 128,
        ttlMs = 30 * 60 * 1000L,
    )
private val aniListPublicDisk = JsonDiskCache(dirName = "anilist_public_cache", maxFiles = 256)
private val aniListPublicInflight =
    ConcurrentHashMap<String, CompletableDeferred<AniListApi.Companion.PublicAnimeInfo?>>()

fun initAniListPublicCache(context: Context) {
    aniListPublicDisk.init(context)
}

fun trimAniListPublicCache() {
    aniListPublicDisk.trim(CachePolicy.ttlMs(CacheKind.DETAIL))
}

fun clearAniListPublicCache() {
    aniListPublicCache.clear()
    aniListPublicDisk.clear()
}

internal suspend fun fetchAniListPublicInfo(
    aniId: Int?,
    malId: Int?,
): AniListApi.Companion.PublicAnimeInfo? {
    val key =
        when {
            aniId != null && aniId > 0 -> "ani:$aniId"
            malId != null && malId > 0 -> "mal:$malId"
            else -> return null
        }
    aniListPublicCache.get(key)?.let { return it }
    val diskTtl = CachePolicy.ttlMs(CacheKind.DETAIL)
    aniListPublicDisk
        .read<AniListApi.Companion.PublicAnimeInfo>(
            key = key,
            type = AniListApi.Companion.PublicAnimeInfo::class.java,
            ttlMs = diskTtl,
        )?.let { cached ->
            aniListPublicCache.put(key, cached)
            cached.aniId?.takeIf { it > 0 }?.let { aniListPublicCache.put("ani:$it", cached) }
            cached.malId?.takeIf { it > 0 }?.let { aniListPublicCache.put("mal:$it", cached) }
            return cached
        }
    aniListPublicInflight[key]?.let { return it.await() }
    val created = CompletableDeferred<AniListApi.Companion.PublicAnimeInfo?>()
    val existing = aniListPublicInflight.putIfAbsent(key, created)
    if (existing != null) return existing.await()
    return try {
        val info = fetchAniListPublicInfoNetwork(aniId, malId)
        if (info != null) {
            info.aniId?.takeIf { it > 0 }?.let { aniListPublicCache.put("ani:$it", info) }
            info.malId?.takeIf { it > 0 }?.let { aniListPublicCache.put("mal:$it", info) }
            aniListPublicCache.put(key, info)
            aniListPublicDisk.write(key, info)
            info.aniId?.takeIf { it > 0 }?.let { k ->
                if ("ani:$k" != key) aniListPublicDisk.write("ani:$k", info)
            }
            info.malId?.takeIf { it > 0 }?.let { k ->
                if ("mal:$k" != key) aniListPublicDisk.write("mal:$k", info)
            }
        }
        created.complete(info)
        info
    } catch (e: CancellationException) {
        created.complete(null)
        throw e
    } catch (_: Exception) {
        created.complete(null)
        null
    } finally {
        aniListPublicInflight.remove(key, created)
    }
}

private suspend fun fetchAniListPublicInfoNetwork(
    aniId: Int?,
    malId: Int?,
): AniListApi.Companion.PublicAnimeInfo? =
    withContext(Dispatchers.IO) {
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
                    .url("https://graphql.anilist.co")
                    .header("Accept", "application/json")
                    .post(payload.toString().toRequestBody(ANILIST_JSON_MEDIA))
                    .build()
            var attempt = 0
            var response = aniListPublicHttp.newCall(req).execute()
            while (response.code == 429 && attempt < 2) {
                val waitSec = (response.header("Retry-After")?.toLongOrNull() ?: 2L).coerceIn(1L, 10L)
                response.close()
                attempt++
                delay(waitSec * 1_000L)
                response = aniListPublicHttp.newCall(req).execute()
            }
            response.use { r ->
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

                val tags = mutableListOf<AniListApi.Companion.PublicTag>()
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
                            tags.add(AniListApi.Companion.PublicTag(name = name, rank = rank))
                        }
                    }
                }
                val topTags = tags.sortedByDescending { it.rank }.take(10)

                val staffList = mutableListOf<AniListApi.Companion.PublicStaff>()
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
                            staffList.add(AniListApi.Companion.PublicStaff(name = full, role = role))
                        }
                    }
                }
                val topStaff = staffList.distinctBy { it.name to it.role }.take(6)

                val extLinks = mutableListOf<AniListApi.Companion.PublicExternalLink>()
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
                            extLinks.add(AniListApi.Companion.PublicExternalLink(site = site, url = url))
                        }
                    }
                }
                val topLinks = extLinks.distinctBy { it.url }.take(6)

                AniListApi.Companion.PublicAnimeInfo(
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
