package com.uwu.animex.data.user

import android.os.Build
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import com.uwu.animex.R
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.core.network.ApiException
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toApiException
import com.uwu.animex.core.security.NativeCore
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.AnimeinNotification
import com.uwu.animex.data.model.GlobalChatMessage
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.model.MovieArtwork
import com.uwu.animex.data.model.MovieArtworkMine
import com.uwu.animex.data.model.MovieArtworkPage
import com.uwu.animex.data.tv.TvPlayback
import com.uwu.animex.data.tv.TvState
import com.uwu.animex.ui.common.PokemonAvatar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

internal data class AuthTokenBundle(
    val guestToken: String? = null,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresAtMs: Long = 0L,
    val refreshAtMs: Long = 0L,
)

internal fun parseAuthTokens(
    root: JsonObject?,
    nowMs: Long = System.currentTimeMillis(),
): AuthTokenBundle {
    val data = root?.get("data")?.takeIf { it.isJsonObject }?.asJsonObject ?: return AuthTokenBundle()
    val tokens = data.get("tokens")?.takeIf { it.isJsonObject }?.asJsonObject ?: data

    fun JsonObject.str(key: String): String? =
        get(key)
            ?.takeIf { it.isJsonPrimitive }
            ?.asString
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    fun JsonObject.longVal(key: String): Long? =
        get(key)?.takeIf { it.isJsonPrimitive }?.let { prim ->
            runCatching { prim.asLong }.getOrNull() ?: prim.asString.trim().toLongOrNull()
        }

    val expiresInSec = tokens.longVal("expires_in")?.takeIf { it > 0L } ?: 600L
    val refreshAfterSec =
        tokens.longVal("refresh_after")?.takeIf { it > 0L }
            ?: (expiresInSec - 60L).coerceAtLeast(expiresInSec / 2L).coerceAtLeast(30L)

    return AuthTokenBundle(
        guestToken = tokens.str("guest_token"),
        accessToken = tokens.str("access_token"),
        refreshToken = tokens.str("refresh_token"),
        expiresAtMs = nowMs + expiresInSec * 1_000L,
        refreshAtMs = nowMs + refreshAfterSec * 1_000L,
    )
}

object UserApi {
    const val APK_VER = "5.3.0"
    private const val GUEST_APP_ID = "animein-apk"
    private const val GUEST_PACKAGE_NAME = "okeko.animein.stream"

    private val gson = Gson()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val textMedia = "text/plain".toMediaType()
    private val http get() = NetworkModule.apiClient

    private val guestMutex = Mutex()
    private val refreshMutex = Mutex()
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

    @Volatile
    private var guestToken: String? = null

    @Volatile
    private var guestRefreshAtMs: Long = 0L

    private suspend fun domain(): String {
        if (Api.activeDomain.isBlank()) Api.ensureReady()
        val d = Api.activeDomain.trimEnd('/')
        if (d.isBlank()) throw ApiException.Config(AppStrings.get(R.string.str_api_domain_is_not_ready_yet))
        return "$d/"
    }

    private fun JsonObject.str(name: String): String? =
        get(name)
            ?.takeIf { it.isJsonPrimitive }
            ?.asString
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    private fun dataOf(obj: JsonObject?): JsonObject? = obj?.get("data")?.takeIf { it.isJsonObject }?.asJsonObject

    private fun messageOf(obj: JsonObject?): String? = obj?.str("message") ?: dataOf(obj)?.str("message")

    private fun codeOf(obj: JsonObject?): String? = obj?.str("code") ?: dataOf(obj)?.str("code")

    private fun deviceName(): String =
        runCatching {
            listOfNotNull(Build.MANUFACTURER?.trim(), Build.MODEL?.trim())
                .filter { it.isNotEmpty() }
                .distinct()
                .joinToString(" ")
                .ifBlank { "Android" }
        }.getOrDefault("Android")

    private fun authParams(forQuery: Boolean = false): Map<String, String> =
        if (forQuery) mapOf("apk_ver" to APK_VER) else emptyMap()

    private fun cacheGuestToken(bundle: AuthTokenBundle) {
        val token = bundle.guestToken?.takeIf { it.isNotBlank() } ?: return
        guestToken = token
        guestRefreshAtMs = bundle.refreshAtMs
    }

    suspend fun ensureGuestToken(forceRefresh: Boolean = false): String? {
        val now = System.currentTimeMillis()
        val cached = guestToken
        if (!forceRefresh && !cached.isNullOrBlank() && now < guestRefreshAtMs) {
            return cached
        }
        return guestMutex.withLock {
            val lockedNow = System.currentTimeMillis()
            val lockedCached = guestToken
            if (!forceRefresh && !lockedCached.isNullOrBlank() && lockedNow < guestRefreshAtMs) {
                return@withLock lockedCached
            }
            val payload =
                mapOf(
                    "app_id" to GUEST_APP_ID,
                    "package_name" to GUEST_PACKAGE_NAME,
                    "timestamp" to (lockedNow / 1_000L),
                )
            val fetched =
                runSuspendCatching {
                    val root =
                        request(
                            method = "POST",
                            path = NativeCore.path(NativeCore.AUTH_GUEST),
                            jsonBody = payload,
                            authed = false,
                            includeGuestToken = false,
                            allowAuthRetry = false,
                        )
                    parseAuthTokens(root, System.currentTimeMillis())
                }.getOrNull()
            if (fetched != null && !fetched.guestToken.isNullOrBlank()) {
                cacheGuestToken(fetched)
                fetched.guestToken
            } else if (!forceRefresh) {
                guestToken
            } else {
                null
            }
        }
    }

    suspend fun ensureAccessToken(forceRefresh: Boolean = false): String? {
        val current = UserSession.accessToken() ?: return null
        if (!forceRefresh && !UserSession.needsTokenRefresh()) return current
        val refreshed = refreshAccessToken(expectedToken = current)
        return refreshed ?: if (!forceRefresh) UserSession.accessToken() else null
    }

    suspend fun refreshAccessToken(expectedToken: String? = null): String? =
        refreshMutex.withLock {
            val latest = UserSession.accessToken()
            if (expectedToken != null &&
                !latest.isNullOrBlank() &&
                latest != expectedToken &&
                !UserSession.needsTokenRefresh()
            ) {
                return@withLock latest
            }
            val refresh = UserSession.refreshToken() ?: return@withLock null
            try {
                val root =
                    request(
                        method = "POST",
                        path = NativeCore.path(NativeCore.AUTH_REFRESH),
                        jsonBody = mapOf("refresh_token" to refresh),
                        authed = false,
                        includeGuestToken = false,
                        allowAuthRetry = false,
                    )
                val bundle = parseAuthTokens(root, System.currentTimeMillis())
                cacheGuestToken(bundle)
                val newAccess = bundle.accessToken ?: return@withLock null
                UserSession.updateTokens(
                    accessToken = newAccess,
                    refreshToken = bundle.refreshToken,
                    expiresAtMs = bundle.expiresAtMs,
                    refreshAtMs = bundle.refreshAtMs,
                )
                newAccess
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException.Http) {
                if (e.code == 401 || e.code == 403) {
                    UserSession.clear()
                    clearFavoriteCache()
                }
                null
            } catch (e: ApiException.Remote) {
                val msg = e.message.orEmpty()
                if (msg.contains("refresh_token", ignoreCase = true) ||
                    msg.contains("refresh token", ignoreCase = true) ||
                    msg.contains("sesi tidak valid", ignoreCase = true) ||
                    msg.contains("invalid session", ignoreCase = true) ||
                    msg.contains("invalid token", ignoreCase = true) ||
                    msg.contains("kedaluwarsa", ignoreCase = true) ||
                    msg.contains("expired", ignoreCase = true) ||
                    msg.contains("revoked", ignoreCase = true) ||
                    msg.contains("unauthorized", ignoreCase = true)
                ) {
                    UserSession.clear()
                    clearFavoriteCache()
                }
                null
            } catch (_: Exception) {
                null
            }
        }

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
        withContext(Dispatchers.IO) {
            val readOnly = method == "GET" || method == "DELETE"
            val creds =
                when {
                    jsonBody != null -> emptyMap()
                    authed -> authParams(forQuery = readOnly)
                    readOnly -> mapOf("apk_ver" to APK_VER)
                    else -> emptyMap()
                }
            val finalQuery = if (readOnly) query + creds else query
            val finalForm =
                when {
                    readOnly || jsonBody != null -> form
                    creds.isNotEmpty() -> form.orEmpty() + creds
                    else -> form
                }

            val body =
                when {
                    jsonBody != null -> gson.toJson(jsonBody).toRequestBody(jsonMedia)
                    multipartForm ->
                        MultipartBody
                            .Builder()
                            .setType(MultipartBody.FORM)
                            .apply {
                                finalForm.orEmpty().forEach { (k, v) ->
                                    addFormDataPart(k, null, v.toRequestBody(textMedia))
                                }
                            }.build()
                    finalForm != null ->
                        FormBody.Builder().apply { finalForm.forEach { (k, v) -> add(k, v) } }.build()
                    method == "POST" || method == "PUT" ->
                        ByteArray(0).toRequestBody(null)
                    else -> null
                }

            fun build(
                domain: String,
                guest: String?,
                bearer: String?,
            ): Request {
                val url =
                    (domain.trimEnd('/') + "/" + path.trimStart('/'))
                        .toHttpUrl()
                        .newBuilder()
                        .apply { finalQuery.forEach { (k, v) -> addQueryParameter(k, v) } }
                        .build()
                return Request
                    .Builder()
                    .url(url)
                    .apply {
                        header("Accept", "application/json")
                        if (!guest.isNullOrBlank()) header("X-Guest-Token", guest)
                        if (!bearer.isNullOrBlank()) header("Authorization", "Bearer $bearer")
                        extraHeaders.forEach { (k, v) -> header(k, v) }
                    }.method(method, body)
                    .build()
            }

            suspend fun executeOnce(
                domain: String,
                guest: String?,
                bearer: String?,
            ): Pair<Int, JsonObject?> {
                val call = http.newCall(build(domain, guest, bearer))
                val handle = currentCoroutineContext().job.invokeOnCompletion { call.cancel() }
                return try {
                    call.execute().use { r ->
                        val text = r.body.string()
                        val obj = parseJsonObject(text)
                        r.code to obj
                    }
                } catch (e: IOException) {
                    throw e.toApiException()
                } finally {
                    handle.dispose()
                }
            }

            val authEndpoint = NativeCore.isAuthPath(path)
            val sendGuestToken =
                includeGuestToken &&
                    (method == "GET" || method == "HEAD") &&
                    !authEndpoint &&
                    !NativeCore.isPrivatePath(path)

            suspend fun send(domain: String): JsonObject {
                var guest = if (sendGuestToken) ensureGuestToken() else null
                var bearer = if (authed && !authEndpoint) ensureAccessToken() else null

                var (code, obj) = executeOnce(domain, guest, bearer)
                val initialMessage = messageOf(obj)
                val authRequired =
                    code == 401 ||
                        code == 403 ||
                        codeOf(obj).equals("AUTH_REQUIRED", ignoreCase = true) ||
                        (
                            authed &&
                                initialMessage != null &&
                                (
                                    initialMessage.contains("login", ignoreCase = true) ||
                                        initialMessage.contains("token", ignoreCase = true) ||
                                        initialMessage.contains("sesi", ignoreCase = true)
                                )
                        )

                if (authRequired && allowAuthRetry) {
                    var retried = false
                    if (authed) {
                        val refreshed =
                            if (!UserSession.refreshToken().isNullOrBlank()) {
                                refreshAccessToken(expectedToken = bearer)
                            } else {
                                null
                            }
                        if (!refreshed.isNullOrBlank()) {
                            bearer = refreshed
                            retried = true
                        } else if (sendGuestToken && !bearer.isNullOrBlank()) {
                            bearer = null
                            retried = true
                        }
                    }
                    if (sendGuestToken) {
                        val refreshedGuest = ensureGuestToken(forceRefresh = true)
                        if (!refreshedGuest.isNullOrBlank() && refreshedGuest != guest) {
                            guest = refreshedGuest
                            retried = true
                        }
                    }
                    if (retried) {
                        val retryResult = executeOnce(domain, guest, bearer)
                        code = retryResult.first
                        obj = retryResult.second
                    }
                }

                val errEl = obj?.get("error")
                val flagged =
                    errEl != null &&
                        errEl.isJsonPrimitive &&
                        (
                            (errEl.asJsonPrimitive.isBoolean && errEl.asBoolean) ||
                                errEl.asString.equals("true", ignoreCase = true) ||
                                errEl.asString == "1"
                        )
                val message = messageOf(obj)
                val isSuccessful = code in 200..299
                when {
                    !isSuccessful && message == null -> throw ApiException.Http(code)
                    !isSuccessful || flagged -> throw ApiException.Remote(message ?: "API error")
                }
                return obj ?: if (allowNonJsonSuccess) JsonObject() else throw ApiException.Parse()
            }

            val current = domain()
            if (readOnly) Api.withFallback { send(it) } else send(current)
        }

    private fun pokemonFrom(obj: JsonObject?): String? {
        if (obj == null) return null
        val active = obj.get("pokemon_active")
        if (active != null && !active.isJsonNull) {
            if (active.isJsonObject) {
                val activeObj = active.asJsonObject
                val id = activeObj.str("no") ?: activeObj.str("pokemon") ?: activeObj.str("id")
                if (id != null) return id
            } else if (active.isJsonPrimitive) {
                val id = active.asString.trim().takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
                if (id != null) return id
            }
        }
        return obj.str("user_pokemon") ?: obj.str("pokemon")
    }

    private fun avatarOf(
        user: JsonObject,
        container: JsonObject? = null,
    ): String? {
        val pokemon = pokemonFrom(container) ?: pokemonFrom(user)
        if (pokemon != null) {
            PokemonAvatar.resolveUrl(pokemon)?.let { return it }
        }
        val avatar = user.str("avatar")
        if (avatar != null) return avatar
        val image = user.str("image")
        val name = user.str("image_name")
        return when {
            name != null && image != null -> if (image.endsWith("/")) image + name else "$image/$name"
            image != null && !image.endsWith("/") -> image
            else -> user.str("image_masukotto")
        }
    }

    private val activePokemonCache =
        TtlCache<String, String>(maxEntries = 32, ttlMs = TimeUnit.MINUTES.toMillis(30))

    fun clearProfileCaches() {
        UserDiskCache.clearProfileCaches()
        activePokemonCache.clear()
    }

    private suspend fun fetchActivePokemonUrl(
        userId: String,
        key: String?,
        accessToken: String?,
    ): String? {
        activePokemonCache.get(userId)?.let { return it }
        val query =
            buildMap {
                put("id_user_view", userId)
                if (accessToken.isNullOrBlank()) {
                    put("id_user", userId)
                    if (!key.isNullOrBlank()) put("key_client", key)
                }
                put("apk_ver", APK_VER)
            }
        val extraHeaders =
            if (!accessToken.isNullOrBlank()) {
                mapOf("Authorization" to "Bearer $accessToken")
            } else {
                emptyMap()
            }
        val root =
            runSuspendCatching {
                request(
                    "GET",
                    NativeCore.path(NativeCore.USER_PROFILE),
                    query = query,
                    extraHeaders = extraHeaders,
                )
            }.getOrNull() ?: return null
        val data = dataOf(root) ?: root
        val user = data.get("user")?.takeIf { it.isJsonObject }?.asJsonObject
        val raw = pokemonFrom(data) ?: pokemonFrom(user)
        val resolved = PokemonAvatar.resolveUrl(raw)
        if (!resolved.isNullOrBlank()) activePokemonCache.put(userId, resolved)
        return resolved
    }

    private suspend fun fetchProfile(
        id: String?,
        key: String?,
        accessToken: String?,
    ): UserProfile {
        val query =
            buildMap {
                if (accessToken.isNullOrBlank()) {
                    if (!id.isNullOrBlank()) put("id_user", id)
                    if (!key.isNullOrBlank()) put("key_client", key)
                }
                put("apk_ver", APK_VER)
            }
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
                query = query,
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
            fetchActivePokemonUrl(resolvedId, key ?: user.str("key_client"), accessToken)?.let {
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
            dateJoin = user.str("date_join"),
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
                query =
                    mapOf(
                        "id_other" to targetId,
                        "id_me" to (UserSession.userId() ?: "0"),
                    ),
                authed = UserSession.isLoggedIn(),
            )
        val data = dataOf(root) ?: root
        val user =
            data.get("user")?.takeIf { it.isJsonObject }?.asJsonObject
                ?: throw ApiException.Remote(AppStrings.get(R.string.str_profile_not_found))
        val likedFlag = data.get("like")?.takeIf { it.isJsonPrimitive }?.asBoolean == true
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
                        "id_me" to (UserSession.userId() ?: "0"),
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
        val token = ensureAccessToken() ?: current.accessToken
        val fetched =
            runSuspendCatching {
                fetchProfile(current.id, current.keyClient, token)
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
                    dateJoin = fetched.dateJoin ?: cur.dateJoin,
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
        cacheGuestToken(tokens)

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
                    dateJoin = fetched.dateJoin ?: baseProfile.dateJoin,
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
                        "device_name" to deviceName(),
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

    suspend fun discussionList(
        movieId: String,
        page: Int = 1,
        force: Boolean = false,
    ): List<Discussion> {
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
        return parseList(root, Discussion::class.java).also { UserDiskCache.putDiscussions(cacheKey, it) }
    }

    suspend fun discussionPost(
        movieId: String,
        text: String,
    ): Discussion {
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
        return gson.fromJson(data, Discussion::class.java)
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
    ): List<Discussion> {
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
        return parseList(root, Discussion::class.java).also { UserDiskCache.putDiscussions(cacheKey, it) }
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
    }

    suspend fun setFavoriteShare(shared: Boolean) {
        request(
            "POST",
            NativeCore.path(NativeCore.USER_FAVORITE_SHARE),
            form = mapOf("flag" to if (shared) "Y" else "N"),
            authed = true,
        )
        UserSession.update { it.copy(shareFavorites = shared) }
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
    ): List<Discussion> {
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
        return parseList(root, Discussion::class.java).also { UserDiskCache.putDiscussions(cacheKey, it) }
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
    ): List<Discussion> {
        val root = request(
            "GET",
            NativeCore.path(NativeCore.REPLY_LIST),
            query = mapOf("id_comment" to commentId, "page" to page.toString(), "sort" to sort),
            authed = UserSession.isLoggedIn(),
        )
        return parseList(root, Discussion::class.java)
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

    private suspend fun uploadMultipart(
        path: String,
        fields: Map<String, String>,
        fileField: String,
        fileName: String,
        bytes: ByteArray,
        allowNonJsonSuccess: Boolean = false,
    ): JsonObject =
        withContext(Dispatchers.IO) {
            val d = domain()
            val creds = authParams()
            val allFields = fields + creds
            val media = "application/octet-stream".toMediaType()
            val body =
                MultipartBody
                    .Builder()
                    .setType(MultipartBody.FORM)
                    .apply {
                        allFields.forEach { (k, v) ->
                            addFormDataPart(k, null, v.toRequestBody(textMedia))
                        }
                        addFormDataPart(fileField, fileName, bytes.toRequestBody(media))
                    }.build()

            suspend fun executeOnce(bearer: String?): Pair<Int, JsonObject?> {
                val url = (d.trimEnd('/') + "/" + path.trimStart('/')).toHttpUrl()
                val req =
                    Request
                        .Builder()
                        .url(url)
                        .apply {
                            header("Accept", "application/json")
                            if (!bearer.isNullOrBlank()) header("Authorization", "Bearer $bearer")
                        }.post(body)
                        .build()
                val call = http.newCall(req)
                val handle = currentCoroutineContext().job.invokeOnCompletion { call.cancel() }
                return try {
                    call.execute().use { r ->
                        val text = r.body.string()
                        val obj = parseJsonObject(text)
                        r.code to obj
                    }
                } catch (e: IOException) {
                    throw e.toApiException()
                } finally {
                    handle.dispose()
                }
            }

            var bearer = ensureAccessToken()
            var (code, obj) = executeOnce(bearer)
            val initialMessage = messageOf(obj)
            val authRequired =
                code == 401 ||
                    code == 403 ||
                    codeOf(obj).equals("AUTH_REQUIRED", ignoreCase = true) ||
                    (
                        initialMessage != null &&
                            (
                                initialMessage.contains("login", ignoreCase = true) ||
                                    initialMessage.contains("token", ignoreCase = true) ||
                                    initialMessage.contains("sesi", ignoreCase = true)
                            )
                    )
            if (authRequired && !UserSession.refreshToken().isNullOrBlank()) {
                val refreshed = refreshAccessToken(expectedToken = bearer)
                if (!refreshed.isNullOrBlank()) {
                    bearer = refreshed
                    val retryRes = executeOnce(bearer)
                    code = retryRes.first
                    obj = retryRes.second
                }
            }

            val errEl = obj?.get("error")
            val flagged =
                errEl != null &&
                    !errEl.isJsonNull &&
                    (
                        (errEl.isJsonPrimitive && errEl.asJsonPrimitive.isBoolean && errEl.asBoolean) ||
                            (errEl.isJsonPrimitive && errEl.asString.equals("true", ignoreCase = true))
                    )
            val message = messageOf(obj)
            val isSuccessful = code in 200..299
            when {
                !isSuccessful && message == null -> throw ApiException.Http(code)
                !isSuccessful || flagged -> throw ApiException.Remote(message ?: "API error")
            }
            obj ?: if (allowNonJsonSuccess) JsonObject() else throw ApiException.Parse()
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

    private fun parseJsonObject(text: String): JsonObject? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        runCatching {
            JsonParser.parseString(trimmed).takeIf { it.isJsonObject }?.asJsonObject
        }.getOrNull()?.let { return it }
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return runCatching {
                JsonParser.parseString(trimmed.substring(start, end + 1)).takeIf { it.isJsonObject }?.asJsonObject
            }.getOrNull()
        }
        return null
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

    private fun <T> parseList(
        root: JsonObject,
        clazz: Class<T>,
    ): List<T> = parseUserApiList(gson, root, clazz)
}

data class GlobalChatFeed(
    val messages: List<GlobalChatMessage> = emptyList(),
    val updates: List<GlobalChatMessage> = emptyList(),
    val news: String? = null,
    val refreshMs: Long = 5_000L,
)

data class OtherUserProfile(
    val id: String,
    val username: String? = null,
    val image: String? = null,
    val views: Long = 0L,
    val likes: Long = 0L,
    val contribs: Long = 0L,
    val dateJoin: String? = null,
    val rankBattle: Int = 0,
    val likedByMe: Boolean = false,
    val favoriteCount: Int = 0,
)

data class AnimeinHistoryItem(
    val id_history: String? = null,
    val movie: String? = null,
    val key_time_stream: String? = null,
    val id: String? = null,
    val index: String? = null,
    val title: String? = null,
    val image: String? = null,
    val views: String? = null,
    val key_time: String? = null,
    val id_movie: String? = null,
)

internal fun <T> parseUserApiList(
    gson: Gson,
    root: JsonObject,
    clazz: Class<T>,
): List<T> {
    fun JsonObject.safeArray(key: String) = get(key)?.takeIf { it.isJsonArray }?.asJsonArray

    val data = root.get("data")
    val arr =
        when {
            data == null || data.isJsonNull -> null
            data.isJsonArray -> data.asJsonArray
            data.isJsonObject -> {
                val o = data.asJsonObject
                o.safeArray("list")
                    ?: o.safeArray("data")
                    ?: o.safeArray("items")
                    ?: o.safeArray("discussion")
                    ?: o.safeArray("movie_discussion")
                    ?: o.safeArray("comment")
                    ?: o.safeArray("comment_replay")
                    ?: o.safeArray("movie")
                    ?: o.safeArray("episode")
                    ?: o.safeArray("fyp")
            }
            else -> null
        } ?: root.safeArray("list")
    if (arr == null) return emptyList()
    val type = TypeToken.getParameterized(List::class.java, clazz).type
    return runCatching { gson.fromJson<List<T>>(arr, type) }.getOrNull().orEmpty()
}
