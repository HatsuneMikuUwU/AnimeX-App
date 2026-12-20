package com.uwu.animex.data.tv

import android.os.SystemClock
import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName
import java.net.URI

data class TvState(
    @SerializedName("channel_id") val channelId: String = DEFAULT_CHANNEL_ID,
    @SerializedName("channel_title") val channelTitle: String? = null,
    @SerializedName("enabled") val enabled: Boolean = false,
    @SerializedName("status") val status: String? = null,
    @SerializedName("schema_version") val schemaVersion: Int = 1,
    @SerializedName("server_time_ms") val serverTimeMs: Long = 0L,
    @SerializedName("state_version") val stateVersion: Long = 0L,
    @SerializedName("sync_interval_ms") val syncIntervalMs: Long = 15_000L,
    @SerializedName("viewer_count") val viewerCount: Int? = null,
    @SerializedName("realtime_instance_id") val realtimeInstanceId: String? = null,
    @SerializedName("current") val current: TvProgram? = null,
    @SerializedName("next") val next: TvProgram? = null,
    @SerializedName("playback") val playback: TvPlayback? = null,
    @SerializedName("permissions") val permissions: TvPermissions? = null,
    @SerializedName("limits") val limits: TvLimits? = null,
) {
    val isOnAir: Boolean
        get() = enabled && status.equals("on_air", ignoreCase = true) && current != null && playback != null

    fun slotId(): String? =
        current?.slotId?.takeIf { it.isNotBlank() }
            ?: playback?.slotId?.takeIf { it.isNotBlank() }

    fun mediaRevision(): String? = playback?.mediaRevision?.takeIf { it.isNotBlank() }

    /**
     * Exact live broadcast playback position calculation matching AnimeIN `TvState.position(serverNowMs)`.
     * Returns `-1L` when the current slot is not airing, expired, or out of bounds.
     */
    fun computePositionMs(serverNowMs: Long): Long {
        if (!isOnAir) return -1L
        val prog = current ?: return -1L
        val pb = playback ?: return -1L

        val startsAt = prog.startsAtMs
        val endsAt = prog.endsAtMs
        if (startsAt != null && endsAt != null && prog.sourceStartMs >= 0L && prog.sourceEndMs > prog.sourceStartMs) {
            if (serverNowMs < startsAt || serverNowMs >= endsAt) return -1L
            val expiresAt = pb.expiresAtMs
            if (expiresAt != null && serverNowMs >= expiresAt) return -1L
            val elapsed = serverNowMs - startsAt
            val sourceSpan = prog.sourceEndMs - prog.sourceStartMs
            if (elapsed >= sourceSpan) return -1L
            return prog.sourceStartMs + elapsed
        }

        // Fallback when schedule window fields are absent but playback position_ms is provided
        val expiresAt = pb.expiresAtMs
        if (expiresAt != null && serverNowMs >= expiresAt) return -1L
        val delta = if (serverTimeMs > 0L) (serverNowMs - serverTimeMs).coerceAtLeast(0L) else 0L
        val estimated = (pb.positionMs + delta).coerceAtLeast(0L)
        val duration = pb.durationMs
        if (duration != null && duration > 0L && estimated >= duration) return -1L
        return estimated
    }

    fun isPlayable(serverNowMs: Long): Boolean {
        if (computePositionMs(serverNowMs) < 0L) return false
        val primaryUrl = playback?.url
        val anyValid = isSafeHttpsUrl(primaryUrl) || playback?.sources.orEmpty().any { isSafeHttpsUrl(it.url) }
        return anyValid
    }

    fun availableSources(): List<TvSource> {
        val pb = playback ?: return emptyList()
        val list = pb.sources.orEmpty().filter { isSafeHttpsUrl(it.url) }
        if (list.isNotEmpty()) {
            return list.sortedByDescending { it.qualityNumber() }
        }
        val fallbackUrl = pb.url?.takeIf { isSafeHttpsUrl(it) } ?: return emptyList()
        return listOf(
            TvSource(
                sourceId = pb.slotId,
                quality = pb.quality ?: "Auto",
                format = pb.format,
                url = fallbackUrl,
                durationMs = pb.durationMs ?: 0L,
                expiresAtMs = pb.expiresAtMs,
                mediaRevision = pb.mediaRevision,
            ),
        )
    }

    fun pickSource(
        preferredQuality: Int,
        failedUrls: Set<String> = emptySet(),
    ): TvSource? {
        val sources = availableSources()
        if (sources.isEmpty()) return null
        val candidates = sources.filterNot { it.url in failedUrls }.ifEmpty { sources }
        if (preferredQuality > 0) {
            candidates.firstOrNull { it.qualityNumber() == preferredQuality }?.let { return it }
            candidates
                .filter { it.qualityNumber() in 1..preferredQuality }
                .maxByOrNull { it.qualityNumber() }
                ?.let { return it }
        }
        return candidates.firstOrNull { it.qualityNumber() == 720 }
            ?: candidates.firstOrNull { it.qualityNumber() == 480 }
            ?: candidates.first()
    }

    companion object {
        const val DEFAULT_CHANNEL_ID = "main"

        fun isSafeHttpsUrl(raw: String?): Boolean {
            if (raw.isNullOrBlank()) return false
            return runCatching {
                val uri = URI(raw)
                uri.scheme.equals("https", ignoreCase = true) &&
                    !uri.host.isNullOrBlank() &&
                    uri.userInfo == null
            }.getOrDefault(false)
        }
    }
}

data class TvProgram(
    @SerializedName("slot_id") val slotId: String? = null,
    @SerializedName("movie_id") val movieId: String? = null,
    @SerializedName("movie_title") val movieTitle: String? = null,
    @SerializedName("episode_id") val episodeId: String? = null,
    @SerializedName("episode_number") val episodeNumber: String? = null,
    @SerializedName("image_poster") val imagePoster: String? = null,
    @SerializedName("starts_at_ms") val startsAtMs: Long? = null,
    @SerializedName("ends_at_ms") val endsAtMs: Long? = null,
    @SerializedName("source_start_ms") val sourceStartMs: Long = 0L,
    @SerializedName("source_end_ms") val sourceEndMs: Long = 0L,
) {
    fun durationMs(): Long {
        val span = sourceEndMs - sourceStartMs
        if (span > 0L) return span
        val s = startsAtMs
        val e = endsAtMs
        return if (s != null && e != null && e > s) e - s else 0L
    }
}

data class TvPlayback(
    @SerializedName("slot_id") val slotId: String? = null,
    @SerializedName("mode") val mode: String? = null,
    @SerializedName("format") val format: String? = null,
    @SerializedName("quality") val quality: String? = null,
    @SerializedName("url") val url: String? = null,
    @SerializedName("position_ms") val positionMs: Long = 0L,
    @SerializedName("duration_ms") val durationMs: Long? = null,
    @SerializedName("duration_policy") val durationPolicy: String? = null,
    @SerializedName("expires_at_ms") val expiresAtMs: Long? = null,
    @SerializedName("media_revision") val mediaRevision: String? = null,
    @SerializedName("sources") val sources: List<TvSource>? = null,
)

data class TvSource(
    @SerializedName("source_id") val sourceId: String? = null,
    @SerializedName("quality") val quality: String? = null,
    @SerializedName("format") val format: String? = null,
    @SerializedName("url") val url: String? = null,
    @SerializedName("width") val width: Int = 0,
    @SerializedName("height") val height: Int = 0,
    @SerializedName("duration_ms") val durationMs: Long = 0L,
    @SerializedName("expires_at_ms") val expiresAtMs: Long? = null,
    @SerializedName("media_revision") val mediaRevision: String? = null,
) {
    fun qualityNumber(): Int {
        val digits = quality?.filter { it.isDigit() }?.toIntOrNull()
        if (digits != null && digits > 0) return digits
        return height.coerceAtLeast(0)
    }

    fun label(): String {
        val q = quality?.trim().orEmpty()
        if (q.isNotEmpty()) return q
        return if (height > 0) "${height}p" else "Auto"
    }
}

data class TvPermissions(
    @SerializedName("can_watch") val canWatch: Boolean = true,
    @SerializedName("can_comment") val canComment: Boolean = true,
    @SerializedName("can_love") val canLove: Boolean = true,
)

data class TvLimits(
    @SerializedName("comment_interval_ms") val commentIntervalMs: Long = 3_000L,
    @SerializedName("comment_max_utf16_units") val commentMaxUtf16Units: Int = 200,
    @SerializedName("love_batch_max") val loveBatchMax: Int = 20,
    @SerializedName("love_burst") val loveBurst: Int = 10,
    @SerializedName("love_rate_per_second") val loveRatePerSecond: Int = 5,
)

data class TvComment(
    val id: String,
    val text: String,
    val userId: String? = null,
    val userName: String,
    val userPokemon: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val clientRequestId: String? = null,
    val isMine: Boolean = false,
)

/**
 * Monotonic server-time estimator matching AnimeIN's `tv/y.smali`.
 */
class TvClock(
    private val monotonicNow: () -> Long = { SystemClock.elapsedRealtime() },
) {
    @Volatile
    private var anchorServerMs: Long = 0L

    @Volatile
    private var anchorMonoMs: Long = 0L

    @Volatile
    var isMeasured: Boolean = false
        private set

    fun seedFromServerTime(serverTimeMs: Long) {
        if (serverTimeMs <= 0L) return
        if (isMeasured) return
        anchorServerMs = serverTimeMs
        anchorMonoMs = monotonicNow()
    }

    fun applyTimeSample(
        clientSentMonoMs: Long,
        serverReceivedAtMs: Long,
        serverSentAtMs: Long,
    ): Boolean {
        val nowMono = monotonicNow()
        if (clientSentMonoMs > nowMono) return false
        val rtt = nowMono - clientSentMonoMs
        if (rtt > 10_000L) return false
        if (serverReceivedAtMs <= 0L || serverSentAtMs < serverReceivedAtMs) return false
        val serverProc = serverSentAtMs - serverReceivedAtMs
        val oneWay = (rtt - serverProc).coerceAtLeast(0L) / 2L
        anchorServerMs = serverSentAtMs + oneWay
        anchorMonoMs = nowMono
        isMeasured = true
        return true
    }

    fun nowServerMs(): Long {
        if (anchorServerMs <= 0L) return System.currentTimeMillis()
        val elapsed = (monotonicNow() - anchorMonoMs).coerceAtLeast(0L)
        return anchorServerMs + elapsed
    }
}

data class TvVoteCandidate(
    val movieId: String,
    val movieTitle: String,
    val episodeId: String,
    val episodeNumber: String,
    val imagePoster: String,
    val votes: Int,
) {
    companion object {
        fun parse(obj: JsonObject?): TvVoteCandidate? {
            if (obj == null) return null
            val movieId = obj.reqStr("movie_id") ?: return null
            val movieTitle = obj.reqStr("movie_title") ?: return null
            val episodeId = obj.reqStr("episode_id") ?: return null
            val episodeNumber = obj.reqStr("episode_number") ?: return null
            val imagePoster = obj.optStr("image_poster").orEmpty()
            val votes = obj.optInt("votes").coerceAtLeast(0)
            return TvVoteCandidate(
                movieId = movieId,
                movieTitle = movieTitle,
                episodeId = episodeId,
                episodeNumber = episodeNumber,
                imagePoster = imagePoster,
                votes = votes,
            )
        }
    }
}

data class TvVoteSnapshot(
    val channelId: String,
    val slotId: String,
    val roundId: String,
    val realtimeInstanceId: String,
    val version: Long,
    val enabled: Boolean,
    val canVote: Boolean,
    val nextThreshold: Int,
    val switchThreshold: Int,
    val candidates: List<TvVoteCandidate>,
    val myVoteEpisodeId: String?,
    val lockedNext: TvVoteCandidate?,
) {
    companion object {
        fun parse(
            obj: JsonObject?,
            expectedChannelId: String = TvState.DEFAULT_CHANNEL_ID,
        ): TvVoteSnapshot? {
            if (obj == null) return null
            val schemaVersion = obj.optInt("schema_version")
            if (schemaVersion != 1) return null
            val channelId = obj.reqStr("channel_id") ?: return null
            if (channelId != expectedChannelId) return null
            val slotId = obj.reqStr("slot_id") ?: return null
            val roundId = obj.reqStr("round_id") ?: return null
            val realtimeInstanceId = obj.reqStr("realtime_instance_id") ?: return null
            val version = obj.optLong("version", -1L)
            if (version < 0L) return null
            val enabled = obj.optBool("enabled") ?: return null
            val canVote = obj.optBool("can_vote") ?: return null
            val nextThreshold = obj.optInt("next_threshold")
            val switchThreshold = obj.optInt("switch_threshold")
            if (nextThreshold <= 0 || switchThreshold <= nextThreshold) return null

            val rawCandidates = obj.get("candidates")?.takeIf { it.isJsonArray }?.asJsonArray ?: return null
            val candidates = ArrayList<TvVoteCandidate>(rawCandidates.size())
            val seenEpisodes = HashSet<String>(rawCandidates.size())
            for (el in rawCandidates) {
                if (!el.isJsonObject) return null
                val candidate = TvVoteCandidate.parse(el.asJsonObject) ?: return null
                if (!seenEpisodes.add(candidate.episodeId)) return null
                candidates.add(candidate)
            }

            val myVoteEpisodeId =
                obj
                    .get("my_vote")
                    ?.takeIf { it.isJsonObject }
                    ?.asJsonObject
                    ?.reqStr("episode_id")

            val lockedNext =
                obj
                    .get("locked_next")
                    ?.takeIf { it.isJsonObject }
                    ?.asJsonObject
                    ?.let { TvVoteCandidate.parse(it) }

            return TvVoteSnapshot(
                channelId = channelId,
                slotId = slotId,
                roundId = roundId,
                realtimeInstanceId = realtimeInstanceId,
                version = version,
                enabled = enabled,
                canVote = canVote,
                nextThreshold = nextThreshold,
                switchThreshold = switchThreshold,
                candidates = candidates,
                myVoteEpisodeId = myVoteEpisodeId,
                lockedNext = lockedNext,
            )
        }
    }
}

data class TvVoteCatalogMovie(
    val movieId: String,
    val movieTitle: String,
    val imagePoster: String,
)

data class TvVoteCatalogEpisode(
    val episodeId: String,
    val episodeNumber: String,
)

data class TvVoteCatalogPage<T>(
    val items: List<T>,
    val nextCursor: String?,
)

private fun JsonObject.optStr(key: String): String? =
    get(key)
        ?.takeIf { it.isJsonPrimitive }
        ?.asString
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

private fun JsonObject.reqStr(key: String): String? = optStr(key)

private fun JsonObject.optInt(
    key: String,
    default: Int = 0,
): Int =
    get(key)?.takeIf { it.isJsonPrimitive }?.let { prim ->
        runCatching { prim.asInt }.getOrNull() ?: prim.asString.trim().toIntOrNull()
    } ?: default

private fun JsonObject.optLong(
    key: String,
    default: Long = 0L,
): Long =
    get(key)?.takeIf { it.isJsonPrimitive }?.let { prim ->
        runCatching { prim.asLong }.getOrNull() ?: prim.asString.trim().toLongOrNull()
    } ?: default

private fun JsonObject.optBool(key: String): Boolean? =
    get(key)?.takeIf { it.isJsonPrimitive }?.let { prim ->
        runCatching { prim.asBoolean }.getOrNull()
    }
