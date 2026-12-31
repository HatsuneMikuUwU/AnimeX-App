package com.uwu.animex.data.user

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.uwu.animex.R
import com.uwu.animex.core.cache.AnimeinProfileCache
import com.uwu.animex.core.cache.UserDiskCache
import com.uwu.animex.core.network.ApiException
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.security.NativeCore
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.AnimeinLoveUser
import com.uwu.animex.data.model.AnimeinMedal
import com.uwu.animex.data.model.AnimeinNotification
import com.uwu.animex.data.model.AnimeinProfileGalleryItem
import com.uwu.animex.data.model.AnimeinSearchUser
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.model.MovieArtworkPage
import com.uwu.animex.data.tv.TvPlayback
import com.uwu.animex.data.tv.TvState
import com.uwu.animex.data.tv.TvVoteCatalogEpisode
import com.uwu.animex.data.tv.TvVoteCatalogMovie
import com.uwu.animex.data.tv.TvVoteCatalogPage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object UserApi {
    const val APK_VER = "5.3.1"

    private val gson: Gson get() = UserApiCore.gson

    private fun JsonObject.str(name: String): String? = with(UserApiCore) { str(name) }

    private fun dataOf(obj: JsonObject?): JsonObject? = UserApiCore.dataOf(obj)

    private fun messageOf(obj: JsonObject?): String? = UserApiCore.messageOf(obj)

    private fun pokemonFrom(obj: JsonObject?): String? = UserApiCore.pokemonFrom(obj)

    private fun avatarOf(
        user: JsonObject,
        container: JsonObject? = null,
    ): String? = UserApiCore.avatarOf(user, container)

    private suspend fun fetchActivePokemonUrl(
        userId: String,
        accessToken: String? = null,
    ): String? = UserApiCore.fetchActivePokemonUrl(userId, accessToken)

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

    private val _favoriteCache = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val favoriteCache: StateFlow<Map<String, Boolean>> = _favoriteCache.asStateFlow()

    fun rememberFavorite(
        movieId: String,
        favorite: Boolean,
    ) {
        if (movieId.isBlank() || !UserSession.isLoggedIn()) return
        if (_favoriteCache.value[movieId] == favorite) return
        _favoriteCache.value = _favoriteCache.value + (movieId to favorite)
    }

    fun clearFavoriteCache() {
        _favoriteCache.value = emptyMap()
        AnimeinProfileCache.clear()
        UserDiskCache.clearAll()
    }

    fun invalidateGuestToken() = UserApiCore.invalidateGuestToken()

    suspend fun ensureGuestToken(forceRefresh: Boolean = false): String? = UserApiCore.ensureGuestToken(forceRefresh)

    suspend fun ensureAccessToken(forceRefresh: Boolean = false): String? = UserApiCore.ensureAccessToken(forceRefresh)

    suspend fun refreshAccessToken(expectedToken: String? = null): String? =
        UserApiCore.refreshAccessToken(expectedToken)

    suspend fun logout() {
        val token = UserSession.accessToken()
        UserSession.clear()
        clearFavoriteCache()
        if (token.isNullOrBlank()) return
        val _ =
            runSuspendCatching {
                request(
                    method = "POST",
                    path = NativeCore.path(NativeCore.AUTH_LOGOUT),
                    authed = false,
                    includeGuestToken = false,
                    allowAuthRetry = false,
                    extraHeaders = mapOf("Authorization" to "Bearer $token"),
                )
            }
    }

    suspend fun logoutAll() {
        val token = UserSession.accessToken()
        UserSession.clear()
        clearFavoriteCache()
        if (token.isNullOrBlank()) return
        val _ =
            runSuspendCatching {
                request(
                    method = "POST",
                    path = NativeCore.path(NativeCore.AUTH_LOGOUT_ALL),
                    authed = false,
                    includeGuestToken = false,
                    allowAuthRetry = false,
                    extraHeaders = mapOf("Authorization" to "Bearer $token"),
                )
            }
    }

    suspend fun register(
        username: String,
        email: String,
        password: String,
        pokemon: String = "152",
    ): String {
        val root =
            request(
                method = "POST",
                path = NativeCore.path(NativeCore.AUTH_REGISTER),
                form =
                    mapOf(
                        "username" to username.trim(),
                        "email" to email.trim(),
                        "password" to password,
                        "pokemon" to pokemon.ifBlank { "152" },
                    ),
                authed = false,
                includeGuestToken = false,
                allowAuthRetry = false,
            )
        return messageOf(root) ?: AppStrings.get(R.string.str_register_success)
    }

    suspend fun forgetPassword(email: String): String {
        val root =
            request(
                method = "POST",
                path = NativeCore.path(NativeCore.AUTH_FORGET),
                form = mapOf("email" to email.trim()),
                authed = false,
                includeGuestToken = false,
                allowAuthRetry = false,
            )
        return messageOf(root) ?: AppStrings.get(R.string.str_forget_password_sent)
    }

    fun clearProfileCaches() {
        UserDiskCache.clearProfileCaches()
        UserApiCore.clearActivePokemonCache()
    }

    private suspend fun fetchProfile(
        id: String?,
        key: String?,
        accessToken: String?,
    ): UserProfile {
        val useSessionAuth = accessToken.isNullOrBlank() && UserSession.isLoggedIn()
        val extraHeaders =
            if (!accessToken.isNullOrBlank()) {
                mapOf("Authorization" to "Bearer $accessToken")
            } else {
                emptyMap()
            }
        val root =
            request(
                "GET",
                NativeCore.path(NativeCore.USER_PROFILE),
                authed = useSessionAuth,
                extraHeaders = extraHeaders,
            )
        val data = dataOf(root)
        val user =
            data?.get("user")?.takeIf { it.isJsonObject }?.asJsonObject
                ?: data?.takeIf { it.str("id") != null || it.str("username") != null }
                ?: throw ApiException.Remote(AppStrings.get(R.string.str_profile_not_found))
        val resolvedId = user.str("id") ?: id
        var resolvedImage = avatarOf(user, data)
        if ((resolvedImage == null || !resolvedImage.contains("/pokemon/", ignoreCase = true)) &&
            !resolvedId.isNullOrBlank()
        ) {
            fetchActivePokemonUrl(resolvedId, accessToken)?.let {
                resolvedImage = it
            }
        }
        return UserProfile(
            id = resolvedId,
            username = user.str("username"),
            email = user.str("email"),
            image = resolvedImage,
            keyClient = key ?: user.str("key_client"),
            accessToken = accessToken,
            views = user.str("views")?.toLongOrNull(),
            likes = user.str("likes")?.toLongOrNull(),
            contribs = user.str("contribs")?.toLongOrNull(),
            moneyCoin = user.str("money_coin")?.trim()?.toLongOrNull(),
            moneyGem = user.str("money_gem")?.trim()?.toLongOrNull(),
            dateJoin = user.str("date_join"),
            rankBattle = user.str("data_rank_battle")?.toIntOrNull() ?: 0,
            shareFavorites = user.str("flag_movie").equals("Y", ignoreCase = true),
        )
    }

    suspend fun fetchOtherProfile(
        userId: String,
        force: Boolean = false,
    ): OtherUserProfile {
        val targetId = userId.trim()
        require(targetId.isNotEmpty()) { AppStrings.get(R.string.str_profile_not_found) }
        val cacheKey = "${UserSession.userId() ?: "0"}:$targetId"
        if (!force) {
            UserDiskCache.getOtherProfile(cacheKey)?.let { return it }
        }
        val root =
            request(
                "GET",
                NativeCore.path(NativeCore.PROFILE_OTHER),
                query = mapOf("id_other" to targetId),
                authed = UserSession.isLoggedIn(),
            )
        val data = dataOf(root) ?: root
        val user =
            data.get("user")?.takeIf { it.isJsonObject }?.asJsonObject
                ?: throw ApiException.Remote(AppStrings.get(R.string.str_profile_not_found))
        val likedFlag = data.get("like")?.takeIf { it.isJsonPrimitive }?.asBoolean == true
        val reportedFlag =
            data.get("report")?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive?.let { prim ->
                (prim.isBoolean && prim.asBoolean) ||
                    prim.asString.equals("true", ignoreCase = true) ||
                    prim.asString == "1"
            } == true
        val favCount = data.str("count_movie")?.toIntOrNull() ?: 0
        val rankBattle = user.str("data_rank_battle")?.toIntOrNull() ?: 0
        val profile =
            OtherUserProfile(
                id = user.str("id") ?: targetId,
                username = user.str("username"),
                image = avatarOf(user, data),
                views = user.str("views")?.toLongOrNull() ?: 0L,
                likes = user.str("likes")?.toLongOrNull() ?: 0L,
                contribs = user.str("contribs")?.toLongOrNull() ?: 0L,
                dateJoin = user.str("date_join"),
                rankBattle = rankBattle,
                likedByMe = likedFlag,
                reportedByMe = reportedFlag,
                favoriteCount = favCount,
            )
        UserDiskCache.putOtherProfile(cacheKey, profile)
        return profile
    }

    suspend fun otherProfileFavorites(
        userId: String,
        page: Int = 0,
        force: Boolean = false,
    ): List<Movie> {
        val targetId = userId.trim()
        if (targetId.isEmpty()) return emptyList()
        val cacheKey = "${UserSession.userId() ?: "0"}:$targetId:$page"
        if (!force) {
            UserDiskCache.getOtherFavorites(cacheKey)?.let { return it }
        }
        val root =
            request(
                "GET",
                NativeCore.path(NativeCore.PROFILE_MOVIE),
                query =
                    mapOf(
                        "id_other" to targetId,
                        "page" to page.toString(),
                    ),
                authed = UserSession.isLoggedIn(),
            )
        val items = parseList(root, Movie::class.java)
        UserDiskCache.putOtherFavorites(cacheKey, items)
        return items
    }

    suspend fun likeOtherProfile(
        userId: String,
        like: Boolean,
    ) {
        val targetId = userId.trim()
        if (targetId.isEmpty()) return
        request(
            "POST",
            NativeCore.path(NativeCore.USER_PROFILE_LIKE),
            form =
                mapOf(
                    "id_user_like" to targetId,
                    "action" to if (like) "1" else "-1",
                ),
            authed = true,
        )
        UserDiskCache.removeOtherProfile("${UserSession.userId() ?: "0"}:$targetId")
        UserDiskCache.clearLoveUsers()
    }

    suspend fun viewOtherProfile(userId: String) {
        val targetId = userId.trim()
        val myId = UserSession.userId()
        if (targetId.isEmpty() || !UserSession.isLoggedIn() || targetId == myId) return
        request(
            "POST",
            NativeCore.path(NativeCore.USER_PROFILE_VIEW),
            form = mapOf("id_user_view" to targetId),
            authed = true,
        )
    }

    suspend fun reportOtherProfile(
        userId: String,
        reason: String,
    ) {
        val targetId = userId.trim()
        val cleanReason = reason.trim()
        if (targetId.isEmpty() || cleanReason.isEmpty()) return
        request(
            "POST",
            NativeCore.path(NativeCore.USER_REPORT_DO),
            form =
                mapOf(
                    "id_user_report" to targetId,
                    "reason" to cleanReason,
                ),
            authed = true,
        )
        UserDiskCache.removeOtherProfile("${UserSession.userId() ?: "0"}:$targetId")
    }

    suspend fun unreportOtherProfile(userId: String) {
        val targetId = userId.trim()
        if (targetId.isEmpty()) return
        request(
            "POST",
            NativeCore.path(NativeCore.USER_REPORT_UN),
            form = mapOf("id_user_report" to targetId),
            authed = true,
        )
        UserDiskCache.removeOtherProfile("${UserSession.userId() ?: "0"}:$targetId")
    }

    suspend fun reportEpisode(
        episodeId: String,
        message: String,
    ) {
        val targetId = episodeId.trim()
        val cleanMessage = message.trim()
        if (targetId.isEmpty() || cleanMessage.isEmpty()) return
        request(
            "POST",
            NativeCore.path(NativeCore.EPISODE_REPORT),
            form =
                mapOf(
                    "id_episode" to targetId,
                    "message" to cleanMessage,
                ),
            authed = true,
        )
    }

    suspend fun editMovieInfo(
        movieId: String,
        type: String,
        value: String,
    ): String? {
        val cleanMovieId = movieId.trim()
        val cleanType = type.trim()
        val cleanValue = value.trim()
        if (cleanMovieId.isEmpty() || cleanType.isEmpty() || cleanValue.isEmpty()) return null
        val root =
            request(
                "POST",
                NativeCore.path(NativeCore.USER_MOVIE_EDIT),
                form =
                    mapOf(
                        "id_movie" to cleanMovieId,
                        "type" to cleanType,
                        "value" to cleanValue,
                    ),
                authed = true,
            )
        return messageOf(root)
    }

    suspend fun refreshCurrentProfile(): UserProfile? {
        val current = UserSession.user.value ?: return null
        if (!current.isAuthenticated) return null
        val fetched =
            runSuspendCatching {
                fetchProfile(current.id, current.keyClient, accessToken = null)
            }.getOrNull() ?: return null
        var updated: UserProfile? = null
        UserSession.update { cur ->
            cur
                .copy(
                    id = fetched.id ?: cur.id,
                    username = fetched.username ?: cur.username,
                    email = fetched.email ?: cur.email,
                    image = fetched.image ?: cur.image,
                    keyClient = fetched.keyClient ?: cur.keyClient,
                    views = fetched.views ?: cur.views,
                    likes = fetched.likes ?: cur.likes,
                    contribs = fetched.contribs ?: cur.contribs,
                    moneyCoin = fetched.moneyCoin ?: cur.moneyCoin,
                    moneyGem = fetched.moneyGem ?: cur.moneyGem,
                    dateJoin = fetched.dateJoin ?: cur.dateJoin,
                    rankBattle = if (fetched.rankBattle > 0) fetched.rankBattle else cur.rankBattle,
                    shareFavorites = fetched.shareFavorites,
                ).also { updated = it }
        }
        return updated
    }

    private suspend fun sessionFrom(
        root: JsonObject,
        fallbackMessage: String,
    ): UserProfile {
        val tokens = parseAuthTokens(root, System.currentTimeMillis())
        UserApiCore.cacheGuestToken(tokens)

        val user = dataOf(root)?.get("user")?.takeIf { it.isJsonObject }?.asJsonObject
        val id = user?.str("id")
        val key = user?.str("key_client")
        val accessToken = tokens.accessToken

        if (accessToken.isNullOrBlank()) {
            throw ApiException.Remote(messageOf(root) ?: fallbackMessage)
        }

        val baseProfile =
            UserProfile(
                id = id,
                username = user?.str("username"),
                email = user?.str("email"),
                image = user?.let { avatarOf(it, dataOf(root)) },
                keyClient = key,
                accessToken = accessToken,
                refreshToken = tokens.refreshToken,
                tokenExpiresAt = tokens.expiresAtMs,
                tokenRefreshAt = tokens.refreshAtMs,
                refreshTokenExpiresAt = tokens.refreshExpiresAtMs,
                moneyCoin = user?.str("money_coin")?.trim()?.toLongOrNull(),
                moneyGem = user?.str("money_gem")?.trim()?.toLongOrNull(),
            )

        return runSuspendCatching { fetchProfile(id, key, accessToken) }
            .getOrNull()
            ?.let { fetched ->
                baseProfile.copy(
                    id = fetched.id ?: baseProfile.id,
                    username = fetched.username ?: baseProfile.username,
                    email = fetched.email ?: baseProfile.email,
                    image = fetched.image ?: baseProfile.image,
                    keyClient = fetched.keyClient ?: baseProfile.keyClient,
                    views = fetched.views ?: baseProfile.views,
                    likes = fetched.likes ?: baseProfile.likes,
                    contribs = fetched.contribs ?: baseProfile.contribs,
                    moneyCoin = fetched.moneyCoin ?: baseProfile.moneyCoin,
                    moneyGem = fetched.moneyGem ?: baseProfile.moneyGem,
                    dateJoin = fetched.dateJoin ?: baseProfile.dateJoin,
                    rankBattle = if (fetched.rankBattle > 0) fetched.rankBattle else baseProfile.rankBattle,
                    shareFavorites = fetched.shareFavorites,
                )
            }
            ?: baseProfile
    }

    suspend fun sessionFromJson(rawJson: String): UserProfile {
        val parsed =
            runCatching { JsonParser.parseString(rawJson).takeIf { it.isJsonObject }?.asJsonObject }
                .getOrNull()
                ?: throw ApiException.Parse()
        val wrapped =
            if (parsed.has("data")) {
                parsed
            } else {
                JsonObject().apply { add("data", parsed) }
            }
        return sessionFrom(wrapped, AppStrings.get(R.string.str_invalid_login_credentials))
    }

    suspend fun login(
        usernameOrEmail: String,
        password: String,
    ): UserProfile {
        val root =
            request(
                method = "POST",
                path = NativeCore.path(NativeCore.AUTH_LOGIN),
                form =
                    mapOf(
                        "username_or_email" to usernameOrEmail,
                        "password" to password,
                        "device_name" to UserApiCore.deviceName(),
                    ),
                includeGuestToken = false,
            )
        return sessionFrom(root, AppStrings.get(R.string.str_invalid_login_credentials))
    }

    data class Discussion(
        @com.google.gson.annotations.SerializedName("id") val id: String? = null,
        @com.google.gson.annotations.SerializedName(
            value = "user_id",
            alternate = ["id_user"],
        ) val userId: String? = null,
        @com.google.gson.annotations.SerializedName(
            value = "username",
            alternate = ["user_name"],
        ) val username: String? =
            null,
        @com.google.gson.annotations.SerializedName("image") val image: String? = null,
        @com.google.gson.annotations.SerializedName(
            value = "user_pokemon",
            alternate = ["pokemon", "pokemon_active"],
        ) val pokemon: String? = null,
        @com.google.gson.annotations.SerializedName("text") val text: String? = null,
        @com.google.gson.annotations.SerializedName("message") val message: String? = null,
        @com.google.gson.annotations.SerializedName("content") val content: String? = null,
        @com.google.gson.annotations.SerializedName("created_at") val createdAt: String? = null,
        @com.google.gson.annotations.SerializedName(
            value = "time",
            alternate = ["key_time"],
        ) val time: String? = null,
        @com.google.gson.annotations.SerializedName("time_updated") val timeUpdated: String? = null,
        @com.google.gson.annotations.SerializedName("type") val type: String? = null,
        @com.google.gson.annotations.SerializedName("rank") val rank: String? = null,
        @com.google.gson.annotations.SerializedName("like") val likeCount: String? = null,
        @com.google.gson.annotations.SerializedName("dislike") val dislikeCount: String? = null,
        @com.google.gson.annotations.SerializedName("replay") val replyCount: String? = null,
        @com.google.gson.annotations.SerializedName("is_like") val reaction: String? = null,
    ) {
        fun body(): String = text ?: message ?: content ?: ""
    }

    suspend fun setFavorite(
        movieId: String,
        favorite: Boolean,
    ) {
        request(
            "POST",
            NativeCore.path(if (favorite) NativeCore.USER_FAVORITE_DO else NativeCore.USER_FAVORITE_UN),
            form = mapOf("id_movie" to movieId),
            authed = true,
        )
        rememberFavorite(movieId, favorite)
        AnimeinProfileCache.onFavoriteChanged(movieId, favorite)
        Api.invalidateDetail(movieId)
    }

    suspend fun favoriteMovies(page: Int = 0): List<Movie> {
        val root =
            request(
                "GET",
                NativeCore.path(NativeCore.USER_FAVORITE_MOVIE),
                query = mapOf("page" to page.toString()),
                authed = true,
            )
        val list = parseList(root, Movie::class.java)
        if (list.isNotEmpty() && UserSession.isLoggedIn()) {
            val updates = list.mapNotNull { m -> m.id?.takeIf { it.isNotBlank() }?.let { it to true } }
            if (updates.isNotEmpty()) {
                _favoriteCache.value = _favoriteCache.value + updates
            }
        }
        return list
    }

    suspend fun historyMovies(): List<Movie> {
        val root =
            request(
                "GET",
                NativeCore.path(NativeCore.USER_HISTORY_MOVIE),
                authed = true,
            )
        return parseList(root, Movie::class.java)
    }

    suspend fun historyEpisodes(): List<AnimeinHistoryItem> {
        val root =
            request(
                "GET",
                NativeCore.path(NativeCore.USER_HISTORY_EPISODE),
                authed = true,
            )
        return parseList(root, AnimeinHistoryItem::class.java)
    }

    suspend fun removeHistory(historyId: String) {
        if (historyId.isBlank()) return
        request(
            "POST",
            NativeCore.path(NativeCore.USER_HISTORY_REMOVE),
            form = mapOf("id" to historyId),
            authed = true,
        )
    }

    suspend fun recordHistory(
        episodeId: String,
        movieId: String,
    ) {
        if (!UserSession.isLoggedIn()) return
        if (episodeId.isBlank() || movieId.isBlank()) return
        request(
            "POST",
            NativeCore.path(NativeCore.USER_HISTORY_DO),
            form = mapOf("id_episode" to episodeId, "id_movie" to movieId),
            authed = true,
        )
    }

    suspend fun updateUsername(username: String) {
        val clean = username.trim()
        request(
            "POST",
            NativeCore.path(NativeCore.USER_PROFILE_USERNAME),
            form = mapOf("username" to clean),
            authed = true,
        )
        UserSession.update { it.copy(username = clean) }
        AnimeinProfileCache.clear()
    }

    suspend fun updateEmail(email: String) {
        val clean = email.trim()
        request(
            "POST",
            NativeCore.path(NativeCore.USER_PROFILE_EMAIL),
            form = mapOf("email" to clean),
            authed = true,
        )
        UserSession.update { it.copy(email = clean) }
        AnimeinProfileCache.clear()
    }

    suspend fun updatePassword(
        oldPassword: String,
        newPassword: String,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.USER_PROFILE_PASSWORD),
            form = mapOf("pass_old" to oldPassword, "pass_new" to newPassword),
            authed = true,
        )
        UserSession.clear()
        clearFavoriteCache()
        clearProfileCaches()
    }

    suspend fun setFavoriteShare(shared: Boolean) {
        request(
            "POST",
            NativeCore.path(NativeCore.USER_FAVORITE_SHARE),
            form = mapOf("flag" to if (shared) "Y" else "N"),
            authed = true,
        )
        UserSession.update { it.copy(shareFavorites = shared) }
        AnimeinProfileCache.clear()
    }

    suspend fun discussionList(
        movieId: String,
        page: Int = 1,
        force: Boolean = false,
    ): List<Discussion> = UserApiSocial.discussionList(movieId, page, force)

    suspend fun discussionPost(
        movieId: String,
        text: String,
    ): Discussion = UserApiSocial.discussionPost(movieId, text)

    suspend fun discussionDelete(id: String) = UserApiSocial.discussionDelete(id)

    suspend fun discussionEdit(
        movieId: String,
        id: String,
        text: String,
    ) = UserApiSocial.discussionEdit(movieId, id, text)

    suspend fun discussionReport(id: String) = UserApiSocial.discussionReport(id)

    suspend fun episodeCommentList(
        episodeId: String,
        page: Int = 0,
        sort: String = "new",
        force: Boolean = false,
    ): List<Discussion> = UserApiSocial.episodeCommentList(episodeId, page, sort, force)

    suspend fun episodeCommentPost(
        episodeId: String,
        text: String,
    ) = UserApiSocial.episodeCommentPost(episodeId, text)

    suspend fun episodeCommentDelete(id: String) = UserApiSocial.episodeCommentDelete(id)

    suspend fun episodeCommentEdit(
        episodeId: String,
        id: String,
        text: String,
    ) = UserApiSocial.episodeCommentEdit(episodeId, id, text)

    suspend fun episodeCommentReport(id: String) = UserApiSocial.episodeCommentReport(id)

    suspend fun cuplixView(clipId: String) = UserApiSocial.cuplixView(clipId)

    suspend fun cuplixLike(
        clipId: String,
        liked: Boolean,
    ) = UserApiSocial.cuplixLike(clipId, liked)

    suspend fun cuplixCommentList(
        clipId: String,
        force: Boolean = false,
    ): List<Discussion> = UserApiSocial.cuplixCommentList(clipId, force)

    suspend fun cuplixCommentPost(
        clipId: String,
        text: String,
    ) = UserApiSocial.cuplixCommentPost(clipId, text)

    suspend fun cuplixCommentEdit(
        clipId: String,
        commentId: String,
        text: String,
    ) = UserApiSocial.cuplixCommentEdit(clipId, commentId, text)

    suspend fun cuplixCommentDelete(commentId: String) = UserApiSocial.cuplixCommentDelete(commentId)

    suspend fun cuplixCommentReport(commentId: String) = UserApiSocial.cuplixCommentReport(commentId)

    suspend fun userCuplixSave(
        episodeId: String,
        startMs: Long,
        endMs: Long,
        caption: String,
        thumbnailBytes: ByteArray,
    ) = UserApiSocial.userCuplixSave(episodeId, startMs, endMs, caption, thumbnailBytes)

    suspend fun userCuplixDelete(fypId: String) = UserApiSocial.userCuplixDelete(fypId)

    suspend fun episodeCommentAction(
        commentId: String,
        type: String,
    ) = UserApiSocial.episodeCommentAction(commentId, type)

    suspend fun episodeCommentReplies(
        commentId: String,
        page: Int = 1,
        sort: String = "new",
    ): List<Discussion> = UserApiSocial.episodeCommentReplies(commentId, page, sort)

    suspend fun episodeCommentReply(
        commentId: String,
        text: String,
    ) = UserApiSocial.episodeCommentReply(commentId, text)

    suspend fun episodeReplyAction(
        replyId: String,
        type: String,
    ) = UserApiSocial.episodeReplyAction(replyId, type)

    suspend fun episodeReplyEdit(
        replyId: String,
        text: String,
    ) = UserApiSocial.episodeReplyEdit(replyId, text)

    suspend fun episodeReplyDelete(replyId: String) = UserApiSocial.episodeReplyDelete(replyId)

    suspend fun episodeReplyReport(replyId: String) = UserApiSocial.episodeReplyReport(replyId)

    suspend fun moviePosters(
        movieId: String,
        page: Int = 0,
        sort: String = "most_liked",
        forceRefresh: Boolean = false,
    ): MovieArtworkPage = UserApiSocial.moviePosters(movieId, page, sort, forceRefresh)

    suspend fun movieCovers(
        movieId: String,
        page: Int = 0,
        sort: String = "most_liked",
        forceRefresh: Boolean = false,
    ): MovieArtworkPage = UserApiSocial.movieCovers(movieId, page, sort, forceRefresh)

    suspend fun moviePosterAction(
        posterId: String,
        type: String,
    ) = UserApiSocial.moviePosterAction(posterId, type)

    suspend fun movieCoverAction(
        coverId: String,
        type: String,
    ) = UserApiSocial.movieCoverAction(coverId, type)

    suspend fun moviePosterReport(posterId: String) = UserApiSocial.moviePosterReport(posterId)

    suspend fun movieCoverReport(coverId: String) = UserApiSocial.movieCoverReport(coverId)

    suspend fun moviePosterDelete(posterId: String) = UserApiSocial.moviePosterDelete(posterId)

    suspend fun movieCoverDelete(coverId: String) = UserApiSocial.movieCoverDelete(coverId)

    suspend fun uploadMoviePoster(
        movieId: String,
        fileName: String,
        bytes: ByteArray,
    ) = UserApiSocial.uploadMoviePoster(movieId, fileName, bytes)

    suspend fun uploadMovieCover(
        movieId: String,
        fileName: String,
        bytes: ByteArray,
    ) = UserApiSocial.uploadMovieCover(movieId, fileName, bytes)

    suspend fun chatData(
        highestId: String? = null,
        lowestId: String? = null,
    ): GlobalChatFeed = UserApiSocial.chatData(highestId, lowestId)

    suspend fun chatSend(
        text: String,
        replyToId: String? = null,
        movieId: String? = null,
        imageFileName: String? = null,
        imageBytes: ByteArray? = null,
    ) = UserApiSocial.chatSend(text, replyToId, movieId, imageFileName, imageBytes)

    suspend fun chatEdit(
        chatId: String,
        text: String,
    ) = UserApiSocial.chatEdit(chatId, text)

    suspend fun chatDelete(chatId: String) = UserApiSocial.chatDelete(chatId)

    suspend fun chatReport(chatId: String) = UserApiSocial.chatReport(chatId)

    suspend fun userNotifications(
        page: Int = 1,
        force: Boolean = false,
    ): List<AnimeinNotification> = UserApiSocial.userNotifications(page, force)

    suspend fun tvState(channelId: String = TvState.DEFAULT_CHANNEL_ID): TvState = UserApiSocial.tvState(channelId)

    suspend fun tvPlayback(
        channelId: String = TvState.DEFAULT_CHANNEL_ID,
        slotId: String,
    ): TvPlayback? = UserApiSocial.tvPlayback(channelId, slotId)

    suspend fun tvVoteMovies(
        channelId: String = TvState.DEFAULT_CHANNEL_ID,
        query: String = "",
        cursor: String? = null,
    ): TvVoteCatalogPage<TvVoteCatalogMovie> = UserApiSocial.tvVoteMovies(channelId, query, cursor)

    suspend fun tvVoteEpisodes(
        channelId: String = TvState.DEFAULT_CHANNEL_ID,
        movieId: String,
        cursor: String? = null,
    ): TvVoteCatalogPage<TvVoteCatalogEpisode> = UserApiSocial.tvVoteEpisodes(channelId, movieId, cursor)

    suspend fun reportUseServerUser(episodeServerId: String) = UserApiSocial.reportUseServerUser(episodeServerId)

    suspend fun userWaifu(force: Boolean = false): WaifuCollection = UserApiWaifu.userWaifu(force)

    suspend fun updateUserWaifu(collection: WaifuCollection): WaifuCollection = UserApiWaifu.updateUserWaifu(collection)

    suspend fun otherProfileWaifu(
        userId: String,
        page: Int = 0,
        force: Boolean = false,
    ): List<WaifuItem> = UserApiWaifu.otherProfileWaifu(userId, page, force)

    suspend fun npcTalkInit(npcId: String): NpcTalkSession = UserApiWaifu.npcTalkInit(npcId)

    suspend fun npcTalkSend(
        npcId: String,
        eventId: String,
        text: String,
        current: NpcTalkSession? = null,
    ): NpcTalkSession = UserApiWaifu.npcTalkSend(npcId, eventId, text, current)

    suspend fun npcTalkChoose(
        npcId: String,
        eventId: String,
        flag: String,
        current: NpcTalkSession? = null,
    ): NpcTalkSession = UserApiWaifu.npcTalkChoose(npcId, eventId, flag, current)

    suspend fun claimNotification(notificationId: String): String = UserApiSocial.claimNotification(notificationId)

    suspend fun claimAllNotifications(): String = UserApiSocial.claimAllNotifications()

    suspend fun findUsers(username: String): List<AnimeinSearchUser> = UserApiSocial.findUsers(username)

    suspend fun profileGallery(
        targetUserId: String,
        forceRefresh: Boolean = false,
    ): List<AnimeinProfileGalleryItem> = UserApiSocial.profileGallery(targetUserId, forceRefresh)

    suspend fun myMedals(forceRefresh: Boolean = false): List<AnimeinMedal> = UserApiSocial.myMedals(forceRefresh)

    suspend fun otherProfileMedals(
        targetUserId: String,
        forceRefresh: Boolean = false,
    ): List<AnimeinMedal> = UserApiSocial.otherProfileMedals(targetUserId, forceRefresh)

    suspend fun calculateMedals(): String? = UserApiSocial.calculateMedals()

    suspend fun otherProfilePokemon(
        targetUserId: String,
        page: Int = 1,
        forceRefresh: Boolean = false,
    ): List<BattlePokemon> = UserApiSocial.otherProfilePokemon(targetUserId, page, forceRefresh)

    suspend fun loveUsers(
        loping: Boolean,
        page: Int = 1,
        forceRefresh: Boolean = false,
    ): List<AnimeinLoveUser> = UserApiSocial.loveUsers(loping, page, forceRefresh)

    suspend fun bagPokemon(forceRefresh: Boolean = false): PokemonBagData = UserApiBag.bagPokemon(forceRefresh)

    suspend fun usePokemon(
        pokemonId: String,
        pokemonNo: String,
    ): String? = UserApiBag.usePokemon(pokemonId, pokemonNo)

    suspend fun evolvePokemon(pokemonId: String): String? = UserApiBag.evolvePokemon(pokemonId)

    suspend fun shopPokemon(forceRefresh: Boolean = false): PokemonShopData = UserApiShop.shopPokemon(forceRefresh)

    suspend fun buyPokemon(pokemonId: String): String? = UserApiShop.buyPokemon(pokemonId)

    suspend fun exchangeCoinToGem(): String? = UserApiShop.exchangeCoinToGem()

    suspend fun coinPackages(forceRefresh: Boolean = false): List<CoinPackage> =
        UserApiShop.coinPackages(forceRefresh = forceRefresh)

    suspend fun createCoinPaymentLink(coinId: String): String = UserApiShop.createCoinPaymentLink(coinId)

    suspend fun battleInfo(forceRefresh: Boolean = false): BattleInfo = UserApiBattle.battleInfo(forceRefresh)

    suspend fun battlePokemonList(forceRefresh: Boolean = false): List<BattlePokemon> =
        UserApiBattle.battlePokemonList(forceRefresh)

    suspend fun battleSaveSlots(
        slot1Id: String,
        slot2Id: String,
        slot3Id: String,
        mode1: Int = 0,
        mode2: Int = 0,
        mode3: Int = 0,
    ): String? = UserApiBattle.battleSaveSlots(slot1Id, slot2Id, slot3Id, mode1, mode2, mode3)

    suspend fun battleStatusUp(
        userPokemonId: String,
        upHp: Int = 0,
        upAtk: Int = 0,
        upDef: Int = 0,
        upSpd: Int = 0,
    ): String? = UserApiBattle.battleStatusUp(userPokemonId, upHp, upAtk, upDef, upSpd)

    suspend fun battleStatusUpgrade(userPokemonId: String): String? = UserApiBattle.battleStatusUpgrade(userPokemonId)

    suspend fun battleStatusReset(userPokemonId: String): String? = UserApiBattle.battleStatusReset(userPokemonId)

    suspend fun battleRankList(forceRefresh: Boolean = false): List<BattleRankEntry> =
        UserApiBattle.battleRankList(forceRefresh)

    suspend fun battleHistory(forceRefresh: Boolean = false): List<BattleHistoryEntry> =
        UserApiBattle.battleHistory(forceRefresh)

    suspend fun battleBannedNow(forceRefresh: Boolean = false): List<BattleBannedPokemon> =
        UserApiBattle.battleBannedNow(forceRefresh = forceRefresh)

    suspend fun battleBannedNext(forceRefresh: Boolean = false): List<BattleBannedPokemon> =
        UserApiBattle.battleBannedNext(forceRefresh = forceRefresh)

    suspend fun battleBannedList(
        page: Int = 1,
        forceRefresh: Boolean = false,
    ): List<BattleBannedPokemon> = UserApiBattle.battleBannedList(page = page, forceRefresh = forceRefresh)

    suspend fun battleVoteBanned(pokemonId: String): String? = UserApiBattle.battleVoteBanned(pokemonId)

    suspend fun startBattleRank(): String = UserApiBattle.startBattleRank()

    suspend fun startBattleTraining(): String = UserApiBattle.startBattleTraining()

    suspend fun startBattleVs(username: String): String = UserApiBattle.startBattleVs(username)

    suspend fun battleSliders(forceRefresh: Boolean = false): List<BattleSliderItem> =
        UserApiBattle.battleSliders(forceRefresh = forceRefresh)
}
