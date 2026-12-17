package com.uwu.animex.data.anilist

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.uwu.animex.R
import com.uwu.animex.core.cache.FreshnessStore
import com.uwu.animex.core.cache.TtlCache
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.core.storage.PrefKeys
import com.uwu.animex.data.api.MalIdLookup
import com.uwu.animex.data.api.TitleMatcher
import com.uwu.animex.data.history.ProfileHistoryState
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Bookmarks
import com.uwu.animex.data.local.History
import com.uwu.animex.data.local.WatchStatus
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.tracker.ListStats
import com.uwu.animex.data.tracker.SubmitResult
import com.uwu.animex.data.tracker.TrackerOutbox
import com.uwu.animex.data.tracker.TrackerSource
import com.uwu.animex.sync.AccountManager
import com.uwu.animex.sync.SyncResult
import com.uwu.animex.sync.SyncStatus
import com.uwu.animex.sync.SyncWatchType
import com.uwu.animex.sync.anilist.AniListApi
import com.uwu.animex.sync.anilist.AniListEditData
import com.uwu.animex.sync.anilist.AniListEditOptions
import com.uwu.animex.sync.anilist.AniListEditUpdate
import com.uwu.animex.sync.anilist.aniScoreToTen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

data class AniFavorite(
    val id: Int,
    val name: String,
    val posterUrl: String? = null,
    val synonyms: List<String>? = null,
)

data class AniProfileFavItem(
    val id: Int,
    val name: String,
    val imageUrl: String? = null,
    val siteUrl: String? = null,
)

data class AniProfileFavourites(
    val anime: List<AniProfileFavItem> = emptyList(),
    val characters: List<AniProfileFavItem> = emptyList(),
    val staff: List<AniProfileFavItem> = emptyList(),
    val studios: List<AniProfileFavItem> = emptyList(),
) {
    val isEmpty: Boolean
        get() = anime.isEmpty() && characters.isEmpty() && staff.isEmpty() && studios.isEmpty()
}

data class AniListUser(
    val id: Int? = null,
    val name: String? = null,
    val avatar: String? = null,
    val bannerImage: String? = null,
    val about: String? = null,
    val donatorTier: Int? = null,
    val donatorBadge: String? = null,
    val moderatorRoles: List<String>? = null,
    val previousNames: List<String>? = null,
    val favourites: AniProfileFavourites? = null,
    val createdAt: Long? = null,
    val stats: ListStats? = null,
)

object AniList {
    val CLIENT_ID: String get() = AniListApi.CLIENT_ID
    val REDIRECT_URI: String get() = AniListApi.REDIRECT_URI
    val PROFILE_URL: String get() = AniListApi.PROFILE_URL

    private const val NOT_FOUND_TTL_MS = 10 * 60 * 1000L
    private const val FAVORITES_TTL_MS = 5 * 60 * 1000L
    private const val PRELOAD_TTL_MS = 2 * 60 * 1000L
    private val gson = Gson()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var prefs: SharedPreferences? = null
    private val repo get() = AccountManager.aniListApi

    private val _loggedIn = MutableStateFlow(false)
    val loggedIn: StateFlow<Boolean> = _loggedIn.asStateFlow()
    private val _user = MutableStateFlow<AniListUser?>(null)
    val user: StateFlow<AniListUser?> = _user.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val statsInflight = AtomicInteger(0)
    private val _statsLoading = MutableStateFlow(false)
    val statsLoading: StateFlow<Boolean> = _statsLoading.asStateFlow()

    private val _history = MutableStateFlow(ProfileHistoryState())
    val history: StateFlow<ProfileHistoryState> = _history.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    private val _autoSync = MutableStateFlow(true)
    val autoSync: StateFlow<Boolean> = _autoSync.asStateFlow()
    private val _links = MutableStateFlow<Map<String, Int>>(emptyMap())
    val links: StateFlow<Map<String, Int>> = _links.asStateFlow()
    private val _favorites = MutableStateFlow<List<AniFavorite>>(emptyList())
    val favorites: StateFlow<List<AniFavorite>> = _favorites.asStateFlow()
    private val favoritesType = object : TypeToken<List<AniFavorite>>() {}.type
    private val favoritesMutex = Mutex()

    @Volatile private var favoritesFetchedAtMs = 0L
    private val preloadCache = ConcurrentHashMap<String, SyncResult>()
    private val preloadAtMs = ConcurrentHashMap<String, Long>()
    private val preloadInflight = ConcurrentHashMap<String, CompletableDeferred<Unit>>()
    private val notFound = TtlCache<String, Boolean>(maxEntries = 128, ttlMs = NOT_FOUND_TTL_MS)
    private val editCache = ConcurrentHashMap<String, AniListEditData>()
    private val mapType = object : TypeToken<HashMap<String, Int>>() {}.type

    @Volatile
    var lastEditOptions: AniListEditOptions? = null
        private set

    fun clearMessage() {
        _message.value = null
    }

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val app = context.applicationContext
        AccountManager.init(app)
        val p = app.getSharedPreferences(PrefKeys.AniList.FILE, Context.MODE_PRIVATE)
        prefs = p
        repo.onSessionExpired = { scope.launch { logout() } }
        _loggedIn.value = repo.authUser() != null
        _autoSync.value = p.getBoolean(PrefKeys.AniList.AUTO_SYNC, true)
        _links.value =
            runCatching {
                gson.fromJson<HashMap<String, Int>>(p.getString(PrefKeys.AniList.MAP, null), mapType)
            }.getOrNull().orEmpty()
        _user.value =
            runCatching {
                gson.fromJson(p.getString(PrefKeys.AniList.USER, null), AniListUser::class.java)
            }.getOrNull()
        _favorites.value =
            runCatching {
                gson.fromJson<List<AniFavorite>>(p.getString(PrefKeys.AniList.FAVORITES, null), favoritesType)
            }.getOrNull().orEmpty()
        lastEditOptions =
            runCatching {
                gson.fromJson(p.getString(PrefKeys.AniList.EDIT_OPTIONS, null), AniListEditOptions::class.java)
            }.getOrNull()
        AniListLibrary.init(app)
        if (_loggedIn.value) {
            scope.launch {
                val _ = runCatching { refreshUser() }
                AniListLibrary.refresh()
            }
            scope.launch { val _ = runSuspendCatching { refreshFavorites() } }
        }
    }

    fun updateAutoSync(value: Boolean) {
        _autoSync.value = value
        prefs?.edit()?.putBoolean(PrefKeys.AniList.AUTO_SYNC, value)?.apply()
    }

    fun startLogin(context: Context) {
        if (CLIENT_ID.isBlank()) {
            _message.value =
                "ANILIST_KEY belum diisi. Daftarkan aplikasi di anilist.co/settings/developer, lalu set env " +
                "ANILIST_KEY atau anilist.key di local.properties."
            return
        }
        val page = repo.loginRequest() ?: run {
            _message.value = AppStrings.get(R.string.str_failed_to_prepare_anilist_login)
            return
        }
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(page.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun isRedirect(uri: Uri?): Boolean = uri != null && repo.isValidRedirectUrl(uri.toString())

    fun handleRedirect(uri: Uri) {
        val error = uri.getQueryParameter("error") ?: uri.fragment?.substringAfter("error=", "")?.substringBefore('&')
        if (!error.isNullOrBlank()) {
            _message.value = AppStrings.get(R.string.fmt_anilist_login_cancelled, error)
            return
        }
        scope.launch {
            _busy.value = true
            try {
                if (!repo.login(uri.toString())) {
                    _message.value =
                        AppStrings.get(R.string.fmt_anilist_login_failed_make_sure_the, REDIRECT_URI)
                    return@launch
                }
                _loggedIn.value = true
                notFound.clear()

                updateAutoSync(true)
                refreshUser()
                runSuspendCatching { AniListLibrary.refresh(force = true) }
                runSuspendCatching { refreshFavorites() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = AppStrings.get(R.string.fmt_anilist_login_failed, e.toUserMessage())
            } finally {
                _busy.value = false
            }
        }
    }

    fun logout() {
        repo.logout()
        prefs
            ?.edit()
            ?.remove(PrefKeys.AniList.USER)
            ?.remove(PrefKeys.AniList.MAP)
            ?.remove(PrefKeys.AniList.TOTALS)
            ?.remove(PrefKeys.AniList.FAVORITES)
            ?.remove(PrefKeys.AniList.EDIT_OPTIONS)
            ?.apply()
        lastEditOptions = null
        _loggedIn.value = false
        _favorites.value = emptyList()
        _history.value = ProfileHistoryState()
        _user.value = null
        _links.value = emptyMap()
        FreshnessStore.forgetOwner(_user.value?.id?.toString() ?: "0")
        favoritesFetchedAtMs = 0L
        preloadCache.clear()
        preloadAtMs.clear()
        preloadInflight.clear()
        notFound.clear()
        editCache.clear()
        AniListLibrary.clear()
    }

    suspend fun refreshHistory() {
        if (_history.value.loading) return
        _history.value = _history.value.copy(loading = true, error = null)
        runSuspendCatching { repo.withAuth { (repo.api as AniListApi).history(it) } }
            .onSuccess { _history.value = ProfileHistoryState(items = it, loaded = true) }
            .onFailure { _history.value = _history.value.copy(loading = false, error = it.toUserMessage()) }
    }

    suspend fun refreshUser(): AniListUser {
        val authUser =
            repo.authUser() ?: throw IllegalStateException(AppStrings.get(R.string.str_you_are_not_logged_in))
        val fallback = AniListUser(authUser.id, authUser.name, authUser.profilePicture)
        val previous = _user.value
        _statsLoading.value = statsInflight.incrementAndGet() > 0
        try {
            val u =
                runSuspendCatching {
                    repo.withAuth {
                        (repo.api as AniListApi).profile(
                            it,
                            previous?.stats,
                        )
                    }
                }.getOrNull()
                    ?: previous?.copy(id = fallback.id, name = fallback.name, avatar = fallback.avatar)
                    ?: fallback
            if (_loggedIn.value) {
                _user.value = u
                prefs?.edit()?.putString(PrefKeys.AniList.USER, gson.toJson(u))?.apply()
            }
            return u
        } finally {
            _statsLoading.value = statsInflight.decrementAndGet() > 0
        }
    }

    private fun saveFavorites(list: List<AniFavorite>) {
        _favorites.value = list
        prefs?.edit()?.putString(PrefKeys.AniList.FAVORITES, gson.toJson(list))?.apply()
    }

    suspend fun refreshFavorites(force: Boolean = false) {
        if (!_loggedIn.value) return
        favoritesMutex.withLock {
            val owner = _user.value?.id?.toString() ?: "0"
            val now = System.currentTimeMillis()
            val freshInRam = now - favoritesFetchedAtMs < FAVORITES_TTL_MS
            val freshOnDisk = FreshnessStore.isFresh("anilist:favorites", FAVORITES_TTL_MS, owner)
            if (!force && _favorites.value.isNotEmpty() && (freshInRam || freshOnDisk)) {
                return
            }
            saveFavorites(repo.withAuth { (repo.api as AniListApi).favorites(it) })
            favoritesFetchedAtMs = System.currentTimeMillis()
            FreshnessStore.markFetched("anilist:favorites", owner)
        }
    }

    suspend fun setFavorite(
        movie: Movie,
        favorite: Boolean,
    ) {
        if (!_loggedIn.value) return
        val movieId = movie.id ?: return
        val aniId =
            aniListIdFor(movieId) ?: resolve(movie)?.id?.toIntOrNull()
                ?: throw IllegalStateException(AppStrings.get(R.string.str_this_anime_was_not_found_on))
        repo.withAuth { (repo.api as AniListApi).setFavourite(it, aniId, favorite) }
        val current = _favorites.value
        saveFavorites(
            if (favorite) {
                if (current.any { it.id == aniId }) {
                    current
                } else {
                    listOf(AniFavorite(aniId, movie.title.orEmpty())) + current
                }
            } else {
                current.filterNot { it.id == aniId }
            },
        )
        scope.launch { val _ = runSuspendCatching { refreshFavorites(force = true) } }
    }

    suspend fun update(
        id: Int,
        status: SyncStatus,
    ): Boolean {
        val ok = TrackerOutbox.submitStatus(TrackerSource.ANILIST, id.toString(), status) != SubmitResult.Rejected
        if (ok) {
            val hint = preloadCache.values.firstOrNull { it.id == id.toString() }
            invalidate(id)
            val needsRefresh =
                AniListLibrary.patch(
                    id = id,
                    status = status.status,
                    progress = status.watchedEpisodes,
                    rating = status.score,
                    startDate = status.startDate,
                    finishDate = status.finishDate,
                    hint = hint,
                    rewatching =
                        status.isRewatching?.let { rw ->
                            rw &&
                                (
                                    status.status == null ||
                                        status.status == SyncWatchType.WATCHING ||
                                        status.status == SyncWatchType.COMPLETED
                                )
                        },
                    rewatchCount = status.rewatchCount,
                )
            if (needsRefresh) scope.launch { AniListLibrary.refresh(force = true) }
        }
        return ok
    }

    suspend fun editData(movie: Movie): AniListEditData {
        val movieId = movie.id ?: throw IllegalStateException(AppStrings.get(R.string.str_this_anime_was_not_found_on))
        val aniId =
            aniListIdFor(movieId) ?: resolve(movie)?.id?.toIntOrNull()
                ?: throw IllegalStateException(AppStrings.get(R.string.str_this_anime_was_not_found_on))
        val data =
            repo.withAuth { (repo.api as AniListApi).editData(it, aniId) }
                ?: throw IllegalStateException(AppStrings.get(R.string.str_this_anime_was_not_found_on))
        cacheId(movieId, aniId)
        cacheTotal(aniId, data.totalEpisodes)
        editCache[movieId] = data
        rememberOptions(data.options)
        return data
    }

    suspend fun saveEntry(
        id: Int,
        update: AniListEditUpdate,
    ): Boolean {
        val ok = TrackerOutbox.submitAniListEntry(id, update) != SubmitResult.Rejected
        if (ok) {
            val hint = preloadCache.values.firstOrNull { it.id == id.toString() }
            invalidate(id)
            val needsRefresh =
                AniListLibrary.patch(
                    id = id,
                    status = aniWatchType(update.status),
                    progress = update.progress,
                    rating = update.score?.let { aniScoreToTen(lastEditOptions?.scoreFormat, it) },
                    startDate = update.startedAt,
                    finishDate = update.completedAt,
                    hint = hint,
                    rewatching = update.status?.let { it == "REPEATING" },
                    rewatchCount = update.repeat,
                )
            if (needsRefresh) scope.launch { AniListLibrary.refresh(force = true) }
        }
        return ok
    }

    suspend fun delete(id: Int): Boolean {
        if (TrackerOutbox.submitDelete(TrackerSource.ANILIST, id.toString()) == SubmitResult.Rejected) return false
        invalidate(id)
        AniListLibrary.remove(id)
        return true
    }

    private fun aniWatchType(status: String?): SyncWatchType? =
        when (status) {
            "CURRENT", "REPEATING" -> SyncWatchType.WATCHING
            "PLANNING" -> SyncWatchType.PLANTOWATCH
            "COMPLETED" -> SyncWatchType.COMPLETED
            "PAUSED" -> SyncWatchType.ONHOLD
            "DROPPED" -> SyncWatchType.DROPPED
            else -> null
        }

    private fun invalidate(id: Int) {
        val keys = preloadCache.entries.filter { it.value.id == id.toString() }.map { it.key }
        keys.forEach { k ->
            preloadCache.remove(k)
            preloadAtMs.remove(k)
        }
        editCache.entries.removeIf { it.value.mediaId == id }
    }

    @Synchronized
    private fun cacheId(
        movieId: String,
        aniListId: Int,
    ) {
        val next = HashMap(_links.value)
        next[movieId] = aniListId
        _links.value = next
        prefs?.edit()?.putString(PrefKeys.AniList.MAP, gson.toJson(next))?.apply()
        MalIdLookup.rememberIds(movieId, aniId = aniListId)
    }

    fun aniListIdFor(movieId: String?): Int? = movieId?.let { _links.value[it] }

    fun link(
        movieId: String,
        aniListId: Int,
    ) = cacheId(movieId, aniListId)

    fun movieIdFor(aniListId: Int): String? =
        _links.value.entries
            .lastOrNull { it.value == aniListId }
            ?.key

    fun preloaded(movieId: String?): SyncResult? = movieId?.let { preloadCache[it] }

    fun editPreloaded(movieId: String?): AniListEditData? = movieId?.let { editCache[it] }

    suspend fun preload(
        movie: Movie,
        force: Boolean = false,
    ) {
        val movieId = movie.id ?: return
        val now = System.currentTimeMillis()
        if (!force &&
            preloadCache[movieId] != null &&
            editCache[movieId] != null &&
            now - (preloadAtMs[movieId] ?: 0L) < PRELOAD_TTL_MS
        ) {
            return
        }
        if (!force) {
            preloadInflight[movieId]?.let {
                it.await()
                return
            }
        }
        val deferred = CompletableDeferred<Unit>()
        val existing = preloadInflight.putIfAbsent(movieId, deferred)
        if (!force && existing != null) {
            existing.await()
            return
        }
        try {
            val aniId =
                aniListIdFor(movieId)
                    ?: MalIdLookup.cachedIds(movieId)?.aniId?.also { cacheId(movieId, it) }
                    ?: runSuspendCatching { findId(movie) }.getOrNull()
                    ?: return
            val (result, edit) =
                runSuspendCatching { repo.withAuth { (repo.api as AniListApi).loadWithEdit(it, aniId) } }.getOrNull()
                    ?: return
            preloadCache[movieId] = result
            editCache[movieId] = edit
            preloadAtMs[movieId] = System.currentTimeMillis()
            cacheTotal(aniId, result.totalEpisodes)
            rememberOptions(edit.options)
        } finally {
            deferred.complete(Unit)
            preloadInflight.remove(movieId, deferred)
        }
    }

    private fun readTotals(): HashMap<String, Int>? =
        runCatching {
            gson.fromJson<HashMap<String, Int>>(prefs?.getString(PrefKeys.AniList.TOTALS, null), mapType)
        }.getOrNull()

    fun cachedTotal(aniListId: Int): Int? = readTotals()?.get(aniListId.toString())

    @Synchronized
    private fun cacheTotal(
        aniListId: Int,
        total: Int?,
    ) {
        val value = total?.takeIf { it > 0 } ?: return
        val m = readTotals() ?: HashMap()
        if (m[aniListId.toString()] == value) return
        m[aniListId.toString()] = value
        prefs?.edit()?.putString(PrefKeys.AniList.TOTALS, gson.toJson(m))?.apply()
    }

    private suspend fun loadCached(id: String): SyncResult? {
        val r = repo.load(id).getOrThrow()
        val aniId = r?.id?.toIntOrNull()
        if (aniId != null) cacheTotal(aniId, r.totalEpisodes)
        return r
    }

    private fun rememberOptions(options: AniListEditOptions) {
        lastEditOptions = options
        prefs?.edit()?.putString(PrefKeys.AniList.EDIT_OPTIONS, gson.toJson(options))?.apply()
    }

    suspend fun resolve(movie: Movie): SyncResult? {
        val movieId = movie.id ?: return null
        aniListIdFor(movieId)?.let { id -> return loadCached(id.toString()) }
        val id = findId(movie) ?: return null
        return loadCached(id.toString())
    }

    private suspend fun findId(movie: Movie): Int? {
        val movieId = movie.id ?: return null
        aniListIdFor(movieId)?.let { return it }
        MalIdLookup.cachedIds(movieId)?.aniId?.let { id ->
            cacheId(movieId, id)
            return id
        }
        if (movie.title == null) return null
        if (notFound.get(movieId) == true) return null
        val found =
            TitleMatcher.match(
                titles = TitleMatcher.titlesOf(movie),
                fetch = { q -> repo.search(q).getOrThrow().orEmpty() },
                idOf = { it.syncId },
                titlesOf = { listOf(it.name) + it.synonyms },
                typeOf = { it.type },
                yearOf = { it.year },
                episodesOf = { it.episodes },
                wantedType = movie.type,
                wantedYear = TitleMatcher.yearOf(movie),
                wantedEpisodes = TitleMatcher.knownEpisodes(movie.id),
            )
        val id = found.guess?.syncId?.toIntOrNull()
        if (id == null) {
            if (found.guess == null) notFound.put(movieId, true)
            return null
        }
        cacheId(movieId, id)
        return id
    }
}

object AniListTracker {
    fun episodeWatched(epId: String) {
        val movie = History.items.value.firstOrNull { it.episode_id == epId } ?: return
        val ep = movie.episode_index?.trim()?.toIntOrNull()

        val local = Bookmarks.status(movie.id)
        if (local != WatchStatus.COMPLETED) {
            Bookmarks.setStatus(movie, WatchStatus.WATCHING)
        }

        if (ep == null) return
        if (!AniList.loggedIn.value || !AniList.autoSync.value) return

        AniList.scope.launch {
            val _ = runCatching {
                val status = sync(movie, ep)
                if (status == SyncWatchType.COMPLETED) {
                    Bookmarks.setStatus(movie, WatchStatus.COMPLETED)
                }
            }
        }
    }

    fun episodeWatched(
        movie: Movie,
        episode: Int,
    ) {
        if (!AniList.loggedIn.value || !AniList.autoSync.value) return
        AniList.scope.launch {
            val _ = runCatching {
                val status = sync(movie, episode)
                if (status == SyncWatchType.COMPLETED) {
                    Bookmarks.setStatus(movie, WatchStatus.COMPLETED)
                }
            }
        }
    }

    private suspend fun syncRewatch(
        id: Int,
        anime: SyncResult,
        cur: SyncStatus,
        ep: Int,
    ): SyncWatchType? {
        val total = anime.totalEpisodes ?: 0

        if (total > 0 && ep >= total && ep == 1) {
            AniList.update(
                id,
                SyncStatus(
                    status = SyncWatchType.COMPLETED,
                    isRewatching = false,
                    rewatchCount = (cur.rewatchCount ?: 0) + 1,
                ),
            )
            return SyncWatchType.COMPLETED
        }

        if (ep == 1) {
            AniList.update(id, SyncStatus(status = SyncWatchType.WATCHING, watchedEpisodes = 1, isRewatching = true))
        }
        return null
    }

    private suspend fun sync(
        movie: Movie,
        ep: Int,
    ): SyncWatchType? {
        val anime = AniList.resolve(movie) ?: return null
        val aniId = anime.id.toIntOrNull() ?: return null
        val cur = anime.myStatus
        val watched = cur?.watchedEpisodes ?: 0
        val rewatching = cur?.isRewatching == true
        if (cur != null && cur.status == SyncWatchType.COMPLETED && ep <= watched) {
            return syncRewatch(aniId, anime, cur, ep)
        }
        if (ep <= watched && cur?.status == SyncWatchType.WATCHING && !rewatching) return null

        val total = anime.totalEpisodes ?: 0
        val newWatched = maxOf(ep, watched)
        val done = total > 0 && newWatched >= total
        val status = if (done) SyncWatchType.COMPLETED else SyncWatchType.WATCHING
        AniList.update(
            aniId,
            SyncStatus(
                status = status,
                watchedEpisodes = newWatched,
                startDate = if (cur?.startDate == null) today() else null,
                finishDate = if (done && cur?.finishDate == null) today() else null,
                isRewatching = if (rewatching) !done else null,
                rewatchCount = if (rewatching && done) (cur.rewatchCount ?: 0) + 1 else null,
            ),
        )
        return status
    }

    private fun today(): String = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
}
