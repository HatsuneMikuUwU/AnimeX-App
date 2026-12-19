package com.uwu.animex.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uwu.animex.core.AppScope
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.api.CuplixFeed
import com.uwu.animex.data.api.CuplixFeedState
import com.uwu.animex.data.api.cuplixKey
import com.uwu.animex.data.local.CuplixPrefs
import com.uwu.animex.data.local.CuplixWatched
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.data.user.UserApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class CuplixShortsUi(
    val loading: Boolean = CuplixFeed.state.value.clips
        .isEmpty(),
    val liked: Map<String, Boolean> = emptyMap(),
)

class CuplixShortsViewModel : ViewModel() {
    val feed: StateFlow<CuplixFeedState> = CuplixFeed.state
    val muted: StateFlow<Boolean> = CuplixPrefs.muted

    private val _ui = MutableStateFlow(CuplixShortsUi())
    val ui: StateFlow<CuplixShortsUi> = _ui.asStateFlow()

    private val viewedIds = HashSet<String>()

    init {
        viewModelScope.launch {
            CuplixFeed.ensureLoaded()
            _ui.update { it.copy(loading = false) }
        }
    }

    fun toggleMute() {
        CuplixPrefs.setMuted(!CuplixPrefs.muted.value)
    }

    fun loadMore() {
        CuplixFeed.loadMore()
    }

    fun retryLoadMore() {
        CuplixFeed.retryLoadMore()
    }

    fun markViewed(clip: Cuplix) {
        CuplixWatched.mark(clip)
        val viewedId = clip.id
        if (!viewedId.isNullOrBlank() && viewedIds.add(viewedId)) {
            AppScope.io.launch {
                val _ = runCatching { UserApi.cuplixView(viewedId) }
            }
        }
    }

    fun setLiked(
        clip: Cuplix,
        value: Boolean,
    ) {
        val clipId = clip.id?.takeIf { it.isNotBlank() } ?: return
        val key = cuplixKey(clip)
        val previous = _ui.value.liked[key] ?: clip.likedByMe
        _ui.update { it.copy(liked = it.liked + (key to value)) }
        viewModelScope.launch {
            runSuspendCatching { UserApi.cuplixLike(clipId, value) }
                .onFailure {
                    _ui.update { state -> state.copy(liked = state.liked + (key to previous)) }
                }
        }
    }
}
