package com.uwu.animex.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.nekopoi.NekopoiApi
import com.uwu.animex.data.nekopoi.NekopoiGenre
import com.uwu.animex.data.nekopoi.NekopoiItem
import com.uwu.animex.data.nekopoi.NekopoiPostDetail
import com.uwu.animex.data.nekopoi.NekopoiSeriesDetail
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class NekopoiBrowseMode {
    RECENT,
    CATEGORY,
    INDEX,
    SEARCH,
    GENRE,
}

data class NekopoiListUiState(
    val mode: NekopoiBrowseMode = NekopoiBrowseMode.RECENT,
    val categories: List<String> = NekopoiApi.DEFAULT_CATEGORIES,
    val selectedCategory: String? = null,
    val selectedLetter: String = "A",
    val searchQuery: String = "",
    val genres: List<NekopoiGenre> = emptyList(),
    val genresLoading: Boolean = false,
    val selectedGenreIds: Set<Int> = emptySet(),
    val items: List<NekopoiItem> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
) {
    val hasMore: Boolean
        get() =
            mode != NekopoiBrowseMode.RECENT &&
                mode != NekopoiBrowseMode.GENRE &&
                page < totalPages
}

class NekopoiListViewModel : ViewModel() {
    private val _ui = MutableStateFlow(NekopoiListUiState())
    val ui: StateFlow<NekopoiListUiState> = _ui.asStateFlow()

    private var activeJob: Job? = null

    init {
        loadRecent(force = false)
    }

    fun selectRecent(force: Boolean = false) {
        _ui.update {
            it.copy(
                mode = NekopoiBrowseMode.RECENT,
                selectedCategory = null,
                searchQuery = "",
                selectedGenreIds = emptySet(),
            )
        }
        loadRecent(force = force)
    }

    fun selectCategory(
        category: String,
        force: Boolean = false,
    ) {
        _ui.update {
            it.copy(
                mode = NekopoiBrowseMode.CATEGORY,
                selectedCategory = category,
                searchQuery = "",
                selectedGenreIds = emptySet(),
            )
        }
        loadPaged(reset = true, force = force)
    }

    fun selectIndex(
        letter: String = _ui.value.selectedLetter,
        force: Boolean = false,
    ) {
        _ui.update {
            it.copy(
                mode = NekopoiBrowseMode.INDEX,
                selectedCategory = null,
                selectedLetter = letter,
                searchQuery = "",
                selectedGenreIds = emptySet(),
            )
        }
        loadPaged(reset = true, force = force)
    }

    fun submitSearch(
        query: String,
        force: Boolean = false,
    ) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            selectRecent(force = false)
            return
        }
        _ui.update {
            it.copy(
                mode = NekopoiBrowseMode.SEARCH,
                selectedCategory = null,
                searchQuery = trimmed,
                selectedGenreIds = emptySet(),
            )
        }
        loadPaged(reset = true, force = force)
    }

    fun ensureGenresLoaded() {
        val current = _ui.value
        if (current.genres.isNotEmpty() || current.genresLoading) return
        _ui.update { it.copy(genresLoading = true) }
        viewModelScope.launch {
            runSuspendCatching { NekopoiApi.genres() }
                .onSuccess { list -> _ui.update { it.copy(genres = list, genresLoading = false) } }
                .onFailure { _ui.update { it.copy(genresLoading = false) } }
        }
    }

    fun applyGenreFilter(
        genreIds: Set<Int>,
        force: Boolean = false,
    ) {
        if (genreIds.isEmpty()) {
            selectRecent(force = false)
            return
        }
        _ui.update {
            it.copy(
                mode = NekopoiBrowseMode.GENRE,
                selectedCategory = null,
                searchQuery = "",
                selectedGenreIds = genreIds,
            )
        }
        loadPaged(reset = true, force = force)
    }

    fun refresh() {
        when (_ui.value.mode) {
            NekopoiBrowseMode.RECENT -> loadRecent(force = true)
            else -> loadPaged(reset = true, force = true)
        }
    }

    fun loadMore() {
        val current = _ui.value
        if (!current.hasMore || current.loading || current.loadingMore) return
        loadPaged(reset = false, force = false)
    }

    private fun loadRecent(force: Boolean) {
        activeJob?.cancel()
        val cached = if (!force) NekopoiApi.peekRecent() else null
        if (cached != null) {
            _ui.update {
                it.copy(
                    categories = cached.sections.map { s -> s.category }.ifEmpty { NekopoiApi.DEFAULT_CATEGORIES },
                    items = cached.featured,
                    page = 1,
                    totalPages = 1,
                    loading = false,
                    refreshing = false,
                    loadingMore = false,
                    error = null,
                )
            }
            return
        }
        _ui.update {
            it.copy(
                loading = it.items.isEmpty(),
                refreshing = force && it.items.isNotEmpty(),
                loadingMore = false,
                error = null,
            )
        }
        activeJob =
            viewModelScope.launch {
                runSuspendCatching { NekopoiApi.recent(force = force) }
                    .onSuccess { recent ->
                        _ui.update {
                            it.copy(
                                categories = recent.sections.map { s -> s.category }.ifEmpty { NekopoiApi.DEFAULT_CATEGORIES },
                                items = recent.featured,
                                page = 1,
                                totalPages = 1,
                                loading = false,
                                refreshing = false,
                                loadingMore = false,
                                error = null,
                            )
                        }
                    }.onFailure { err ->
                        _ui.update {
                            it.copy(
                                loading = false,
                                refreshing = false,
                                loadingMore = false,
                                error = err.message ?: "Failed to load Nekopoi",
                            )
                        }
                    }
            }
    }

    private fun loadPaged(
        reset: Boolean,
        force: Boolean,
    ) {
        if (reset) activeJob?.cancel()
        val state = _ui.value
        val nextPage = if (reset) 1 else state.page + 1
        _ui.update {
            it.copy(
                loading = reset && !force,
                refreshing = reset && force,
                loadingMore = !reset,
                error = if (reset) null else it.error,
                items = if (reset && !force) emptyList() else it.items,
            )
        }
        activeJob =
            viewModelScope.launch {
                val result =
                    runSuspendCatching {
                        when (state.mode) {
                            NekopoiBrowseMode.CATEGORY ->
                                NekopoiApi.byCategory(
                                    category = state.selectedCategory.orEmpty(),
                                    page = nextPage,
                                    force = force,
                                )
                            NekopoiBrowseMode.INDEX ->
                                NekopoiApi.index(
                                    letter = state.selectedLetter,
                                    type = "hentai",
                                    page = nextPage,
                                    force = force,
                                )
                            NekopoiBrowseMode.SEARCH ->
                                NekopoiApi.search(
                                    query = state.searchQuery,
                                    page = nextPage,
                                    force = force,
                                )
                            NekopoiBrowseMode.GENRE ->
                                NekopoiApi.searchByGenre(
                                    termIds = state.selectedGenreIds.toList(),
                                    force = force,
                                )
                            NekopoiBrowseMode.RECENT -> {
                                val r = NekopoiApi.recent(force = force)
                                com.uwu.animex.data.nekopoi.NekopoiPage(r.featured, r.featured.size, 1)
                            }
                        }
                    }
                result
                    .onSuccess { pageData ->
                        _ui.update { cur ->
                            val merged =
                                if (reset) {
                                    pageData.items
                                } else {
                                    (cur.items + pageData.items).distinctBy { "${it.type}:${it.id}" }
                                }
                            cur.copy(
                                items = merged,
                                page = nextPage,
                                totalPages = pageData.totalPages,
                                loading = false,
                                refreshing = false,
                                loadingMore = false,
                                error = null,
                            )
                        }
                    }.onFailure { err ->
                        _ui.update { cur ->
                            cur.copy(
                                loading = false,
                                refreshing = false,
                                loadingMore = false,
                                error = err.message ?: "Failed to load Nekopoi",
                            )
                        }
                    }
            }
    }
}

data class NekopoiPostUiState(
    val detail: NekopoiPostDetail? = null,
    val loading: Boolean = true,
    val error: String? = null,
)

class NekopoiPostViewModel : ViewModel() {
    private val _ui = MutableStateFlow(NekopoiPostUiState())
    val ui: StateFlow<NekopoiPostUiState> = _ui.asStateFlow()

    private var loadedId: Int = -1

    fun load(
        postId: Int,
        force: Boolean = false,
    ) {
        if (!force && loadedId == postId && _ui.value.detail != null) return
        loadedId = postId
        _ui.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            runSuspendCatching { NekopoiApi.post(postId, force = force) }
                .onSuccess { detail -> _ui.update { NekopoiPostUiState(detail = detail, loading = false) } }
                .onFailure { err ->
                    _ui.update {
                        it.copy(
                            loading = false,
                            error = err.message ?: "Failed to load post",
                        )
                    }
                }
        }
    }
}

data class NekopoiSeriesUiState(
    val detail: NekopoiSeriesDetail? = null,
    val loading: Boolean = true,
    val error: String? = null,
)

class NekopoiSeriesViewModel : ViewModel() {
    private val _ui = MutableStateFlow(NekopoiSeriesUiState())
    val ui: StateFlow<NekopoiSeriesUiState> = _ui.asStateFlow()

    private var loadedId: Int = -1

    fun load(
        seriesId: Int,
        force: Boolean = false,
    ) {
        if (!force && loadedId == seriesId && _ui.value.detail != null) return
        loadedId = seriesId
        _ui.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            runSuspendCatching { NekopoiApi.series(seriesId, force = force) }
                .onSuccess { detail -> _ui.update { NekopoiSeriesUiState(detail = detail, loading = false) } }
                .onFailure { err ->
                    _ui.update {
                        it.copy(
                            loading = false,
                            error = err.message ?: "Failed to load series",
                        )
                    }
                }
        }
    }
}
