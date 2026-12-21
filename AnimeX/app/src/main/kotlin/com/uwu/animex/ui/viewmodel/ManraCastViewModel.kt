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
import com.uwu.animex.data.manra.ManraCastComment
import com.uwu.animex.data.manra.ManraCastGalleryItem
import com.uwu.animex.data.manra.ManraCastPanel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ManraCastUi(
    val panel: ManraCastPanel? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val likeBusy: Boolean = false,
    val isShy: Boolean = false,
    val speechText: String = "",
    val gallerySort: String = "newest",
    val galleryItems: List<ManraCastGalleryItem> = emptyList(),
    val galleryHasMore: Boolean = false,
    val galleryLoading: Boolean = true,
    val galleryLoadingMore: Boolean = false,
    val galleryUploading: Boolean = false,
    val galleryError: String? = null,
    val commentItems: List<ManraCastComment> = emptyList(),
    val commentHasMore: Boolean = false,
    val commentLoading: Boolean = true,
    val commentLoadingMore: Boolean = false,
    val commentSending: Boolean = false,
    val commentError: String? = null,
)

class ManraCastViewModel(
    private val castId: String,
    private val initialNpcId: String = "",
) : ViewModel() {
    private val initialPanel = ManraApi.peekCastPanel(castId)
    private val _ui =
        MutableStateFlow(
            ManraCastUi(
                panel = initialPanel,
                loading = initialPanel == null,
                speechText = initialPanel?.greeting.orEmpty(),
            ),
        )
    val ui: StateFlow<ManraCastUi> = _ui.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _commentSent = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val commentSent: SharedFlow<Unit> = _commentSent.asSharedFlow()

    private var galleryPage = 1
    private var commentPage = 1
    private var shyJob: Job? = null

    fun loadPanel() {
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, error = null) }
            runSuspendCatching { ManraApi.castPanel(castId) }
                .onSuccess { fetched ->
                    _ui.update { cur ->
                        cur.copy(
                            panel = fetched,
                            loading = false,
                            error = null,
                            speechText = cur.speechText.ifBlank { fetched.greeting },
                        )
                    }
                }.onFailure { err ->
                    _ui.update {
                        it.copy(
                            loading = false,
                            error = err.message ?: AppStrings.get(R.string.str_manra_cast_load_failed),
                        )
                    }
                }
        }
    }

    fun triggerShy() {
        shyJob?.cancel()
        _ui.update { it.copy(isShy = true) }
        shyJob =
            viewModelScope.launch {
                delay(2200L)
                _ui.update { it.copy(isShy = false) }
            }
    }

    fun setSpeechText(text: String) {
        if (text.isNotBlank()) _ui.update { it.copy(speechText = text) }
    }

    fun toggleLike() {
        val state = _ui.value
        val current = state.panel ?: return
        val npcId = current.npcId.ifBlank { initialNpcId }
        if (npcId.isBlank() || state.likeBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(likeBusy = true) }
            runSuspendCatching { ManraApi.toggleCastLike(npcId) }
                .onSuccess { (liked, likes) ->
                    val nextLikes = likes ?: (current.likes + if (liked) 1 else -1).coerceAtLeast(0)
                    val reaction = if (liked) current.lineLike else current.lineUnlike
                    _ui.update { cur ->
                        cur.copy(
                            panel = current.copy(liked = liked, likes = nextLikes),
                            likeBusy = false,
                            speechText = reaction.ifBlank { cur.speechText },
                        )
                    }
                    if (liked) triggerShy()
                }.onFailure { err ->
                    _ui.update { it.copy(likeBusy = false) }
                    _messages.tryEmit(err.message ?: AppStrings.get(R.string.str_manra_cast_like_failed))
                }
        }
    }

    fun setGallerySort(sort: String) {
        if (_ui.value.gallerySort == sort && _ui.value.galleryItems.isNotEmpty()) return
        _ui.update { it.copy(gallerySort = sort) }
        loadGallery(reset = true, targetSort = sort)
    }

    fun loadGallery(
        reset: Boolean,
        targetSort: String = _ui.value.gallerySort,
    ) {
        val cur = _ui.value
        if (!reset && (cur.galleryLoading || cur.galleryLoadingMore || !cur.galleryHasMore)) return
        viewModelScope.launch {
            _ui.update {
                if (reset) {
                    it.copy(galleryLoading = true, galleryError = null)
                } else {
                    it.copy(galleryLoadingMore = true)
                }
            }
            val nextPage = if (reset) 1 else galleryPage + 1
            runSuspendCatching { ManraApi.castGallery(castId, page = nextPage, sort = targetSort) }
                .onSuccess { res ->
                    _ui.update { state ->
                        if (reset) {
                            galleryPage = 1
                            state.copy(
                                galleryItems = res.items,
                                galleryHasMore = res.hasMore,
                                galleryLoading = false,
                                galleryLoadingMore = false,
                                galleryError = null,
                            )
                        } else {
                            val seen = state.galleryItems.mapTo(HashSet()) { it.id }
                            val added = res.items.filter { seen.add(it.id) }
                            galleryPage = nextPage
                            state.copy(
                                galleryItems = state.galleryItems + added,
                                galleryHasMore = res.hasMore && added.isNotEmpty(),
                                galleryLoading = false,
                                galleryLoadingMore = false,
                            )
                        }
                    }
                }.onFailure { err ->
                    val msg = err.message ?: AppStrings.get(R.string.str_manra_gallery_load_failed)
                    _ui.update {
                        it.copy(
                            galleryLoading = false,
                            galleryLoadingMore = false,
                            galleryError = if (reset || it.galleryItems.isEmpty()) msg else it.galleryError,
                        )
                    }
                    _messages.tryEmit(msg)
                }
        }
    }

    fun uploadGalleryImage(bytes: ByteArray) {
        if (_ui.value.galleryUploading) return
        viewModelScope.launch {
            _ui.update { it.copy(galleryUploading = true) }
            runSuspendCatching {
                ManraApi.uploadCastGallery(
                    castId = castId,
                    fileName = "fanart_${System.currentTimeMillis()}.jpg",
                    bytes = bytes,
                )
            }.onSuccess {
                _messages.tryEmit(AppStrings.get(R.string.str_manra_gallery_upload_success))
                _ui.update { it.copy(galleryUploading = false) }
                loadGallery(reset = true)
            }.onFailure { err ->
                _ui.update { it.copy(galleryUploading = false) }
                _messages.tryEmit(err.message ?: AppStrings.get(R.string.str_manra_gallery_upload_failed))
            }
        }
    }

    fun toggleGalleryUp(itemId: String) {
        viewModelScope.launch {
            runSuspendCatching { ManraApi.toggleCastGalleryUp(itemId) }
                .onSuccess { (upped, pts) ->
                    _ui.update { state ->
                        state.copy(
                            galleryItems =
                                state.galleryItems.map { cur ->
                                    if (cur.id != itemId) {
                                        cur
                                    } else {
                                        cur.copy(
                                            upped = upped,
                                            pointCount =
                                                pts ?: (cur.pointCount + if (upped) 1 else -1).coerceAtLeast(0),
                                        )
                                    }
                                },
                        )
                    }
                }
        }
    }

    fun loadComments(reset: Boolean) {
        val cur = _ui.value
        if (!reset && (cur.commentLoading || cur.commentLoadingMore || !cur.commentHasMore)) return
        viewModelScope.launch {
            _ui.update {
                if (reset) {
                    it.copy(commentLoading = true, commentError = null)
                } else {
                    it.copy(commentLoadingMore = true)
                }
            }
            val target = if (reset) 1 else commentPage + 1
            runSuspendCatching { ManraApi.castComments(castId, page = target) }
                .onSuccess { res ->
                    _ui.update { state ->
                        if (reset) {
                            commentPage = 1
                            state.copy(
                                commentItems = res.items,
                                commentHasMore = res.hasMore,
                                commentLoading = false,
                                commentLoadingMore = false,
                                commentError = null,
                            )
                        } else {
                            val seen = state.commentItems.mapTo(HashSet()) { it.id }
                            val added = res.items.filter { seen.add(it.id) }
                            commentPage = target
                            state.copy(
                                commentItems = state.commentItems + added,
                                commentHasMore = res.hasMore && added.isNotEmpty(),
                                commentLoading = false,
                                commentLoadingMore = false,
                            )
                        }
                    }
                }.onFailure { err ->
                    val empty = _ui.value.commentItems.isEmpty()
                    val msg = err.message ?: AppStrings.get(R.string.str_manra_comments_load_failed)
                    _ui.update {
                        it.copy(
                            commentLoading = false,
                            commentLoadingMore = false,
                            commentError = if (reset && empty) msg else it.commentError,
                        )
                    }
                    if (!reset || !empty) {
                        _messages.tryEmit(msg)
                    }
                }
        }
    }

    fun sendComment(
        text: String,
        onFailure: (() -> Unit)? = null,
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _ui.value.commentSending) {
            onFailure?.invoke()
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(commentSending = true) }
            runSuspendCatching { ManraApi.sendCastComment(castId, trimmed) }
                .onSuccess {
                    _ui.update { it.copy(commentSending = false) }
                    _commentSent.tryEmit(Unit)
                    loadComments(reset = true)
                }.onFailure { err ->
                    _ui.update { it.copy(commentSending = false) }
                    onFailure?.invoke()
                    _messages.tryEmit(err.message ?: AppStrings.get(R.string.str_manra_comment_send_failed))
                }
        }
    }

    companion object {
        fun factory(
            castId: String,
            initialNpcId: String = "",
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { ManraCastViewModel(castId, initialNpcId) }
            }
    }
}
