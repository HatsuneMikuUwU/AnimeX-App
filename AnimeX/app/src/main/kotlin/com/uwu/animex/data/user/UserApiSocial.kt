package com.uwu.animex.data.user

import com.uwu.animex.core.cache.AnimeinProfileCache
import com.uwu.animex.core.cache.ArtworkGalleryCache
import com.uwu.animex.core.cache.UserDiskCache
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import com.uwu.animex.core.security.NativeCore
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.model.AnimeinLoveUser
import com.uwu.animex.data.model.AnimeinMedal
import com.uwu.animex.data.model.AnimeinNotification
import com.uwu.animex.data.model.AnimeinProfileGalleryItem
import com.uwu.animex.data.model.AnimeinSearchUser
import com.uwu.animex.data.model.GlobalChatMessage
import com.uwu.animex.data.model.MovieArtwork
import com.uwu.animex.data.model.MovieArtworkMine
import com.uwu.animex.data.model.MovieArtworkPage
import com.uwu.animex.data.tv.TvPlayback
import com.uwu.animex.data.tv.TvState
import com.uwu.animex.data.tv.TvVoteCatalogEpisode
import com.uwu.animex.data.tv.TvVoteCatalogMovie
import com.uwu.animex.data.tv.TvVoteCatalogPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object UserApiSocial {

    private val gson: Gson get() = UserApiCore.gson

    private fun JsonObject.str(name: String): String? = with(UserApiCore) { str(name) }

    private fun dataOf(obj: JsonObject?): JsonObject? = UserApiCore.dataOf(obj)

    private fun <T> parseList(
        root: JsonObject,
        clazz: Class<T>,
    ): List<T> = UserApiCore.parseList(root, clazz)

    private suspend fun request(
        method: String,
        path: String,
        query: Map<String, String> = emptyMap(),
        form: Map<String, String>? = null,
        jsonBody: Any? = null,
        multipartForm: Boolean = false,
        authed: Boolean = false,
        includeGuestToken: Boolean = true,
        allowAuthRetry: Boolean = true,
        extraHeaders: Map<String, String> = emptyMap(),
        allowNonJsonSuccess: Boolean = false,
    ): JsonObject =
        UserApiCore.request(
            method = method,
            path = path,
            query = query,
            form = form,
            jsonBody = jsonBody,
            multipartForm = multipartForm,
            authed = authed,
            includeGuestToken = includeGuestToken,
            allowAuthRetry = allowAuthRetry,
            extraHeaders = extraHeaders,
            allowNonJsonSuccess = allowNonJsonSuccess,
        )

    private suspend fun uploadMultipart(
        path: String,
        fields: Map<String, String>,
        fileField: String,
        fileName: String,
        bytes: ByteArray,
        allowNonJsonSuccess: Boolean = false,
    ): JsonObject =
        UserApiCore.uploadMultipart(
            path = path,
            fields = fields,
            fileField = fileField,
            fileName = fileName,
            bytes = bytes,
            allowNonJsonSuccess = allowNonJsonSuccess,
        )

    suspend fun discussionList(
        movieId: String,
        page: Int = 1,
        force: Boolean = false,
    ): List<UserApi.Discussion> {
        val cacheKey = "${UserSession.userId() ?: "0"}:movie:$movieId:$page"
        if (!force) {
            UserDiskCache.getDiscussions(cacheKey)?.let { return it }
        }
        val root =
            request(
                "GET",
                NativeCore.path(NativeCore.DISCUSSION_LIST),
                query =
                    mapOf(
                        "id_movie" to movieId,
                        "page" to page.toString(),
                    ),
                authed = UserSession.isLoggedIn(),
            )
        return parseList(root, UserApi.Discussion::class.java).also { UserDiskCache.putDiscussions(cacheKey, it) }
    }

    suspend fun discussionPost(
        movieId: String,
        text: String,
    ): UserApi.Discussion {
        val root =
            request(
                "POST",
                NativeCore.path(NativeCore.DISCUSSION_POST),
                form = mapOf("text" to text, "id_movie" to movieId),
                multipartForm = true,
                authed = true,
            )
        UserDiskCache.clearDiscussions()
        val data = dataOf(root) ?: root
        return gson.fromJson(data, UserApi.Discussion::class.java)
    }

    suspend fun discussionDelete(id: String) {
        request(
            "POST",
            NativeCore.path(NativeCore.DISCUSSION_DELETE),
            form = mapOf("id_movie_discussion" to id),
            authed = true,
        )
        UserDiskCache.clearDiscussions()
    }

    suspend fun discussionEdit(
        movieId: String,
        id: String,
        text: String,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.DISCUSSION_EDIT),
            form = mapOf("text" to text, "id_movie_discussion" to id, "id_movie" to movieId),
            authed = true,
        )
        UserDiskCache.clearDiscussions()
    }

    suspend fun discussionReport(id: String) {
        request(
            "POST",
            NativeCore.path(NativeCore.DISCUSSION_REPORT),
            form = mapOf("id_discussion" to id),
            authed = true,
        )
    }

    suspend fun episodeCommentList(
        episodeId: String,
        page: Int = 0,
        sort: String = "new",
        force: Boolean = false,
    ): List<UserApi.Discussion> {
        val cacheKey = "${UserSession.userId() ?: "0"}:episode:$episodeId:$page:$sort"
        if (!force) {
            UserDiskCache.getDiscussions(cacheKey)?.let { return it }
        }
        val root =
            request(
                "GET",
                NativeCore.path(NativeCore.COMMENT_LIST),
                query =
                    mapOf(
                        "id_episode" to episodeId,
                        "page" to page.toString(),
                        "sort" to sort,
                    ),
                authed = UserSession.isLoggedIn(),
            )
        return parseList(root, UserApi.Discussion::class.java).also { UserDiskCache.putDiscussions(cacheKey, it) }
    }

    suspend fun episodeCommentPost(
        episodeId: String,
        text: String,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.COMMENT_POST),
            form = mapOf("text" to text, "id_episode" to episodeId),
            multipartForm = true,
            authed = true,
        )
        UserDiskCache.clearDiscussions()
    }

    suspend fun episodeCommentDelete(id: String) {
        request(
            "POST",
            NativeCore.path(NativeCore.COMMENT_DELETE),
            form = mapOf("id_comment" to id),
            authed = true,
        )
        UserDiskCache.clearDiscussions()
    }

    suspend fun episodeCommentEdit(
        episodeId: String,
        id: String,
        text: String,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.COMMENT_EDIT),
            form = mapOf("text" to text, "id_comment" to id, "id_episode" to episodeId),
            authed = true,
        )
        UserDiskCache.clearDiscussions()
    }

    suspend fun episodeCommentReport(id: String) {
        request(
            "POST",
            NativeCore.path(NativeCore.COMMENT_REPORT),
            form = mapOf("id_comment" to id),
            authed = true,
        )
    }

    suspend fun cuplixView(clipId: String) {
        request(
            "POST",
            NativeCore.path(NativeCore.FYP_VIEW),
            form = mapOf("id_fyp" to clipId),
            authed = UserSession.isLoggedIn(),
        )
    }

    suspend fun cuplixLike(
        clipId: String,
        liked: Boolean,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.FYP_LIKE),
            form = mapOf("id_fyp" to clipId, "action" to if (liked) "Y" else "N"),
            authed = true,
        )
    }

    suspend fun cuplixCommentList(
        clipId: String,
        force: Boolean = false,
    ): List<UserApi.Discussion> {
        val cacheKey = "${UserSession.userId() ?: "0"}:cuplix:$clipId"
        if (!force) {
            UserDiskCache.getDiscussions(cacheKey)?.let { return it }
        }
        val root =
            request(
                "GET",
                NativeCore.path(NativeCore.FYP_COMMENT_LIST),
                query = mapOf("id_fyp" to clipId),
                authed = UserSession.isLoggedIn(),
            )
        return parseList(root, UserApi.Discussion::class.java).also { UserDiskCache.putDiscussions(cacheKey, it) }
    }

    suspend fun cuplixCommentPost(
        clipId: String,
        text: String,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.FYP_COMMENT_POST),
            form = mapOf("id_fyp" to clipId, "comment" to text),
            authed = true,
        )
        UserDiskCache.clearDiscussions()
    }

    suspend fun cuplixCommentEdit(
        clipId: String,
        commentId: String,
        text: String,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.FYP_COMMENT_EDIT),
            form =
                mapOf(
                    "id_fyp" to clipId,
                    "id_fyp_comment" to commentId,
                    "comment" to text,
                ),
            authed = true,
        )
        UserDiskCache.clearDiscussions()
    }

    suspend fun cuplixCommentDelete(commentId: String) {
        request(
            "POST",
            NativeCore.path(NativeCore.FYP_COMMENT_DELETE),
            form = mapOf("id_fyp_comment" to commentId),
            authed = true,
        )
        UserDiskCache.clearDiscussions()
    }

    suspend fun cuplixCommentReport(commentId: String) {
        request(
            "POST",
            NativeCore.path(NativeCore.FYP_COMMENT_REPORT),
            form = mapOf("id_comment" to commentId),
            authed = true,
        )
    }

    suspend fun userCuplixSave(
        episodeId: String,
        startMs: Long,
        endMs: Long,
        caption: String,
        thumbnailBytes: ByteArray,
    ) {
        val cleanId = episodeId.trim()
        val cleanCaption = caption.trim()
        if (cleanId.isEmpty() || cleanCaption.isEmpty()) return
        uploadMultipart(
            path = NativeCore.path(NativeCore.USER_FYP_SAVE),
            fields =
                mapOf(
                    "id_episode" to cleanId,
                    "time_start" to startMs.coerceAtLeast(0L).toString(),
                    "time_end" to endMs.coerceAtLeast(startMs + 1_000L).toString(),
                    "caption" to cleanCaption,
                ),
            fileField = "thumbnail",
            fileName = "temp_bitmap.png",
            bytes = thumbnailBytes,
        )
    }

    suspend fun userCuplixDelete(fypId: String) {
        val cleanId = fypId.trim()
        if (cleanId.isEmpty()) return
        request(
            "POST",
            NativeCore.path(NativeCore.USER_FYP_DELETE),
            form = mapOf("id_fyp" to cleanId),
            authed = true,
        )
    }

    suspend fun episodeCommentAction(
        commentId: String,
        type: String,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.COMMENT_ACTION),
            form = mapOf("id_comment" to commentId, "type" to type),
            authed = true,
        )
        UserDiskCache.clearDiscussions()
    }

    suspend fun episodeCommentReplies(
        commentId: String,
        page: Int = 1,
        sort: String = "new",
    ): List<UserApi.Discussion> {
        val root = request(
            "GET",
            NativeCore.path(NativeCore.REPLY_LIST),
            query = mapOf("id_comment" to commentId, "page" to page.toString(), "sort" to sort),
            authed = UserSession.isLoggedIn(),
        )
        return parseList(root, UserApi.Discussion::class.java)
    }

    suspend fun episodeCommentReply(
        commentId: String,
        text: String,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.REPLY_POST),
            form = mapOf("id_comment" to commentId, "text" to text),
            multipartForm = true,
            authed = true,
        )
    }

    suspend fun episodeReplyAction(
        replyId: String,
        type: String,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.REPLY_ACTION),
            form = mapOf("id_comment_replay" to replyId, "type" to type),
            authed = true,
        )
    }

    suspend fun episodeReplyEdit(
        replyId: String,
        text: String,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.REPLY_EDIT),
            form = mapOf("id_comment_replay" to replyId, "text" to text),
            authed = true,
        )
    }

    suspend fun episodeReplyDelete(replyId: String) {
        request(
            "POST",
            NativeCore.path(NativeCore.REPLY_DELETE),
            form = mapOf("id_comment_replay" to replyId),
            authed = true,
        )
    }

    suspend fun episodeReplyReport(replyId: String) {
        request(
            "POST",
            NativeCore.path(NativeCore.REPLY_REPORT),
            form = mapOf("id_comment_replay" to replyId),
            authed = true,
        )
    }

    suspend fun moviePosters(
        movieId: String,
        page: Int = 0,
        sort: String = "top",
        forceRefresh: Boolean = false,
    ): MovieArtworkPage =
        fetchMovieArtwork(NativeCore.path(NativeCore.MOVIE_POSTER_LIST), "poster", movieId, page, sort, forceRefresh)

    suspend fun movieCovers(
        movieId: String,
        page: Int = 0,
        sort: String = "top",
        forceRefresh: Boolean = false,
    ): MovieArtworkPage =
        fetchMovieArtwork(NativeCore.path(NativeCore.MOVIE_COVER_LIST), "cover", movieId, page, sort, forceRefresh)

    private suspend fun fetchMovieArtwork(
        path: String,
        listKey: String,
        movieId: String,
        page: Int,
        sort: String,
        forceRefresh: Boolean,
    ): MovieArtworkPage {
        val cacheKey = ArtworkGalleryCache.key(listKey, movieId, sort, page, UserSession.userId())
        if (!forceRefresh) {
            ArtworkGalleryCache.get(cacheKey)?.let { return it }
        }
        val root =
            request(
                method = "GET",
                path = path,
                query =
                    mapOf(
                        "id_movie" to movieId,
                        "page" to page.coerceAtLeast(0).toString(),
                        "sort" to sort,
                    ),
                authed = UserSession.isLoggedIn(),
            )
        val data = dataOf(root)
        val arr = data?.get(listKey)?.takeIf { it.isJsonArray }?.asJsonArray
        val items =
            if (arr != null) {
                val type = TypeToken.getParameterized(List::class.java, MovieArtwork::class.java).type
                runCatching { gson.fromJson<List<MovieArtwork>>(arr, type) }.getOrNull().orEmpty()
            } else {
                emptyList()
            }
        val mineEl = data?.get("mine")?.takeIf { it.isJsonObject }?.asJsonObject
        val mine = mineEl?.let { runCatching { gson.fromJson(it, MovieArtworkMine::class.java) }.getOrNull() }
        val result = MovieArtworkPage(items = items, mine = mine)
        ArtworkGalleryCache.put(cacheKey, result)
        return result
    }

    suspend fun moviePosterAction(
        posterId: String,
        type: String,
    ) {
        request(
            method = "POST",
            path = NativeCore.path(NativeCore.MOVIE_POSTER_ACTION),
            form = mapOf("id_movie_poster" to posterId, "type" to type),
            authed = true,
        )
        ArtworkGalleryCache.invalidateKind("poster")
    }

    suspend fun movieCoverAction(
        coverId: String,
        type: String,
    ) {
        request(
            method = "POST",
            path = NativeCore.path(NativeCore.MOVIE_COVER_ACTION),
            form = mapOf("id_movie_cover" to coverId, "type" to type),
            authed = true,
        )
        ArtworkGalleryCache.invalidateKind("cover")
    }

    suspend fun moviePosterReport(posterId: String) {
        request(
            method = "POST",
            path = NativeCore.path(NativeCore.MOVIE_POSTER_REPORT),
            form = mapOf("id_movie_poster" to posterId),
            authed = true,
        )
    }

    suspend fun movieCoverReport(coverId: String) {
        request(
            method = "POST",
            path = NativeCore.path(NativeCore.MOVIE_COVER_REPORT),
            form = mapOf("id_movie_cover" to coverId),
            authed = true,
        )
    }

    suspend fun moviePosterDelete(posterId: String) {
        request(
            method = "POST",
            path = NativeCore.path(NativeCore.MOVIE_POSTER_DELETE),
            form = mapOf("id_movie_poster" to posterId),
            authed = true,
        )
        ArtworkGalleryCache.invalidateKind("poster")
    }

    suspend fun movieCoverDelete(coverId: String) {
        request(
            method = "POST",
            path = NativeCore.path(NativeCore.MOVIE_COVER_DELETE),
            form = mapOf("id_movie_cover" to coverId),
            authed = true,
        )
        ArtworkGalleryCache.invalidateKind("cover")
    }

    suspend fun uploadMoviePoster(
        movieId: String,
        fileName: String,
        bytes: ByteArray,
    ) {
        uploadMultipart(
            path = NativeCore.path(NativeCore.MOVIE_POSTER_UPLOAD),
            fields = mapOf("id_movie" to movieId),
            fileField = "userfile",
            fileName = fileName,
            bytes = bytes,
        )
        ArtworkGalleryCache.invalidateMovie("poster", movieId)
    }

    suspend fun uploadMovieCover(
        movieId: String,
        fileName: String,
        bytes: ByteArray,
    ) {
        uploadMultipart(
            path = NativeCore.path(NativeCore.MOVIE_COVER_UPLOAD),
            fields = mapOf("id_movie" to movieId),
            fileField = "userfile",
            fileName = fileName,
            bytes = bytes,
        )
        ArtworkGalleryCache.invalidateMovie("cover", movieId)
    }

    suspend fun chatData(
        highestId: String? = null,
        lowestId: String? = null,
    ): GlobalChatFeed {
        val query =
            buildMap {
                highestId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("highest_id", it) }
                lowestId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("lowest_id", it) }
            }
        val root =
            request(
                "GET",
                NativeCore.path(NativeCore.CHAT_DATA),
                query = query,
                authed = UserSession.isLoggedIn(),
            )
        return withContext(Dispatchers.Default) {
            val dataObj = root.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
            val listType = TypeToken.getParameterized(List::class.java, GlobalChatMessage::class.java).type

            fun parseArray(key: String): List<GlobalChatMessage> {
                val arr =
                    dataObj?.get(key)?.takeIf { it.isJsonArray }?.asJsonArray
                        ?: root.get(key)?.takeIf { it.isJsonArray }?.asJsonArray
                        ?: return emptyList()
                return runCatching { gson.fromJson<List<GlobalChatMessage>>(arr, listType) }.getOrNull().orEmpty()
            }

            val newsEl = dataObj?.get("news") ?: root.get("news")
            val newsText =
                when {
                    newsEl == null || newsEl.isJsonNull -> null
                    newsEl.isJsonPrimitive -> newsEl.asString.trim().takeIf {
                        it.isNotEmpty() &&
                            !it.equals("null", true)
                    }
                    newsEl.isJsonObject ->
                        newsEl.asJsonObject
                            .get("value")
                            ?.takeIf { it.isJsonPrimitive }
                            ?.asString
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() && !it.equals("null", true) }
                    else -> null
                }
            val refreshRaw =
                dataObj
                    ?.get("refresh")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asString
                    ?.trim()
                    ?.toLongOrNull()
                    ?: root
                        .get("refresh")
                        ?.takeIf { it.isJsonPrimitive }
                        ?.asString
                        ?.trim()
                        ?.toLongOrNull()
            val refreshMs =
                when {
                    refreshRaw == null || refreshRaw <= 0L -> 5_000L
                    refreshRaw < 1_000L -> refreshRaw * 1_000L
                    else -> refreshRaw
                }.coerceIn(4_000L, 30_000L)

            GlobalChatFeed(
                messages = parseArray("chat"),
                updates = parseArray("chat_update"),
                news = newsText,
                refreshMs = refreshMs,
            )
        }
    }

    suspend fun chatSend(
        text: String,
        replyToId: String? = null,
        movieId: String? = null,
        imageFileName: String? = null,
        imageBytes: ByteArray? = null,
    ) {
        val fields =
            buildMap {
                put("text", text)
                put("id_chat_replay", replyToId?.trim()?.takeIf { it.isNotEmpty() } ?: "0")
                movieId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("id_movie", it) }
            }
        val path = NativeCore.path(NativeCore.CHAT_SEND)
        if (imageBytes != null && imageBytes.isNotEmpty()) {
            uploadMultipart(
                path = path,
                fields = fields,
                fileField = "image",
                fileName = imageFileName?.takeIf { it.isNotBlank() } ?: "chat.jpg",
                bytes = imageBytes,
            )
        } else {
            request(
                "POST",
                path,
                form = fields,
                multipartForm = true,
                authed = true,
            )
        }
    }

    suspend fun chatEdit(
        chatId: String,
        text: String,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.CHAT_EDIT),
            form = mapOf("id_chat" to chatId, "text" to text),
            authed = true,
            allowNonJsonSuccess = true,
        )
    }

    suspend fun chatDelete(chatId: String) {
        request(
            "POST",
            NativeCore.path(NativeCore.CHAT_DELETE),
            form = mapOf("id_chat" to chatId),
            authed = true,
            allowNonJsonSuccess = true,
        )
    }

    suspend fun chatReport(chatId: String) {
        request(
            "POST",
            NativeCore.path(NativeCore.CHAT_REPORT),
            form = mapOf("id_chat" to chatId),
            authed = true,
            allowNonJsonSuccess = true,
        )
    }

    suspend fun userNotifications(
        page: Int = 1,
        force: Boolean = false,
    ): List<AnimeinNotification> {
        val cacheKey = "${UserSession.userId() ?: "0"}:$page"
        if (!force) {
            UserDiskCache.getNotifications(cacheKey)?.let { return it }
        }
        val root =
            request(
                "GET",
                NativeCore.path(NativeCore.USER_NOTIFICATION_LIST),
                query = mapOf("page" to page.toString()),
                authed = true,
            )
        val data = root.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
        val arr = data?.get("notification")?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()
        val type = TypeToken.getParameterized(List::class.java, AnimeinNotification::class.java).type
        val parsed = runCatching { gson.fromJson<List<AnimeinNotification>>(arr, type) }.getOrNull().orEmpty()
        UserDiskCache.putNotifications(cacheKey, parsed)
        return parsed
    }

    suspend fun tvState(channelId: String = TvState.DEFAULT_CHANNEL_ID): TvState {
        val root =
            request(
                method = "GET",
                path = NativeCore.path(NativeCore.TV_STATE),
                query = mapOf("channel_id" to channelId),
                authed = UserSession.isLoggedIn(),
                extraHeaders = mapOf("Cache-Control" to "no-store"),
            )
        val data =
            root.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
                ?: root
        return gson.fromJson(data, TvState::class.java) ?: TvState(channelId = channelId)
    }

    suspend fun tvPlayback(
        channelId: String = TvState.DEFAULT_CHANNEL_ID,
        slotId: String,
    ): TvPlayback? {
        val root =
            request(
                method = "GET",
                path = NativeCore.path(NativeCore.TV_PLAYBACK),
                query = mapOf("channel_id" to channelId, "slot_id" to slotId),
                authed = UserSession.isLoggedIn(),
                extraHeaders = mapOf("Cache-Control" to "no-store"),
            )
        val data =
            root.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
                ?: root
        val playbackObj =
            data.get("playback")?.takeIf { it.isJsonObject }?.asJsonObject
                ?: data
        return runCatching { gson.fromJson(playbackObj, TvPlayback::class.java) }.getOrNull()
    }

    suspend fun tvVoteMovies(
        channelId: String = TvState.DEFAULT_CHANNEL_ID,
        query: String = "",
        cursor: String? = null,
    ): TvVoteCatalogPage<TvVoteCatalogMovie> {
        val params = LinkedHashMap<String, String>()
        params["channel_id"] = channelId
        query.trim().takeIf { it.isNotEmpty() }?.let { params["q"] = it }
        cursor?.trim()?.takeIf { it.isNotEmpty() }?.let { params["cursor"] = it }
        val root =
            request(
                method = "GET",
                path = NativeCore.path(NativeCore.TV_VOTE_MOVIES),
                query = params,
                authed = UserSession.isLoggedIn(),
                extraHeaders = mapOf("Cache-Control" to "no-store"),
            )
        val data = dataOf(root) ?: root
        val arr = data.get("items")?.takeIf { it.isJsonArray }?.asJsonArray
        val items = ArrayList<TvVoteCatalogMovie>()
        if (arr != null) {
            for (el in arr) {
                if (!el.isJsonObject) continue
                val obj = el.asJsonObject
                val movieId = obj.str("movie_id") ?: continue
                val movieTitle = obj.str("movie_title") ?: continue
                val poster = obj.str("image_poster").orEmpty()
                items.add(TvVoteCatalogMovie(movieId = movieId, movieTitle = movieTitle, imagePoster = poster))
            }
        }
        val nextCursor = data.str("next_cursor")?.takeIf { it != cursor }
        return TvVoteCatalogPage(items = items, nextCursor = nextCursor)
    }

    suspend fun tvVoteEpisodes(
        channelId: String = TvState.DEFAULT_CHANNEL_ID,
        movieId: String,
        cursor: String? = null,
    ): TvVoteCatalogPage<TvVoteCatalogEpisode> {
        val params = LinkedHashMap<String, String>()
        params["channel_id"] = channelId
        params["movie_id"] = movieId
        cursor?.trim()?.takeIf { it.isNotEmpty() }?.let { params["cursor"] = it }
        val root =
            request(
                method = "GET",
                path = NativeCore.path(NativeCore.TV_VOTE_EPISODES),
                query = params,
                authed = UserSession.isLoggedIn(),
                extraHeaders = mapOf("Cache-Control" to "no-store"),
            )
        val data = dataOf(root) ?: root
        val arr = data.get("items")?.takeIf { it.isJsonArray }?.asJsonArray
        val items = ArrayList<TvVoteCatalogEpisode>()
        if (arr != null) {
            for (el in arr) {
                if (!el.isJsonObject) continue
                val obj = el.asJsonObject
                val episodeId = obj.str("episode_id") ?: continue
                val episodeNumber = obj.str("episode_number") ?: continue
                items.add(TvVoteCatalogEpisode(episodeId = episodeId, episodeNumber = episodeNumber))
            }
        }
        val nextCursor = data.str("next_cursor")?.takeIf { it != cursor }
        return TvVoteCatalogPage(items = items, nextCursor = nextCursor)
    }

    suspend fun reportUseServerUser(episodeServerId: String) {
        val serverId = episodeServerId.trim()
        if (serverId.isEmpty()) return
        request(
            method = "GET",
            path = NativeCore.path(NativeCore.MOVIE_STREAM_USE_SERVER_USER),
            query = mapOf("id_episode_server" to serverId),
            authed = UserSession.isLoggedIn(),
            extraHeaders = mapOf("Cache-Control" to "no-store"),
        )
    }

    suspend fun claimNotification(notificationId: String): String {
        val cleanId = notificationId.trim()
        require(cleanId.isNotEmpty())
        val root =
            request(
                method = "POST",
                path = NativeCore.path(NativeCore.USER_NOTIFICATION_CLAIM),
                form = mapOf("id_notification" to cleanId),
                authed = true,
            )
        UserDiskCache.clearNotifications()
        UserDiskCache.clearPokemonBag()
        UserDiskCache.clearPokemonShop()
        UserDiskCache.clearMedals()
        AnimeinProfileCache.clear()
        return UserApiCore.messageOf(root) ?: ""
    }

    suspend fun claimAllNotifications(): String {
        val root =
            request(
                method = "POST",
                path = NativeCore.path(NativeCore.USER_NOTIFICATION_CLAIM_ALL),
                form = emptyMap(),
                authed = true,
            )
        UserDiskCache.clearNotifications()
        UserDiskCache.clearPokemonBag()
        UserDiskCache.clearPokemonShop()
        UserDiskCache.clearMedals()
        AnimeinProfileCache.clear()
        return UserApiCore.messageOf(root) ?: ""
    }

    suspend fun findUsers(username: String): List<AnimeinSearchUser> {
        val q = username.trim().removePrefix("@")
        if (q.length < 2) return emptyList()
        val root =
            request(
                method = "GET",
                path = NativeCore.path(NativeCore.USER_FIND),
                query = mapOf("username" to q),
                authed = UserSession.isLoggedIn(),
            )
        val data = dataOf(root)
        val arr =
            data?.get("user")?.takeIf { it.isJsonArray }?.asJsonArray
                ?: data?.get("users")?.takeIf { it.isJsonArray }?.asJsonArray
                ?: data?.get("data")?.takeIf { it.isJsonArray }?.asJsonArray
                ?: root.get("data")?.takeIf { it.isJsonArray }?.asJsonArray
                ?: return emptyList()
        return buildList {
            for (el in arr) {
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val id =
                    obj
                        .get("id")
                        ?.takeIf { !it.isJsonNull }
                        ?.asString
                        ?.trim()
                        ?: obj
                            .get("id_user")
                            ?.takeIf { !it.isJsonNull }
                            ?.asString
                            ?.trim()
                        ?: continue
                val uname =
                    obj
                        .get("username")
                        ?.takeIf { !it.isJsonNull }
                        ?.asString
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?: continue
                val rank = obj
                    .get("rank")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                val proRaw = obj
                    .get("pro")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.trim()
                val isPro = proRaw == "1" || proRaw.equals("true", ignoreCase = true)
                add(
                    AnimeinSearchUser(
                        id = id,
                        username = uname,
                        avatar = UserApiCore.avatarOf(obj),
                        rank = rank,
                        isPro = isPro,
                    ),
                )
            }
        }
    }

    suspend fun profileGallery(
        targetUserId: String,
        forceRefresh: Boolean = false,
    ): List<AnimeinProfileGalleryItem> {
        val target = targetUserId.trim()
        if (target.isEmpty()) return emptyList()
        val myId = UserSession.userId().orEmpty().ifBlank { "0" }
        val cacheKey = "$myId:$target"
        if (!forceRefresh) {
            UserDiskCache.getProfileGallery(cacheKey)?.let { return it }
        }
        val root =
            request(
                method = "GET",
                path = NativeCore.path(NativeCore.PROFILE_GALLERY),
                query =
                    mapOf(
                        "id_me" to myId,
                        "id_other" to target,
                    ),
                authed = UserSession.isLoggedIn(),
            )
        val data = dataOf(root) ?: return emptyList()
        val result = mutableListOf<AnimeinProfileGalleryItem>()

        fun collectFrom(
            key: String,
            defaultType: String,
        ) {
            val arr = data.get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: return
            for (el in arr) {
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val img = obj
                    .get("image")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.trim()
                    .orEmpty()
                if (img.isEmpty()) continue
                val id = obj
                    .get("id")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.trim()
                    .orEmpty()
                val movieId = obj
                    .get("id_movie")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.trim()
                    .orEmpty()
                val rawType = obj
                    .get("type")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.trim()
                    .orEmpty()
                val type = rawType.ifBlank { defaultType }.lowercase()
                val point = obj
                    .get("point")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.toIntOrNull() ?: 0
                val adminChoice = obj.get("admin_choice")?.takeIf { !it.isJsonNull }?.asString == "1"
                result.add(
                    AnimeinProfileGalleryItem(
                        id = id.ifBlank { "${type}_${result.size}" },
                        movieId = movieId,
                        image = Api.absUrl(img) ?: img,
                        type = type,
                        point = point,
                        adminChoice = adminChoice,
                    ),
                )
            }
        }

        collectFrom("poster", "poster")
        collectFrom("cover", "cover")
        if (result.isEmpty()) {
            collectFrom("gallery", "poster")
            collectFrom("items", "poster")
        }
        UserDiskCache.putProfileGallery(cacheKey, result)
        return result
    }

    suspend fun myMedals(forceRefresh: Boolean = false): List<AnimeinMedal> {
        val cacheKey = "self:${UserSession.userId()?.takeIf { it.isNotBlank() } ?: "0"}"
        if (!forceRefresh) {
            UserDiskCache.getMedals(cacheKey)?.let { return it }
        }
        val root =
            request(
                method = "GET",
                path = NativeCore.path(NativeCore.USER_PROFILE_MEDAL),
                authed = true,
            )
        return parseMedals(root).also { UserDiskCache.putMedals(cacheKey, it) }
    }

    suspend fun otherProfileMedals(
        targetUserId: String,
        forceRefresh: Boolean = false,
    ): List<AnimeinMedal> {
        val target = targetUserId.trim()
        if (target.isEmpty()) return emptyList()
        val myId = UserSession.userId().orEmpty().ifBlank { "0" }
        val cacheKey = "other:$myId:$target"
        if (!forceRefresh) {
            UserDiskCache.getMedals(cacheKey)?.let { return it }
        }
        val root =
            request(
                method = "GET",
                path = NativeCore.path(NativeCore.PROFILE_MEDAL),
                query =
                    mapOf(
                        "id_me" to myId,
                        "id_other" to target,
                    ),
                authed = UserSession.isLoggedIn(),
            )
        return parseMedals(root).also { UserDiskCache.putMedals(cacheKey, it) }
    }

    suspend fun calculateMedals(): String? {
        val root =
            request(
                method = "POST",
                path = NativeCore.path(NativeCore.USER_MEDAL_CALCULATE),
                form = emptyMap(),
                authed = true,
            )
        UserDiskCache.clearMedals()
        AnimeinProfileCache.clear()
        return UserApiCore.messageOf(root)
    }

    suspend fun otherProfilePokemon(
        targetUserId: String,
        page: Int = 1,
        forceRefresh: Boolean = false,
    ): List<BattlePokemon> {
        val target = targetUserId.trim()
        if (target.isEmpty()) return emptyList()
        val myId = UserSession.userId().orEmpty().ifBlank { "0" }
        val cacheKey = "other:$myId:$target:$page"
        if (!forceRefresh) {
            UserDiskCache.getOtherPokemon(cacheKey)?.let { return it }
        }
        val root =
            request(
                method = "GET",
                path = NativeCore.path(NativeCore.PROFILE_POKEMON),
                query =
                    mapOf(
                        "id_other" to target,
                        "page" to page.toString(),
                    ),
                authed = UserSession.isLoggedIn(),
            )
        val data = dataOf(root) ?: root
        val arr = data.get("pokemon")?.takeIf { it.isJsonArray }?.asJsonArray
        val items =
            buildList {
                if (arr != null) {
                    for (el in arr) {
                        val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                        UserApiBattle.parsePokemon(obj)?.let(::add)
                    }
                }
            }
        UserDiskCache.putOtherPokemon(cacheKey, items)
        return items
    }

    private fun parseMedals(root: JsonObject): List<AnimeinMedal> {
        val data = dataOf(root) ?: return emptyList()
        val arr =
            data.get("medal")?.takeIf { it.isJsonArray }?.asJsonArray
                ?: data.get("medals")?.takeIf { it.isJsonArray }?.asJsonArray
                ?: return emptyList()
        return buildList {
            for (el in arr) {
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val id = obj
                    .get("id")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.trim()
                    .orEmpty()
                val name = obj
                    .get("name")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.trim()
                    .orEmpty()
                if (name.isEmpty()) continue
                val desc = obj
                    .get("desc")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.trim()
                    .orEmpty()
                val rawImg = obj
                    .get("image")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.trim()
                val activeRaw = obj
                    .get("active")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.trim()
                val active = activeRaw == "1" || activeRaw.equals("true", ignoreCase = true)
                val progress = obj
                    .get("progress")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.trim()
                    .orEmpty()
                add(
                    AnimeinMedal(
                        id = id.ifBlank { "medal_$size" },
                        name = name,
                        desc = desc,
                        image = rawImg?.takeIf { it.isNotEmpty() }?.let { Api.absUrl(it) ?: it },
                        active = active,
                        progress = progress,
                    ),
                )
            }
        }
    }

    suspend fun loveUsers(
        loping: Boolean,
        page: Int = 1,
        forceRefresh: Boolean = false,
    ): List<AnimeinLoveUser> {
        val myId = UserSession.userId()?.takeIf { it.isNotBlank() } ?: "0"
        val cacheKey = "$myId:${if (loping) "loping" else "lopers"}:$page"
        if (!forceRefresh) {
            UserDiskCache.getLoveUsers(cacheKey)?.let { return it }
        }
        val op = if (loping) NativeCore.USER_LOVE_LOPING else NativeCore.USER_LOVE_LOPERS
        val root =
            request(
                method = "GET",
                path = NativeCore.path(op),
                query = mapOf("page" to page.toString()),
                authed = true,
            )
        val data = dataOf(root) ?: return emptyList()
        val arr =
            data.get("loping")?.takeIf { it.isJsonArray }?.asJsonArray
                ?: data.get("lopers")?.takeIf { it.isJsonArray }?.asJsonArray
                ?: data.get("love")?.takeIf { it.isJsonArray }?.asJsonArray
                ?: return emptyList()
        return buildList {
            for (el in arr) {
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val uid =
                    obj
                        .get("id_user")
                        ?.takeIf { !it.isJsonNull }
                        ?.asString
                        ?.trim()
                        ?: obj
                            .get("id")
                            ?.takeIf { !it.isJsonNull }
                            ?.asString
                            ?.trim()
                        ?: continue
                val uname = obj
                    .get("username")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.trim()
                    .orEmpty()
                if (uname.isEmpty()) continue
                val id = obj
                    .get("id")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.trim()
                    .orEmpty()
                    .ifBlank { uid }
                val rank = obj
                    .get("rank")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                val proRaw = obj
                    .get("pro")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.trim()
                val isPro = proRaw == "1" || proRaw.equals("true", ignoreCase = true)
                val likes = obj
                    .get("likes")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.toLongOrNull() ?: 0L
                val views = obj
                    .get("views")
                    ?.takeIf { !it.isJsonNull }
                    ?.asString
                    ?.toLongOrNull() ?: 0L
                add(
                    AnimeinLoveUser(
                        id = id,
                        userId = uid,
                        username = uname,
                        avatar = UserApiCore.avatarOf(obj),
                        rank = rank,
                        isPro = isPro,
                        likes = likes,
                        views = views,
                    ),
                )
            }
        }.also { UserDiskCache.putLoveUsers(cacheKey, it) }
    }
}
