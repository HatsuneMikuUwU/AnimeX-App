package com.uwu.animex.sync.anilist

import android.content.Context
import android.util.Log
import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.ApolloRequest
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.CustomScalarAdapters
import com.apollographql.apollo.api.Mutation
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.api.Query
import com.apollographql.apollo.api.json.BufferedSinkJsonWriter
import com.apollographql.apollo.exception.ApolloHttpException
import com.apollographql.apollo.interceptor.ApolloInterceptor
import com.apollographql.apollo.interceptor.ApolloInterceptorChain
import com.apollographql.apollo.network.okHttpClient
import com.apollographql.cache.normalized.FetchPolicy
import com.apollographql.cache.normalized.api.SchemaCoordinatesMaxAgeProvider
import com.apollographql.cache.normalized.apolloStore
import com.apollographql.cache.normalized.fetchPolicy
import com.apollographql.cache.normalized.garbageCollect
import com.apollographql.cache.normalized.memory.MemoryCacheFactory
import com.apollographql.cache.normalized.sql.SqlNormalizedCacheFactory
import com.apollographql.cache.normalized.storeReceivedDate
import com.uwu.animex.R
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.graphql.cache.Cache
import com.uwu.animex.graphql.cache.Cache.cache
import com.uwu.animex.sync.HttpException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import okio.Buffer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

/**
 * Shared Apollo Kotlin GraphQL client for all AniList operations.
 *
 * Uses the same two-tier normalized cache architecture as AniSync:
 * 1. Memory cache (10 MB)
 * 2. SQLite normalized cache (`apollo_cache.db`, trimmed to 64 MB in maintenance)
 *
 * All network calls flow through [NetworkModule.client] (inheriting DoH, connection pooling,
 * and [com.uwu.animex.core.network.HostRateLimiterInterceptor]) and pass through
 * [AniListRequestCoalescer] so identical concurrent queries share one network call.
 */
object AniListApolloClient {
    private const val TAG = "AniListApollo"
    private const val ENDPOINT = "https://graphql.anilist.co"
    private const val MEMORY_CACHE_BYTES = 10 * 1024 * 1024 // 10 MB
    private const val MAX_DISK_CACHE_BYTES = 16L * 1024 * 1024 // 16 MB
    private const val TRIM_FACTOR = 0.1f
    const val CACHE_DB_NAME = "apollo_cache.db"
    private val SQLITE_SUFFIXES = listOf("", "-journal", "-wal", "-shm")
    private val DEFAULT_MAX_AGE = 1.days

    private val lock = Any()

    @Volatile
    private var apolloClient: ApolloClient? = null

    private val okHttp by lazy {
        NetworkModule.client
            .newBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    fun init(context: Context) {
        if (apolloClient != null) return
        synchronized(lock) {
            if (apolloClient != null) return
            val app = context.applicationContext
            discardLegacyCache(app)
            val cacheFactory =
                MemoryCacheFactory(maxSizeBytes = MEMORY_CACHE_BYTES)
                    .chain(SqlNormalizedCacheFactory(context = app, name = CACHE_DB_NAME))
            apolloClient =
                ApolloClient
                    .Builder()
                    .serverUrl(ENDPOINT)
                    .okHttpClient(okHttp)
                    .httpExposeErrorBody(true)
                    .addInterceptor(AniListRequestCoalescer(), ApolloInterceptor.InsertionPoint.BeforeNetwork)
                    .cache(cacheFactory, defaultMaxAge = DEFAULT_MAX_AGE)
                    .storeReceivedDate(true)
                    .build()
        }
    }

    private fun discardLegacyCache(app: Context) {
        val legacy = app.getDatabasePath(CACHE_DB_NAME)
        SQLITE_SUFFIXES.forEach { suffix ->
            runCatching { java.io.File(legacy.parentFile, legacy.name + suffix).delete() }
        }
    }

    private fun client(): ApolloClient {
        apolloClient?.let { return it }
        return synchronized(lock) {
            apolloClient ?: ApolloClient
                .Builder()
                .serverUrl(ENDPOINT)
                .okHttpClient(okHttp)
                .httpExposeErrorBody(true)
                .addInterceptor(AniListRequestCoalescer(), ApolloInterceptor.InsertionPoint.BeforeNetwork)
                .cache(MemoryCacheFactory(maxSizeBytes = MEMORY_CACHE_BYTES), defaultMaxAge = DEFAULT_MAX_AGE)
                .storeReceivedDate(true)
                .build()
                .also { apolloClient = it }
        }
    }

    suspend fun <D : Query.Data> query(
        query: Query<D>,
        token: String? = null,
        fetchPolicy: FetchPolicy = FetchPolicy.NetworkFirst,
    ): D =
        withContext(Dispatchers.IO) {
            val response = executeQueryWithRetry(query, token, fetchPolicy)
            response.exception?.let { ex ->
                if (ex is ApolloHttpException) {
                    throw HttpException(ex.statusCode)
                }
                throw ex
            }
            response.errors
                ?.firstOrNull()
                ?.message
                ?.let { throw IllegalStateException(it) }
            response.data ?: throw IllegalStateException(AppStrings.get(R.string.str_empty_anilist_response))
        }

    suspend fun <D : Query.Data> queryOrNull(
        query: Query<D>,
        token: String? = null,
        fetchPolicy: FetchPolicy = FetchPolicy.CacheFirst,
    ): D? =
        withContext(Dispatchers.IO) {
            try {
                val response = executeQueryWithRetry(query, token, fetchPolicy)
                val ex = response.exception
                if (ex != null) {
                    if (ex is ApolloHttpException && ex.statusCode == 404) return@withContext null
                    return@withContext response.data
                }
                response.data
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }

    suspend fun <D : Mutation.Data> mutate(
        mutation: Mutation<D>,
        token: String? = null,
    ): D =
        withContext(Dispatchers.IO) {
            val call =
                client()
                    .mutation(mutation)
                    .apply {
                        if (!token.isNullOrBlank()) {
                            addHttpHeader("Authorization", "Bearer $token")
                        }
                    }
            val response = call.execute()
            response.exception?.let { ex ->
                if (ex is ApolloHttpException) {
                    throw HttpException(ex.statusCode)
                }
                throw ex
            }
            response.errors
                ?.firstOrNull()
                ?.message
                ?.let { throw IllegalStateException(it) }
            response.data ?: throw IllegalStateException(AppStrings.get(R.string.str_empty_anilist_response))
        }

    suspend fun maintain() {
        val current = apolloClient ?: return
        withContext(Dispatchers.IO) {
            try {
                val store = current.apolloStore
                val collected =
                    store.garbageCollect(
                        SchemaCoordinatesMaxAgeProvider(Cache.maxAges, defaultMaxAge = DEFAULT_MAX_AGE),
                        maxStale = Duration.ZERO,
                    )
                val remaining = store.trim(maxSizeBytes = MAX_DISK_CACHE_BYTES, trimFactor = TRIM_FACTOR)
                Log.d(TAG, "Apollo cache GC collected=$collected remainingBytes=$remaining")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Apollo cache maintenance failed", e)
            }
        }
    }

    suspend fun clearCache() {
        val current = apolloClient ?: return
        withContext(Dispatchers.IO) {
            try {
                current.apolloStore.clearAll()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Apollo cache clear failed", e)
            }
        }
    }

    private suspend fun <D : Query.Data> executeQueryWithRetry(
        query: Query<D>,
        token: String?,
        fetchPolicy: FetchPolicy,
    ): ApolloResponse<D> {
        var attempt = 0
        while (true) {
            val call =
                client()
                    .query(query)
                    .fetchPolicy(fetchPolicy)
                    .apply {
                        if (!token.isNullOrBlank()) {
                            addHttpHeader("Authorization", "Bearer $token")
                        }
                    }
            val response = call.execute()
            val httpEx = response.exception as? ApolloHttpException
            if (httpEx != null && httpEx.statusCode == 429 && attempt < 2) {
                val retryAfterSec =
                    httpEx.headers
                        .firstOrNull { it.name.equals("Retry-After", ignoreCase = true) }
                        ?.value
                        ?.trim()
                        ?.toLongOrNull()
                        ?: 2L
                attempt++
                delay(retryAfterSec.coerceIn(1L, 15L) * 1_000L)
                continue
            }
            return response
        }
    }
}

/**
 * Collapses identical concurrent GraphQL queries into a single network call.
 * Keyed by auth header hash + operation name + serialized variables so authenticated and
 * unauthenticated requests never collide. Mutations are never coalesced.
 */
private class AniListRequestCoalescer : ApolloInterceptor {
    private val inflight = ConcurrentHashMap<String, CompletableDeferred<ApolloResponse<*>>>()

    override fun <D : Operation.Data> intercept(
        request: ApolloRequest<D>,
        chain: ApolloInterceptorChain,
    ): Flow<ApolloResponse<D>> {
        if (request.operation !is Query) return chain.proceed(request)

        return flow {
            val key = coalescingKey(request)
            val existing = inflight[key]
            if (existing != null) {
                @Suppress("UNCHECKED_CAST")
                emit(existing.await() as ApolloResponse<D>)
                return@flow
            }
            val created = CompletableDeferred<ApolloResponse<*>>()
            val racer = inflight.putIfAbsent(key, created)
            if (racer != null) {
                @Suppress("UNCHECKED_CAST")
                emit(racer.await() as ApolloResponse<D>)
                return@flow
            }
            try {
                val response = chain.proceed(request).first()
                created.complete(response)
                emit(response)
            } catch (t: Throwable) {
                created.completeExceptionally(t)
                throw t
            } finally {
                inflight.remove(key, created)
            }
        }
    }

    private fun <D : Operation.Data> coalescingKey(request: ApolloRequest<D>): String {
        val authHash =
            request.httpHeaders
                ?.firstOrNull { it.name.equals("Authorization", ignoreCase = true) }
                ?.value
                .hashCode()
        return "$authHash/${request.operation.name()}:${serializeVariables(request)}"
    }

    private fun <D : Operation.Data> serializeVariables(request: ApolloRequest<D>): String {
        val adapters = request.executionContext[CustomScalarAdapters] ?: CustomScalarAdapters.Empty
        val buffer = Buffer()
        BufferedSinkJsonWriter(buffer).use { writer ->
            writer.beginObject()
            request.operation.serializeVariables(writer, adapters, withDefaultValues = true)
            writer.endObject()
        }
        return buffer.readUtf8()
    }
}
