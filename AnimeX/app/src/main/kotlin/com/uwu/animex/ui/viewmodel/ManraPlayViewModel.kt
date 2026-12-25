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
import com.uwu.animex.data.manra.ManraChapterComment
import com.uwu.animex.data.manra.ManraChoice
import com.uwu.animex.data.manra.ManraLine
import com.uwu.animex.data.manra.ManraLineType
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@Immutable
data class ManraPlayUi(
    val activeChapterIdx: Int = 0,
    val activeChapterId: String = "",
    val activeChapterTitle: String = "",
    val lines: List<ManraLine> = emptyList(),
    val lineIndex: Int = 0,
    val loading: Boolean = true,
    val choosing: Boolean = false,
    val error: String? = null,
    val finished: Boolean = false,
    val chapterLiked: Boolean = false,
    val chapterLikes: Int = 0,
    val commentCount: Int = 0,
    val likeBusy: Boolean = false,
    val lastBg: String? = null,
    val lastSprite: String? = null,
    val currentBgmUrl: String? = null,
    val commentItems: List<ManraChapterComment> = emptyList(),
    val commentLoading: Boolean = true,
    val commentLoadingMore: Boolean = false,
    val commentSending: Boolean = false,
    val reactingCommentId: String? = null,
    val commentHasMore: Boolean = false,
    val commentError: String? = null,
)

class ManraPlayViewModel(
    private val manraId: String,
    initialChapterId: String,
    initialChapterTitle: String,
    initialChapterIndex: Int,
) : ViewModel() {
    private val _ui =
        MutableStateFlow(
            ManraPlayUi(
                activeChapterIdx = initialChapterIndex,
                activeChapterId = initialChapterId,
                activeChapterTitle = initialChapterTitle,
            ),
        )
    val ui: StateFlow<ManraPlayUi> = _ui.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _commentSent = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val commentSent: SharedFlow<Unit> = _commentSent.asSharedFlow()

    private var commentPage = 1
    private var finishJob: Job? = null

    fun switchChapter(
        index: Int,
        chapterId: String,
        title: String,
        loggedIn: Boolean,
    ) {
        commentPage = 1
        _ui.update {
            it.copy(
                activeChapterIdx = index,
                activeChapterId = chapterId,
                activeChapterTitle = title,
                commentItems = emptyList(),
                commentHasMore = false,
                commentError = null,
            )
        }
        viewModelScope.launch {
            finishJob?.join()
            loadChapter(chapterId, resetStart = false, loggedIn = loggedIn)
        }
    }

    fun loadChapter(
        chId: String = _ui.value.activeChapterId,
        resetStart: Boolean,
        loggedIn: Boolean,
    ) {
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    loading = true,
                    error = null,
                    finished = false,
                    lastBg = null,
                    lastSprite = null,
                    currentBgmUrl = null,
                )
            }
            val (playResult, progress) =
                coroutineScope {
                    val progJob =
                        if (!resetStart && loggedIn) {
                            async {
                                withTimeoutOrNull(1_500L) {
                                    runSuspendCatching { ManraApi.getProgress(manraId) }.getOrNull()
                                }
                            }
                        } else {
                            null
                        }
                    val playRes = runSuspendCatching { ManraApi.playChapter(chId) }
                    val prog =
                        if (playRes.isSuccess) {
                            progJob?.await()
                        } else {
                            progJob?.cancel()
                            null
                        }
                    playRes to prog
                }
            playResult
                .onSuccess { playData ->
                    var startIdx = 0
                    if (progress != null &&
                        playData.lines.isNotEmpty() &&
                        (progress.chapterId.isBlank() || progress.chapterId == chId)
                    ) {
                        val byId =
                            progress.lastLineId.takeIf { it.isNotBlank() }?.let { lid ->
                                playData.lines.indexOfFirst { it.id == lid }
                            } ?: -1
                        val bySeq =
                            if (byId < 0 && progress.lastLineSequence > 0) {
                                playData.lines.indexOfFirst { it.sequence >= progress.lastLineSequence }
                            } else {
                                -1
                            }
                        val resolved = if (byId >= 0) byId else bySeq
                        if (resolved in playData.lines.indices) startIdx = resolved
                    }
                    val (stageBg, stageSprite, stageBgm) = resolveStageState(playData.lines, startIdx)
                    _ui.update { cur ->
                        cur.copy(
                            lines = playData.lines,
                            lineIndex = startIdx,
                            chapterLiked = playData.chapterLiked,
                            chapterLikes = playData.chapterLikes,
                            commentCount = playData.commentCount,
                            loading = false,
                            error = null,
                            lastBg = stageBg,
                            currentBgmUrl = stageBgm,
                            lastSprite = stageSprite,
                        )
                    }
                    launch { runSuspendCatching { ManraApi.recordChapterView(chId) } }
                }.onFailure { err ->
                    _ui.update {
                        it.copy(
                            loading = false,
                            error = err.message ?: AppStrings.get(R.string.str_manra_chapter_load_failed),
                        )
                    }
                }
        }
    }

    fun onLineChanged(loggedIn: Boolean) {
        val state = _ui.value
        val line = state.lines.getOrNull(state.lineIndex) ?: return
        _ui.update { cur ->
            cur.copy(
                lastBg = line.imageBgUrl?.takeIf { it.isNotBlank() } ?: cur.lastBg,
                currentBgmUrl = line.soundBgUrl?.takeIf { it.isNotBlank() } ?: cur.currentBgmUrl,
                lastSprite = resolveSprite(line, fallback = cur.lastSprite),
            )
        }
        val shouldSave = state.lineIndex == 0 || state.lineIndex % 5 == 0 || state.lineIndex == state.lines.lastIndex
        if (loggedIn && line.id.isNotBlank() && shouldSave) {
            viewModelScope.launch {
                runSuspendCatching {
                    ManraApi.saveProgress(
                        manraId = manraId,
                        chapterId = state.activeChapterId,
                        lineId = line.id,
                        sequence = line.sequence,
                    )
                }
            }
        }
    }

    fun finishCurrentChapter(loggedIn: Boolean) {
        val state = _ui.value
        _ui.update { it.copy(finished = true) }
        val last = state.lines.lastOrNull()
        if (loggedIn && last != null && last.id.isNotBlank()) {
            finishJob =
                viewModelScope.launch {
                    withContext(NonCancellable) {
                        val _ =
                            runSuspendCatching {
                                ManraApi.finishChapter(
                                    manraId = manraId,
                                    chapterId = state.activeChapterId,
                                    lineId = last.id,
                                    sequence = last.sequence,
                                )
                            }
                    }
                }
        }
    }

    fun advanceLine(loggedIn: Boolean) {
        val state = _ui.value
        if (state.lines.isEmpty() || state.choosing || state.finished) return
        if (state.lineIndex < state.lines.lastIndex) {
            _ui.update { it.copy(lineIndex = it.lineIndex + 1) }
        } else {
            finishCurrentChapter(loggedIn)
        }
    }

    fun previousLine() {
        _ui.update { cur ->
            val prevIdx = (cur.lineIndex - 1).coerceAtLeast(0)
            val (stageBg, stageSprite, stageBgm) = resolveStageState(cur.lines, prevIdx)
            cur.copy(
                lineIndex = prevIdx,
                lastBg = stageBg,
                lastSprite = stageSprite,
                currentBgmUrl = stageBgm,
            )
        }
    }

    fun replayChapter() {
        _ui.update { cur ->
            val (stageBg, stageSprite, stageBgm) = resolveStageState(cur.lines, 0)
            cur.copy(
                finished = false,
                lineIndex = 0,
                lastBg = stageBg,
                lastSprite = stageSprite,
                currentBgmUrl = stageBgm,
            )
        }
    }

    fun submitChoice(
        choice: ManraChoice,
        loggedIn: Boolean,
    ) {
        val state = _ui.value
        val line = state.lines.getOrNull(state.lineIndex) ?: return
        if (state.choosing) return
        viewModelScope.launch {
            _ui.update { it.copy(choosing = true) }
            runSuspendCatching {
                ManraApi.chooseLine(
                    manraId = manraId,
                    chapterId = state.activeChapterId,
                    lineId = line.id,
                    choiceId = choice.id,
                )
            }.onSuccess { appended ->
                if (appended.isNotEmpty()) {
                    val before = state.lines.take(state.lineIndex + 1)
                    val existingIds = before.mapTo(HashSet()) { it.id }
                    val fresh = appended.filter { it.id.isBlank() || existingIds.add(it.id) }
                    if (fresh.isNotEmpty()) {
                        _ui.update {
                            it.copy(
                                lines = before + fresh,
                                lineIndex = state.lineIndex + 1,
                                choosing = false,
                            )
                        }
                    } else {
                        _ui.update { it.copy(choosing = false) }
                        advanceLine(loggedIn)
                    }
                } else {
                    _ui.update { it.copy(choosing = false) }
                    advanceLine(loggedIn)
                }
            }.onFailure { err ->
                _ui.update { it.copy(choosing = false) }
                _messages.tryEmit(err.message ?: AppStrings.get(R.string.str_manra_choice_send_failed))
            }
        }
    }

    fun toggleChapterLike() {
        val state = _ui.value
        if (state.likeBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(likeBusy = true) }
            runSuspendCatching { ManraApi.toggleChapterLike(state.activeChapterId) }
                .onSuccess { (liked, count) ->
                    _ui.update { cur ->
                        cur.copy(
                            chapterLiked = liked,
                            chapterLikes = count ?: (cur.chapterLikes + if (liked) 1 else -1).coerceAtLeast(0),
                            likeBusy = false,
                        )
                    }
                }.onFailure { err ->
                    _ui.update { it.copy(likeBusy = false) }
                    _messages.tryEmit(err.message ?: AppStrings.get(R.string.str_manra_chapter_like_failed))
                }
        }
    }

    fun loadComments(reset: Boolean) {
        val cur = _ui.value
        if (!reset && (cur.commentLoading || cur.commentLoadingMore || !cur.commentHasMore)) return
        val chId = cur.activeChapterId
        viewModelScope.launch {
            _ui.update {
                if (reset) {
                    it.copy(commentLoading = true, commentError = null)
                } else {
                    it.copy(commentLoadingMore = true)
                }
            }
            val targetPage = if (reset) 1 else commentPage + 1
            runSuspendCatching { ManraApi.chapterComments(chId, page = targetPage) }
                .onSuccess { res ->
                    _ui.update { state ->
                        if (reset) {
                            commentPage = 1
                            state.copy(
                                commentItems = res.items,
                                commentHasMore = res.hasMore,
                                commentCount = res.items.size.coerceAtLeast(state.commentCount),
                                commentLoading = false,
                                commentLoadingMore = false,
                                commentError = null,
                            )
                        } else {
                            val seen = state.commentItems.mapTo(HashSet()) { it.id }
                            val added = res.items.filter { seen.add(it.id) }
                            val merged = state.commentItems + added
                            commentPage = targetPage
                            state.copy(
                                commentItems = merged,
                                commentHasMore = res.hasMore && added.isNotEmpty(),
                                commentCount = merged.size.coerceAtLeast(state.commentCount),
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
                            commentError = if (empty) msg else it.commentError,
                        )
                    }
                    if (!empty) {
                        _messages.tryEmit(msg)
                    }
                }
        }
    }

    fun sendComment(
        text: String,
        onFailure: (() -> Unit)? = null,
    ) {
        val state = _ui.value
        if (state.commentSending) {
            onFailure?.invoke()
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(commentSending = true) }
            runSuspendCatching { ManraApi.sendChapterComment(state.activeChapterId, text) }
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

    fun reactComment(
        item: ManraChapterComment,
        reaction: String,
    ) {
        if (_ui.value.reactingCommentId != null) return
        val isLike =
            when (reaction) {
                "Y" -> true
                "N" -> false
                else -> item.liked
            }
        viewModelScope.launch {
            _ui.update { it.copy(reactingCommentId = item.id) }
            runSuspendCatching {
                ManraApi.reactChapterComment(
                    commentId = item.id,
                    like = isLike,
                    current = item,
                )
            }.onSuccess { updated ->
                _ui.update { state ->
                    state.copy(
                        commentItems =
                            state.commentItems.map { existing ->
                                if (existing.id == updated.id) updated else existing
                            },
                        reactingCommentId = null,
                    )
                }
            }.onFailure { err ->
                _ui.update { it.copy(reactingCommentId = null) }
                _messages.tryEmit(err.message ?: AppStrings.get(R.string.str_manra_comment_react_failed))
            }
        }
    }

    private fun resolveStageState(
        lines: List<ManraLine>,
        targetIndex: Int,
    ): Triple<String?, String?, String?> {
        if (lines.isEmpty() || targetIndex !in lines.indices) return Triple(null, null, null)
        var bg: String? = null
        var sprite: String? = null
        var bgm: String? = null
        for (i in 0..targetIndex) {
            val line = lines[i]
            line.imageBgUrl?.takeIf { it.isNotBlank() }?.let { bg = it }
            line.soundBgUrl?.takeIf { it.isNotBlank() }?.let { bgm = it }
            sprite = resolveSprite(line, fallback = sprite)
        }
        return Triple(bg, sprite, bgm)
    }

    private fun resolveSprite(
        line: ManraLine?,
        fallback: String?,
    ): String? {
        if (line == null) return fallback
        return when (line.type) {
            ManraLineType.NPC_DIALOG, ManraLineType.NPC_ACTION, ManraLineType.NPC_ONLY ->
                line.imageNpcUrl?.takeIf { it.isNotBlank() } ?: fallback
            ManraLineType.BG_ONLY, ManraLineType.VIDEO_SHORT -> null
            else -> if (!line.imageNpcUrl.isNullOrBlank()) line.imageNpcUrl else null
        }
    }

    companion object {
        fun factory(
            manraId: String,
            initialChapterId: String,
            initialChapterTitle: String,
            initialChapterIndex: Int,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    ManraPlayViewModel(
                        manraId = manraId,
                        initialChapterId = initialChapterId,
                        initialChapterTitle = initialChapterTitle,
                        initialChapterIndex = initialChapterIndex,
                    )
                }
            }
    }
}
