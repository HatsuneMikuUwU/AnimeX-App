package com.uwu.animex.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.uwu.animex.R
import com.uwu.animex.core.cache.UserDiskCache
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.data.user.WaifuCollection
import com.uwu.animex.data.user.WaifuItem
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class WaifuUiState(
    val isSelf: Boolean = true,
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val saving: Boolean = false,
    val error: String? = null,
    val original: WaifuCollection = WaifuCollection(),
    val editedItems: List<WaifuItem> = emptyList(),
    val otherItems: List<WaifuItem> = emptyList(),
    val otherPage: Int = 0,
    val otherHasMore: Boolean = true,
    val otherLoadingMore: Boolean = false,
) {
    val hasChanges: Boolean
        get() = isSelf && editedItems != original.items
}

class WaifuViewModel(
    private val userId: String,
) : ViewModel() {
    private val isSelf = userId.isBlank()

    private val _ui: MutableStateFlow<WaifuUiState>
    val ui: StateFlow<WaifuUiState>

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        val cachedSelf = if (isSelf) UserDiskCache.peekUserWaifu(UserSession.userId()) else null
        val cachedOther =
            if (!isSelf) {
                UserDiskCache.peekOtherWaifu("${UserSession.userId() ?: "0"}:${userId.trim()}:0")
            } else {
                null
            }
        val hasInitialCache = if (isSelf) cachedSelf != null else cachedOther != null
        _ui =
            MutableStateFlow(
                WaifuUiState(
                    isSelf = isSelf,
                    loading = !hasInitialCache,
                    original = cachedSelf ?: WaifuCollection(),
                    editedItems = cachedSelf?.items.orEmpty(),
                    otherItems = cachedOther.orEmpty(),
                    otherHasMore = (cachedOther?.size ?: 10) >= 10,
                ),
            )
        ui = _ui.asStateFlow()
        load()
    }

    fun load(isPullRefresh: Boolean = false) {
        viewModelScope.launch {
            _ui.update { state ->
                state.copy(
                    refreshing = if (isPullRefresh) true else state.refreshing,
                    loading = if (!isPullRefresh &&
                        state.editedItems.isEmpty() &&
                        state.otherItems.isEmpty()
                    ) {
                        true
                    } else {
                        state.loading
                    },
                    error = null,
                )
            }
            if (isSelf) {
                if (!isPullRefresh && _ui.value.editedItems.isEmpty()) {
                    val stale = UserDiskCache.readStaleUserWaifu(UserSession.userId())
                    if (stale != null) {
                        _ui.update { state ->
                            if (state.editedItems.isEmpty()) {
                                state.copy(
                                    original = stale,
                                    editedItems = stale.items,
                                    loading = false,
                                )
                            } else {
                                state
                            }
                        }
                    }
                }
                runSuspendCatching { UserApi.userWaifu(force = isPullRefresh) }
                    .onSuccess { col ->
                        _ui.update {
                            it.copy(
                                original = col,
                                editedItems = col.items,
                                loading = false,
                                refreshing = false,
                            )
                        }
                    }.onFailure { err ->
                        val fallback = err.message ?: AppStrings.get(R.string.str_waifu_load_failed)
                        val hadData = _ui.value.editedItems.isNotEmpty()
                        _ui.update {
                            it.copy(
                                error = if (!hadData) fallback else it.error,
                                loading = false,
                                refreshing = false,
                            )
                        }
                        if (hadData && isPullRefresh) {
                            _messages.tryEmit(fallback)
                        }
                    }
            } else {
                if (!isPullRefresh && _ui.value.otherItems.isEmpty()) {
                    val key = "${UserSession.userId() ?: "0"}:${userId.trim()}:0"
                    val stale = UserDiskCache.readStaleOtherWaifu(key)
                    if (!stale.isNullOrEmpty()) {
                        _ui.update { state ->
                            if (state.otherItems.isEmpty()) {
                                state.copy(
                                    otherItems = stale,
                                    otherHasMore = stale.size >= 10,
                                    loading = false,
                                )
                            } else {
                                state
                            }
                        }
                    }
                }
                runSuspendCatching { UserApi.otherProfileWaifu(userId, page = 0, force = isPullRefresh) }
                    .onSuccess { list ->
                        _ui.update {
                            it.copy(
                                otherItems = list,
                                otherPage = 0,
                                otherHasMore = list.size >= 10,
                                loading = false,
                                refreshing = false,
                            )
                        }
                    }.onFailure { err ->
                        val fallback = err.message ?: AppStrings.get(R.string.str_waifu_load_failed)
                        val hadData = _ui.value.otherItems.isNotEmpty()
                        _ui.update {
                            it.copy(
                                error = if (!hadData) fallback else it.error,
                                loading = false,
                                refreshing = false,
                            )
                        }
                        if (hadData && isPullRefresh) {
                            _messages.tryEmit(fallback)
                        }
                    }
            }
        }
    }

    fun loadMoreOther() {
        val current = _ui.value
        if (isSelf || current.otherLoadingMore || !current.otherHasMore) return
        viewModelScope.launch {
            _ui.update { it.copy(otherLoadingMore = true) }
            val nextPage = _ui.value.otherPage + 1
            runSuspendCatching { UserApi.otherProfileWaifu(userId, page = nextPage) }
                .onSuccess { more ->
                    _ui.update { state ->
                        val existing = state.otherItems.map { it.id }.toSet()
                        val fresh = more.filter { it.id !in existing }
                        if (fresh.isEmpty()) {
                            state.copy(otherHasMore = false, otherLoadingMore = false)
                        } else {
                            state.copy(
                                otherItems = state.otherItems + fresh,
                                otherPage = nextPage,
                                otherHasMore = more.size >= 10,
                                otherLoadingMore = false,
                            )
                        }
                    }
                }.onFailure {
                    _ui.update { it.copy(otherHasMore = false, otherLoadingMore = false) }
                }
        }
    }

    fun moveItem(
        from: Int,
        to: Int,
    ) {
        _ui.update { state ->
            if (from !in state.editedItems.indices || to !in state.editedItems.indices) return@update state
            val mutable = state.editedItems.toMutableList()
            val moved = mutable.removeAt(from)
            mutable.add(to, moved)
            state.copy(editedItems = mutable)
        }
    }

    fun toggleVisible(
        index: Int,
        visible: Boolean,
    ) {
        _ui.update { state ->
            state.copy(
                editedItems =
                    state.editedItems.mapIndexed { i, item ->
                        if (i == index) item.copy(isVisible = visible) else item
                    },
            )
        }
    }

    fun saveChanges() {
        val current = _ui.value
        if (!isSelf || current.saving || !current.hasChanges) return
        viewModelScope.launch {
            _ui.update { it.copy(saving = true) }
            runSuspendCatching {
                UserApi.updateUserWaifu(current.original.copy(items = current.editedItems))
            }.onSuccess { updated ->
                _ui.update {
                    it.copy(
                        original = updated,
                        editedItems = updated.items,
                        saving = false,
                    )
                }
                _messages.tryEmit(AppStrings.get(R.string.str_waifu_saved))
            }.onFailure { err ->
                _ui.update { it.copy(saving = false) }
                val msg = err.message.orEmpty()
                if (msg.contains("revision", ignoreCase = true) || msg.contains("berubah", ignoreCase = true)) {
                    _messages.tryEmit(AppStrings.get(R.string.str_waifu_server_changed))
                    load(isPullRefresh = true)
                } else {
                    _messages.tryEmit(msg.ifBlank { AppStrings.get(R.string.str_waifu_save_failed) })
                }
            }
        }
    }

    companion object {
        fun factory(userId: String): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = WaifuViewModel(userId) as T
            }
    }
}
