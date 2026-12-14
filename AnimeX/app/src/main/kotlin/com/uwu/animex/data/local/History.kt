package com.uwu.animex.data.local

import android.content.Context
import com.uwu.animex.core.AppScope
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.local.db.AnimeDao
import com.uwu.animex.data.local.db.AnimeDatabase
import com.uwu.animex.data.local.db.HistoryEntity
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.user.AnimeinProfileCache
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.data.user.dedupeAnimeinHistory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object History {
    private const val MAX = 100

    @Volatile
    private var dao: AnimeDao? = null
    private val scope get() = AppScope.io
    private val writeMutex = Mutex()

    private val _items = MutableStateFlow<List<Movie>>(emptyList())
    val items: StateFlow<List<Movie>> = _items.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (dao != null) return
        val app = context.applicationContext
        val animeDao = AnimeDatabase.get(app).animeDao()
        dao = animeDao
        scope.launch {
            animeDao.observeHistory(MAX).collect { list ->
                _items.value =
                    list.map { e ->
                        Movie(
                            id = e.movieId,
                            title = e.title,
                            image_poster = e.imagePoster,
                            image_cover = e.imageCover,
                            type = e.type,
                            year = e.year,
                            status = e.status,
                            genre = e.genre,
                            studio = e.studio,
                            views = e.views,
                            favorites = e.favorites,
                            aired_start = e.airedStart,
                            aired_end = e.airedEnd,
                            day = e.day,
                            time = e.time,
                            episode_index = e.episodeIndex,
                            episode_id = e.episodeId,
                        )
                    }
            }
        }
    }

    @Volatile
    private var staged: Triple<Movie, String?, String>? = null

    fun stage(
        movie: Movie,
        episodeIndex: String?,
        episodeId: String,
    ) {
        staged = Triple(movie, episodeIndex, episodeId)
    }

    @Volatile
    private var lastSyncedEpisodeId: String? = null

    fun commit(
        episodeId: String,
        fallbackMovieId: String? = null,
    ) {
        val s = staged
        val movieId =
            if (s != null && s.third == episodeId) {
                staged = null
                record(s.first, s.second, s.third)
                s.first.id ?: fallbackMovieId
            } else {
                fallbackMovieId
            }
        syncServerHistory(movieId, episodeId)
    }

    private fun syncServerHistory(
        movieId: String?,
        episodeId: String,
    ) {
        if (movieId.isNullOrBlank() || episodeId.isBlank()) return
        if (!AnimeinAccountPrefs.enabled.value || !UserSession.isLoggedIn()) return
        if (lastSyncedEpisodeId == episodeId) return
        lastSyncedEpisodeId = episodeId
        scope.launch {
            runCatching {
                UserApi.recordHistory(episodeId = episodeId, movieId = movieId)
                val serverItems = runCatching { UserApi.historyEpisodes() }.getOrNull()
                if (serverItems != null) {
                    val (kept, staleIds) =
                        dedupeAnimeinHistory(
                            items = serverItems,
                            preferredMovieId = movieId,
                            preferredEpisodeId = episodeId,
                        )
                    staleIds.forEach { hid ->
                        runCatching { UserApi.removeHistory(hid) }
                    }
                    AnimeinProfileCache.saveHistory(UserSession.userId(), kept)
                }
            }.onFailure {
                if (lastSyncedEpisodeId == episodeId) {
                    lastSyncedEpisodeId = null
                }
            }
        }
    }

    fun record(
        movie: Movie,
        episodeIndex: String?,
        episodeId: String? = null,
    ) {
        val id = movie.id ?: return
        val activeDao = dao ?: return
        scope.launch {
            writeMutex.withLock {
                val old = activeDao.getHistory(id)
                activeDao.upsertHistory(
                    HistoryEntity(
                        movieId = id,
                        title = movie.title ?: old?.title,
                        imagePoster = movie.image_poster ?: old?.imagePoster,
                        imageCover = movie.image_cover ?: old?.imageCover,
                        type = movie.type ?: old?.type,
                        year = movie.year ?: old?.year,
                        status = movie.status ?: old?.status,
                        genre = movie.genre ?: old?.genre,
                        studio = movie.studio ?: old?.studio,
                        views = movie.views ?: old?.views,
                        favorites = movie.favorites ?: old?.favorites,
                        airedStart = movie.aired_start ?: old?.airedStart,
                        airedEnd = movie.aired_end ?: old?.airedEnd,
                        day = movie.day ?: old?.day,
                        time = movie.time ?: old?.time,
                        episodeIndex = episodeIndex,
                        episodeId = episodeId,
                        watchedAt = System.currentTimeMillis(),
                    ),
                )
                activeDao.trimHistory(MAX)
            }
        }
    }

    fun remove(id: String) {
        val activeDao = dao ?: return
        scope.launch { writeMutex.withLock { activeDao.deleteHistory(id) } }
    }

    fun clear() {
        val activeDao = dao ?: return
        scope.launch { writeMutex.withLock { activeDao.clearHistory() } }
    }

    fun applyContinueWatching(
        movieId: String?,
        isDone: Boolean,
        nextLookup: Api.NextEpisodeLookup,
    ) {
        if (movieId == null || !isDone) return
        when (nextLookup) {
            is Api.NextEpisodeLookup.Exists ->
                record(Movie(id = movieId), nextLookup.episode.index, nextLookup.episode.id)
            Api.NextEpisodeLookup.NoNext ->
                remove(movieId)
            Api.NextEpisodeLookup.Unknown ->
                Unit
        }
    }
}
