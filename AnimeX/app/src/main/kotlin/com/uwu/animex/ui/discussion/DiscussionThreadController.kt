package com.uwu.animex.ui.discussion

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.ui.viewmodel.DiscussionViewModel

@Stable
internal class ThreadState {
    var expanded by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var replies by mutableStateOf<List<UserApi.Discussion>>(emptyList())
}

internal data class ReplyTarget(
    val parent: UserApi.Discussion,
    val username: String,
    val snippet: String,
    val mention: Boolean,
)

internal class DiscussionThreadController(
    private val viewModel: DiscussionViewModel,
    private val getDraft: () -> String,
    private val setDraft: (String) -> Unit,
) {
    private val threads = HashMap<String, ThreadState>()
    var replyTarget by mutableStateOf<ReplyTarget?>(null)

    fun threadOf(id: String): ThreadState = threads.getOrPut(id) { ThreadState() }

    fun loadThread(
        parent: UserApi.Discussion,
        thread: ThreadState,
        onLoaded: (() -> Unit)? = null,
    ) {
        thread.expanded = true
        thread.loading = true
        viewModel.loadReplies(parent) { loaded ->
            thread.replies = loaded
            thread.loading = false
            onLoaded?.invoke()
        }
    }

    fun toggleThread(parent: UserApi.Discussion) {
        val id = parent.id?.takeIf(String::isNotBlank) ?: return
        val thread = threadOf(id)
        if (thread.expanded) thread.expanded = false else loadThread(parent, thread)
    }

    fun startReply(target: ReplyTarget) {
        replyTarget = target
        if (target.mention && getDraft().isBlank()) setDraft("@${target.username} ")
    }

    fun cancelReply() {
        val target = replyTarget ?: return
        if (getDraft().trim() == "@${target.username}") setDraft("")
        replyTarget = null
    }
}
