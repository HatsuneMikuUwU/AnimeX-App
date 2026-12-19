package com.uwu.animex.data.manra

import android.os.SystemClock
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.security.NativeCore
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.api.ApiTransport
import com.uwu.animex.data.user.UserApiCore
import com.uwu.animex.data.user.UserSession
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

object ManraApi {
    private data class CacheEntry<T>(
        val value: T,
        val at: Long,
    )

    private val listCache = ConcurrentHashMap<String, CacheEntry<List<ManraSummary>>>()
    private val detailCache = ConcurrentHashMap<String, CacheEntry<ManraDetail>>()
    private val playCache = ConcurrentHashMap<String, CacheEntry<ManraPlayData>>()
    private val castPanelCache = ConcurrentHashMap<String, CacheEntry<ManraCastPanel>>()
    private val castGalleryCache = ConcurrentHashMap<String, CacheEntry<ManraCastGalleryPage>>()
    private val castGiftCache = ConcurrentHashMap<String, CacheEntry<List<ManraCastGift>>>()

    private fun authTag(): String = if (UserSession.isLoggedIn()) "auth" else "anon"

    private fun <T> CacheEntry<T>.isFresh(kind: CacheKind): Boolean {
        val ttl = CachePolicy.ttlMs(kind)
        return ttl == Long.MAX_VALUE || SystemClock.elapsedRealtime() - at < ttl
    }

    fun clearCache() {
        listCache.clear()
        detailCache.clear()
        playCache.clear()
        castPanelCache.clear()
        castGalleryCache.clear()
        castGiftCache.clear()
    }

    fun peekList(
        page: Int = 1,
        keyword: String = "",
        limit: Int = 20,
        sort: String = "popular",
    ): List<ManraSummary>? {
        val key = "${authTag()}|$page|$limit|$sort|${keyword.trim()}"
        return listCache[key]?.takeIf { it.isFresh(CacheKind.LIST) }?.value
    }

    fun peekDetail(manraId: String): ManraDetail? {
        val key = "${authTag()}|$manraId"
        return detailCache[key]?.takeIf { it.isFresh(CacheKind.DETAIL) }?.value
    }

    fun peekCastPanel(castId: String): ManraCastPanel? {
        val key = "${authTag()}|$castId"
        return castPanelCache[key]?.takeIf { it.isFresh(CacheKind.DETAIL) }?.value
    }

    private fun JsonObject.str(name: String): String? =
        get(name)
            ?.takeIf { it.isJsonPrimitive }
            ?.asString
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    private fun JsonObject.firstStr(vararg keys: String): String? {
        for (key in keys) {
            str(key)?.let { return it }
        }
        return null
    }

    private fun JsonObject.intVal(
        name: String,
        default: Int = 0,
    ): Int =
        get(name)?.takeIf { it.isJsonPrimitive }?.let { prim ->
            runCatching { prim.asInt }.getOrNull() ?: prim.asString.trim().toIntOrNull()
        } ?: default

    private fun JsonObject.boolVal(
        name: String,
        default: Boolean = false,
    ): Boolean {
        val elem = get(name)?.takeIf { it.isJsonPrimitive } ?: return default
        return runCatching { elem.asBoolean }.getOrNull()
            ?: when (elem.asString.trim().lowercase(Locale.ROOT)) {
                "1", "true", "yes", "y" -> true
                "0", "false", "no", "n" -> false
                else -> default
            }
    }

    private fun JsonObject.obj(name: String): JsonObject? =
        get(name)?.takeIf { it.isJsonObject }?.asJsonObject

    private fun JsonObject.arr(vararg keys: String): JsonArray? {
        for (key in keys) {
            val found = get(key)?.takeIf { it.isJsonArray }?.asJsonArray
            if (found != null) return found
        }
        return null
    }

    private fun resolveUrl(raw: String?): String? {
        val clean = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return Api.absUrl(clean) ?: clean
    }

    private fun parseGenres(elem: JsonElement?): String {
        if (elem == null || elem.isJsonNull) return ""
        return when {
            elem.isJsonPrimitive -> elem.asString.trim()
            elem.isJsonArray ->
                elem.asJsonArray
                    .mapNotNull { item ->
                        when {
                            item.isJsonPrimitive -> item.asString.trim().takeIf { it.isNotEmpty() }
                            item.isJsonObject -> {
                                val obj = item.asJsonObject
                                obj.firstStr("name", "title", "label")
                            }
                            else -> null
                        }
                    }.joinToString(", ")
            elem.isJsonObject -> elem.asJsonObject.firstStr("name", "title", "label").orEmpty()
            else -> ""
        }
    }

    fun parseHomeManraList(arr: JsonArray?): List<ManraSummary> {
        if (arr == null) return emptyList()
        return buildList {
            for (el in arr) {
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val id = obj.firstStr("id_manra", "id").orEmpty()
                if (id.isBlank()) continue
                add(
                    ManraSummary(
                        id = id,
                        title = obj.firstStr("title", "name").orEmpty().ifBlank { "-" },
                        status = obj.str("status").orEmpty(),
                        mode = ManraMode.fromRaw(obj.str("mode")),
                        synopsis = obj.str("synopsis").orEmpty(),
                        airedStart = obj.str("aired_start").orEmpty(),
                        airedEnd = obj.str("aired_end").orEmpty(),
                        author = obj.str("author").orEmpty(),
                        views = obj.str("views").orEmpty().ifBlank { "0" },
                        viewsText = obj.str("views_text").orEmpty(),
                        likes = obj.str("likes").orEmpty().ifBlank { "0" },
                        likesText = obj.str("likes_text").orEmpty(),
                        liked = obj.boolVal("liked", default = false),
                        imagePoster = resolveUrl(obj.firstStr("image_poster", "poster")),
                        imageCover = resolveUrl(obj.firstStr("image_cover", "cover")),
                        genres = parseGenres(obj.get("genres") ?: obj.get("genre")),
                        chapterCount = obj.intVal("chapter_count", default = 0),
                    ),
                )
            }
        }
    }

    suspend fun list(
        page: Int = 1,
        keyword: String = "",
        limit: Int = 20,
        sort: String = "popular",
        force: Boolean = false,
    ): List<ManraSummary> {
        val cacheKey = "${authTag()}|$page|$limit|$sort|${keyword.trim()}"
        if (!force) {
            listCache[cacheKey]?.takeIf { it.isFresh(CacheKind.LIST) }?.let { return it.value }
        }
        val params =
            buildMap {
                put("page", page.toString())
                put("limit", limit.toString())
                if (sort.isNotBlank()) put("sort", sort)
                if (keyword.isNotBlank()) put("keyword", keyword.trim())
            }
        val data =
            if (!UserSession.isLoggedIn() && keyword.isBlank()) {
                ApiTransport.getData(NativeCore.path(NativeCore.MANRA_LIST), params, force = force)
            } else {
                val root =
                    UserApiCore.request(
                        method = "GET",
                        path = NativeCore.path(NativeCore.MANRA_LIST),
                        query = params,
                        authed = UserSession.isLoggedIn(),
                    )
                UserApiCore.dataOf(root) ?: root
            } ?: return emptyList()
        val arr = data.arr("manra", "items", "list", "data")
        val parsed = parseHomeManraList(arr)
        if (parsed.isNotEmpty()) {
            listCache[cacheKey] = CacheEntry(parsed, SystemClock.elapsedRealtime())
        }
        return parsed
    }

    suspend fun detail(
        manraId: String,
        force: Boolean = false,
    ): ManraDetail {
        val cacheKey = "${authTag()}|$manraId"
        if (!force) {
            detailCache[cacheKey]?.takeIf { it.isFresh(CacheKind.DETAIL) }?.let { return it.value }
        }
        val data =
            if (!UserSession.isLoggedIn() && !force) {
                ApiTransport.getData(
                    NativeCore.path(NativeCore.MANRA_DETAIL),
                    mapOf("id_manra" to manraId),
                    force = false,
                )
            } else {
                val root =
                    UserApiCore.request(
                        method = "GET",
                        path = NativeCore.path(NativeCore.MANRA_DETAIL),
                        query = mapOf("id_manra" to manraId),
                        authed = UserSession.isLoggedIn(),
                    )
                UserApiCore.dataOf(root) ?: root
            } ?: JsonObject()
        return parseDetail(data, fallbackId = manraId).also {
            detailCache[cacheKey] = CacheEntry(it, SystemClock.elapsedRealtime())
        }
    }

    private fun parseDetail(
        root: JsonObject,
        fallbackId: String,
    ): ManraDetail {
        val manra = root.obj("manra") ?: root
        val chapters =
            buildList {
                val arr = root.arr("chapters") ?: manra.arr("chapters")
                if (arr != null) {
                    for (el in arr) {
                        val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                        val id = obj.firstStr("id_manra_chapter", "id").orEmpty()
                        if (id.isBlank()) continue
                        val seq = obj.intVal("sequence", default = size + 1)
                        val idx = obj.intVal("index", default = seq)
                        val lockedFlag = obj.boolVal("is_locked", obj.boolVal("locked", default = false))
                        val isOpen = obj.boolVal("is_open", default = true)
                        val keyStatus = obj.str("key_status")
                        val inactiveKey = keyStatus != null && !keyStatus.equals("active", ignoreCase = true)
                        add(
                            ManraChapter(
                                id = id,
                                index = idx,
                                indexLabel = String.format(Locale.US, "#%02d", idx),
                                title = obj.str("title").orEmpty().ifBlank { "-" },
                                releaseDate = obj.firstStr("release", "date").orEmpty(),
                                views = obj.str("views").orEmpty().ifBlank { "0" },
                                likes = obj.str("likes").orEmpty().ifBlank { "0" },
                                imageUrl = resolveUrl(obj.firstStr("image", "image_url")),
                                locked = lockedFlag || !isOpen || inactiveKey,
                                finished = obj.boolVal("is_finished", default = false),
                            ),
                        )
                    }
                }
            }
        val casts =
            buildList {
                val arr = root.arr("casts") ?: manra.arr("casts")
                if (arr != null) {
                    for (el in arr) {
                        val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                        val castId = obj.firstStr("id_manra_cast", "id").orEmpty()
                        if (castId.isBlank()) continue
                        val lockedFlag = obj.boolVal("is_locked", obj.boolVal("locked", default = false))
                        val isOpen = obj.boolVal("is_open", default = true)
                        add(
                            ManraCast(
                                castId = castId,
                                npcId = obj.firstStr("id_manra_npc", "npc_id").orEmpty(),
                                fullName = obj.firstStr("name", "full_name").orEmpty().ifBlank { "-" },
                                role = obj.str("role").orEmpty().ifBlank { "Support" },
                                likes = obj.str("likes").orEmpty().ifBlank { "0" },
                                imageUrl = resolveUrl(obj.firstStr("image", "image_url")),
                                locked = lockedFlag || !isOpen,
                            ),
                        )
                    }
                }
            }
        val genres =
            parseGenres(root.get("genres"))
                .ifBlank { parseGenres(manra.get("genres") ?: manra.get("genre")) }
        return ManraDetail(
            id = manra.firstStr("id_manra", "id").orEmpty().ifBlank { fallbackId },
            title = manra.str("title").orEmpty().ifBlank { "-" },
            status = manra.str("status").orEmpty(),
            mode = ManraMode.fromRaw(manra.str("mode")),
            synopsis = manra.str("synopsis").orEmpty(),
            genres = genres,
            airedStart = manra.str("aired_start").orEmpty(),
            airedEnd = manra.str("aired_end").orEmpty(),
            author = manra.str("author").orEmpty(),
            views = manra.str("views").orEmpty().ifBlank { "0" },
            likes = manra.str("likes").orEmpty().ifBlank { "0" },
            liked = manra.boolVal("liked", default = false),
            imageCover = resolveUrl(manra.firstStr("image_cover", "cover")),
            imagePoster = resolveUrl(manra.firstStr("image_poster", "poster")),
            heroDarkText = manra.str("hero_text_color").equals("dark", ignoreCase = true),
            chapters = chapters,
            casts = casts,
        )
    }

    suspend fun toggleManraLike(manraId: String): Pair<Boolean, String?> {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.MANRA_LIKE),
                form = mapOf("id_manra" to manraId),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val liked = data.boolVal("liked", default = true)
        val likes = data.firstStr("likes", "like_count")
        detailCache.remove("${authTag()}|$manraId")
        listCache.clear()
        return liked to likes
    }

    suspend fun getProgress(manraId: String): ManraProgress? {
        if (!UserSession.isLoggedIn()) return null
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.MANRA_PROGRESS),
                query = mapOf("id_manra" to manraId),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val prog = data.obj("progress") ?: data
        val lineId = prog.firstStr("last_line_id", "id_manra_chapter_line").orEmpty()
        val seq = prog.intVal("last_line_sequence", default = 0)
        val chapterId = prog.firstStr("id_manra_chapter", "chapter_id").orEmpty()
        if (lineId.isBlank() && seq <= 0 && chapterId.isBlank()) return null
        return ManraProgress(chapterId = chapterId, lastLineId = lineId, lastLineSequence = seq)
    }

    suspend fun saveProgress(
        manraId: String,
        chapterId: String,
        lineId: String,
        sequence: Int,
    ) {
        if (!UserSession.isLoggedIn()) return
        val form =
            buildMap {
                put("id_manra", manraId)
                put("id_manra_chapter", chapterId)
                put("id_manra_chapter_line", lineId)
                if (sequence > 0) put("last_line_sequence", sequence.toString())
            }
        UserApiCore.request(
            method = "POST",
            path = NativeCore.path(NativeCore.MANRA_PROGRESS_SAVE),
            form = form,
            authed = true,
        )
    }

    suspend fun finishChapter(
        manraId: String,
        chapterId: String,
        lineId: String,
        sequence: Int,
    ) {
        if (!UserSession.isLoggedIn()) return
        val form =
            buildMap {
                put("id_manra", manraId)
                put("id_manra_chapter", chapterId)
                put("id_manra_chapter_line", lineId)
                put("last_line_sequence", sequence.toString())
            }
        detailCache.remove("${authTag()}|$manraId")
        UserApiCore.request(
            method = "POST",
            path = NativeCore.path(NativeCore.MANRA_PROGRESS_CHAPTER_FINISH),
            form = form,
            authed = true,
        )
    }

    suspend fun resetChapterProgress(
        manraId: String,
        chapterId: String,
    ) {
        detailCache.remove("${authTag()}|$manraId")
        playCache.remove("${authTag()}|$chapterId")
        UserApiCore.request(
            method = "POST",
            path = NativeCore.path(NativeCore.MANRA_PROGRESS_RESET),
            form =
                mapOf(
                    "id_manra" to manraId,
                    "id_manra_chapter" to chapterId,
                ),
            authed = true,
        )
    }

    suspend fun playChapter(
        chapterId: String,
        lastLineId: String? = null,
        force: Boolean = false,
    ): ManraPlayData {
        val cacheKey = if (lastLineId.isNullOrBlank()) "${authTag()}|$chapterId" else null
        if (!force && cacheKey != null) {
            playCache[cacheKey]?.takeIf { it.isFresh(CacheKind.EPISODES) }?.let { return it.value }
        }
        val query =
            buildMap {
                put("id_manra_chapter", chapterId)
                if (!lastLineId.isNullOrBlank()) put("id_last_line", lastLineId)
            }
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.MANRA_CHAPTER_PLAY),
                query = query,
                authed = UserSession.isLoggedIn(),
            )
        val data = UserApiCore.dataOf(root) ?: root
        val chapterObj = data.obj("chapter")
        return ManraPlayData(
            lines = parsePlayLines(data.arr("lines", "line")),
            nextLastLineId = data.firstStr("next_last_line_id", "id_last_line"),
            chapterLiked =
                chapterObj?.boolVal("liked", default = false)
                    ?: data.boolVal("liked", default = false),
            chapterLikes =
                chapterObj?.intVal("likes", default = 0)
                    ?: data.intVal("likes", default = 0),
            commentCount =
                chapterObj?.intVal("comment_count", default = 0)
                    ?: data.intVal("comment_count", default = 0),
        ).also { result ->
            if (cacheKey != null && result.lines.isNotEmpty()) {
                playCache[cacheKey] = CacheEntry(result, SystemClock.elapsedRealtime())
            }
        }
    }

    suspend fun chooseLine(
        manraId: String,
        chapterId: String,
        lineId: String,
        choiceId: String,
    ): List<ManraLine> {
        playCache.remove("${authTag()}|$chapterId")
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.MANRA_CHAPTER_CHOOSE),
                form =
                    mapOf(
                        "id_manra" to manraId,
                        "id_manra_chapter" to chapterId,
                        "id_manra_chapter_line" to lineId,
                        "id_manra_chapter_line_choose" to choiceId,
                    ),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        return parsePlayLines(data.arr("lines", "line"))
    }

    private fun parsePlayLines(arr: JsonArray?): List<ManraLine> {
        if (arr == null) return emptyList()
        return buildList {
            for (el in arr) {
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val choices =
                    buildList {
                        val rawChoices = obj.arr("choices", "choose_list")
                        if (rawChoices != null) {
                            for (cEl in rawChoices) {
                                val cObj = cEl.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                                val cId = cObj.firstStr("id_manra_chapter_line_choose", "id").orEmpty()
                                val cText = cObj.firstStr("text", "choice_text").orEmpty().ifBlank { "-" }
                                add(
                                    ManraChoice(
                                        id = cId,
                                        text = cText,
                                        flag = cObj.str("flag"),
                                        point = cObj.intVal("affection_point", cObj.intVal("point", default = 0)),
                                    ),
                                )
                            }
                        }
                    }
                val heartBase = obj.intVal("heart_lv", default = 3)
                add(
                    ManraLine(
                        id = obj.firstStr("id", "id_manra_chapter_line").orEmpty(),
                        sequence = obj.intVal("sequence", default = size + 1),
                        type = ManraLineType.fromRaw(obj.str("type")),
                        text = obj.str("text").orEmpty(),
                        npcName = obj.firstStr("npc_name", "npc_name_full", "name").orEmpty(),
                        npcId = obj.firstStr("id_manra_npc", "npc_id").orEmpty(),
                        npcPoseId = obj.str("id_manra_npc_pose").orEmpty(),
                        heartLvNpc = obj.intVal("npc_heart_lv", default = heartBase),
                        imageBgUrl = resolveUrl(obj.str("image_bg")),
                        imageNpcUrl = resolveUrl(obj.firstStr("npc_image", "image_npc", "npc_pose_url")),
                        soundBgUrl = resolveUrl(obj.str("sound_bg")),
                        videoUrl = resolveUrl(obj.str("video_url")),
                        videoUseSound = obj.boolVal("video_use_sound", default = false),
                        choices = choices,
                    ),
                )
            }
        }
    }

    suspend fun toggleChapterLike(chapterId: String): Pair<Boolean, Int?> {
        playCache.remove("${authTag()}|$chapterId")
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.MANRA_CHAPTER_LIKE),
                form = mapOf("id_manra_chapter" to chapterId),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val liked = data.boolVal("liked", default = true)
        val likes =
            if (data.has("likes")) {
                data.intVal("likes")
            } else if (data.has("like_count")) {
                data.intVal("like_count")
            } else {
                null
            }
        return liked to likes
    }

    suspend fun recordChapterView(chapterId: String) {
        UserApiCore.request(
            method = "POST",
            path = NativeCore.path(NativeCore.MANRA_CHAPTER_VIEW),
            form = mapOf("id_manra_chapter" to chapterId),
            authed = UserSession.isLoggedIn(),
        )
    }

    suspend fun chapterComments(
        chapterId: String,
        page: Int = 1,
    ): ManraChapterCommentPage {
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.MANRA_CHAPTER_COMMENT),
                query =
                    mapOf(
                        "id_manra_chapter" to chapterId,
                        "page" to page.toString(),
                        "sort" to "newest",
                    ),
                authed = UserSession.isLoggedIn(),
            )
        val data = UserApiCore.dataOf(root) ?: root
        val arr = data.arr("items", "comments", "comment")
        val items =
            buildList {
                if (arr != null) {
                    for (el in arr) {
                        val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                        val id = obj.firstStr("id_manra_chapter_comment", "id").orEmpty()
                        if (id.isBlank()) continue
                        add(
                            ManraChapterComment(
                                id = id,
                                userId = obj.str("id_user").orEmpty(),
                                username = obj.firstStr("sender_name", "username").orEmpty().ifBlank { "-" },
                                pokemon = obj.str("pokemon").orEmpty().ifBlank { "025" },
                                text = obj.str("text").orEmpty(),
                                time = obj.firstStr("key_time", "time").orEmpty(),
                                likeCount = obj.intVal("like_count", default = 0),
                                dislikeCount = obj.intVal("dislike_count", default = 0),
                                replyCount = obj.intVal("reply_count", default = 0),
                                liked = obj.boolVal("liked", default = false),
                                disliked = obj.boolVal("disliked", default = false),
                            ),
                        )
                    }
                }
            }
        val total = data.intVal("total", default = items.size)
        val hasMore = data.boolVal("has_more", default = items.size >= 15)
        return ManraChapterCommentPage(items = items, total = total, hasMore = hasMore)
    }

    suspend fun sendChapterComment(
        chapterId: String,
        text: String,
    ) {
        playCache.remove("${authTag()}|$chapterId")
        UserApiCore.request(
            method = "POST",
            path = NativeCore.path(NativeCore.MANRA_CHAPTER_COMMENT_SEND),
            form =
                mapOf(
                    "id_manra_chapter" to chapterId,
                    "text" to text.trim(),
                ),
            authed = true,
        )
    }

    suspend fun likeChapterComment(commentId: String) {
        UserApiCore.request(
            method = "POST",
            path = NativeCore.path(NativeCore.MANRA_CHAPTER_COMMENT_LIKE),
            form = mapOf("id_manra_chapter_comment" to commentId),
            authed = true,
        )
    }

    suspend fun dislikeChapterComment(commentId: String) {
        UserApiCore.request(
            method = "POST",
            path = NativeCore.path(NativeCore.MANRA_CHAPTER_COMMENT_DISLIKE),
            form = mapOf("id_manra_chapter_comment" to commentId),
            authed = true,
        )
    }

    suspend fun castPanel(
        castId: String,
        force: Boolean = false,
    ): ManraCastPanel {
        val cacheKey = "${authTag()}|$castId"
        if (!force) {
            castPanelCache[cacheKey]?.takeIf { it.isFresh(CacheKind.DETAIL) }?.let { return it.value }
        }
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.MANRA_CAST_PANEL),
                query = mapOf("id_manra_cast" to castId),
                authed = UserSession.isLoggedIn(),
            )
        val data = UserApiCore.dataOf(root) ?: root
        val cast = data.obj("cast") ?: data
        val lines = data.obj("lines") ?: cast.obj("lines")
        return ManraCastPanel(
            castId = cast.firstStr("id_manra_cast", "id").orEmpty().ifBlank { castId },
            npcId = cast.firstStr("id_manra_npc", "npc_id").orEmpty(),
            name = cast.firstStr("full_name", "name").orEmpty(),
            role = cast.str("role").orEmpty(),
            idlePoseUrl =
                resolveUrl(
                    data.firstStr("idle_pose", "image_url", "image")
                        ?: cast.firstStr("idle_pose", "image_url", "image"),
                ),
            shyPoseUrl = resolveUrl(data.str("shy_pose") ?: cast.str("shy_pose")),
            greeting = data.str("greeting") ?: cast.str("greeting").orEmpty(),
            heartLevel = data.intVal("heart_lv", cast.intVal("heart_lv", default = 0)),
            liked = data.boolVal("liked", cast.boolVal("liked", default = false)),
            likes = data.intVal("likes", cast.intVal("likes", default = 0)),
            lineLike = lines?.str("like").orEmpty(),
            lineUnlike = lines?.str("unlike").orEmpty(),
            lineCommentClose = lines?.str("comment_close").orEmpty(),
            lineGalleryClose = lines?.str("gallery_close").orEmpty(),
        ).also {
            castPanelCache[cacheKey] = CacheEntry(it, SystemClock.elapsedRealtime())
        }
    }

    suspend fun toggleCastLike(npcId: String): Pair<Boolean, Int?> {
        castPanelCache.clear()
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.MANRA_CAST_LIKE),
                form = mapOf("id_manra_npc" to npcId),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val liked = data.boolVal("liked", default = true)
        val likes = if (data.has("likes")) data.intVal("likes") else null
        return liked to likes
    }

    suspend fun castGallery(
        castId: String,
        page: Int = 1,
        sort: String = "newest",
        force: Boolean = false,
    ): ManraCastGalleryPage {
        val cacheKey = "${authTag()}|$castId|$page|$sort"
        if (!force) {
            castGalleryCache[cacheKey]?.takeIf { it.isFresh(CacheKind.LIST) }?.let { return it.value }
        }
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.MANRA_CAST_GALLERY),
                query =
                    mapOf(
                        "id_manra_cast" to castId,
                        "page" to page.toString(),
                        "sort" to sort,
                    ),
                authed = UserSession.isLoggedIn(),
            )
        val data = UserApiCore.dataOf(root) ?: root
        val arr = data.arr("items", "gallery")
        val items =
            buildList {
                if (arr != null) {
                    for (el in arr) {
                        val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                        val id = obj.firstStr("id_manra_cast_gallery", "id").orEmpty()
                        val full = resolveUrl(obj.firstStr("image_url", "image")).orEmpty()
                        val thumb = resolveUrl(obj.str("thumb_url")).orEmpty().ifBlank { full }
                        if (id.isBlank() || full.isBlank()) continue
                        add(
                            ManraCastGalleryItem(
                                id = id,
                                imageUrl = full,
                                thumbUrl = thumb,
                                width = obj.intVal("image_width", default = 0),
                                height = obj.intVal("image_height", default = 0),
                                uploaderName = obj.str("uploader_name").orEmpty().ifBlank { "-" },
                                pointCount = obj.intVal("point_count", default = 0),
                                upped = obj.boolVal("upped", default = false),
                            ),
                        )
                    }
                }
            }
        val hasMore = data.boolVal("has_more", default = items.size >= 15)
        return ManraCastGalleryPage(items = items, hasMore = hasMore).also {
            castGalleryCache[cacheKey] = CacheEntry(it, SystemClock.elapsedRealtime())
        }
    }

    suspend fun toggleCastGalleryUp(galleryId: String): Pair<Boolean, Int?> {
        castGalleryCache.clear()
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.MANRA_CAST_GALLERY_UP),
                form = mapOf("id_manra_cast_gallery" to galleryId),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val upped = data.boolVal("upped", default = true)
        val points = if (data.has("point_count")) data.intVal("point_count") else null
        return upped to points
    }

    suspend fun uploadCastGallery(
        castId: String,
        fileName: String,
        bytes: ByteArray,
    ) {
        castGalleryCache.clear()
        UserApiCore.uploadMultipart(
            path = NativeCore.path(NativeCore.MANRA_CAST_GALLERY_UPLOAD),
            fields = mapOf("id_manra_cast" to castId),
            fileField = "image",
            fileName = fileName,
            bytes = bytes,
        )
    }

    suspend fun castComments(
        castId: String,
        page: Int = 1,
    ): ManraCastCommentPage {
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.MANRA_CAST_COMMENT),
                query =
                    mapOf(
                        "id_manra_cast" to castId,
                        "page" to page.toString(),
                    ),
                authed = UserSession.isLoggedIn(),
            )
        val data = UserApiCore.dataOf(root) ?: root
        val arr = data.arr("items", "comments")
        val items =
            buildList {
                if (arr != null) {
                    for (el in arr) {
                        val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                        val id = obj.firstStr("id", "id_manra_cast_comment").orEmpty()
                        val text = obj.str("text").orEmpty()
                        if (id.isBlank() && text.isBlank()) continue
                        add(
                            ManraCastComment(
                                id = id.ifBlank { "${size}_${text.hashCode()}" },
                                text = text,
                                time = obj.firstStr("time", "key_time").orEmpty(),
                                senderName = obj.firstStr("sender_name", "username").orEmpty().ifBlank { "-" },
                                senderType = obj.str("sender_type").orEmpty().ifBlank { "user" },
                                senderUserId = obj.firstStr("id_user", "sender_user_id", "user_id").orEmpty(),
                            ),
                        )
                    }
                }
            }
        val hasMore = data.boolVal("has_more", default = items.size >= 15)
        return ManraCastCommentPage(items = items, hasMore = hasMore)
    }

    suspend fun sendCastComment(
        castId: String,
        text: String,
    ) {
        UserApiCore.request(
            method = "POST",
            path = NativeCore.path(NativeCore.MANRA_CAST_COMMENT_SEND),
            form =
                mapOf(
                    "id_manra_cast" to castId,
                    "text" to text.trim(),
                ),
            authed = true,
        )
    }

    suspend fun castGifts(
        castId: String,
        force: Boolean = false,
    ): List<ManraCastGift> {
        val cacheKey = "${authTag()}|$castId"
        if (!force) {
            castGiftCache[cacheKey]?.takeIf { it.isFresh(CacheKind.LIST) }?.let { return it.value }
        }
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.MANRA_CAST_GIFT),
                query = mapOf("id_manra_cast" to castId),
                authed = UserSession.isLoggedIn(),
            )
        val data = UserApiCore.dataOf(root) ?: root
        val arr = data.arr("items", "gifts") ?: return emptyList()
        return buildList {
            for (el in arr) {
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val id = obj.firstStr("id_manra_npc_gifts", "id").orEmpty()
                if (id.isBlank()) continue
                add(
                    ManraCastGift(
                        id = id,
                        name = obj.str("name").orEmpty().ifBlank { "-" },
                        iconUrl = resolveUrl(obj.firstStr("icon_url", "image", "icon")),
                        affectionPoint = obj.intVal("affection_point", default = 0),
                        coinPrice = obj.intVal("coin_price", default = 0),
                        gemPrice = obj.intVal("gem_price", default = 0),
                        heartLv = obj.intVal("heart_lv", default = 0),
                    ),
                )
            }
        }.also { items ->
            if (items.isNotEmpty()) {
                castGiftCache[cacheKey] = CacheEntry(items, SystemClock.elapsedRealtime())
            }
        }
    }

    suspend fun sendCastGift(
        castId: String,
        giftId: String,
    ): Int? {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.MANRA_CAST_GIFT_SEND),
                form =
                    mapOf(
                        "id_manra_cast" to castId,
                        "id_manra_npc_gifts" to giftId,
                    ),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        return if (data.has("heart_lv")) data.intVal("heart_lv") else null
    }
}
