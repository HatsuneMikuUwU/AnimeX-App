package com.uwu.animex.ui.viewmodel

import com.uwu.animex.core.cache.AnimeinProfileCache
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.api.AniZip
import com.uwu.animex.data.api.AniZipInfo
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.ArtworkOverrides
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.user.AnimeinHistoryItem
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val FAVORITE_PAGE_MIN_SIZE = 10

@Immutable
data class AnimeinProfileUi(
    val accountBusy: Boolean = false,
    val shareBusy: Boolean = false,
    val pullRefreshing: Boolean = false,
    val favorites: List<Movie> = emptyList(),
    val favLoading: Boolean = false,
    val favLoaded: Boolean = false,
    val favError: String? = null,
    val favPage: Int = 0,
    val favHasMore: Boolean = false,
    val favLoadingMore: Boolean = false,
    val history: List<AnimeinHistoryItem> = emptyList(),
    val historyMovies: List<Movie> = emptyList(),
    val histLoading: Boolean = false,
    val histLoaded: Boolean = false,
    val histError: String? = null,
    val removingHistoryIds: Set<String> = emptySet(),
    val historyAniZip: Map<String, AniZipInfo> = emptyMap(),
    val histRefreshedSession: Boolean = false,
    val myCuplix: List<Cuplix> = emptyList(),
    val myCuplixLoading: Boolean = false,
    val myCuplixLoaded: Boolean = false,
    val myCuplixError: String? = null,
    val myCuplixCursor: Map<String, String> = emptyMap(),
    val myCuplixHasMore: Boolean = false,
    val myCuplixLoadingMore: Boolean = false,
    val deletingCuplixIds: Set<String> = emptySet(),
)

class AnimeinProfileViewModel : ViewModel() {
    val loggedIn = UserSession.loggedIn
    val user = UserSession.user
    val artworkOverrides = ArtworkOverrides.overrides

    private val _ui = MutableStateFlow(initialStateFor(UserSession.userId()))
    val ui: StateFlow<AnimeinProfileUi> = _ui.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var lastUserId: String? = UserSession.userId()
    private var favGeneration: Long = 0L
    private var cuplixGeneration: Long = 0L

    init {
        viewModelScope.launch {
            UserSession.loggedIn.collect { isLoggedIn ->
                val currentUserId = UserSession.userId()
                if (isLoggedIn) {
                    if (currentUserId != lastUserId) {
                        lastUserId = currentUserId
                        _ui.value = initialStateFor(currentUserId)
                    }
                    coroutineScope {
                        launch { val _ = runSuspendCatching { UserApi.refreshCurrentProfile() } }
                        launch { loadFavorites(reset = true, silent = _ui.value.favLoaded) }
                    }
                } else {
                    lastUserId = null
                    favGeneration++
                    cuplixGeneration++
                    AnimeinProfileCache.clear()
                    _ui.value = AnimeinProfileUi()
                }
            }
        }
    }

    fun onTabSelected(tab: Int) {
        if (!UserSession.isLoggedIn()) return
        val cur = _ui.value
        if (tab == 2) {
            if (!cur.histRefreshedSession && !cur.histLoading) {
                viewModelScope.launch { loadHistory(silent = cur.histLoaded) }
            }
            prefetchHistoryAniZip(cur.history)
        } else if (tab == 3 && !cur.myCuplixLoaded && !cur.myCuplixLoading) {
            viewModelScope.launch { loadMyCuplix(reset = true, silent = cur.myCuplixLoaded) }
        }
    }

    fun refresh(activeTab: Int) {
        if (!UserSession.isLoggedIn() || _ui.value.pullRefreshing) return
        viewModelScope.launch {
            _ui.update { it.copy(pullRefreshing = true) }
            try {
                val cur = _ui.value
                coroutineScope {
                    launch { val _ = runSuspendCatching { UserApi.refreshCurrentProfile() } }
                    launch { loadFavorites(reset = true, silent = cur.favLoaded) }
                    if (cur.histLoaded || activeTab == 2) {
                        launch { loadHistory(silent = cur.histLoaded) }
                    }
                    if (cur.myCuplixLoaded || activeTab == 3) {
                        launch { loadMyCuplix(reset = true, silent = cur.myCuplixLoaded) }
                    }
                }
            } finally {
                _ui.update { it.copy(pullRefreshing = false) }
            }
        }
    }

    fun retryFavorites() {
        viewModelScope.launch { loadFavorites(reset = true) }
    }

    fun loadMoreFavorites() {
        val cur = _ui.value
        if (UserSession.isLoggedIn() && cur.favHasMore && !cur.favLoading && !cur.favLoadingMore) {
            viewModelScope.launch { loadFavorites(reset = false) }
        }
    }

    fun retryHistory() {
        viewModelScope.launch { loadHistory() }
    }

    fun retryMyCuplix() {
        viewModelScope.launch { loadMyCuplix(reset = true) }
    }

    fun loadMoreMyCuplix() {
        val cur = _ui.value
        if (UserSession.isLoggedIn() && cur.myCuplixHasMore && !cur.myCuplixLoading && !cur.myCuplixLoadingMore) {
            viewModelScope.launch { loadMyCuplix(reset = false) }
        }
    }

    fun logout(allDevices: Boolean) {
        viewModelScope.launch {
            if (allDevices) UserApi.logoutAll() else UserApi.logout()
        }
    }

    fun updateUsername(
        value: String,
        onSuccess: () -> Unit,
    ) {
        if (_ui.value.accountBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(accountBusy = true) }
            try {
                UserApi.updateUsername(value)
                onSuccess()
                _messages.tryEmit(AppStrings.get(R.string.str_username_updated))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.tryEmit(e.toUserMessage())
            } finally {
                _ui.update { it.copy(accountBusy = false) }
            }
        }
    }

    fun updateEmail(
        value: String,
        onSuccess: () -> Unit,
    ) {
        if (_ui.value.accountBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(accountBusy = true) }
            try {
                UserApi.updateEmail(value)
                onSuccess()
                _messages.tryEmit(AppStrings.get(R.string.str_email_updated))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.tryEmit(e.toUserMessage())
            } finally {
                _ui.update { it.copy(accountBusy = false) }
            }
        }
    }

    fun updatePassword(
        oldPass: String,
        newPass: String,
        onSuccess: () -> Unit,
    ) {
        if (_ui.value.accountBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(accountBusy = true) }
            try {
                UserApi.updatePassword(oldPass, newPass)
                onSuccess()
                _messages.tryEmit(AppStrings.get(R.string.str_password_updated))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.tryEmit(e.toUserMessage())
            } finally {
                _ui.update { it.copy(accountBusy = false) }
            }
        }
    }

    fun setFavoriteShare(next: Boolean) {
        if (_ui.value.shareBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(shareBusy = true) }
            try {
                UserApi.setFavoriteShare(next)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.tryEmit(e.toUserMessage())
            } finally {
                _ui.update { it.copy(shareBusy = false) }
            }
        }
    }

    fun removeHistoryItem(item: AnimeinHistoryItem) {
        val hid = item.id_history?.takeIf { it.isNotBlank() } ?: return
        val cur = _ui.value
        if (hid in cur.removingHistoryIds) return
        val previous = cur.history
        val updated = previous.filterNot { it.id_history == hid }
        val movies = cur.historyMovies
        _ui.update {
            it.copy(
                removingHistoryIds = it.removingHistoryIds + hid,
                history = updated,
            )
        }
        AnimeinProfileCache.saveHistory(UserSession.userId(), updated, movies)
        viewModelScope.launch {
            try {
                UserApi.removeHistory(hid)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update { it.copy(history = previous) }
                AnimeinProfileCache.saveHistory(UserSession.userId(), previous, movies)
                _messages.tryEmit(e.toUserMessage())
            } finally {
                _ui.update { it.copy(removingHistoryIds = it.removingHistoryIds - hid) }
            }
        }
    }

    fun deleteMyCuplix(
        clipId: String,
        onDeleted: () -> Unit,
    ) {
        if (clipId.isBlank() || clipId in _ui.value.deletingCuplixIds) return
        _ui.update { it.copy(deletingCuplixIds = it.deletingCuplixIds + clipId) }
        viewModelScope.launch {
            try {
                UserApi.userCuplixDelete(clipId)
                _ui.update { it.copy(myCuplix = it.myCuplix.filterNot { c -> c.id == clipId }) }
                onDeleted()
                _messages.tryEmit(AppStrings.get(R.string.str_cuplix_deleted_server))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.tryEmit(e.toUserMessage())
            } finally {
                _ui.update { it.copy(deletingCuplixIds = it.deletingCuplixIds - clipId) }
            }
        }
    }

    private fun prefetchHistoryAniZip(history: List<AnimeinHistoryItem>) {
        if (history.isEmpty()) return
        val existing = _ui.value.historyAniZip
        val movieIds =
            history
                .mapNotNull { it.id_movie?.takeIf { id -> id.isNotBlank() } }
                .distinct()
                .filterNot { it in existing }
        if (movieIds.isEmpty()) return
        viewModelScope.launch {
            coroutineScope {
                movieIds.forEach { mId ->
                    launch {
                        val info = runSuspendCatching { AniZip.load(mId) }.getOrNull() ?: return@launch
                        _ui.update { it.copy(historyAniZip = it.historyAniZip + (mId to info)) }
                    }
                }
            }
        }
    }

    private suspend fun loadFavorites(
        reset: Boolean,
        silent: Boolean = false,
    ) {
        val cur = _ui.value
        if (!reset && (cur.favLoading || cur.favLoadingMore || !cur.favHasMore)) return
        val gen = if (reset) ++favGeneration else favGeneration
        if (reset) {
            _ui.update {
                it.copy(
                    favLoading = if (silent) it.favLoading else true,
                    favLoadingMore = false,
                    favError = null,
                )
            }
        } else {
            _ui.update { it.copy(favLoadingMore = true) }
        }
        try {
            val targetPage = if (reset) 0 else cur.favPage + 1
            val pageItems = UserApi.favoriteMovies(targetPage)
            if (gen != favGeneration) return
            val nextPage = if (reset) 0 else targetPage
            val nextHasMore = pageItems.size >= FAVORITE_PAGE_MIN_SIZE
            var savedList: List<Movie> = emptyList()
            _ui.update { state ->
                val nextList =
                    if (reset) {
                        pageItems
                    } else {
                        val seen = state.favorites.mapNotNull { it.id }.toHashSet()
                        state.favorites + pageItems.filter { it.id == null || it.id !in seen }
                    }
                savedList = nextList
                state.copy(
                    favorites = nextList,
                    favPage = nextPage,
                    favHasMore = nextHasMore,
                    favLoaded = true,
                    favError = null,
                )
            }
            AnimeinProfileCache.saveFavorites(UserSession.userId(), savedList, nextPage, nextHasMore)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (gen != favGeneration) return
            if (reset) {
                if (!_ui.value.favLoaded) {
                    _ui.update { it.copy(favError = e.toUserMessage()) }
                }
            } else {
                _messages.tryEmit(AppStrings.get(R.string.str_failed_to_load_animein_favorites))
            }
        } finally {
            if (gen == favGeneration) {
                _ui.update { it.copy(favLoading = false, favLoadingMore = false) }
            }
        }
    }

    private suspend fun loadHistory(silent: Boolean = false) {
        _ui.update { it.copy(histLoading = if (silent) it.histLoading else true, histError = null) }
        try {
            val (episodes, movies) =
                coroutineScope {
                    val epDeferred = async { runSuspendCatching { UserApi.historyEpisodes() } }
                    val movDeferred = async { runSuspendCatching { UserApi.historyMovies() } }
                    val epRes = epDeferred.await()
                    val movRes = movDeferred.await()
                    if (epRes.isFailure && movRes.isFailure) {
                        throw (movRes.exceptionOrNull() ?: epRes.exceptionOrNull()!!)
                    }
                    epRes.getOrDefault(emptyList()) to movRes.getOrDefault(emptyList())
                }
            _ui.update {
                it.copy(
                    history = episodes,
                    historyMovies = movies,
                    histLoaded = true,
                    histRefreshedSession = true,
                    histError = null,
                )
            }
            AnimeinProfileCache.saveHistory(UserSession.userId(), episodes, movies)
            prefetchHistoryAniZip(episodes)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!_ui.value.histLoaded) {
                _ui.update { it.copy(histError = e.toUserMessage()) }
            }
        } finally {
            _ui.update { it.copy(histLoading = false) }
        }
    }

    private suspend fun loadMyCuplix(
        reset: Boolean,
        silent: Boolean = false,
    ) {
        val uid = UserSession.userId().orEmpty()
        if (uid.isBlank()) return
        val cur = _ui.value
        if (!reset && (cur.myCuplixLoading || cur.myCuplixLoadingMore || !cur.myCuplixHasMore)) return
        val gen = if (reset) ++cuplixGeneration else cuplixGeneration
        if (reset) {
            _ui.update {
                it.copy(
                    myCuplixLoading = if (silent) it.myCuplixLoading else true,
                    myCuplixLoadingMore = false,
                    myCuplixError = null,
                )
            }
        } else {
            _ui.update { it.copy(myCuplixLoadingMore = true) }
        }
        try {
            val page =
                Api.cuplixScroll(
                    sort = "new",
                    cursor = if (reset) emptyMap() else cur.myCuplixCursor,
                    keyIdFyp = "",
                    idUserFyp = uid,
                    force = true,
                )
            if (gen != cuplixGeneration) return
            _ui.update { state ->
                val nextList =
                    if (reset) {
                        page.clips
                    } else {
                        val seen = state.myCuplix.mapNotNull { it.id }.toHashSet()
                        state.myCuplix + page.clips.filter { it.id == null || it.id !in seen }
                    }
                state.copy(
                    myCuplix = nextList,
                    myCuplixCursor = page.cursor,
                    myCuplixHasMore = page.clips.isNotEmpty() && page.cursor.isNotEmpty(),
                    myCuplixLoaded = true,
                    myCuplixError = null,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (gen != cuplixGeneration) return
            if (reset) {
                if (!_ui.value.myCuplixLoaded) {
                    _ui.update { it.copy(myCuplixError = e.toUserMessage()) }
                }
            } else {
                _messages.tryEmit(AppStrings.get(R.string.str_failed_to_load_cuplix))
            }
        } finally {
            if (gen == cuplixGeneration) {
                _ui.update { it.copy(myCuplixLoading = false, myCuplixLoadingMore = false) }
            }
        }
    }

    private fun initialStateFor(userId: String?): AnimeinProfileUi {
        val snap = AnimeinProfileCache.peek(userId)
        return AnimeinProfileUi(
            favorites = snap.favorites,
            favLoaded = snap.favLoaded,
            favPage = snap.favPage,
            favHasMore = snap.favHasMore,
            history = snap.history,
            historyMovies = snap.historyMovies,
            histLoaded = snap.histLoaded,
        )
    }
}
