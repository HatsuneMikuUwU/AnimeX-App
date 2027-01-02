package com.uwu.animex.data.news

import com.uwu.animex.core.AppScope
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.api.AnimeNewsApi
import com.uwu.animex.data.api.AnimeNewsArticle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

data class AnimeNewsFeedState(
    val articles: List<AnimeNewsArticle> = emptyList(),
    val loading: Boolean = false,
    val failed: Boolean = false,
    val error: String? = null,
    val baseToken: Long = 0L,
)

val AnimeNewsHomeFeed = AnimeNewsHomeState()

class AnimeNewsHomeState {
    private val _state = MutableStateFlow(AnimeNewsFeedState())
    val state: StateFlow<AnimeNewsFeedState> = _state.asStateFlow()

    private val loadLock = Mutex()

    @Volatile
    private var generation = 0

    @Volatile
    private var replaceOnNextSeed = false

    fun markStale() {
        replaceOnNextSeed = true
    }

    fun clear() {
        generation++
        replaceOnNextSeed = false
        _state.value = AnimeNewsFeedState()
    }

    fun seed(
        base: List<AnimeNewsArticle>,
        token: Long,
        appendToExisting: Boolean = false,
    ) {
        if (token != 0L && _state.value.baseToken == token) return
        val replace = replaceOnNextSeed
        replaceOnNextSeed = false
        val append = appendToExisting && !replace
        val current = _state.value
        val seeded = base.distinctBy { it.url }
        val articles =
            when {
                seeded.isEmpty() -> current.articles
                append -> (current.articles + seeded).distinctBy { it.url }
                else -> seeded
            }
        if (articles.isEmpty() && (current.loading || current.failed)) {
            _state.update { it.copy(baseToken = token) }
            return
        }
        generation++
        _state.value =
            AnimeNewsFeedState(
                articles = articles,
                loading = false,
                failed = false,
                error = null,
                baseToken = token,
            )
    }

    fun onArticlesUpdated(
        latest: List<AnimeNewsArticle>,
        replaceList: Boolean = false,
    ) {
        if (latest.isEmpty()) return
        _state.update { current ->
            if (replaceList || current.articles.isEmpty()) {
                val next = latest.distinctBy { it.url }
                if (next == current.articles && !current.loading && !current.failed) {
                    current
                } else {
                    current.copy(
                        articles = next,
                        loading = false,
                        failed = false,
                        error = null,
                    )
                }
            } else {
                val byUrl = latest.associateBy { it.url }
                val merged = current.articles.map { byUrl[it.url] ?: it }
                if (merged == current.articles) current else current.copy(articles = merged)
            }
        }
    }

    fun ensureLoaded() {
        val current = _state.value
        if (current.articles.isNotEmpty() || current.loading) return
        val cached = AnimeNewsApi.peek().orEmpty()
        if (cached.isNotEmpty()) {
            _state.update {
                it.copy(
                    articles = cached.distinctBy { a -> a.url },
                    loading = false,
                    failed = false,
                    error = null,
                )
            }
            if (!AnimeNewsApi.isFresh()) {
                AppScope.io.launch {
                    val _ = runSuspendCatching { AnimeNewsApi.load(force = true) }
                }
            }
            return
        }
        _state.update { it.copy(loading = true, failed = false, error = null) }
        AppScope.io.launch { fetchInitial() }
    }

    private suspend fun fetchInitial(force: Boolean = false) {
        if (!loadLock.tryLock()) return
        val gen = generation
        try {
            _state.update { it.copy(loading = true, failed = false, error = null) }
            val loaded = AnimeNewsApi.load(force = force || !AnimeNewsApi.isFresh())
            if (gen != generation) return
            val articles = loaded.distinctBy { it.url }
            val nothingToShow = articles.isEmpty()
            _state.update {
                if (gen != generation) {
                    it
                } else {
                    it.copy(
                        articles = articles,
                        loading = false,
                        failed = nothingToShow,
                    )
                }
            }
        } catch (e: CancellationException) {
            _state.update { if (gen != generation) it else it.copy(loading = false) }
            throw e
        } catch (e: Exception) {
            _state.update {
                if (gen != generation) {
                    it
                } else {
                    it.copy(loading = false, failed = it.articles.isEmpty(), error = e.toUserMessage())
                }
            }
        } finally {
            loadLock.unlock()
        }
    }
}
