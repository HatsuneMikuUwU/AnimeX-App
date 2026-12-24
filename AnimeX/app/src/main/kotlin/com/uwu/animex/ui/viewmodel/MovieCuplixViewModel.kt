package com.uwu.animex.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.api.cuplixKey
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.ui.common.CuplixCardBadge
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Eye
import io.github.wolfeleo2.solaricons.lineduotone.Like
import io.github.wolfeleo2.solaricons.lineduotone.ListOrdered
import io.github.wolfeleo2.solaricons.lineduotone.RefreshSquare
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class MovieCuplixSort(
    val apiValue: String,
    val labelRes: Int,
    val icon: ImageVector,
    val cardBadge: CuplixCardBadge,
) {
    Newest("NEW", R.string.str_latest, SolarIcons.LineDuotone.RefreshSquare.imageVector, CuplixCardBadge.Views),
    Likes("likes", R.string.str_cuplix_sort_likes, SolarIcons.LineDuotone.Like.imageVector, CuplixCardBadge.Likes),
    Views("views", R.string.str_cuplix_sort_views, SolarIcons.LineDuotone.Eye.imageVector, CuplixCardBadge.Views),
    Episode("episode", R.string.str_episode, SolarIcons.LineDuotone.ListOrdered.imageVector, CuplixCardBadge.Episode),
}

@Immutable
data class MovieCuplixUi(
    val sort: MovieCuplixSort = MovieCuplixSort.Newest,
    val clips: List<Cuplix> = emptyList(),
    val page: Int = 0,
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val refreshing: Boolean = false,
    val hasMore: Boolean = true,
    val loadFailed: Boolean = false,
    val loadError: String? = null,
)

class MovieCuplixViewModel(
    private val movieId: String,
) : ViewModel() {
    private val _ui = MutableStateFlow(MovieCuplixUi())
    val ui: StateFlow<MovieCuplixUi> = _ui.asStateFlow()

    private var activeJob: Job? = null

    init {
        loadPage(targetPage = 1, reset = true)
    }

    fun setSort(sort: MovieCuplixSort) {
        if (_ui.value.sort == sort) return
        activeJob?.cancel()
        _ui.value = MovieCuplixUi(sort = sort)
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
            targetPage = if (cur.clips.isEmpty()) 1 else cur.page + 1,
            reset = cur.clips.isEmpty(),
        )
    }

    private fun loadPage(
        targetPage: Int,
        reset: Boolean,
        isRefresh: Boolean = false,
    ) {
        val cur = _ui.value
        if (!reset && !isRefresh && (cur.loading || cur.loadingMore || cur.refreshing)) return
        if (reset || isRefresh) {
            activeJob?.cancel()
        }
        val activeSort = _ui.value.sort
        activeJob =
            viewModelScope.launch {
                _ui.update { state ->
                    state.copy(
                        refreshing = if (isRefresh) true else state.refreshing,
                        loading = if (reset && !isRefresh) true else state.loading,
                        loadingMore = if (!reset && !isRefresh) true else state.loadingMore,
                        loadFailed = false,
                        loadError = null,
                    )
                }
                val fetched =
                    runSuspendCatching {
                        Api.movieCuplix(
                            movieId = movieId,
                            page = targetPage,
                            type = activeSort.apiValue,
                            force = isRefresh,
                        )
                    }
                if (!isActive) return@launch
                fetched
                    .onSuccess { list ->
                        _ui.update { state ->
                            val nextClips =
                                if (reset) {
                                    list.distinctBy { cuplixKey(it) }
                                } else {
                                    val existing = state.clips.mapTo(HashSet()) { cuplixKey(it) }
                                    state.clips + list.filter { existing.add(cuplixKey(it)) }
                                }
                            state.copy(
                                clips = nextClips,
                                page = targetPage,
                                hasMore = list.isNotEmpty(),
                                loadFailed = false,
                                loadError = null,
                                loading = false,
                                loadingMore = false,
                                refreshing = false,
                            )
                        }
                    }.onFailure { err ->
                        _ui.update { state ->
                            state.copy(
                                loadFailed = true,
                                loadError = err.toUserMessage(),
                                loading = false,
                                loadingMore = false,
                                refreshing = false,
                            )
                        }
                    }
            }
    }

    companion object {
        fun factory(movieId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    MovieCuplixViewModel(movieId)
                }
            }
    }
}
