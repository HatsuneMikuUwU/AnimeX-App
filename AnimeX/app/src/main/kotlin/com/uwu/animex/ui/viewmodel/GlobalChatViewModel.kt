package com.uwu.animex.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.GlobalChatMessage
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.notifications.discussion.DiscussionNotificationService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class GlobalChatUiState(
    val messages: List<GlobalChatMessage> = emptyList(),
    val newsBanner: String? = null,
    val refreshMs: Long = 5_000L,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingOlder: Boolean = false,
    val loadOlderError: Boolean = false,
    val hasMoreOlder: Boolean = true,
    val initialScrollDone: Boolean = false,
    val errorMsg: String? = null,
    val sending: Boolean = false,
    val actionBusy: Boolean = false,
    val replyTarget: GlobalChatMessage? = null,
    val attachedImageName: String? = null,
    val hasAttachedImage: Boolean = false,
)

sealed interface GlobalChatEvent {
    data class ShowSnackbar(
        val message: String,
    ) : GlobalChatEvent

    data class ScrollToIndex(
        val index: Int,
        val animate: Boolean,
    ) : GlobalChatEvent

    data class NewMessagesArrived(
        val prevLastIndex: Int,
        val targetIndex: Int,
    ) : GlobalChatEvent

    data object ClearDraft : GlobalChatEvent

    data class RestoreDraft(
        val text: String,
    ) : GlobalChatEvent

    data class JumpToMessage(
        val messageId: String,
    ) : GlobalChatEvent
}

class GlobalChatViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(GlobalChatUiState())
    val uiState: StateFlow<GlobalChatUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<GlobalChatEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<GlobalChatEvent> = _events.asSharedFlow()

    private var accountEnabled: Boolean = false
    private var inForeground: Boolean = true
    private var attachedImageBytes: ByteArray? = null
    private var pollingJob: Job? = null
    private var jumpJob: Job? = null

    fun onAccountEnabledChanged(enabled: Boolean) {
        accountEnabled = enabled
        if (!enabled) {
            pollingJob?.cancel()
            pollingJob = null
            _uiState.update { it.copy(loading = false) }
            return
        }
        if (_uiState.value.messages.isEmpty()) {
            loadInitial(showRefresh = false)
        }
        if (inForeground) startPollingIfNeeded()
    }

    fun onForegroundChanged(active: Boolean) {
        if (inForeground == active) return
        inForeground = active
        if (!active) {
            pollingJob?.cancel()
            pollingJob = null
        } else if (accountEnabled) {
            startPollingIfNeeded()
        }
    }

    private fun startPollingIfNeeded() {
        if (!inForeground || pollingJob?.isActive == true) return
        pollingJob =
            viewModelScope.launch {
                while (isActive && accountEnabled && inForeground) {
                    delay(_uiState.value.refreshMs)
                    if (!inForeground) break
                    pollNew()
                }
            }
    }

    fun loadInitial(showRefresh: Boolean = false) {
        viewModelScope.launch {
            loadInitialSuspend(showRefresh)
        }
    }

    private suspend fun loadInitialSuspend(showRefresh: Boolean) {
        if (!accountEnabled) {
            _uiState.update { it.copy(loading = false) }
            return
        }
        _uiState.update { state ->
            state.copy(
                refreshing = if (showRefresh) true else state.refreshing,
                loading = if (!showRefresh && state.messages.isEmpty()) true else state.loading,
                errorMsg = null,
                loadOlderError = false,
            )
        }
        val res = runSuspendCatching { UserApi.chatData() }
        res
            .onSuccess { feed ->
                val merged =
                    withContext(Dispatchers.Default) { mergeMessages(emptyList(), feed.messages, feed.updates) }
                _uiState.update {
                    it.copy(
                        messages = merged,
                        newsBanner = feed.news,
                        refreshMs = feed.refreshMs,
                        hasMoreOlder = feed.messages.isNotEmpty(),
                        initialScrollDone = if (merged.isNotEmpty()) true else it.initialScrollDone,
                    )
                }
                if (merged.isNotEmpty()) {
                    val targetIndex = (if (feed.news != null) 1 else 0) + merged.lastIndex
                    _events.tryEmit(GlobalChatEvent.ScrollToIndex(targetIndex, animate = false))
                }
                markReadIfLoggedIn(merged)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(errorMsg = err.toUserMessage())
                }
            }
        _uiState.update { it.copy(loading = false, refreshing = false) }
    }

    private suspend fun pollNew() {
        val current = _uiState.value
        if (!accountEnabled || current.loading) return
        val high = highestIdOf(current.messages)
        val res = runSuspendCatching { UserApi.chatData(highestId = high) }
        res.onSuccess { feed ->
            _uiState.update { state ->
                state.copy(
                    refreshMs = feed.refreshMs,
                    newsBanner = feed.news ?: state.newsBanner,
                )
            }
            if (feed.messages.isNotEmpty() || feed.updates.isNotEmpty()) {
                val latest = _uiState.value
                val prevMessages = latest.messages
                val prevLastIndex = prevMessages.lastIndex
                val prevCount = prevMessages.size
                val merged =
                    withContext(Dispatchers.Default) {
                        mergeMessages(prevMessages, feed.messages, feed.updates)
                    }
                if (merged != prevMessages) {
                    _uiState.update { it.copy(messages = merged) }
                }
                if (merged.size > prevCount && merged.isNotEmpty()) {
                    val targetIndex = (if (_uiState.value.newsBanner != null) 1 else 0) + merged.lastIndex
                    _events.tryEmit(
                        GlobalChatEvent.NewMessagesArrived(
                            prevLastIndex = prevLastIndex,
                            targetIndex = targetIndex,
                        ),
                    )
                }
                markReadIfLoggedIn(merged)
            }
        }
    }

    fun loadOlder() {
        val current = _uiState.value
        if (current.loadingOlder || !current.hasMoreOlder || current.messages.isEmpty()) return
        val low = lowestIdOf(current.messages) ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(loadingOlder = true, loadOlderError = false) }
            val res = runSuspendCatching { UserApi.chatData(lowestId = low) }
            res
                .onSuccess { feed ->
                    if (feed.messages.isEmpty()) {
                        _uiState.update { it.copy(hasMoreOlder = false) }
                    } else {
                        val existing = _uiState.value.messages
                        val prevCount = existing.size
                        val merged =
                            withContext(Dispatchers.Default) {
                                mergeMessages(feed.messages, existing, feed.updates)
                            }
                        if (merged.size == prevCount) {
                            _uiState.update { it.copy(hasMoreOlder = false) }
                        } else {
                            _uiState.update { it.copy(messages = merged) }
                        }
                    }
                }.onFailure {
                    _uiState.update { it.copy(loadOlderError = true) }
                }
            _uiState.update { it.copy(loadingOlder = false) }
        }
    }

    fun jumpToMessage(messageId: String) {
        if (messageId.isBlank()) return
        jumpJob?.cancel()
        if (_uiState.value.messages.any { it.id == messageId }) {
            _events.tryEmit(GlobalChatEvent.JumpToMessage(messageId))
            return
        }
        jumpJob =
            viewModelScope.launch {
                val maxPages = 5
                var pagesLoaded = 0
                try {
                    while (isActive && pagesLoaded < maxPages) {
                        val current = _uiState.value
                        if (current.messages.any { it.id == messageId }) {
                            _events.tryEmit(GlobalChatEvent.JumpToMessage(messageId))
                            return@launch
                        }
                        if (current.loadingOlder || !current.hasMoreOlder || current.messages.isEmpty()) break
                        val low = lowestIdOf(current.messages) ?: break
                        _uiState.update { it.copy(loadingOlder = true, loadOlderError = false) }
                        val res = runSuspendCatching { UserApi.chatData(lowestId = low) }
                        var shouldContinue = false
                        res
                            .onSuccess { feed ->
                                if (feed.messages.isEmpty()) {
                                    _uiState.update { it.copy(hasMoreOlder = false) }
                                } else {
                                    val existing = _uiState.value.messages
                                    val prevCount = existing.size
                                    val merged =
                                        withContext(Dispatchers.Default) {
                                            mergeMessages(feed.messages, existing, feed.updates)
                                        }
                                    if (merged.size == prevCount) {
                                        _uiState.update { it.copy(hasMoreOlder = false) }
                                    } else {
                                        _uiState.update { it.copy(messages = merged) }
                                        shouldContinue = true
                                    }
                                }
                            }.onFailure {
                                _uiState.update { it.copy(loadOlderError = true) }
                            }
                        _uiState.update { it.copy(loadingOlder = false) }
                        if (_uiState.value.messages.any { it.id == messageId }) {
                            _events.tryEmit(GlobalChatEvent.JumpToMessage(messageId))
                            return@launch
                        }
                        if (!shouldContinue) break
                        pagesLoaded++
                    }
                } finally {
                    _uiState.update { it.copy(loadingOlder = false) }
                }
            }
    }

    fun setReplyTarget(target: GlobalChatMessage?) {
        _uiState.update { it.copy(replyTarget = target) }
    }

    fun setAttachedImage(
        name: String,
        bytes: ByteArray,
    ) {
        attachedImageBytes = bytes
        _uiState.update { it.copy(attachedImageName = name, hasAttachedImage = true) }
    }

    fun clearAttachedImage() {
        attachedImageBytes = null
        _uiState.update { it.copy(attachedImageName = null, hasAttachedImage = false) }
    }

    fun submitMessage(text: String) {
        val current = _uiState.value
        val imgBytes = attachedImageBytes
        val imgName = current.attachedImageName
        if (current.sending || (text.isBlank() && imgBytes == null)) {
            if (text.isNotBlank()) _events.tryEmit(GlobalChatEvent.RestoreDraft(text))
            return
        }
        val replyTarget = current.replyTarget
        val replyId = replyTarget?.id?.takeIf { it.isNotBlank() }
        attachedImageBytes = null
        _uiState.update {
            it.copy(
                sending = true,
                replyTarget = null,
                attachedImageName = null,
                hasAttachedImage = false,
            )
        }
        viewModelScope.launch {
            val res =
                runSuspendCatching {
                    UserApi.chatSend(
                        text = text,
                        replyToId = replyId,
                        imageFileName = imgName,
                        imageBytes = imgBytes,
                    )
                }
            res
                .onSuccess {
                    pollNew()
                    val latest = _uiState.value
                    markReadIfLoggedIn(latest.messages, hasSentMessage = true)
                    if (latest.messages.isNotEmpty()) {
                        val targetIndex = (if (latest.newsBanner != null) 1 else 0) + latest.messages.lastIndex
                        _events.tryEmit(GlobalChatEvent.ScrollToIndex(targetIndex, animate = true))
                    }
                }.onFailure { err ->
                    if (imgBytes != null && attachedImageBytes == null) {
                        attachedImageBytes = imgBytes
                    }
                    _uiState.update { state ->
                        state.copy(
                            replyTarget = state.replyTarget ?: replyTarget,
                            attachedImageName = if (!state.hasAttachedImage &&
                                imgBytes != null
                            ) {
                                imgName
                            } else {
                                state.attachedImageName
                            },
                            hasAttachedImage = state.hasAttachedImage || imgBytes != null,
                        )
                    }
                    if (text.isNotBlank()) {
                        _events.tryEmit(GlobalChatEvent.RestoreDraft(text))
                    }
                    _events.tryEmit(
                        GlobalChatEvent.ShowSnackbar(
                            err.toUserMessage(),
                        ),
                    )
                }
            _uiState.update { it.copy(sending = false) }
        }
    }

    fun editMessage(
        item: GlobalChatMessage,
        newText: String,
        onComplete: () -> Unit,
    ) {
        val chatId = item.id?.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(actionBusy = true) }
            val res = runSuspendCatching { UserApi.chatEdit(chatId = chatId, text = newText) }
            res
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(
                            messages =
                                state.messages.map {
                                    if (it.id == chatId) {
                                        it.copy(text = newText, time_updated = "1")
                                    } else {
                                        it
                                    }
                                },
                        )
                    }
                    onComplete()
                    _events.tryEmit(GlobalChatEvent.ShowSnackbar(AppStrings.get(R.string.global_chat_updated)))
                }.onFailure { err ->
                    _events.tryEmit(
                        GlobalChatEvent.ShowSnackbar(
                            err.toUserMessage(),
                        ),
                    )
                }
            _uiState.update { it.copy(actionBusy = false) }
        }
    }

    fun deleteMessage(
        item: GlobalChatMessage,
        onComplete: () -> Unit,
    ) {
        val chatId = item.id?.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(actionBusy = true) }
            val res = runSuspendCatching { UserApi.chatDelete(chatId) }
            res
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(messages = state.messages.filterNot { it.id == chatId })
                    }
                    onComplete()
                    _events.tryEmit(GlobalChatEvent.ShowSnackbar(AppStrings.get(R.string.global_chat_deleted)))
                }.onFailure { err ->
                    _events.tryEmit(
                        GlobalChatEvent.ShowSnackbar(
                            err.toUserMessage(),
                        ),
                    )
                }
            _uiState.update { it.copy(actionBusy = false) }
        }
    }

    fun reportMessage(
        item: GlobalChatMessage,
        onComplete: () -> Unit,
    ) {
        val chatId = item.id?.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(actionBusy = true) }
            val res = runSuspendCatching { UserApi.chatReport(chatId) }
            res
                .onSuccess {
                    onComplete()
                    _events.tryEmit(GlobalChatEvent.ShowSnackbar(AppStrings.get(R.string.global_chat_reported)))
                }.onFailure { err ->
                    _events.tryEmit(
                        GlobalChatEvent.ShowSnackbar(
                            err.toUserMessage(),
                        ),
                    )
                }
            _uiState.update { it.copy(actionBusy = false) }
        }
    }

    fun logout() {
        viewModelScope.launch {
            UserApi.logout()
        }
    }

    private fun markReadIfLoggedIn(
        list: List<GlobalChatMessage>,
        hasSentMessage: Boolean = false,
    ) {
        val session = UserSession.user.value
        if (session?.isAuthenticated != true) return
        val myUserId = session.id?.takeIf { it.isNotBlank() }
        DiscussionNotificationService.markGlobalChatRead(
            highestId = highestIdOf(list),
            ownMessageIds = list.filter { myUserId != null && it.id_user == myUserId }.mapNotNull { it.id },
            hasSentMessage = hasSentMessage,
        )
    }

    private fun mergeMessages(
        existing: List<GlobalChatMessage>,
        incoming: List<GlobalChatMessage>,
        updates: List<GlobalChatMessage> = emptyList(),
    ): List<GlobalChatMessage> {
        val byId = LinkedHashMap<String, GlobalChatMessage>(existing.size + incoming.size)
        var fallbackKey = 0
        for (m in existing) {
            val k = m.id?.takeIf { it.isNotBlank() } ?: "local_${fallbackKey++}"
            byId[k] = m
        }
        for (m in incoming) {
            val k = m.id?.takeIf { it.isNotBlank() } ?: "local_${fallbackKey++}"
            byId[k] = m
        }
        for (u in updates) {
            val k = u.id?.takeIf { it.isNotBlank() } ?: continue
            if (byId.containsKey(k)) {
                byId[k] = u
            }
        }
        return byId.values.sortedBy { it.id?.toLongOrNull() ?: Long.MAX_VALUE }
    }

    private fun highestIdOf(list: List<GlobalChatMessage>): String? =
        list.mapNotNull { it.id?.toLongOrNull() }.maxOrNull()?.toString()
            ?: list.lastOrNull()?.id?.takeIf { it.isNotBlank() }

    private fun lowestIdOf(list: List<GlobalChatMessage>): String? =
        list.mapNotNull { it.id?.toLongOrNull() }.minOrNull()?.toString()
            ?: list.firstOrNull()?.id?.takeIf { it.isNotBlank() }
}
