package com.uwu.animex.data.api

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.core.network.NetworkModule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object TenraiApi {
    private const val BASE_URL = "https://api.tenrai.org/v1"
    private const val MAX_ETAG_ENTRIES = 128
    private const val MAX_EPISODE_FLAG_PAGES = 6

    private data class EtagEntry(
        val etag: String,
        val items: List<TenraiRecommendation>,
    )

    private val http =
        NetworkModule.client
            .newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

    private val recCache =
        TtlCache<Int, List<TenraiRecommendation>>(
            maxEntries = 64,
            ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) },
        )

    private val flagsCache =
        TtlCache<Int, TenraiEpisodeFlags>(
            maxEntries = 64,
            ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) },
        )

    private val fullCache =
        TtlCache<Int, TenraiAnimeFull>(
            maxEntries = 64,
            ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) },
        )

    private val statsCache =
        TtlCache<Int, TenraiStatistics>(
            maxEntries = 64,
            ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) },
        )

    private val reviewsCache =
        TtlCache<String, List<TenraiReview>>(
            maxEntries = 64,
            ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) },
        )

    private val videosCache =
        TtlCache<Int, List<TenraiVideo>>(
            maxEntries = 64,
            ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) },
        )

    private val charactersCache =
        TtlCache<Int, List<AnimeCharacter>>(
            maxEntries = 64,
            ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) },
        )

    private val staffCache =
        TtlCache<Int, List<TenraiStaff>>(
            maxEntries = 64,
            ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) },
        )

    private val newsCache =
        TtlCache<Int, List<TenraiNews>>(
            maxEntries = 64,
            ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) },
        )

    private val picturesCache =
        TtlCache<Int, List<String>>(
            maxEntries = 64,
            ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) },
        )

    private val episodeInfoCache =
        TtlCache<Int, Map<Int, TenraiEpisodeInfo>>(
            maxEntries = 64,
            ttlMs = { CachePolicy.ttlMs(CacheKind.STABLE) },
        )

    private val listCache =
        TtlCache<String, List<TenraiAnimeSummary>>(
            maxEntries = 32,
            ttlMs = { CachePolicy.ttlMs(CacheKind.SHORT) },
        )

    private val etagCache = ConcurrentHashMap<Int, EtagEntry>()
    private val inFlight = ConcurrentHashMap<Int, CompletableDeferred<List<TenraiRecommendation>>>()
    private val flagsInFlight = ConcurrentHashMap<Int, CompletableDeferred<TenraiEpisodeFlags>>()

    fun clearCache() {
        recCache.clear()
        flagsCache.clear()
        fullCache.clear()
        statsCache.clear()
        reviewsCache.clear()
        videosCache.clear()
        charactersCache.clear()
        staffCache.clear()
        newsCache.clear()
        picturesCache.clear()
        episodeInfoCache.clear()
        listCache.clear()
        etagCache.clear()
    }

    suspend fun recommendations(malId: Int): List<TenraiRecommendation> {
        if (malId <= 0) return emptyList()
        recCache.get(malId)?.let { return it }

        val fresh = CompletableDeferred<List<TenraiRecommendation>>()
        val existing = inFlight.putIfAbsent(malId, fresh)
        if (existing != null) {
            return existing.await()
        }

        return try {
            val result = fetchRecommendations(malId)
            fresh.complete(result)
            result
        } catch (e: CancellationException) {
            fresh.cancel(e)
            throw e
        } catch (_: Throwable) {
            fresh.complete(emptyList())
            emptyList()
        } finally {
            inFlight.remove(malId, fresh)
        }
    }

    suspend fun episodeFlags(malId: Int): TenraiEpisodeFlags {
        if (malId <= 0) return TenraiEpisodeFlags()
        flagsCache.get(malId)?.let { return it }

        val fresh = CompletableDeferred<TenraiEpisodeFlags>()
        val existing = flagsInFlight.putIfAbsent(malId, fresh)
        if (existing != null) {
            return existing.await()
        }

        return try {
            val result = fetchEpisodeFlags(malId)
            fresh.complete(result)
            result
        } catch (e: CancellationException) {
            fresh.cancel(e)
            throw e
        } catch (_: Throwable) {
            val empty = TenraiEpisodeFlags()
            fresh.complete(empty)
            empty
        } finally {
            flagsInFlight.remove(malId, fresh)
        }
    }

    suspend fun animeFull(malId: Int, force: Boolean = false): TenraiAnimeFull? {
        if (malId <= 0) return null
        if (!force) fullCache.get(malId)?.let { return it }
        val body = getJson("$BASE_URL/anime/$malId/full?sfw=true") ?: return null
        val parsed = parseAnimeFull(body) ?: return null
        fullCache.put(malId, parsed)
        return parsed
    }

    suspend fun statistics(malId: Int, force: Boolean = false): TenraiStatistics? {
        if (malId <= 0) return null
        if (!force) statsCache.get(malId)?.let { return it }
        val body = getJson("$BASE_URL/anime/$malId/statistics") ?: return null
        val parsed = parseStatistics(body) ?: return null
        statsCache.put(malId, parsed)
        return parsed
    }

    suspend fun reviews(
        malId: Int,
        sort: String = "most_helpful",
        sentiment: String? = null,
        hideSpoiler: Boolean = true,
        force: Boolean = false,
    ): List<TenraiReview> {
        if (malId <= 0) return emptyList()
        val key = "$malId:$sort:${sentiment.orEmpty()}:$hideSpoiler"
        if (!force) reviewsCache.get(key)?.let { return it }
        val spoiler = if (hideSpoiler) "exclude" else "include"
        val query =
            buildString {
                append("sort=").append(URLEncoder.encode(sort, "UTF-8"))
                append("&spoiler=").append(spoiler)
                if (!sentiment.isNullOrBlank()) {
                    append("&sentiment=").append(URLEncoder.encode(sentiment, "UTF-8"))
                }
            }
        val body = getJson("$BASE_URL/anime/$malId/reviews?$query") ?: return emptyList()
        val parsed = parseReviews(body)
        reviewsCache.put(key, parsed)
        return parsed
    }

    suspend fun videos(malId: Int, force: Boolean = false): List<TenraiVideo> {
        if (malId <= 0) return emptyList()
        if (!force) videosCache.get(malId)?.let { return it }
        val body = getJson("$BASE_URL/anime/$malId/videos") ?: return emptyList()
        val parsed = parseVideos(body)
        videosCache.put(malId, parsed)
        return parsed
    }

    suspend fun characters(malId: Int, force: Boolean = false): List<AnimeCharacter> {
        if (malId <= 0) return emptyList()
        if (!force) charactersCache.get(malId)?.let { return it }
        val body = getJson("$BASE_URL/anime/$malId/characters") ?: return emptyList()
        val parsed = parseCharacters(body)
        charactersCache.put(malId, parsed)
        return parsed
    }

    suspend fun staff(malId: Int, force: Boolean = false): List<TenraiStaff> {
        if (malId <= 0) return emptyList()
        if (!force) staffCache.get(malId)?.let { return it }
        val body = getJson("$BASE_URL/anime/$malId/staff") ?: return emptyList()
        val parsed = parseStaff(body)
        staffCache.put(malId, parsed)
        return parsed
    }

    suspend fun news(malId: Int, force: Boolean = false): List<TenraiNews> {
        if (malId <= 0) return emptyList()
        if (!force) newsCache.get(malId)?.let { return it }
        val body = getJson("$BASE_URL/anime/$malId/news") ?: return emptyList()
        val parsed = parseNews(body)
        newsCache.put(malId, parsed)
        return parsed
    }

    suspend fun pictures(malId: Int, force: Boolean = false): List<String> {
        if (malId <= 0) return emptyList()
        if (!force) picturesCache.get(malId)?.let { return it }
        val body = getJson("$BASE_URL/anime/$malId/pictures") ?: return emptyList()
        val parsed = parsePictures(body)
        picturesCache.put(malId, parsed)
        return parsed
    }

    suspend fun episodeDetails(malId: Int, force: Boolean = false): Map<Int, TenraiEpisodeInfo> {
        if (malId <= 0) return emptyMap()
        if (!force) episodeInfoCache.get(malId)?.let { return it }
        val body = getJson("$BASE_URL/anime/$malId/episodes?page=1") ?: return emptyMap()
        val parsed = parseEpisodeDetails(body)
        if (parsed.isNotEmpty()) {
            episodeInfoCache.put(malId, parsed)
        }
        return parsed
    }

    suspend fun topAnime(
        filter: String,
        limit: Int = 16,
        force: Boolean = false,
    ): List<TenraiAnimeSummary> {
        val key = "top:$filter:$limit"
        if (!force) listCache.get(key)?.let { return it }
        val encoded = URLEncoder.encode(filter, "UTF-8")
        val body = getJson("$BASE_URL/top/anime?filter=$encoded&sfw=true&limit=$limit") ?: return emptyList()
        val parsed = parseAnimeSummaries(body)
        if (parsed.isNotEmpty()) listCache.put(key, parsed)
        return parsed
    }

    suspend fun seasonNow(
        limit: Int = 16,
        force: Boolean = false,
    ): List<TenraiAnimeSummary> {
        val key = "season:now:$limit"
        if (!force) listCache.get(key)?.let { return it }
        val body = getJson("$BASE_URL/seasons/now?sfw=true&limit=$limit") ?: return emptyList()
        val parsed = parseAnimeSummaries(body)
        if (parsed.isNotEmpty()) listCache.put(key, parsed)
        return parsed
    }

    suspend fun seasonUpcoming(
        limit: Int = 16,
        force: Boolean = false,
    ): List<TenraiAnimeSummary> {
        val key = "season:upcoming:$limit"
        if (!force) listCache.get(key)?.let { return it }
        val body = getJson("$BASE_URL/seasons/upcoming?sfw=true&limit=$limit") ?: return emptyList()
        val parsed = parseAnimeSummaries(body)
        if (parsed.isNotEmpty()) listCache.put(key, parsed)
        return parsed
    }

    suspend fun schedules(
        day: String? = null,
        limit: Int = 25,
        force: Boolean = false,
    ): List<TenraiAnimeSummary> {
        val key = "schedules:${day.orEmpty()}:$limit"
        if (!force) listCache.get(key)?.let { return it }
        val filterParam =
            day?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }?.let { "&filter=$it" }.orEmpty()
        val body = getJson("$BASE_URL/schedules?sfw=true&limit=$limit$filterParam") ?: return emptyList()
        val parsed = parseAnimeSummaries(body)
        if (parsed.isNotEmpty()) listCache.put(key, parsed)
        return parsed
    }

    private suspend fun getJson(url: String): String? =
        withContext(Dispatchers.IO) {
            val req =
                Request
                    .Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .build()
            try {
                http.newCall(req).execute().use { resp ->
                    if (resp.code in 200..299) resp.body.string() else null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                null
            }
        }

    private suspend fun fetchRecommendations(malId: Int): List<TenraiRecommendation> =
        withContext(Dispatchers.IO) {
            val previous = etagCache[malId]
            val req =
                Request
                    .Builder()
                    .url("$BASE_URL/anime/$malId/recommendations?sfw=true")
                    .header("Accept", "application/json")
                    .apply {
                        previous?.etag?.let { header("If-None-Match", it) }
                    }.build()

            http.newCall(req).execute().use { resp ->
                when (resp.code) {
                    304 -> {
                        val reused = previous?.items.orEmpty()
                        recCache.put(malId, reused)
                        reused
                    }
                    404 -> {
                        recCache.put(malId, emptyList())
                        emptyList()
                    }
                    in 200..299 -> {
                        val items = parseRecommendations(resp.body.string())
                        recCache.put(malId, items)
                        resp.header("ETag")?.trim()?.takeIf { it.isNotEmpty() }?.let { etag ->
                            if (etagCache.size >= MAX_ETAG_ENTRIES) {
                                etagCache.clear()
                            }
                            etagCache[malId] = EtagEntry(etag, items)
                        }
                        items
                    }
                    else -> emptyList()
                }
            }
        }

    private suspend fun fetchEpisodeFlags(malId: Int): TenraiEpisodeFlags =
        coroutineScope {
            val fillerJob = async { fetchFlaggedEpisodeNumbers(malId, "filler") }
            val recapJob = async { fetchFlaggedEpisodeNumbers(malId, "recap") }
            val filler = fillerJob.await()
            val recap = recapJob.await()
            if (filler == null && recap == null) {
                return@coroutineScope TenraiEpisodeFlags()
            }
            val flags = TenraiEpisodeFlags(filler = filler.orEmpty(), recap = recap.orEmpty())
            if (filler != null && recap != null) {
                flagsCache.put(malId, flags)
            }
            flags
        }

    private suspend fun fetchFlaggedEpisodeNumbers(
        malId: Int,
        flagParam: String,
    ): Set<Int>? =
        withContext(Dispatchers.IO) {
            val numbers = HashSet<Int>()
            var page = 1
            while (page <= MAX_EPISODE_FLAG_PAGES) {
                val req =
                    Request
                        .Builder()
                        .url("$BASE_URL/anime/$malId/episodes?$flagParam=true&page=$page")
                        .header("Accept", "application/json")
                        .build()

                val pageResult =
                    http.newCall(req).execute().use { resp ->
                        when (resp.code) {
                            404 -> emptySet<Int>() to false
                            in 200..299 -> parseEpisodeNumbersPage(resp.body.string())
                            else -> return@withContext null
                        }
                    }
                numbers.addAll(pageResult.first)
                if (!pageResult.second || pageResult.first.isEmpty()) break
                page++
            }
            numbers
        }

    internal fun parseRecommendations(json: String): List<TenraiRecommendation> {
        val data = dataArray(json) ?: return emptyList()
        val byId = LinkedHashMap<Int, TenraiRecommendation>()
        for (el in data) {
            val obj = el.asObjOrNull() ?: continue
            val entry = obj.obj("entry") ?: continue
            val malId = entry.int("mal_id")?.takeIf { it > 0 } ?: continue
            val title = entry.str("title") ?: continue
            val votes = obj.int("votes")?.coerceAtLeast(0) ?: 0

            val existing = byId[malId]
            if (existing == null || votes > existing.votes) {
                byId[malId] = TenraiRecommendation(malId = malId, title = title, votes = votes)
            }
        }
        return byId.values.sortedByDescending { it.votes }
    }

    internal fun parseEpisodeNumbersPage(json: String): Pair<Set<Int>, Boolean> {
        val obj = rootObj(json) ?: return emptySet<Int>() to false
        val hasNext = obj.obj("pagination")?.bool("has_next_page") ?: false
        val data = obj.arr("data") ?: return emptySet<Int>() to false

        val numbers = LinkedHashSet<Int>()
        for (el in data) {
            val epNum = el.asObjOrNull()?.int("mal_id")?.takeIf { it > 0 } ?: continue
            numbers.add(epNum)
        }
        return numbers to hasNext
    }

    internal fun parseAnimeFull(json: String): TenraiAnimeFull? {
        val data = rootObj(json)?.obj("data") ?: return null
        val malId = data.int("mal_id")?.takeIf { it > 0 } ?: return null
        val title = data.str("title") ?: return null

        val theme = data.obj("theme")
        val openings = theme?.arr("openings")?.mapNotNull { it.asStrOrNull() }.orEmpty()
        val endings = theme?.arr("endings")?.mapNotNull { it.asStrOrNull() }.orEmpty()

        val relations =
            data.arr("relations")?.mapNotNull { relEl ->
                val relObj = relEl.asObjOrNull() ?: return@mapNotNull null
                val relName = relObj.str("relation") ?: return@mapNotNull null
                val entries =
                    relObj.arr("entry")?.mapNotNull { entryEl ->
                        val eObj = entryEl.asObjOrNull() ?: return@mapNotNull null
                        val eId = eObj.int("mal_id")?.takeIf { it > 0 } ?: return@mapNotNull null
                        val eType = eObj.str("type") ?: "anime"
                        val eName = eObj.str("name") ?: return@mapNotNull null
                        TenraiRelationEntry(malId = eId, type = eType, name = eName)
                    }.orEmpty()
                if (entries.isEmpty()) null else TenraiRelationGroup(relation = relName, entries = entries)
            }.orEmpty()

        val external =
            data.arr("external")?.mapNotNull { extEl ->
                val extObj = extEl.asObjOrNull() ?: return@mapNotNull null
                val name = extObj.str("name") ?: return@mapNotNull null
                val url = extObj.str("url") ?: return@mapNotNull null
                TenraiExternalLink(name = name, url = url)
            }.orEmpty()

        return TenraiAnimeFull(
            malId = malId,
            title = title,
            titleEnglish = data.str("title_english"),
            synopsis = data.str("synopsis"),
            posterUrl = extractPosterUrl(data),
            score = data.dbl("score"),
            scoredBy = data.int("scored_by"),
            rank = data.int("rank"),
            popularity = data.int("popularity"),
            members = data.int("members"),
            favorites = data.int("favorites"),
            type = data.str("type"),
            status = data.str("status"),
            episodes = data.int("episodes"),
            year = data.int("year"),
            season = data.str("season"),
            studios = extractNamedList(data, "studios"),
            genres = extractNamedList(data, "genres"),
            openings = openings,
            endings = endings,
            relations = relations,
            external = external,
        )
    }

    internal fun parseStatistics(json: String): TenraiStatistics? {
        val data = rootObj(json)?.obj("data") ?: return null
        val scores =
            data.arr("scores")?.mapNotNull { el ->
                val obj = el.asObjOrNull() ?: return@mapNotNull null
                val score = obj.int("score") ?: return@mapNotNull null
                val votes = obj.int("votes") ?: 0
                val pct = obj.dbl("percentage") ?: 0.0
                TenraiScoreBucket(score = score, votes = votes, percentage = pct)
            }?.sortedByDescending { it.score }.orEmpty()

        return TenraiStatistics(
            watching = data.int("watching") ?: 0,
            completed = data.int("completed") ?: 0,
            onHold = data.int("on_hold") ?: 0,
            dropped = data.int("dropped") ?: 0,
            planToWatch = data.int("plan_to_watch") ?: 0,
            total = data.int("total") ?: 0,
            scores = scores,
        )
    }

    internal fun parseReviews(json: String): List<TenraiReview> {
        val data = dataArray(json) ?: return emptyList()
        return data.mapNotNull { el ->
            val obj = el.asObjOrNull() ?: return@mapNotNull null
            val malId = obj.int("mal_id") ?: return@mapNotNull null
            val review = obj.str("review") ?: return@mapNotNull null
            val username = obj.obj("user")?.str("username") ?: "MAL User"
            val tags = obj.arr("tags")?.mapNotNull { it.asStrOrNull() }.orEmpty()
            val helpful = obj.obj("reactions")?.int("overall") ?: 0
            TenraiReview(
                malId = malId,
                username = username,
                score = obj.int("score"),
                date = obj.str("date")?.take(10),
                review = review,
                tags = tags,
                isSpoiler = obj.bool("is_spoiler") ?: false,
                helpfulCount = helpful,
            )
        }
    }

    internal fun parseVideos(json: String): List<TenraiVideo> {
        val data = rootObj(json)?.obj("data") ?: return emptyList()
        val results = ArrayList<TenraiVideo>()
        val seen = HashSet<String>()

        data.arr("promo")?.forEach { el ->
            val obj = el.asObjOrNull() ?: return@forEach
            val trailer = obj.obj("trailer") ?: return@forEach
            val ytId = trailer.str("youtube_id") ?: return@forEach
            if (!seen.add(ytId)) return@forEach
            val title = obj.str("title") ?: "PV"
            val thumb = trailer.obj("images")?.let { it.str("maximum_image_url") ?: it.str("large_image_url") ?: it.str("image_url") }
            results.add(TenraiVideo(title = title, youtubeId = ytId, thumbnail = thumb, kind = "PV"))
        }

        data.arr("music_videos")?.forEach { el ->
            val obj = el.asObjOrNull() ?: return@forEach
            val video = obj.obj("video") ?: return@forEach
            val ytId = video.str("youtube_id") ?: return@forEach
            if (!seen.add(ytId)) return@forEach
            val title = obj.str("title") ?: "Music Video"
            val thumb = video.obj("images")?.let { it.str("maximum_image_url") ?: it.str("large_image_url") ?: it.str("image_url") }
            results.add(TenraiVideo(title = title, youtubeId = ytId, thumbnail = thumb, kind = "MV"))
        }

        return results
    }

    internal fun parseCharacters(json: String): List<AnimeCharacter> {
        val data = dataArray(json) ?: return emptyList()
        return data.mapNotNull { el ->
            val obj = el.asObjOrNull() ?: return@mapNotNull null
            val charObj = obj.obj("character") ?: return@mapNotNull null
            val charName = charObj.str("name") ?: return@mapNotNull null
            val charId = charObj.int("mal_id")
            val charImg = extractPosterUrl(charObj)
            val role =
                when (obj.str("role")?.uppercase()) {
                    "MAIN" -> CharacterRole.MAIN
                    "SUPPORTING" -> CharacterRole.SUPPORTING
                    "BACKGROUND" -> CharacterRole.BACKGROUND
                    else -> null
                }

            val jpVa =
                obj.arr("voice_actors")
                    ?.mapNotNull { it.asObjOrNull() }
                    ?.firstOrNull { it.str("language").equals("Japanese", ignoreCase = true) }
                    ?.obj("person")

            val vaPerson =
                jpVa?.str("name")?.let { vaName ->
                    Person(name = vaName, image = extractPosterUrl(jpVa))
                }

            AnimeCharacter(
                id = charId,
                character = Person(name = charName, image = charImg),
                role = role,
                voiceActor = vaPerson,
            )
        }
    }

    internal fun parseStaff(json: String): List<TenraiStaff> {
        val data = dataArray(json) ?: return emptyList()
        return data.mapNotNull { el ->
            val obj = el.asObjOrNull() ?: return@mapNotNull null
            val person = obj.obj("person") ?: return@mapNotNull null
            val malId = person.int("mal_id") ?: return@mapNotNull null
            val name = person.str("name") ?: return@mapNotNull null
            val positions = obj.arr("positions")?.mapNotNull { it.asStrOrNull() }.orEmpty()
            TenraiStaff(
                malId = malId,
                name = name,
                image = extractPosterUrl(person),
                positions = positions,
            )
        }
    }

    internal fun parseNews(json: String): List<TenraiNews> {
        val data = dataArray(json) ?: return emptyList()
        return data.mapNotNull { el ->
            val obj = el.asObjOrNull() ?: return@mapNotNull null
            val malId = obj.int("mal_id") ?: return@mapNotNull null
            val title = obj.str("title") ?: return@mapNotNull null
            val url = obj.str("url") ?: return@mapNotNull null
            TenraiNews(
                malId = malId,
                title = title,
                url = url,
                date = obj.str("date")?.take(10),
                author = obj.str("author_username"),
                excerpt = obj.str("excerpt"),
            )
        }
    }

    internal fun parsePictures(json: String): List<String> {
        val data = dataArray(json) ?: return emptyList()
        return data.mapNotNull { el ->
            val obj = el.asObjOrNull() ?: return@mapNotNull null
            obj.obj("webp")?.let { it.str("large_image_url") ?: it.str("image_url") }
                ?: obj.obj("jpg")?.let { it.str("large_image_url") ?: it.str("image_url") }
        }.distinct()
    }

    internal fun parseEpisodeDetails(json: String): Map<Int, TenraiEpisodeInfo> {
        val data = dataArray(json) ?: return emptyMap()
        val result = LinkedHashMap<Int, TenraiEpisodeInfo>()
        for (el in data) {
            val obj = el.asObjOrNull() ?: continue
            val num = obj.int("mal_id")?.takeIf { it > 0 } ?: continue
            result[num] =
                TenraiEpisodeInfo(
                    number = num,
                    title = obj.str("title"),
                    aired = obj.str("aired")?.take(10),
                    score = obj.dbl("score"),
                    filler = obj.bool("filler") ?: false,
                    recap = obj.bool("recap") ?: false,
                )
        }
        return result
    }

    internal fun parseAnimeSummaries(json: String): List<TenraiAnimeSummary> {
        val data = dataArray(json) ?: return emptyList()
        val seen = HashSet<Int>()
        val results = ArrayList<TenraiAnimeSummary>()
        for (el in data) {
            val obj = el.asObjOrNull() ?: continue
            val malId = obj.int("mal_id")?.takeIf { it > 0 } ?: continue
            if (!seen.add(malId)) continue
            val title = obj.str("title") ?: continue
            val broadcastObj = obj.obj("broadcast")
            val broadcast =
                broadcastObj?.let {
                    val day = it.str("day")
                    val time = it.str("time")
                    val tz = it.str("timezone")
                    if (day != null || time != null) TenraiBroadcast(day = day, time = time, timezone = tz) else null
                }
            results.add(
                TenraiAnimeSummary(
                    malId = malId,
                    title = title,
                    titleEnglish = obj.str("title_english"),
                    posterUrl = extractPosterUrl(obj),
                    synopsis = obj.str("synopsis"),
                    score = obj.dbl("score"),
                    type = obj.str("type"),
                    status = obj.str("status"),
                    year = obj.int("year"),
                    season = obj.str("season"),
                    episodes = obj.int("episodes"),
                    genres = extractNamedList(obj, "genres"),
                    studios = extractNamedList(obj, "studios"),
                    members = obj.int("members"),
                    favorites = obj.int("favorites"),
                    broadcast = broadcast,
                ),
            )
        }
        return results
    }

    private fun rootObj(json: String): JsonObject? =
        runCatching { JsonParser.parseString(json) }
            .getOrNull()
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject

    private fun dataArray(json: String) = rootObj(json)?.arr("data")

    private fun extractPosterUrl(obj: JsonObject): String? {
        val images = obj.obj("images") ?: return null
        return images.obj("webp")?.let { it.str("large_image_url") ?: it.str("image_url") }
            ?: images.obj("jpg")?.let { it.str("large_image_url") ?: it.str("image_url") }
    }

    private fun extractNamedList(obj: JsonObject, key: String): List<String> =
        obj.arr(key)?.mapNotNull { it.asObjOrNull()?.str("name") }.orEmpty()

    private fun JsonElement.asObjOrNull(): JsonObject? = takeIf { isJsonObject }?.asJsonObject

    private fun JsonElement.asStrOrNull(): String? =
        takeIf { isJsonPrimitive }?.asString?.trim()?.takeIf { it.isNotEmpty() }

    private fun JsonObject.obj(key: String): JsonObject? = get(key)?.asObjOrNull()

    private fun JsonObject.arr(key: String) = get(key)?.takeIf { it.isJsonArray }?.asJsonArray

    private fun JsonObject.str(key: String): String? = get(key)?.asStrOrNull()

    private fun JsonObject.int(key: String): Int? =
        get(key)?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive?.let { runCatching { it.asInt }.getOrNull() }

    private fun JsonObject.dbl(key: String): Double? =
        get(key)?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive?.let { runCatching { it.asDouble }.getOrNull() }

    private fun JsonObject.bool(key: String): Boolean? =
        get(key)?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive?.let { runCatching { it.asBoolean }.getOrNull() }
}
