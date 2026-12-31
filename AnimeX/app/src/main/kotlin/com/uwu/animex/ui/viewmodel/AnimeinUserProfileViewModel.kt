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
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.ArtworkOverrides
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.user.OtherUserProfile
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class AnimeinUserProfileUi(
    val profile: OtherUserProfile? = null,
    val profileLoading: Boolean = true,
    val profileError: String? = null,
    val likeBusy: Boolean = false,
    val reportBusy: Boolean = false,
    val pullRefreshing: Boolean = false,
    val favorites: List<Movie> = emptyList(),
    val favLoading: Boolean = false,
    val favLoadingMore: Boolean = false,
    val favLoaded: Boolean = false,
    val favHasMore: Boolean = false,
    val favPage: Int = 0,
    val favError: String? = null,
)

class AnimeinUserProfileViewModel(
    private val userId: String,
) : ViewModel() {
    val animeinAccountEnabled = AnimeinAccountPrefs.enabled
    val session = UserSession.user
    val artworkOverrides = ArtworkOverrides.overrides

    private val _ui = MutableStateFlow(AnimeinUserProfileUi())
    val ui: StateFlow<AnimeinUserProfileUi> = _ui.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            val s = UserSession.user.value
            val isLoggedIn = s?.isAuthenticated == true
            val isSelf = isLoggedIn && !s.id.isNullOrBlank() && s.id == userId
            coroutineScope {
                launch { loadProfile() }
                launch { loadFavorites(reset = true) }
                if (isLoggedIn && !isSelf) {
                    launch { val _ = runSuspendCatching { UserApi.viewOtherProfile(userId) } }
                }
            }
        }
    }

    fun refresh() {
        if (_ui.value.pullRefreshing) return
        viewModelScope.launch {
            _ui.update { it.copy(pullRefreshing = true) }
            try {
                val cur = _ui.value
                coroutineScope {
                    launch { loadProfile(silent = cur.profile != null, force = true) }
                    launch { loadFavorites(reset = true, silent = cur.favLoaded, force = true) }
                }
            } finally {
                _ui.update { it.copy(pullRefreshing = false) }
            }
        }
    }

    fun retryProfile() {
        viewModelScope.launch { loadProfile() }
    }

    fun retryFavorites() {
        viewModelScope.launch { loadFavorites(reset = true) }
    }

    fun loadMoreFavorites() {
        val cur = _ui.value
        if (!cur.favLoading && !cur.favLoadingMore && cur.favHasMore) {
            viewModelScope.launch { loadFavorites(reset = false) }
        }
    }

    fun toggleLike() {
        val state = _ui.value
        if (state.likeBusy) return
        val cur = state.profile ?: return
        val nextLiked = !cur.likedByMe
        val nextLikes = (cur.likes + if (nextLiked) 1L else -1L).coerceAtLeast(0L)
        _ui.update {
            it.copy(
                profile = cur.copy(likedByMe = nextLiked, likes = nextLikes),
                likeBusy = true,
            )
        }
        viewModelScope.launch {
            try {
                UserApi.likeOtherProfile(userId, nextLiked)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update { it.copy(profile = cur) }
                _messages.tryEmit(e.toUserMessage())
            } finally {
                _ui.update { it.copy(likeBusy = false) }
            }
        }
    }

    fun reportProfile(
        reason: String,
        onReported: () -> Unit,
    ) {
        if (_ui.value.reportBusy) return
        _ui.update { it.copy(reportBusy = true) }
        viewModelScope.launch {
            try {
                UserApi.reportOtherProfile(userId, reason)
                _ui.update { state -> state.copy(profile = state.profile?.copy(reportedByMe = true)) }
                onReported()
                _messages.tryEmit(AppStrings.get(R.string.str_report_sent))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.tryEmit(e.toUserMessage())
            } finally {
                _ui.update { it.copy(reportBusy = false) }
            }
        }
    }

    fun unreportProfile(onUnreported: () -> Unit) {
        if (_ui.value.reportBusy) return
        _ui.update { it.copy(reportBusy = true) }
        viewModelScope.launch {
            try {
                UserApi.unreportOtherProfile(userId)
                _ui.update { state -> state.copy(profile = state.profile?.copy(reportedByMe = false)) }
                onUnreported()
                _messages.tryEmit(AppStrings.get(R.string.str_unreport_sent))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.tryEmit(e.toUserMessage())
            } finally {
                _ui.update { it.copy(reportBusy = false) }
            }
        }
    }

    private suspend fun loadProfile(
        silent: Boolean = false,
        force: Boolean = false,
    ) {
        if (!silent) {
            _ui.update { it.copy(profileLoading = true, profileError = null) }
        }
        try {
            val loaded = UserApi.fetchOtherProfile(userId, force = force)
            _ui.update { it.copy(profile = loaded, profileError = null) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (_ui.value.profile == null) {
                _ui.update { it.copy(profileError = e.toUserMessage()) }
            } else {
                _messages.tryEmit(e.toUserMessage())
            }
        } finally {
            _ui.update { it.copy(profileLoading = false) }
        }
    }

    private suspend fun loadFavorites(
        reset: Boolean,
        silent: Boolean = false,
        force: Boolean = false,
    ) {
        val cur = _ui.value
        if (reset && cur.favLoading) return
        if (!reset && (cur.favLoading || cur.favLoadingMore || !cur.favHasMore)) return
        val nextPage = if (reset) 0 else cur.favPage + 1
        if (reset) {
            if (!silent) {
                _ui.update { it.copy(favLoading = true, favError = null) }
            }
        } else {
            _ui.update { it.copy(favLoadingMore = true) }
        }
        try {
            val pageItems = UserApi.otherProfileFavorites(userId, nextPage, force = force)
            val nextHasMore = pageItems.size >= 15
            _ui.update { state ->
                val nextList =
                    if (reset) {
                        pageItems
                    } else {
                        val existing = state.favorites.mapNotNull { it.id }.toSet()
                        state.favorites + pageItems.filter { it.id == null || it.id !in existing }
                    }
                state.copy(
                    favorites = nextList,
                    favPage = nextPage,
                    favHasMore = nextHasMore,
                    favLoaded = true,
                    favError = null,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (reset && _ui.value.favorites.isEmpty()) {
                _ui.update { it.copy(favError = e.toUserMessage()) }
            } else {
                _messages.tryEmit(e.toUserMessage())
            }
        } finally {
            _ui.update { it.copy(favLoading = false, favLoadingMore = false) }
        }
    }

    companion object {
        fun factory(userId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    AnimeinUserProfileViewModel(userId)
                }
            }
    }
}
