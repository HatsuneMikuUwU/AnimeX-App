package com.uwu.animex.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uwu.animex.R
import com.uwu.animex.data.api.CuplixAllFeed
import com.uwu.animex.data.api.CuplixFeedState
import com.uwu.animex.ui.common.CuplixCardBadge
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.History
import io.github.wolfeleo2.solaricons.lineduotone.Like
import io.github.wolfeleo2.solaricons.lineduotone.RefreshSquare
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class CuplixAllSort(
    val apiValue: String,
    val labelRes: Int,
    val icon: ImageVector,
    val cardBadge: CuplixCardBadge,
) {
    Likes(
        "scroll_likes",
        R.string.str_cuplix_sort_likes,
        SolarIcons.LineDuotone.Like.imageVector,
        CuplixCardBadge.Likes,
    ),
    Newest("scroll_new", R.string.str_latest, SolarIcons.LineDuotone.RefreshSquare.imageVector, CuplixCardBadge.Views),
    Oldest("scroll_old", R.string.str_oldest, SolarIcons.LineDuotone.History.imageVector, CuplixCardBadge.Views),
    ;

    companion object {
        fun fromApi(value: String?): CuplixAllSort = entries.firstOrNull { it.apiValue == value } ?: Likes
    }
}

@Immutable
data class CuplixAllUi(
    val sort: CuplixAllSort = CuplixAllSort.fromApi(CuplixAllFeed.currentSort()),
    val refreshing: Boolean = false,
)

class CuplixAllViewModel : ViewModel() {
    val feed: StateFlow<CuplixFeedState> = CuplixAllFeed.state

    private val _ui = MutableStateFlow(CuplixAllUi())
    val ui: StateFlow<CuplixAllUi> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            CuplixAllFeed.ensureLoaded()
        }
    }

    fun refresh() {
        if (_ui.value.refreshing) return
        viewModelScope.launch {
            _ui.update { it.copy(refreshing = true) }
            try {
                CuplixAllFeed.reload()
            } finally {
                _ui.update { it.copy(refreshing = false) }
            }
        }
    }

    fun setSort(selected: CuplixAllSort) {
        if (_ui.value.sort == selected) return
        _ui.update { it.copy(sort = selected) }
        viewModelScope.launch {
            CuplixAllFeed.setSort(selected.apiValue)
        }
    }

    fun loadMore() {
        CuplixAllFeed.loadMore()
    }

    fun retryLoadMore() {
        CuplixAllFeed.retryLoadMore()
    }
}
