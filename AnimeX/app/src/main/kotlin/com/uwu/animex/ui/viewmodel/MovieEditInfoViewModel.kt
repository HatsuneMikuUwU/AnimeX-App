package com.uwu.animex.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.ExploreItem
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.user.UserApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class MovieEditInfoUi(
    val movie: Movie? = null,
    val loadingMovie: Boolean = true,
    val loadError: String? = null,
    val genres: List<ExploreItem> = emptyList(),
    val genresLoading: Boolean = false,
    val genresError: String? = null,
    val submitting: Boolean = false,
    val submitError: String? = null,
)

class MovieEditInfoViewModel(
    private val movieId: String,
    private val fallbackTitle: String?,
) : ViewModel() {
    private val _ui = MutableStateFlow(MovieEditInfoUi())
    val ui: StateFlow<MovieEditInfoUi> = _ui.asStateFlow()

    private var movieJob: Job? = null
    private var genresJob: Job? = null

    init {
        loadMovie()
    }

    fun loadMovie() {
        movieJob?.cancel()
        _ui.update { it.copy(loadingMovie = true, loadError = null) }
        movieJob =
            viewModelScope.launch {
                runSuspendCatching { Api.detail(movieId) }.fold(
                    onSuccess = { loaded ->
                        _ui.update {
                            it.copy(
                                movie = loaded ?: Movie(id = movieId, title = fallbackTitle),
                                loadingMovie = false,
                            )
                        }
                    },
                    onFailure = { err ->
                        _ui.update {
                            it.copy(
                                loadError =
                                    err.toUserMessage().takeIf { m -> m.isNotBlank() }
                                        ?: AppStrings.get(R.string.str_edit_info_submit_failed),
                                loadingMovie = false,
                            )
                        }
                    },
                )
            }
    }

    fun loadGenresIfNeeded() {
        val cur = _ui.value
        if (cur.genres.isNotEmpty() || cur.genresLoading) return
        reloadGenres()
    }

    fun reloadGenres() {
        genresJob?.cancel()
        _ui.update { it.copy(genresLoading = true, genresError = null) }
        genresJob =
            viewModelScope.launch {
                runSuspendCatching { Api.exploreGenres() }.fold(
                    onSuccess = { list ->
                        val filtered = list.filter { !it.id.isNullOrBlank() && it.displayName.isNotBlank() }
                        _ui.update {
                            it.copy(
                                genres = filtered,
                                genresError =
                                    if (filtered.isEmpty()) {
                                        AppStrings.get(R.string.str_edit_info_genre_load_failed)
                                    } else {
                                        null
                                    },
                                genresLoading = false,
                            )
                        }
                    },
                    onFailure = { err ->
                        _ui.update {
                            it.copy(
                                genresError =
                                    err.toUserMessage().takeIf { m -> m.isNotBlank() }
                                        ?: AppStrings.get(R.string.str_edit_info_genre_load_failed),
                                genresLoading = false,
                            )
                        }
                    },
                )
            }
    }

    fun clearSubmitError() {
        _ui.update { it.copy(submitError = null) }
    }

    fun submitEdit(
        apiType: String,
        value: String,
        onSuccess: (String) -> Unit,
    ) {
        if (_ui.value.submitting) return
        viewModelScope.launch {
            _ui.update { it.copy(submitting = true, submitError = null) }
            runSuspendCatching {
                UserApi.editMovieInfo(
                    movieId = movieId,
                    type = apiType,
                    value = value,
                )
            }.fold(
                onSuccess = { serverMsg ->
                    _ui.update { it.copy(submitting = false) }
                    onSuccess(
                        serverMsg?.takeIf { it.isNotBlank() }
                            ?: AppStrings.get(R.string.str_edit_info_submitted),
                    )
                },
                onFailure = { err ->
                    _ui.update {
                        it.copy(
                            submitting = false,
                            submitError =
                                err.toUserMessage().takeIf { m -> m.isNotBlank() }
                                    ?: AppStrings.get(R.string.str_edit_info_submit_failed),
                        )
                    }
                },
            )
        }
    }

    companion object {
        fun factory(
            movieId: String,
            movieTitle: String?,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    MovieEditInfoViewModel(movieId, movieTitle)
                }
            }
    }
}
