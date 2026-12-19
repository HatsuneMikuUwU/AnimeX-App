package com.uwu.animex.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.model.MovieContributor
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class MovieContributorUi(
    val items: List<MovieContributor> = emptyList(),
    val page: Int = 0,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val loadFailed: Boolean = false,
)

class MovieContributorViewModel(
    private val movieId: String,
) : ViewModel() {
    private val _ui = MutableStateFlow(MovieContributorUi())
    val ui: StateFlow<MovieContributorUi> = _ui.asStateFlow()

    private var activeJob: Job? = null

    init {
        loadPage(targetPage = 1, reset = true)
    }

    fun refresh() {
        if (!_ui.value.refreshing) {
            loadPage(targetPage = 1, reset = true, isRefresh = true)
        }
    }

    fun loadMore() {
        val cur = _ui.value
        if (cur.hasMore && !cur.loading && !cur.loadingMore && !cur.loadFailed && cur.page >= 1) {
            loadPage(targetPage = cur.page + 1, reset = false)
        }
    }

    fun retry() {
        val cur = _ui.value
        loadPage(
            targetPage = if (cur.items.isEmpty()) 1 else cur.page + 1,
            reset = cur.items.isEmpty(),
        )
    }

    private fun loadPage(
        targetPage: Int,
        reset: Boolean,
        isRefresh: Boolean = false,
    ) {
        val cur = _ui.value
        if (!reset && (cur.loading || cur.loadingMore || !cur.hasMore)) return
        activeJob?.cancel()
        _ui.update { state ->
            state.copy(
                loadFailed = false,
                refreshing = if (reset && isRefresh) true else state.refreshing,
                loading = if (reset && !isRefresh) true else state.loading,
                loadingMore = if (!reset) true else state.loadingMore,
            )
        }
        activeJob =
            viewModelScope.launch {
                val fetched =
                    runSuspendCatching {
                        Api.movieContributors(
                            movieId = movieId,
                            page = targetPage,
                            force = isRefresh || targetPage > 1,
                        )
                    }
                fetched
                    .onSuccess { list ->
                        _ui.update { state ->
                            val nextItems =
                                if (reset) {
                                    list.distinctBy { it.id_user ?: it.id ?: it.username }
                                } else {
                                    val existing =
                                        state.items.mapTo(HashSet()) { it.id_user ?: it.id ?: it.username }
                                    state.items +
                                        list.filter { existing.add(it.id_user ?: it.id ?: it.username) }
                                }
                            state.copy(
                                items = nextItems,
                                page = targetPage,
                                hasMore = list.isNotEmpty(),
                                loadFailed = false,
                                loading = false,
                                refreshing = false,
                                loadingMore = false,
                            )
                        }
                    }.onFailure {
                        _ui.update { state ->
                            state.copy(
                                loadFailed = true,
                                loading = false,
                                refreshing = false,
                                loadingMore = false,
                            )
                        }
                    }
            }
    }

    companion object {
        fun factory(movieId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    MovieContributorViewModel(movieId)
                }
            }
    }
}
