package com.uwu.animex.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.manra.ManraApi
import com.uwu.animex.data.manra.ManraSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ManraListUi(
    val items: List<ManraSummary> = emptyList(),
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val error: String? = null,
)

class ManraListViewModel : ViewModel() {
    private val initialItems = ManraApi.peekList().orEmpty()
    private val _ui =
        MutableStateFlow(
            ManraListUi(
                items = initialItems,
                loading = initialItems.isEmpty(),
            ),
        )
    val ui: StateFlow<ManraListUi> = _ui.asStateFlow()

    private var page = 1

    init {
        load(reset = true)
    }

    fun load(
        reset: Boolean,
        force: Boolean = false,
    ) {
        val cur = _ui.value
        if (!reset && (cur.loading || cur.loadingMore || !cur.hasMore)) return
        viewModelScope.launch {
            _ui.update { state ->
                if (reset) {
                    state.copy(
                        loading = state.items.isEmpty(),
                        refreshing = state.items.isNotEmpty(),
                        error = null,
                    )
                } else {
                    state.copy(loadingMore = true)
                }
            }
            val targetPage = if (reset) 1 else page + 1
            runSuspendCatching { ManraApi.list(page = targetPage, force = force) }
                .onSuccess { fetched ->
                    _ui.update { state ->
                        if (reset) {
                            page = 1
                            state.copy(
                                items = fetched,
                                loading = false,
                                refreshing = false,
                                loadingMore = false,
                                hasMore = fetched.size >= 15,
                                error = null,
                            )
                        } else {
                            val existing = state.items.mapTo(HashSet()) { it.id }
                            val added = fetched.filter { existing.add(it.id) }
                            page = targetPage
                            state.copy(
                                items = state.items + added,
                                loading = false,
                                refreshing = false,
                                loadingMore = false,
                                hasMore = fetched.size >= 15 && added.isNotEmpty(),
                                error = null,
                            )
                        }
                    }
                }.onFailure { err ->
                    _ui.update { state ->
                        state.copy(
                            loading = false,
                            refreshing = false,
                            loadingMore = false,
                            hasMore = false,
                            error =
                                if (state.items.isEmpty()) {
                                    err.message ?: AppStrings.get(R.string.str_manra_list_load_failed)
                                } else {
                                    state.error
                                },
                        )
                    }
                }
        }
    }
}
