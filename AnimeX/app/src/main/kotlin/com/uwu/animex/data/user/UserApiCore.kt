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
import com.uwu.animex.data.api.ApiAuthPolicy
import com.uwu.animex.data.api.AuthRetryAction
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.GlobalChatMessage
import com.uwu.animex.ui.common.PokemonAvatar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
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
    val refreshExpiresAtMs: Long = 0L,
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
    val rawRefreshExp = tokens.longVal("refresh_expires_at") ?: 0L
    val refreshExpiresAtMs =
        when {
            rawRefreshExp <= 0L -> 0L
            rawRefreshExp < 10_000_000_000L -> rawRefreshExp * 1_000L
            else -> rawRefreshExp
        }

    return AuthTokenBundle(
        guestToken = tokens.str("guest_token"),
        accessToken = tokens.str("access_token"),
        refreshToken = tokens.str("refresh_token"),
        expiresAtMs = nowMs + expiresInSec * 1_000L,
        refreshAtMs = nowMs + refreshAfterSec * 1_000L,
        refreshExpiresAtMs = refreshExpiresAtMs,
    )
}

internal object UserApiCore {
    private const val GUEST_APP_ID = "animein-apk"
    private const val GUEST_PACKAGE_NAME = "okeko.animein.stream"

    internal val gson = Gson()
    internal val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val textMedia = "text/plain".toMediaType()
    internal val http get() = NetworkModule.apiClient

    private val guestMutex = Mutex()
    private val refreshMutex = Mutex()

    @Volatile
    private var guestToken: String? = null

    @Volatile
    private var guestOrigin: String = ""

    @Volatile
    private var guestRefreshAtMs: Long = 0L

    @Volatile
    private var guestBlockedUntilMs: Long = 0L

    @Volatile
    private var refreshBlockedUntilMs: Long = 0L

    internal suspend fun domain(): String {
        if (Api.activeDomain.isBlank()) Api.ensureReady()
        val d = Api.activeDomain.trimEnd('/')
        if (d.isBlank()) throw ApiException.Config(AppStrings.get(R.string.str_api_domain_is_not_ready_yet))
        return "$d/"
    }

    internal fun JsonObject.str(name: String): String? =
        get(name)
            ?.takeIf { it.isJsonPrimitive }
            ?.asString
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    internal fun dataOf(obj: JsonObject?): JsonObject? = obj?.get("data")?.takeIf { it.isJsonObject }?.asJsonObject

    internal fun messageOf(obj: JsonObject?): String? = obj?.str("message") ?: dataOf(obj)?.str("message")

    internal fun codeOf(obj: JsonObject?): String? = obj?.str("code") ?: dataOf(obj)?.str("code")

    internal fun deviceName(): String =
        runCatching {
            listOfNotNull(Build.MANUFACTURER?.trim(), Build.MODEL?.trim())
                .filter { it.isNotEmpty() }
                .distinct()
                .joinToString(" ")
                .ifBlank { "Android" }
        }.getOrDefault("Android")

    internal fun authParams(forQuery: Boolean = false): Map<String, String> =
        if (forQuery) mapOf("apk_ver" to UserApi.APK_VER) else emptyMap()

    private fun currentOrigin(): String = Api.activeDomain.trimEnd('/')

    internal fun invalidateGuestToken() {
        guestToken = null
        guestOrigin = ""
        guestRefreshAtMs = 0L
        guestBlockedUntilMs = 0L
    }

    internal fun cacheGuestToken(
        bundle: AuthTokenBundle,
        origin: String = currentOrigin(),
    ) {
        val token = bundle.guestToken?.takeIf { it.isNotBlank() } ?: return
        guestToken = token
        guestOrigin = origin.trimEnd('/')
        guestRefreshAtMs = bundle.refreshAtMs
        guestBlockedUntilMs = 0L
    }

    suspend fun ensureGuestToken(forceRefresh: Boolean = false): String? {
        val now = System.currentTimeMillis()
        val origin = currentOrigin()
        val cached = guestToken
        val sameOrigin = origin.isBlank() || guestOrigin.equals(origin, ignoreCase = true)
        if (!forceRefresh && sameOrigin && !cached.isNullOrBlank() && now < guestRefreshAtMs) {
            return cached
        }
        if (now < guestBlockedUntilMs) {
            return if (sameOrigin) cached else null
        }
        return guestMutex.withLock {
            val lockedNow = System.currentTimeMillis()
            val lockedOrigin = runSuspendCatching { domain().trimEnd('/') }.getOrDefault(currentOrigin())
            val lockedCached = guestToken
            val lockedSameOrigin = lockedOrigin.isBlank() || guestOrigin.equals(lockedOrigin, ignoreCase = true)
            if (!forceRefresh && lockedSameOrigin && !lockedCached.isNullOrBlank() && lockedNow < guestRefreshAtMs) {
                return@withLock lockedCached
            }
            if (lockedNow < guestBlockedUntilMs) {
                return@withLock if (lockedSameOrigin) lockedCached else null
            }
            val payload =
                mapOf(
                    "app_id" to GUEST_APP_ID,
                    "package_name" to GUEST_PACKAGE_NAME,
                    "timestamp" to (lockedNow / 1_000L),
                )
            val fetched =
                runSuspendCatching {
                    withContext(Dispatchers.IO) {
                        val base = lockedOrigin.ifBlank { domain().trimEnd('/') }
                        val url =
                            (base + "/" + NativeCore.path(NativeCore.AUTH_GUEST).trimStart('/'))
                                .toHttpUrl()
                        val reqBody = gson.toJson(payload).toRequestBody(jsonMedia)
                        val req =
                            Request
                                .Builder()
                                .url(url)
                                .header("Accept", "application/json")
                                .post(reqBody)
                                .build()
                        val call = http.newCall(req)
                        val handle = currentCoroutineContext().job.invokeOnCompletion { call.cancel() }
                        try {
                            call.execute().use { r ->
                                if (r.code == 429 || r.code == 503) {
                                    val retryMs = ApiAuthPolicy.parseRetryAfterMs(r.header("Retry-After")) ?: 30_000L
                                    guestBlockedUntilMs = System.currentTimeMillis() + retryMs
                                    return@use null
                                }
                                val root = parseJsonObject(r.body.string())
                                if (r.code !in 200..299 || root == null) return@use null
                                parseAuthTokens(root, System.currentTimeMillis())
                            }
                        } finally {
                            handle.dispose()
                        }
                    }
                }.getOrNull()
            if (fetched != null && !fetched.guestToken.isNullOrBlank()) {
                cacheGuestToken(fetched, origin = lockedOrigin)
                fetched.guestToken
            } else if (!forceRefresh && lockedSameOrigin) {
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
            if (UserSession.isRefreshTokenExpired()) {
                UserSession.clear()
                UserApi.clearFavoriteCache()
                return@withLock null
            }
            if (System.currentTimeMillis() < refreshBlockedUntilMs) {
                return@withLock null
            }
            val refresh = UserSession.refreshToken() ?: return@withLock null
            try {
                val (code, root, authErrorHeader) =
                    withContext(Dispatchers.IO) {
                        val base = domain()
                        val url =
                            (base.trimEnd('/') + "/" + NativeCore.path(NativeCore.AUTH_REFRESH).trimStart('/'))
                                .toHttpUrl()
                        val reqBody = gson.toJson(mapOf("refresh_token" to refresh)).toRequestBody(jsonMedia)
                        val req =
                            Request
                                .Builder()
                                .url(url)
                                .header("Accept", "application/json")
                                .post(reqBody)
                                .build()
                        val call = http.newCall(req)
                        val handle = currentCoroutineContext().job.invokeOnCompletion { call.cancel() }
                        try {
                            call.execute().use { r ->
                                if (r.code == 429 || r.code == 503) {
                                    val retryMs = ApiAuthPolicy.parseRetryAfterMs(r.header("Retry-After")) ?: 30_000L
                                    refreshBlockedUntilMs = System.currentTimeMillis() + retryMs
                                }
                                val obj = parseJsonObject(r.body.string())
                                Triple(r.code, obj, r.header(ApiAuthPolicy.HEADER_AUTH_ERROR))
                            }
                        } finally {
                            handle.dispose()
                        }
                    }
                val errEl = root?.get("error")
                val flagged =
                    errEl != null &&
                        errEl.isJsonPrimitive &&
                        (
                            (errEl.asJsonPrimitive.isBoolean && errEl.asBoolean) ||
                                errEl.asString.equals("true", ignoreCase = true) ||
                                errEl.asString == "1"
                        )
                if (code !in 200..299 || flagged) {
                    val authErrorCode = ApiAuthPolicy.resolveAuthErrorCode(authErrorHeader, codeOf(root))
                    if (ApiAuthPolicy.shouldClearSessionOnRefreshFailure(code, authErrorCode, messageOf(root))) {
                        UserSession.clear()
                        UserApi.clearFavoriteCache()
                    }
                    return@withLock null
                }
                val bundle = parseAuthTokens(root, System.currentTimeMillis())
                cacheGuestToken(bundle)
                val newAccess = bundle.accessToken ?: return@withLock null
                refreshBlockedUntilMs = 0L
                UserSession.updateTokens(
                    accessToken = newAccess,
                    refreshToken = bundle.refreshToken,
                    expiresAtMs = bundle.expiresAtMs,
                    refreshAtMs = bundle.refreshAtMs,
                    refreshExpiresAtMs = bundle.refreshExpiresAtMs,
                )
                newAccess
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }

    internal suspend fun request(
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
                    readOnly -> mapOf("apk_ver" to UserApi.APK_VER)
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
            ): Triple<Int, JsonObject?, String?> {
                val call = http.newCall(build(domain, guest, bearer))
                val handle = currentCoroutineContext().job.invokeOnCompletion { call.cancel() }
                return try {
                    call.execute().use { r ->
                        val text = r.body.string()
                        val obj = parseJsonObject(text)
                        Triple(r.code, obj, r.header(ApiAuthPolicy.HEADER_AUTH_ERROR))
                    }
                } catch (e: IOException) {
                    throw e.toApiException()
                } finally {
                    handle.dispose()
                }
            }

            val authEndpoint = NativeCore.isAuthPath(path)
            val publicNoAuth = ApiAuthPolicy.isPublicNoAuthPath(path)
            val sendGuestToken =
                includeGuestToken &&
                    (method == "GET" || method == "HEAD") &&
                    !authEndpoint &&
                    !publicNoAuth &&
                    !NativeCore.isPrivatePath(path) &&
                    !extraHeaders.containsKey("X-Guest-Token")
            val sendBearer =
                authed &&
                    !authEndpoint &&
                    !publicNoAuth &&
                    !extraHeaders.containsKey("Authorization")

            suspend fun send(domain: String): JsonObject {
                var bearer = if (sendBearer) ensureAccessToken() else null
                var guest = if (sendGuestToken) ensureGuestToken() else null

                var (code, obj, authErrorHeader) = executeOnce(domain, guest, bearer)
                val authErrorCode = ApiAuthPolicy.resolveAuthErrorCode(authErrorHeader, codeOf(obj))
                val explicitAccessAuthError =
                    code != 401 &&
                        sendBearer &&
                        authErrorCode.equals(ApiAuthPolicy.CODE_INVALID_ACCESS_TOKEN, ignoreCase = true)

                if (allowAuthRetry && (code == 401 || explicitAccessAuthError)) {
                    val action =
                        if (code == 401) {
                            ApiAuthPolicy.decide401Retry(
                                authErrorCode = authErrorCode,
                                hasBearer = !bearer.isNullOrBlank(),
                                hasRefreshToken = !UserSession.refreshToken().isNullOrBlank(),
                                canUseGuest = sendGuestToken,
                            )
                        } else if (!UserSession.refreshToken().isNullOrBlank()) {
                            AuthRetryAction.REFRESH_ACCESS
                        } else {
                            AuthRetryAction.NONE
                        }
                    var retried = false
                    if (action == AuthRetryAction.REFRESH_ACCESS || action == AuthRetryAction.REFRESH_BOTH) {
                        val refreshed = refreshAccessToken(expectedToken = bearer)
                        if (!refreshed.isNullOrBlank()) {
                            bearer = refreshed
                            retried = true
                        }
                    }
                    if (action == AuthRetryAction.REFRESH_GUEST || action == AuthRetryAction.REFRESH_BOTH) {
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
                        authErrorHeader = retryResult.third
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
                val finalAuthCode = ApiAuthPolicy.resolveAuthErrorCode(authErrorHeader, codeOf(obj))
                val hintAlpha =
                    !isSuccessful &&
                        ApiAuthPolicy.needsAlphaDomainHint(
                            channel = Api.domainChannel.value,
                            httpStatus = code,
                            authErrorCode = finalAuthCode,
                            isPrivateEndpoint = NativeCore.isPrivatePath(path),
                            isLoggedIn = UserSession.isLoggedIn(),
                        )
                when {
                    !isSuccessful && message == null ->
                        throw ApiException.Http(code, requiresAlphaDomain = hintAlpha)
                    !isSuccessful || flagged ->
                        throw ApiException.Remote(message ?: "API error", requiresAlphaDomain = hintAlpha)
                }
                return obj ?: if (allowNonJsonSuccess) JsonObject() else throw ApiException.Parse()
            }

            val current = domain()
            if (readOnly) Api.withFallback { send(it) } else send(current)
        }

    internal fun pokemonFrom(obj: JsonObject?): String? {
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

    internal fun avatarOf(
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

    internal fun clearActivePokemonCache() {
        activePokemonCache.clear()
    }

    internal suspend fun fetchActivePokemonUrl(
        userId: String,
        accessToken: String? = null,
    ): String? {
        activePokemonCache.get(userId)?.let { return it }
        val useSessionAuth = accessToken.isNullOrBlank() && UserSession.isLoggedIn()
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
                    query = mapOf("id_user_view" to userId),
                    authed = useSessionAuth,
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

    internal suspend fun uploadMultipart(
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

            suspend fun executeOnce(bearer: String?): Triple<Int, JsonObject?, String?> {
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
                        Triple(r.code, obj, r.header(ApiAuthPolicy.HEADER_AUTH_ERROR))
                    }
                } catch (e: IOException) {
                    throw e.toApiException()
                } finally {
                    handle.dispose()
                }
            }

            var bearer = ensureAccessToken()
            var (code, obj, authErrorHeader) = executeOnce(bearer)
            val authErrorCode = ApiAuthPolicy.resolveAuthErrorCode(authErrorHeader, codeOf(obj))
            val explicitAccessAuthError =
                code != 401 &&
                    authErrorCode.equals(ApiAuthPolicy.CODE_INVALID_ACCESS_TOKEN, ignoreCase = true)
            val shouldRefresh =
                when {
                    code == 401 ->
                        ApiAuthPolicy.decide401Retry(
                            authErrorCode = authErrorCode,
                            hasBearer = !bearer.isNullOrBlank(),
                            hasRefreshToken = !UserSession.refreshToken().isNullOrBlank(),
                            canUseGuest = false,
                        ) == AuthRetryAction.REFRESH_ACCESS
                    explicitAccessAuthError -> !UserSession.refreshToken().isNullOrBlank()
                    else -> false
                }
            if (shouldRefresh) {
                val refreshed = refreshAccessToken(expectedToken = bearer)
                if (!refreshed.isNullOrBlank()) {
                    bearer = refreshed
                    val retryRes = executeOnce(bearer)
                    code = retryRes.first
                    obj = retryRes.second
                    authErrorHeader = retryRes.third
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
            val finalAuthCode = ApiAuthPolicy.resolveAuthErrorCode(authErrorHeader, codeOf(obj))
            val hintAlpha =
                !isSuccessful &&
                    ApiAuthPolicy.needsAlphaDomainHint(
                        channel = Api.domainChannel.value,
                        httpStatus = code,
                        authErrorCode = finalAuthCode,
                        isPrivateEndpoint = NativeCore.isPrivatePath(path),
                        isLoggedIn = UserSession.isLoggedIn(),
                    )
            when {
                !isSuccessful && message == null ->
                    throw ApiException.Http(code, requiresAlphaDomain = hintAlpha)
                !isSuccessful || flagged ->
                    throw ApiException.Remote(message ?: "API error", requiresAlphaDomain = hintAlpha)
            }
            obj ?: if (allowNonJsonSuccess) JsonObject() else throw ApiException.Parse()
        }

    internal fun parseJsonObject(text: String): JsonObject? {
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

    internal fun <T> parseList(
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
    val reportedByMe: Boolean = false,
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
