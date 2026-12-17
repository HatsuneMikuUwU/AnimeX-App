package com.uwu.animex.sync.anilist

import android.content.Context
import com.apollographql.apollo.api.Optional
import com.apollographql.cache.normalized.FetchPolicy
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.cache.JsonDiskCache
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.graphql.GetPublicAnimeByIdQuery
import com.uwu.animex.graphql.GetPublicAnimeByMalIdQuery
import com.uwu.animex.graphql.fragment.FuzzyDateFields
import com.uwu.animex.graphql.fragment.MediaTitleFields
import com.uwu.animex.graphql.fragment.PublicMediaFields
import com.uwu.animex.graphql.type.ExternalLinkType
import com.uwu.animex.graphql.type.FuzzyDateInput
import com.uwu.animex.graphql.type.MediaListStatus
import com.uwu.animex.graphql.type.MediaRankType
import com.uwu.animex.sync.SyncWatchType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import java.util.concurrent.ConcurrentHashMap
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

internal data class OAuthPayload(
    val state: String,
)

internal fun MediaTitleFields?.displayEnglishFirst(): String =
    this?.english?.takeIf { it.isNotBlank() }
        ?: this?.romaji?.takeIf { it.isNotBlank() }
        ?: this?.native.orEmpty()

internal fun MediaTitleFields?.displayRomajiFirst(): String =
    this?.romaji?.takeIf { it.isNotBlank() }
        ?: this?.english?.takeIf { it.isNotBlank() }
        ?: this?.native.orEmpty()

internal fun MediaTitleFields?.allTitles(): List<String> =
    listOfNotNull(this?.romaji, this?.english, this?.native).distinct()

internal fun FuzzyDateFields?.toIso(): String? {
    val y = this?.year?.takeIf { it > 0 } ?: return null
    val m = month?.takeIf { it > 0 } ?: return "%04d".format(y)
    val d = day?.takeIf { it > 0 } ?: return "%04d-%02d".format(y, m)
    return "%04d-%02d-%02d".format(y, m, d)
}

internal fun FuzzyDateFields?.toUtcEpochMs(): Long? {
    val y = this?.year?.takeIf { it > 0 } ?: return null
    val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
    cal.clear()
    cal.set(y, (month?.takeIf { it > 0 } ?: 1) - 1, day?.takeIf { it > 0 } ?: 1)
    return cal.timeInMillis
}

internal fun String?.toFuzzyInput(): FuzzyDateInput? {
    val parts = this?.split("-")?.mapNotNull { it.toIntOrNull() } ?: return null
    if (parts.size != 3 || parts[0] <= 0) return null
    return FuzzyDateInput(
        year = Optional.present(parts[0]),
        month = Optional.present(parts[1]),
        day = Optional.present(parts[2]),
    )
}

internal fun String?.toFuzzyOrClear(): FuzzyDateInput {
    val parts = this?.split("-")?.mapNotNull { it.toIntOrNull() }.orEmpty()
    val valid = parts.firstOrNull()?.let { it > 0 } == true
    return FuzzyDateInput(
        year = Optional.present(if (valid) parts.getOrNull(0) else null),
        month = Optional.present(if (valid) parts.getOrNull(1) else null),
        day = Optional.present(if (valid) parts.getOrNull(2) else null),
    )
}

internal fun watchType(status: MediaListStatus?): SyncWatchType? =
    when (status) {
        MediaListStatus.CURRENT, MediaListStatus.REPEATING -> SyncWatchType.WATCHING
        MediaListStatus.COMPLETED -> SyncWatchType.COMPLETED
        MediaListStatus.PAUSED -> SyncWatchType.ONHOLD
        MediaListStatus.DROPPED -> SyncWatchType.DROPPED
        MediaListStatus.PLANNING -> SyncWatchType.PLANTOWATCH
        else -> null
    }

internal fun listStatusEnum(status: SyncWatchType?): MediaListStatus? =
    when (status) {
        SyncWatchType.WATCHING -> MediaListStatus.CURRENT
        SyncWatchType.COMPLETED -> MediaListStatus.COMPLETED
        SyncWatchType.ONHOLD -> MediaListStatus.PAUSED
        SyncWatchType.DROPPED -> MediaListStatus.DROPPED
        SyncWatchType.PLANTOWATCH -> MediaListStatus.PLANNING
        else -> null
    }

internal fun parseAdvancedScores(raw: Any?): Map<String, Double> {
    val map = raw as? Map<*, *> ?: return emptyMap()
    val out = LinkedHashMap<String, Double>(map.size)
    for ((k, v) in map) {
        val key = k as? String ?: continue
        val num = (v as? Number)?.toDouble() ?: continue
        out[key] = num
    }
    return out
}

internal fun parseCustomListsMap(raw: Any?): Map<String, Boolean> {
    val map = raw as? Map<*, *> ?: return emptyMap()
    val out = LinkedHashMap<String, Boolean>(map.size)
    for ((k, v) in map) {
        val key = k as? String ?: continue
        val flag = v as? Boolean ?: continue
        out[key] = flag
    }
    return out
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
): AniListApi.Companion.PublicAnimeInfo? {
    val fields: PublicMediaFields =
        when {
            aniId != null && aniId > 0 ->
                AniListApolloClient
                    .queryOrNull(
                        GetPublicAnimeByIdQuery(id = Optional.present(aniId)),
                        fetchPolicy = FetchPolicy.CacheFirst,
                    )?.Media
                    ?.publicMediaFields

            malId != null && malId > 0 ->
                AniListApolloClient
                    .queryOrNull(
                        GetPublicAnimeByMalIdQuery(idMal = Optional.present(malId)),
                        fetchPolicy = FetchPolicy.CacheFirst,
                    )?.Media
                    ?.publicMediaFields

            else -> null
        } ?: return null

    val resolvedAni = fields.id.takeIf { it > 0 }
    val resolvedMal = fields.idMal?.takeIf { it > 0 }
    val avg = fields.weightedScore?.takeIf { it > 0 }
    val mean = fields.meanScore?.takeIf { it > 0 }
    val members = fields.popularity?.takeIf { it > 0 }
    val source = fields.source?.rawValue?.takeIf { it.isNotBlank() && it != "UNKNOWN__" }

    var ratedRank: Int? = null
    var popRank: Int? = null
    for (ranking in fields.rankings.orEmpty()) {
        if (ranking == null || ranking.allTime != true) continue
        val rankVal = ranking.rank.takeIf { it > 0 } ?: continue
        if (ranking.type == MediaRankType.RATED && ratedRank == null) ratedRank = rankVal
        if (ranking.type == MediaRankType.POPULAR && popRank == null) popRank = rankVal
    }

    val topTags =
        fields.tags
            .orEmpty()
            .filterNotNull()
            .filter { it.isMediaSpoiler != true && it.isGeneralSpoiler != true }
            .mapNotNull { tag ->
                val name = tag.name.trim()
                val rank = tag.rank ?: 0
                if (name.isNotBlank() && rank > 0) {
                    AniListApi.Companion.PublicTag(name = name, rank = rank)
                } else {
                    null
                }
            }.sortedByDescending { it.rank }
            .take(10)

    val topStaff =
        fields.staff
            ?.edges
            .orEmpty()
            .filterNotNull()
            .mapNotNull { edge ->
                val role = edge.role?.trim().orEmpty()
                val full = edge.node?.name?.full?.trim().orEmpty()
                if (full.isNotBlank() && role.isNotBlank()) {
                    AniListApi.Companion.PublicStaff(name = full, role = role)
                } else {
                    null
                }
            }.distinctBy { it.name to it.role }
            .take(6)

    val topLinks =
        fields.externalLinks
            .orEmpty()
            .filterNotNull()
            .filter { it.type == ExternalLinkType.INFO || it.type == ExternalLinkType.SOCIAL }
            .mapNotNull { link ->
                val site = link.site.trim()
                val url = link.url?.trim().orEmpty()
                if (site.isNotBlank() && (url.startsWith("https://") || url.startsWith("http://"))) {
                    AniListApi.Companion.PublicExternalLink(site = site, url = url)
                } else {
                    null
                }
            }.distinctBy { it.url }
            .take(6)

    return AniListApi.Companion.PublicAnimeInfo(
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
