package com.uwu.animex.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uwu.animex.R
import com.uwu.animex.core.cache.UserDiskCache
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.ArtworkOverrides
import com.uwu.animex.data.local.EpisodeAlerts
import com.uwu.animex.data.model.AnimeinNotification
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.notifications.subscription.AnimeinInboxBadge
import com.uwu.animex.notifications.subscription.NotificationHistory
import com.uwu.animex.notifications.subscription.SubscriptionStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class NotificationInboxUi(
    val items: List<AnimeinNotification> = emptyList(),
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val page: Int = 1,
    val hasMore: Boolean = true,
    val error: String? = null,
    val claimingIds: Set<String> = emptySet(),
    val claimingAll: Boolean = false,
)

class NotificationCenterViewModel : ViewModel() {
    val history = NotificationHistory.items
    val alerts = EpisodeAlerts.alerts
    val artworkOverrides = ArtworkOverrides.overrides
    val animeinAccountEnabled = AnimeinAccountPrefs.enabled
    val session = UserSession.user

    private val _inbox = MutableStateFlow(NotificationInboxUi())
    val inbox: StateFlow<NotificationInboxUi> = _inbox.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var inboxJob: Job? = null

    fun ensureInboxLoaded(loggedIn: Boolean) {
        if (!loggedIn) {
            inboxJob?.cancel()
            _inbox.value = NotificationInboxUi()
            AnimeinInboxBadge.clear()
            return
        }
        val cur = _inbox.value
        if (cur.items.isEmpty() && !cur.loading) {
            val cached = UserDiskCache.peekNotifications(UserSession.userId(), page = 1)
            if (!cached.isNullOrEmpty()) {
                AnimeinInboxBadge.updateFrom(cached)
                _inbox.update {
                    it.copy(
                        items = cached,
                        page = 2,
                        hasMore = true,
                    )
                }
            }
            loadInbox(loggedIn = true, reset = true, force = false)
        }
    }

    fun refreshInbox(loggedIn: Boolean) {
        loadInbox(loggedIn = loggedIn, reset = true, force = true)
    }

    fun loadMoreInbox(loggedIn: Boolean) {
        loadInbox(loggedIn = loggedIn, reset = false, force = false)
    }

    fun clearHistory() {
        NotificationHistory.clear()
    }

    fun removeHistory(item: SubscriptionStore) {
        NotificationHistory.remove(item)
    }

    fun disableAlert(movieId: String) {
        EpisodeAlerts.disable(movieId)
    }

    fun claimBonus(notificationId: String) {
        val id = notificationId.trim()
        if (id.isEmpty()) return
        val cur = _inbox.value
        if (id in cur.claimingIds || cur.claimingAll) return
        _inbox.update { it.copy(claimingIds = it.claimingIds + id) }
        viewModelScope.launch {
            val res = runSuspendCatching { UserApi.claimNotification(id) }
            res
                .onSuccess { msg ->
                    _inbox.update { state ->
                        val updated =
                            state.items.map { item ->
                                if (item.id == id) item.copy(flag_claim = "1", flag_read = "1") else item
                            }
                        AnimeinInboxBadge.updateFrom(updated)
                        state.copy(
                            claimingIds = state.claimingIds - id,
                            items = updated,
                        )
                    }
                    _messages.tryEmit(msg.ifBlank { AppStrings.get(R.string.str_bonus_claimed_toast) })
                }.onFailure { err ->
                    _inbox.update { it.copy(claimingIds = it.claimingIds - id) }
                    _messages.tryEmit(err.toUserMessage())
                }
        }
    }

    fun claimAllBonuses() {
        val cur = _inbox.value
        if (cur.claimingAll || cur.items.none { it.hasClaimableBonus }) return
        _inbox.update { it.copy(claimingAll = true) }
        viewModelScope.launch {
            val res = runSuspendCatching { UserApi.claimAllNotifications() }
            res
                .onSuccess { msg ->
                    _inbox.update { state ->
                        val updated =
                            state.items.map { item ->
                                if (item.hasClaimableBonus) {
                                    item.copy(flag_claim = "1", flag_read = "1")
                                } else {
                                    item
                                }
                            }
                        AnimeinInboxBadge.updateFrom(updated)
                        state.copy(
                            claimingAll = false,
                            items = updated,
                        )
                    }
                    _messages.tryEmit(msg.ifBlank { AppStrings.get(R.string.str_bonus_claimed_toast) })
                }.onFailure { err ->
                    _inbox.update { it.copy(claimingAll = false) }
                    _messages.tryEmit(err.toUserMessage())
                }
        }
    }

    private fun loadInbox(
        loggedIn: Boolean,
        reset: Boolean,
        force: Boolean,
    ) {
        if (!loggedIn) {
            inboxJob?.cancel()
            _inbox.value = NotificationInboxUi()
            AnimeinInboxBadge.clear()
            return
        }
        val cur = _inbox.value
        if (!reset && (cur.loadingMore || !cur.hasMore)) return
        if (reset) {
            inboxJob?.cancel()
        }
        val targetPage = if (reset) 1 else cur.page
        _inbox.update { state ->
            state.copy(
                loading = if (reset && state.items.isEmpty()) true else state.loading,
                refreshing = if (reset && state.items.isNotEmpty()) true else state.refreshing,
                loadingMore = if (!reset) true else state.loadingMore,
                error = null,
            )
        }
        inboxJob =
            viewModelScope.launch {
                if (reset && !force && _inbox.value.items.isEmpty()) {
                    val stale = UserDiskCache.readStaleNotifications(UserSession.userId(), page = 1)
                    if (!stale.isNullOrEmpty()) {
                        _inbox.update { state ->
                            if (state.items.isEmpty()) {
                                state.copy(
                                    items = stale,
                                    page = 2,
                                    hasMore = true,
                                    loading = false,
                                    refreshing = true,
                                )
                            } else {
                                state
                            }
                        }
                    }
                }
                val res = runSuspendCatching { UserApi.userNotifications(page = targetPage, force = force) }
                res
                    .onSuccess { list ->
                        _inbox.update { state ->
                            val nextItems =
                                if (reset) {
                                    list
                                } else {
                                    val existingIds = state.items.mapNotNull { it.id }.toSet()
                                    val appended = list.filter { it.id == null || it.id !in existingIds }
                                    state.items + appended
                                }
                            AnimeinInboxBadge.updateFrom(nextItems)
                            state.copy(
                                items = nextItems,
                                page = if (reset) 2 else targetPage + 1,
                                hasMore = list.isNotEmpty(),
                                loading = false,
                                refreshing = false,
                                loadingMore = false,
                            )
                        }
                    }.onFailure { err ->
                        _inbox.update { state ->
                            state.copy(
                                error =
                                    if (reset && state.items.isEmpty()) {
                                        err.toUserMessage()
                                    } else {
                                        state.error
                                    },
                                loading = false,
                                refreshing = false,
                                loadingMore = false,
                            )
                        }
                    }
            }
    }
}
