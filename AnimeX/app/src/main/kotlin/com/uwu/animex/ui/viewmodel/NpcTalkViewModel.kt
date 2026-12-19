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
import com.uwu.animex.data.user.NpcTalkChoice
import com.uwu.animex.data.user.NpcTalkLine
import com.uwu.animex.data.user.NpcTalkSession
import com.uwu.animex.data.user.UserApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class NpcTalkUi(
    val loading: Boolean = true,
    val sending: Boolean = false,
    val error: String? = null,
    val session: NpcTalkSession? = null,
    val lineIndex: Int = 0,
    val lastBg: String? = null,
    val lastSprite: String? = null,
    val pendingPlayerText: String? = null,
)

class NpcTalkViewModel(
    private val npcId: String,
) : ViewModel() {
    private val _ui = MutableStateFlow(NpcTalkUi())
    val ui: StateFlow<NpcTalkUi> = _ui.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun initTalk(loggedIn: Boolean) {
        if (!loggedIn) {
            _ui.update { it.copy(loading = false) }
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, error = null) }
            runSuspendCatching { UserApi.npcTalkInit(npcId) }
                .onSuccess { next ->
                    val first = next.lines.firstOrNull()
                    _ui.update { cur ->
                        cur.copy(
                            loading = false,
                            error = null,
                            session = next,
                            lineIndex = 0,
                            lastBg = first?.imageBg?.takeIf { it.isNotBlank() } ?: cur.lastBg,
                            lastSprite = resolveSprite(first),
                        )
                    }
                }.onFailure { err ->
                    _ui.update {
                        it.copy(
                            loading = false,
                            error = err.message ?: AppStrings.get(R.string.str_char_talk_start_failed),
                        )
                    }
                }
        }
    }

    fun submitChoice(choice: NpcTalkChoice) {
        val current = _ui.value.session ?: return
        if (_ui.value.sending) return
        val spoken = choice.text.ifBlank { choice.flag }
        viewModelScope.launch {
            _ui.update { it.copy(sending = true, pendingPlayerText = spoken) }
            runSuspendCatching {
                UserApi.npcTalkChoose(
                    npcId = npcId,
                    eventId = current.eventId,
                    flag = choice.flag,
                    current = current,
                )
            }.onSuccess { next ->
                val first = next.lines.firstOrNull()
                _ui.update { cur ->
                    cur.copy(
                        sending = false,
                        session = next,
                        lineIndex = 0,
                        pendingPlayerText = null,
                        lastBg = first?.imageBg?.takeIf { it.isNotBlank() } ?: cur.lastBg,
                        lastSprite = resolveSprite(first),
                    )
                }
            }.onFailure { err ->
                _ui.update { it.copy(sending = false, pendingPlayerText = null) }
                _messages.tryEmit(err.message ?: AppStrings.get(R.string.str_manra_choice_send_failed))
            }
        }
    }

    fun submitMessage(text: String) {
        val current = _ui.value.session ?: return
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _ui.value.sending) return
        viewModelScope.launch {
            _ui.update { it.copy(sending = true, pendingPlayerText = trimmed) }
            runSuspendCatching {
                UserApi.npcTalkSend(
                    npcId = npcId,
                    eventId = current.eventId,
                    text = trimmed,
                    current = current,
                )
            }.onSuccess { next ->
                val first = next.lines.firstOrNull()
                _ui.update { cur ->
                    cur.copy(
                        sending = false,
                        session = next,
                        lineIndex = 0,
                        pendingPlayerText = null,
                        lastBg = first?.imageBg?.takeIf { it.isNotBlank() } ?: cur.lastBg,
                        lastSprite = resolveSprite(first),
                    )
                }
            }.onFailure { err ->
                _ui.update { it.copy(sending = false, pendingPlayerText = null) }
                _messages.tryEmit(err.message ?: AppStrings.get(R.string.str_char_talk_send_failed))
            }
        }
    }

    fun advanceLine() {
        _ui.update { cur ->
            val lines = cur.session?.lines.orEmpty()
            if (cur.lineIndex < lines.lastIndex) {
                val nextIdx = cur.lineIndex + 1
                val line = lines.getOrNull(nextIdx)
                cur.copy(
                    lineIndex = nextIdx,
                    lastBg = line?.imageBg?.takeIf { it.isNotBlank() } ?: cur.lastBg,
                    lastSprite = resolveSprite(line, fallback = cur.lastSprite),
                )
            } else {
                cur
            }
        }
    }

    private fun resolveSprite(
        line: NpcTalkLine?,
        fallback: String? = null,
    ): String? {
        if (line == null) return fallback
        return when (line.type) {
            "NPC_DIALOG", "NPC_ACTION", "NPC_ONLY" -> line.npcImage?.takeIf { it.isNotBlank() } ?: fallback
            else -> null
        }
    }

    companion object {
        fun factory(npcId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { NpcTalkViewModel(npcId) }
            }
    }
}
