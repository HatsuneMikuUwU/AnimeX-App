package com.uwu.animex.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.manra.ManraApi
import com.uwu.animex.data.manra.ManraDetail
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ManraDetailUi(
    val detail: ManraDetail? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val likeBusy: Boolean = false,
    val resetBusy: Boolean = false,
)

class ManraDetailViewModel(
    private val manraId: String,
) : ViewModel() {
    private val initialDetail = ManraApi.peekDetail(manraId)
    private val _ui =
        MutableStateFlow(
            ManraDetailUi(
                detail = initialDetail,
                loading = initialDetail == null,
            ),
        )
    val ui: StateFlow<ManraDetailUi> = _ui.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            ManraApi.detailUpdated.collect { update ->
                if (update.manraId == manraId) {
                    update.finishedChapterId?.let { applyLocalChapterUnlock(it) }
                    load(force = true, silent = true)
                }
            }
        }
    }

    private fun applyLocalChapterUnlock(finishedChapterId: String) {
        _ui.update { state ->
            val current = state.detail ?: return@update state
            val finishedIdx = current.chapters.indexOfFirst { it.id == finishedChapterId }
            if (finishedIdx < 0) return@update state
            val updatedChapters =
                current.chapters.mapIndexed { idx, ch ->
                    when (idx) {
                        finishedIdx -> ch.copy(finished = true, locked = false)
                        finishedIdx + 1 -> ch.copy(locked = false)
                        else -> ch
                    }
                }
            state.copy(detail = current.copy(chapters = updatedChapters))
        }
    }

    fun load(
        force: Boolean = false,
        silent: Boolean = false,
    ) {
        viewModelScope.launch {
            _ui.update { state ->
                state.copy(
                    loading = state.detail == null,
                    refreshing = !silent && state.detail != null,
                    error = null,
                )
            }
            runSuspendCatching { ManraApi.detail(manraId, force = force) }
                .onSuccess { fetched ->
                    _ui.update {
                        it.copy(
                            detail = fetched,
                            loading = false,
                            refreshing = false,
                            error = null,
                        )
                    }
                }.onFailure { err ->
                    val hasDetail = _ui.value.detail != null
                    _ui.update {
                        it.copy(
                            loading = false,
                            refreshing = false,
                            error =
                                if (!hasDetail) {
                                    err.message ?: AppStrings.get(R.string.str_manra_detail_load_failed)
                                } else {
                                    null
                                },
                        )
                    }
                    if (hasDetail) {
                        _messages.tryEmit(err.message ?: AppStrings.get(R.string.str_manra_refresh_failed))
                    }
                }
        }
    }

    fun toggleLike() {
        val state = _ui.value
        val current = state.detail ?: return
        if (state.likeBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(likeBusy = true) }
            runSuspendCatching { ManraApi.toggleManraLike(current.id) }
                .onSuccess { (liked, likesStr) ->
                    val nextLikes =
                        likesStr
                            ?: current.likes.toLongOrNull()?.let { n ->
                                (if (liked) n + 1 else (n - 1).coerceAtLeast(0)).toString()
                            } ?: current.likes
                    _ui.update {
                        it.copy(
                            detail = current.copy(liked = liked, likes = nextLikes),
                            likeBusy = false,
                        )
                    }
                }.onFailure { err ->
                    _ui.update { it.copy(likeBusy = false) }
                    _messages.tryEmit(err.message ?: AppStrings.get(R.string.str_manra_like_failed))
                }
        }
    }

    fun resetChapterProgress(
        chapterId: String,
        onSuccess: () -> Unit,
    ) {
        val current = _ui.value.detail ?: return
        if (_ui.value.resetBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(resetBusy = true) }
            runSuspendCatching { ManraApi.resetChapterProgress(current.id, chapterId) }
                .onSuccess {
                    _ui.update { it.copy(resetBusy = false) }
                    onSuccess()
                }.onFailure { err ->
                    _ui.update { it.copy(resetBusy = false) }
                    _messages.tryEmit(err.message ?: AppStrings.get(R.string.str_manra_reset_failed))
                }
        }
    }

    companion object {
        fun factory(manraId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { ManraDetailViewModel(manraId) }
            }
    }
}
