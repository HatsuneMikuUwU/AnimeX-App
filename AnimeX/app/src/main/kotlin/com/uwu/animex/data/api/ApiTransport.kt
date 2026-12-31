package com.uwu.animex.data.api

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import com.uwu.animex.R
import com.uwu.animex.core.AppScope
import com.uwu.animex.core.cache.CacheKind
import com.uwu.animex.core.cache.CachePolicy
import com.uwu.animex.core.cache.AppCache
import com.uwu.animex.core.cache.ResponseCache
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.core.cache.canonicalCacheKey
import com.uwu.animex.core.network.ApiException
import com.uwu.animex.core.network.ConnectivityMonitor
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.core.network.UrlSecurity
import com.uwu.animex.core.network.toApiException
import com.uwu.animex.core.security.NativeCore
import com.uwu.animex.core.security.Secrets
import com.uwu.animex.core.storage.PrefKeys
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.Envelope
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.lang.reflect.Type
import java.util.concurrent.TimeUnit

internal object ApiTransport {
    private const val MAX_OLDEST_FILES = 64
    private const val MAX_OLDEST_AGE_MS = 30L * 24 * 60 * 60 * 1000L
    private const val GATE_RETRY_MS = 60 * 1000L
    private const val GATE_TTL_MS = 6 * 60 * 60 * 1000L
    private const val RESTORE_MAX_MS = 10 * 60 * 1000L
    private const val GATE_TIMEOUT_S = 15L

    private val http: OkHttpClient get() = NetworkModule.apiClient
    private val gateHttp: OkHttpClient by lazy {
        NetworkModule.apiClient
            .newBuilder()
            .callTimeout(GATE_TIMEOUT_S, TimeUnit.SECONDS)
            .build()
    }
    internal val gson = Gson()
    private val absoluteUrlScheme = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")
    private val unsafeFileChars = Regex("[^A-Za-z0-9_-]")
    private val cache = ResponseCache()
    private var prefs: SharedPreferences? = null

    @Volatile
    var activeDomain: String = ""
        private set

    @Volatile
    var remoteConfig: RemoteConfig = RemoteConfig.EMPTY
        private set

    private val _domainChannel = MutableStateFlow(ApiDomainChannel.STANDARD)
    val domainChannel: StateFlow<ApiDomainChannel> = _domainChannel.asStateFlow()

    @Volatile
    private var savedStandardDomain: String = ""

    @Volatile
    private var savedAlphaDomain: String = ""

    @Volatile
    private var mainDomain: String = ""

    @Volatile
    private var alphaDomain: String = ""

    @Volatile
    private var fallbackAt = 0L

    @Volatile
    private var resolved = false

    @Volatile
    private var hasSavedDomain = false

    @Volatile
    private var lastGateFailure = 0L

    @Volatile
    private var resolvedAt = 0L

    @Volatile
    private var lastForcedGateAt = 0L

    @Volatile
    private var restoreDelayMs = GATE_RETRY_MS

    @Volatile
    private var restoring = false
    private val mutex = Mutex()

    private val oldestCache = TtlCache<String, Api.OldestEpisodes>(maxEntries = 16, ttlMs = Long.MAX_VALUE)

    @Volatile
    private var oldestDir: File? = null

    private fun oldestFile(id: String): File? {
        val dir = oldestDir ?: return null
        return File(dir, id.replace(unsafeFileChars, "_") + ".json")
    }

    fun cachedOldestEpisodes(id: String): Api.OldestEpisodes? {
        oldestCache.get(id)?.let { return it }
        val file = oldestFile(id)?.takeIf { it.exists() } ?: return null
        val loaded =
            runCatching { gson.fromJson(file.readText(), Api.OldestEpisodes::class.java) }
                .getOrNull()
        if (loaded == null) {
            file.delete()
            return null
        }
        oldestCache.put(id, loaded)
        return loaded
    }

    fun cacheOldestEpisodes(
        id: String,
        state: Api.OldestEpisodes,
    ) {
        oldestCache.put(id, state)
        val file = oldestFile(id) ?: return
        val json = gson.toJson(state)
        AppScope.io.launch {
            val _ = runCatching {
                file.parentFile?.mkdirs()
                val tmp = File(file.parentFile, file.name + ".tmp")
                tmp.writeText(json)
                if (!tmp.renameTo(file)) {
                    file.delete()
                    tmp.renameTo(file)
                }
            }
        }
    }

    private val inflight = HashMap<String, Deferred<String>>()

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val app = context.applicationContext
        prefs = app.getSharedPreferences(PrefKeys.Api.FILE, Context.MODE_PRIVATE)
        cache.init(File(app.cacheDir, "${AppCache.ANIMEIN_CACHE_DIR}/api"))
        oldestDir = File(app.cacheDir, "${AppCache.ANIMEIN_CACHE_DIR}/oldest_episodes").also { it.mkdirs() }

        val storedChannel = ApiDomainChannel.fromPref(prefs?.getString(PrefKeys.Api.CHANNEL, null))
        _domainChannel.value = storedChannel
        val savedMain =
            prefs?.getString(PrefKeys.Api.DOMAIN, null)?.takeIf { it.isNotBlank() }?.let { value ->
                runCatching { normalizeDomain(value) }.getOrNull()
            }
        val savedAlpha =
            prefs?.getString(PrefKeys.Api.DOMAIN_ALPHA, null)?.takeIf { it.isNotBlank() }?.let { value ->
                runCatching { normalizeDomain(value) }.getOrNull()
            }
        savedStandardDomain = savedMain.orEmpty()
        savedAlphaDomain = savedAlpha.orEmpty()
        applyDomainOrder(storedChannel)
        hasSavedDomain = activeDomain.isNotBlank()
    }

    private fun applyDomainOrder(channel: ApiDomainChannel) {
        val previous = activeDomain
        val (primary, secondary) = ApiDomainPolicy.resolveOrder(channel, savedStandardDomain, savedAlphaDomain)
        activeDomain = primary
        mainDomain = primary
        alphaDomain = secondary
        fallbackAt = 0L
        restoring = false
        restoreDelayMs = GATE_RETRY_MS
        if (previous.isNotBlank() && !previous.equals(primary, ignoreCase = true)) {
            UserApi.invalidateGuestToken()
        }
    }

    fun setDomainChannel(channel: ApiDomainChannel) {
        if (_domainChannel.value == channel) return
        _domainChannel.value = channel
        prefs?.edit()?.putString(PrefKeys.Api.CHANNEL, channel.prefValue)?.apply()
        applyDomainOrder(channel)
        val missingPreferred =
            when (channel) {
                ApiDomainChannel.STANDARD -> savedStandardDomain.isBlank()
                ApiDomainChannel.ALPHA -> savedAlphaDomain.isBlank()
            }
        if (missingPreferred && Secrets.apiGateUrl.isNotBlank()) {
            refreshDomainsInBackground()
        }
    }

    fun domainHostFor(channel: ApiDomainChannel): String? {
        val raw =
            when (channel) {
                ApiDomainChannel.STANDARD -> savedStandardDomain
                ApiDomainChannel.ALPHA -> savedAlphaDomain
            }
        return raw.takeIf { it.isNotBlank() }?.toHttpUrlOrNull()?.host
    }

    fun clearTransportCache() {
        cache.clear()
        oldestCache.clear()
        oldestDir?.listFiles()?.forEach { it.delete() }
    }

    private fun normalizeDomain(raw: String): String = ApiDomainConfig.normalize(raw)

    private suspend fun fetch(
        domain: String,
        path: String,
        params: Map<String, String>,
        client: OkHttpClient = http,
        headers: Map<String, String> = emptyMap(),
        includeAuth: Boolean = true,
    ): String =
        withContext(Dispatchers.IO) {
            val url =
                (domain + path)
                    .toHttpUrl()
                    .newBuilder()
                    .apply {
                        params.forEach { (k, v) -> addQueryParameter(k, v) }
                        if (!params.containsKey("apk_ver")) {
                            addQueryParameter("apk_ver", UserApi.APK_VER)
                        }
                    }.build()

            suspend fun executeOnce(
                guestToken: String?,
                accessToken: String?,
            ): Triple<Int, String, String?> {
                val req =
                    Request
                        .Builder()
                        .url(url)
                        .apply {
                            if (!guestToken.isNullOrBlank()) header("X-Guest-Token", guestToken)
                            if (!accessToken.isNullOrBlank()) header("Authorization", "Bearer $accessToken")
                            headers.forEach { (k, v) -> header(k, v) }
                        }.build()
                val call = client.newCall(req)
                val handle = currentCoroutineContext().job.invokeOnCompletion { call.cancel() }
                return try {
                    call.execute().use { r ->
                        Triple(r.code, r.body.string(), r.header(ApiAuthPolicy.HEADER_AUTH_ERROR))
                    }
                } catch (e: IOException) {
                    throw e.toApiException()
                } finally {
                    handle.dispose()
                }
            }

            val allowAuth =
                includeAuth &&
                    !ApiAuthPolicy.isPublicNoAuthPath(path) &&
                    !NativeCore.isAuthPath(path)
            val allowGuest = allowAuth && !NativeCore.isPrivatePath(path) && !headers.containsKey("X-Guest-Token")
            val allowBearer = allowAuth && !headers.containsKey("Authorization")

            var bearer = if (allowBearer) UserApi.ensureAccessToken() else null
            var guest = if (allowGuest) UserApi.ensureGuestToken() else null
            var (code, body, authErrorHeader) = executeOnce(guest, bearer)

            val initialAuthErrorCode =
                if (allowAuth) {
                    ApiAuthPolicy.resolveAuthErrorCode(authErrorHeader, ApiAuthPolicy.extractErrorCode(body))
                } else {
                    null
                }
            val explicitAccessAuthError =
                code != 401 &&
                    allowBearer &&
                    initialAuthErrorCode.equals(ApiAuthPolicy.CODE_INVALID_ACCESS_TOKEN, ignoreCase = true)
            val explicitGuestAuthError =
                code != 401 &&
                    allowGuest &&
                    (
                        initialAuthErrorCode.equals(ApiAuthPolicy.CODE_INVALID_GUEST_TOKEN, ignoreCase = true) ||
                            initialAuthErrorCode.equals(ApiAuthPolicy.CODE_GUEST_TOKEN_REQUIRED, ignoreCase = true)
                    )

            if (allowAuth && (code == 401 || explicitAccessAuthError || explicitGuestAuthError)) {
                val action =
                    when {
                        code == 401 ->
                            ApiAuthPolicy.decide401Retry(
                                authErrorCode = initialAuthErrorCode,
                                hasBearer = !bearer.isNullOrBlank(),
                                hasRefreshToken = !UserSession.refreshToken().isNullOrBlank(),
                                canUseGuest = allowGuest,
                            )
                        explicitAccessAuthError && !UserSession.refreshToken().isNullOrBlank() ->
                            AuthRetryAction.REFRESH_ACCESS
                        explicitGuestAuthError ->
                            AuthRetryAction.REFRESH_GUEST
                        else -> AuthRetryAction.NONE
                    }
                var retried = false
                if (action == AuthRetryAction.REFRESH_ACCESS || action == AuthRetryAction.REFRESH_BOTH) {
                    val refreshed = UserApi.refreshAccessToken(expectedToken = bearer)
                    if (!refreshed.isNullOrBlank()) {
                        bearer = refreshed
                        retried = true
                    }
                }
                if (action == AuthRetryAction.REFRESH_GUEST || action == AuthRetryAction.REFRESH_BOTH) {
                    val refreshedGuest = UserApi.ensureGuestToken(forceRefresh = true)
                    if (!refreshedGuest.isNullOrBlank() && refreshedGuest != guest) {
                        guest = refreshedGuest
                        retried = true
                    }
                }
                if (retried) {
                    val retryResult = executeOnce(guest, bearer)
                    code = retryResult.first
                    body = retryResult.second
                    authErrorHeader = retryResult.third
                }
            }

            if (code !in 200..299) {
                val finalAuthCode =
                    ApiAuthPolicy.resolveAuthErrorCode(authErrorHeader, ApiAuthPolicy.extractErrorCode(body))
                val hintAlpha =
                    ApiAuthPolicy.needsAlphaDomainHint(
                        channel = _domainChannel.value,
                        httpStatus = code,
                        authErrorCode = finalAuthCode,
                        isPrivateEndpoint = NativeCore.isPrivatePath(path),
                        isLoggedIn = UserSession.isLoggedIn(),
                    )
                throw ApiException.Http(code, requiresAlphaDomain = hintAlpha)
            }
            body
        }

    private suspend fun fetchShared(
        key: String,
        domain: String,
        path: String,
        params: Map<String, String>,
    ): String {
        val authFlag = if (UserSession.isLoggedIn()) "1" else "0"
        val inflightKey = "$domain|$authFlag|$key"
        val deferred =
            synchronized(inflight) {
                inflight.getOrPut(inflightKey) {
                    AppScope.io.async(start = CoroutineStart.LAZY) {
                        try {
                            fetch(domain, path, params)
                        } finally {
                            synchronized(inflight) { inflight.remove(inflightKey) }
                        }
                    }
                }
            }
        deferred.start()
        return deferred.await()
    }

    private val networkPaths: MutableSet<String> = java.util.concurrent.ConcurrentHashMap
        .newKeySet()

    fun fetchedThisSession(pathPart: String): Boolean = networkPaths.any { pathPart in it }

    private fun cacheKey(
        path: String,
        params: Map<String, String>,
    ): String = canonicalCacheKey(path, params)

    internal fun <T> peek(
        path: String,
        type: Type,
        params: Map<String, String> = emptyMap(),
    ): T? {
        val key = cacheKey(path, params)
        val kind = kindOf(path)
        val maxAge = CachePolicy.ttlMs(kind) + CachePolicy.staleWhileRevalidateMs(kind)
        val json = cache.getMemory(key, maxAge) ?: cache.getDisk(key, maxAge) ?: return null
        return try {
            val env: Envelope<T>? =
                gson.fromJson(json, TypeToken.getParameterized(Envelope::class.java, type).type)
            if (env == null || env.error == true) null else env.data
        } catch (_: Exception) {
            null
        }
    }

    private val kindRules: List<Pair<String, CacheKind>> by lazy {
        val rules = ArrayList<Pair<String, CacheKind>>()

        fun add(
            op: Int,
            kind: CacheKind,
        ) {
            NativeCore.path(op).takeIf { it.isNotBlank() }?.let { rules += it to kind }
        }
        add(NativeCore.HOME_LIST, CacheKind.HOME)
        add(NativeCore.HOME_SECTION, CacheKind.HOME)
        add(NativeCore.HOME_NEW_EPISODE, CacheKind.HOME)
        add(NativeCore.HOME_CUPLIX, CacheKind.HOME)
        add(NativeCore.FYP_SCROLL, CacheKind.HOME)
        add(NativeCore.SCHEDULE, CacheKind.LIST)
        add(NativeCore.EXPLORE_MOVIE, CacheKind.SEARCH)
        add(NativeCore.FIND, CacheKind.SEARCH)
        add(NativeCore.DETAIL, CacheKind.DETAIL)
        add(NativeCore.EPISODE_LIST, CacheKind.EPISODES)
        add(NativeCore.TRAILER_MOVIE, CacheKind.DETAIL)
        add(NativeCore.TRAILER_GLOBAL, CacheKind.LIST)
        add(NativeCore.EXPLORE_DATA, CacheKind.LIST)
        add(NativeCore.EXPLORE_GENRE, CacheKind.STABLE)
        add(NativeCore.EXPLORE_YEAR, CacheKind.STABLE)
        add(NativeCore.EXPLORE_MANRA_NPC, CacheKind.LIST)
        add(NativeCore.MANRA_LIST, CacheKind.LIST)
        add(NativeCore.MANRA_DETAIL, CacheKind.DETAIL)
        add(NativeCore.MOVIE_CONTRIBUTOR_LIST, CacheKind.STABLE)
        add(NativeCore.MOVIE_FYP_LIST, CacheKind.LIST)
        runCatching { NativeCore.searchPlan() }.getOrNull()?.forEach { entry ->
            entry.substringBefore('|').takeIf { it.isNotBlank() }?.let { rules += it to CacheKind.SEARCH }
        }
        rules.sortedByDescending { it.first.length }
    }

    private fun kindOf(path: String): CacheKind =
        kindRules.firstOrNull { path.startsWith(it.first) }?.second ?: CacheKind.LIST

    fun trimMemory() {
        cache.evictMemory()
    }

    fun trimCache() {
        cache.trim()
        val dir = oldestDir ?: return
        val files = dir.listFiles() ?: return
        val now = System.currentTimeMillis()
        val jsonFiles = ArrayList<File>(files.size)
        for (f in files) {
            if (!f.isFile) continue
            if (f.name.endsWith(".tmp") || now - f.lastModified() > MAX_OLDEST_AGE_MS) {
                f.delete()
            } else {
                jsonFiles += f
            }
        }
        if (jsonFiles.size > MAX_OLDEST_FILES) {
            jsonFiles
                .sortedByDescending { it.lastModified() }
                .drop(MAX_OLDEST_FILES)
                .forEach { it.delete() }
        }
    }

    internal suspend fun fetchCached(
        path: String,
        params: Map<String, String>,
        force: Boolean = false,
    ): String {
        val volatile = NativeCore.isVolatile(path) || path == Api.cuplixServerPath
        val key = cacheKey(path, params)
        val kind = kindOf(path)
        val ttl = CachePolicy.ttlMs(kind)
        // Hasil pencarian/explore bersifat sementara & bervariasi tinggi -> cukup di RAM, tidak perlu menumpuk di disk.
        val persistToDisk = kind != CacheKind.SEARCH

        if (!volatile && !force) {
            if (ttl > 0L) {
                cache.getMemory(key, ttl)?.let { return it }
                if (persistToDisk) {
                    withContext(Dispatchers.IO) { cache.getDisk(key, ttl) }?.let { return it }
                }
            }
            if (!ConnectivityMonitor.isOnline()) {
                val offline =
                    if (persistToDisk) {
                        withContext(Dispatchers.IO) { cache.getStale(key) }
                    } else {
                        cache.getMemoryAny(key)
                    }
                offline?.let { return it }
            } else {
                val swr = CachePolicy.staleWhileRevalidateMs(kind)
                if (swr > ttl) {
                    val stale =
                        cache.getMemory(key, swr)
                            ?: if (persistToDisk) withContext(Dispatchers.IO) { cache.getDisk(key, swr) } else null
                    if (stale != null) {
                        refreshInBackground(key, path, params)
                        return stale
                    }
                }
            }
        }

        return try {
            ensureDomains()
            val body = withFallback { domain -> fetchShared(key, domain, path, params) }
            networkPaths.add(path)
            if (!volatile) {
                if (persistToDisk) {
                    withContext(Dispatchers.IO) { cache.put(key, body, persistToDisk = true) }
                } else {
                    cache.put(key, body, persistToDisk = false)
                }
            }
            body
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!volatile && !force) {
                val stale =
                    if (persistToDisk) {
                        withContext(Dispatchers.IO) { cache.getStale(key) }
                    } else {
                        cache.getMemoryAny(key)
                    }
                if (stale != null) return stale
            }
            throw e.normalized()
        }
    }

    private val backgroundRefreshing: MutableSet<String> = java.util.concurrent.ConcurrentHashMap
        .newKeySet()

    private fun refreshInBackground(
        key: String,
        path: String,
        params: Map<String, String>,
    ) {
        if (!backgroundRefreshing.add(key)) return
        AppScope.io.launch {
            try {
                ensureDomains()
                val body = withFallback { domain -> fetchShared(key, domain, path, params) }
                networkPaths.add(path)
                cache.put(key, body, persistToDisk = kindOf(path) != CacheKind.SEARCH)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Data basi tetap dipakai; percobaan berikutnya akan mengulang.
            } finally {
                backgroundRefreshing.remove(key)
            }
        }
    }

    private fun gateFresh(): Boolean = resolved && SystemClock.elapsedRealtime() - resolvedAt < GATE_TTL_MS

    suspend fun ensureReady() {
        ensureDomains()
    }

    private suspend fun ensureDomains() {
        if (gateFresh()) return

        val hasPreferred =
            when (_domainChannel.value) {
                ApiDomainChannel.STANDARD -> savedStandardDomain.isNotBlank()
                ApiDomainChannel.ALPHA -> savedAlphaDomain.isNotBlank()
            }
        if (hasSavedDomain && activeDomain.isNotBlank() && hasPreferred) {
            if (Secrets.apiGateUrl.isNotBlank()) refreshDomainsInBackground()
            return
        }
        mutex.withLock { resolveDomainsLocked() }
    }

    private fun restoreMainIfDue() {
        val before = activeDomain
        activeDomain =
            ApiDomainPolicy.restoreMainDomain(
                currentDomain = activeDomain,
                mainDomain = mainDomain,
                alphaDomain = alphaDomain,
                fallbackAt = fallbackAt,
                now = SystemClock.elapsedRealtime(),
                retryAfterMs = restoreDelayMs,
            )
        if (activeDomain != before) restoring = true
    }

    private fun onDomainSuccess(domain: String) {
        if (domain == mainDomain) {
            restoring = false
            restoreDelayMs = GATE_RETRY_MS
        }
    }

    private fun switchTo(domain: String) {
        val previous = activeDomain
        activeDomain = domain
        if (previous.isNotBlank() && !previous.equals(domain, ignoreCase = true)) {
            UserApi.invalidateGuestToken()
        }
        if (domain == mainDomain) {
            restoring = false
            restoreDelayMs = GATE_RETRY_MS
            return
        }
        fallbackAt = SystemClock.elapsedRealtime()
        restoreDelayMs =
            if (restoring) (restoreDelayMs * 2).coerceAtMost(RESTORE_MAX_MS) else GATE_RETRY_MS
        restoring = false
    }

    suspend fun <T> withFallback(block: suspend (domain: String) -> T): T {
        restoreMainIfDue()
        val first = activeDomain
        val failure: Exception =
            try {
                return block(first).also { onDomainSuccess(first) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e
            }
        if (!ApiDomainPolicy.isDomainDown(failure)) throw failure

        val tried = mutableSetOf(first)
        ApiDomainPolicy.fallbackDomain(first, mainDomain, alphaDomain, failure)?.let { other ->
            tried += other
            try {
                return block(other).also { switchTo(other) }
            } catch (c: CancellationException) {
                throw c
            } catch (_: Exception) {
            }
        }

        refreshGateAfterFailure()
        for (domain in listOf(mainDomain, alphaDomain)) {
            if (domain.isBlank() || !tried.add(domain)) continue
            try {
                return block(domain).also { switchTo(domain) }
            } catch (c: CancellationException) {
                throw c
            } catch (_: Exception) {
            }
        }
        throw failure
    }

    private suspend fun refreshGateAfterFailure() {
        if (Secrets.apiGateUrl.isBlank()) return
        mutex.withLock {
            val now = SystemClock.elapsedRealtime()
            if (lastForcedGateAt != 0L && now - lastForcedGateAt < GATE_RETRY_MS) return
            lastForcedGateAt = now
            resolveDomainsLocked(force = true)
        }
    }

    @Volatile
    private var refreshing = false

    private fun refreshDomainsInBackground() {
        val throttled =
            lastGateFailure != 0L && SystemClock.elapsedRealtime() - lastGateFailure < GATE_RETRY_MS
        if (refreshing || throttled) return
        refreshing = true
        AppScope.io.launch {
            try {
                mutex.withLock { resolveDomainsLocked() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            } finally {
                refreshing = false
            }
        }
    }

    private suspend fun resolveDomainsLocked(force: Boolean = false) {
        if (!force && gateFresh()) return
        val gate = Secrets.apiGateUrl
        if (gate.isBlank()) {
            if (activeDomain.isNotBlank()) return
            throw ApiException.Config("API_GATE_URL belum diisi (env atau api.gate di local.properties)")
        }

        val now = SystemClock.elapsedRealtime()
        val throttled = lastGateFailure != 0L && now - lastGateFailure < GATE_RETRY_MS
        if (throttled && activeDomain.isNotBlank()) return

        try {
            val secureGate = normalizeDomain(gate)
            val json =
                fetch(
                    secureGate,
                    NativeCore.path(NativeCore.GATE_SETUP),
                    emptyMap(),
                    gateHttp,
                    headers = mapOf("X-No-Base-Rewrite" to "1"),
                    includeAuth = false,
                )
            val config = RemoteConfigParser.parse(json)
            val parsedAlpha =
                config.domainApiAlpha
                    ?.takeIf { it.isNotBlank() }
                    ?.let { runCatching { normalizeDomain(it) }.getOrNull() }
            val parsedMain =
                config.domainApi
                    .takeIf { it.isNotBlank() }
                    ?.let { runCatching { normalizeDomain(it) }.getOrNull() }
            if (parsedMain == null && parsedAlpha == null) {
                throw ApiException.Remote(AppStrings.get(R.string.str_server_did_not_return_a_valid))
            }
            remoteConfig = config
            savedStandardDomain = parsedMain.orEmpty()
            savedAlphaDomain = parsedAlpha.orEmpty()
            applyDomainOrder(_domainChannel.value)
            prefs
                ?.edit()
                ?.also { editor ->
                    if (parsedMain.isNullOrBlank()) {
                        editor.remove(PrefKeys.Api.DOMAIN)
                    } else {
                        editor.putString(PrefKeys.Api.DOMAIN, parsedMain)
                    }
                    if (parsedAlpha.isNullOrBlank()) {
                        editor.remove(PrefKeys.Api.DOMAIN_ALPHA)
                    } else {
                        editor.putString(PrefKeys.Api.DOMAIN_ALPHA, parsedAlpha)
                    }
                }?.apply()
            lastGateFailure = 0L
            hasSavedDomain = true
            resolved = true
            resolvedAt = SystemClock.elapsedRealtime()
            restoring = false
            restoreDelayMs = GATE_RETRY_MS
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            lastGateFailure = now
            if (activeDomain.isBlank()) throw e.normalized()
        }
    }

    private fun Exception.normalized(): Exception =
        when (this) {
            is ApiException -> this
            is IOException -> toApiException()
            is JsonParseException,
            is IllegalStateException,
            is ClassCastException,
            is UnsupportedOperationException,
            -> ApiException.Parse(this)
            else -> this
        }

    internal suspend fun <T> firstNonEmpty(attempts: List<suspend () -> List<T>>): List<T> {
        var failure: Exception? = null
        var succeeded = false
        for (attempt in attempts) {
            try {
                val list = attempt()
                succeeded = true
                if (list.isNotEmpty()) return list
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException.Offline) {
                throw e
            } catch (e: Exception) {
                if (failure == null) failure = e
            }
        }
        val err = failure
        if (!succeeded && err != null) throw err
        return emptyList()
    }

    internal suspend fun <T> firstNonEmpty(vararg attempts: suspend () -> List<T>): List<T> =
        firstNonEmpty(attempts.toList())

    internal suspend fun <T> get(
        path: String,
        type: Type,
        params: Map<String, String> = emptyMap(),
        force: Boolean = false,
    ): T? {
        val json = fetchCached(path, params, force)
        return withContext(Dispatchers.Default) {
            val env: Envelope<T>? =
                try {
                    gson.fromJson(json, TypeToken.getParameterized(Envelope::class.java, type).type)
                } catch (e: JsonParseException) {
                    invalidateCachedResponse(path, params)
                    throw ApiException.Parse(e)
                }
            if (env == null) {
                invalidateCachedResponse(path, params)
                throw ApiException.Parse()
            }
            if (env.error == true) {
                invalidateCachedResponse(path, params)
                throw ApiException.Remote(env.message ?: "API error")
            }
            env.data
        }
    }

    internal suspend fun getData(
        path: String,
        params: Map<String, String> = emptyMap(),
        force: Boolean = false,
    ): JsonObject? {
        val json = fetchCached(path, params, force)
        return withContext(Dispatchers.Default) {
            val root =
                try {
                    JsonParser.parseString(json).asJsonObject
                } catch (e: JsonParseException) {
                    invalidateCachedResponse(path, params)
                    throw ApiException.Parse(e)
                } catch (e: IllegalStateException) {
                    invalidateCachedResponse(path, params)
                    throw ApiException.Parse(e)
                }
            val err = root.get("error")
            val isError =
                when {
                    err == null || err.isJsonNull -> false
                    err.isJsonPrimitive && err.asJsonPrimitive.isBoolean -> err.asBoolean
                    err.isJsonPrimitive -> err.asString.equals("true", ignoreCase = true)
                    else -> false
                }
            if (isError) {
                invalidateCachedResponse(path, params)
                throw ApiException.Remote(
                    root.get("message")?.takeIf { it.isJsonPrimitive }?.asString ?: "API error",
                )
            }
            root.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
        }
    }

    internal suspend fun invalidateCachedResponse(
        path: String,
        params: Map<String, String>,
    ) {
        withContext(Dispatchers.IO) { cache.remove(cacheKey(path, params)) }
    }

    fun absUrl(path: String?): String? {
        val raw = path?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val hasScheme = absoluteUrlScheme.containsMatchIn(raw)
        val candidate =
            when {
                raw.startsWith("//") -> "https:$raw"
                hasScheme -> raw
                activeDomain.isBlank() -> return null
                else -> activeDomain.trimEnd('/') + "/" + raw.trimStart('/')
            }
        return UrlSecurity.secureOrNull(candidate)
    }
}
