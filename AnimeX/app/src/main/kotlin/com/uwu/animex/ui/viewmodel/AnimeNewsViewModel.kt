package com.uwu.animex.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uwu.animex.R
import com.uwu.animex.data.api.AnimeNewsApi
import com.uwu.animex.data.api.AnimeNewsArticle
import com.uwu.animex.data.local.AppStrings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class AnimeNewsUiState(
    val items: List<AnimeNewsArticle> = emptyList(),
    val selectedSourceId: String? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val error: String? = null,
) {
    val filtered: List<AnimeNewsArticle>
        get() =
            if (selectedSourceId == null) {
                items
            } else {
                items.filter { it.sourceId == selectedSourceId }
            }
}

class AnimeNewsViewModel : ViewModel() {
    private val _ui =
        MutableStateFlow(
            AnimeNewsApi.peek()?.takeIf { it.isNotEmpty() }?.let { cached ->
                AnimeNewsUiState(
                    items = cached,
                    loading = false,
                    hasMore = AnimeNewsApi.hasMore(),
                )
            } ?: AnimeNewsUiState(),
        )
    val ui: StateFlow<AnimeNewsUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            AnimeNewsApi.articles.collect { latest ->
                if (latest.isEmpty()) return@collect
                _ui.update { state ->
                    if (state.items.isEmpty()) {
                        state.copy(
                            items = latest,
                            loading = false,
                            hasMore = AnimeNewsApi.hasMore(),
                            error = null,
                        )
                    } else {
                        val byUrl = latest.associateBy { it.url }
                        val merged = state.items.map { item -> byUrl[item.url] ?: item }
                        if (merged == state.items) state else state.copy(items = merged)
                    }
                }
            }
        }
        load(force = false)
    }

    fun selectSource(sourceId: String?) {
        _ui.update { it.copy(selectedSourceId = sourceId) }
    }

    fun refresh() {
        load(force = true)
    }

    fun loadMore() {
        val current = _ui.value
        if (current.loading || current.refreshing || current.loadingMore || !current.hasMore) return
        viewModelScope.launch {
            _ui.update { it.copy(loadingMore = true) }
            val result = runCatching { AnimeNewsApi.loadMore(current.items) }.getOrNull()
            if (result != null) {
                val (more, hasMore) = result
                _ui.update { state ->
                    val existingIds = state.items.mapTo(HashSet(state.items.size)) { it.id }
                    val unique = more.filter { existingIds.add(it.id) }
                    state.copy(
                        items = state.items + unique,
                        loadingMore = false,
                        hasMore = hasMore,
                    )
                }
            } else {
                _ui.update { it.copy(loadingMore = false) }
            }
        }
    }

    private fun load(force: Boolean) {
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    loading = it.items.isEmpty(),
                    refreshing = force && it.items.isNotEmpty(),
                    loadingMore = false,
                    error = null,
                )
            }
            val result = runCatching { AnimeNewsApi.load(force = force) }.getOrNull()
            if (result != null && result.isNotEmpty()) {
                _ui.update {
                    it.copy(
                        items = result,
                        loading = false,
                        refreshing = false,
                        hasMore = AnimeNewsApi.hasMore(),
                        error = null,
                    )
                }
            } else {
                _ui.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        error = if (it.items.isEmpty()) AppStrings.get(R.string.str_news_load_failed) else null,
                    )
                }
            }
        }
    }
}
