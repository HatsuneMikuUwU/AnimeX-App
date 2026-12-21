package com.uwu.animex.ui.viewmodel

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.uwu.animex.R
import com.uwu.animex.core.notification.AdminFcmConfig
import com.uwu.animex.core.notification.AdminFcmSender
import com.uwu.animex.core.notification.AdminNotifyPayload
import com.uwu.animex.core.notification.AdminNotifyType
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class AdminNotifyUi(
    val config: AdminFcmConfig,
    val hasVault: Boolean = AdminFcmSender.hasEmbeddedVault(),
    val unlocking: Boolean = false,
    val sending: Boolean = false,
    val selectedType: AdminNotifyType = AdminNotifyType.DEV_ANNOUNCEMENT,
)

class AdminNotifyViewModel(
    private val appContext: Context,
) : ViewModel() {
    private val _ui =
        MutableStateFlow(
            AdminNotifyUi(
                config = AdminFcmSender.loadConfig(appContext),
            ),
        )
    val ui: StateFlow<AdminNotifyUi> = _ui.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun selectType(type: AdminNotifyType) {
        _ui.update { it.copy(selectedType = type) }
    }

    fun unlock(
        rawCode: String,
        onUnlocked: () -> Unit,
    ) {
        val code = rawCode.trim()
        if (code.isEmpty() || _ui.value.unlocking) return
        _ui.update { it.copy(unlocking = true) }
        viewModelScope.launch {
            val res = AdminFcmSender.unlockVault(appContext, code)
            res.fold(
                onSuccess = { saved ->
                    _ui.update { it.copy(config = saved, unlocking = false) }
                    onUnlocked()
                    _messages.tryEmit(appContext.getString(R.string.admin_notify_unlocked_ok))
                },
                onFailure = { err ->
                    _ui.update { it.copy(unlocking = false) }
                    _messages.tryEmit(
                        err.message ?: appContext.getString(R.string.admin_notify_unlock_failed),
                    )
                },
            )
        }
    }

    fun lock() {
        AdminFcmSender.lock(appContext)
        _ui.update { it.copy(config = AdminFcmSender.loadConfig(appContext)) }
        _messages.tryEmit(appContext.getString(R.string.admin_notify_locked_ok))
    }

    fun send(
        title: String,
        body: String,
        url: String,
        version: String,
    ) {
        val cur = _ui.value
        if (cur.sending || !cur.config.isConfigured) return
        val type = cur.selectedType
        _ui.update { it.copy(sending = true) }
        viewModelScope.launch {
            val payload =
                AdminNotifyPayload(
                    type = type,
                    title = title,
                    body = body,
                    url = url,
                    version = version,
                )
            val result = AdminFcmSender.send(appContext, payload)
            _ui.update { it.copy(sending = false) }
            result.fold(
                onSuccess = {
                    _messages.tryEmit(appContext.getString(R.string.admin_notify_sent_ok, type.topic))
                },
                onFailure = { err ->
                    _messages.tryEmit(
                        err.message ?: appContext.getString(R.string.settings_unknown_error),
                    )
                },
            )
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    AdminNotifyViewModel(context.applicationContext)
                }
            }
    }
}
