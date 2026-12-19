package com.uwu.animex.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uwu.animex.R
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.user.DefaultAccount
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class LoginUiState(
    val busy: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
    val registerBusy: Boolean = false,
    val registerError: String? = null,
    val forgetBusy: Boolean = false,
    val forgetError: String? = null,
)

class LoginViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun login(
        identity: String,
        password: String,
        onSuccess: () -> Unit,
    ) {
        if (_uiState.value.busy) return
        if (identity.isBlank() || password.isBlank()) {
            _uiState.update {
                it.copy(error = AppStrings.get(R.string.str_email_username_and_password_are_required))
            }
            return
        }
        _uiState.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                val profile = UserApi.login(identity.trim(), password)
                UserSession.save(profile)
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.toUserMessage()) }
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    fun useSharedAccount(onSuccess: () -> Unit) {
        if (_uiState.value.busy) return
        _uiState.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                UserSession.save(DefaultAccount.signIn())
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.toUserMessage()) }
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    fun register(
        username: String,
        email: String,
        password: String,
        confirmPassword: String,
        starterPokemon: String,
        onRegistered: (username: String, message: String) -> Unit,
    ) {
        if (_uiState.value.registerBusy) return
        val u = username.trim()
        val em = email.trim()
        if (u.isBlank() || em.isBlank() || password.isBlank()) {
            _uiState.update {
                it.copy(registerError = AppStrings.get(R.string.str_register_fields_required))
            }
            return
        }
        if (password != confirmPassword) {
            _uiState.update {
                it.copy(registerError = AppStrings.get(R.string.str_register_password_mismatch))
            }
            return
        }
        _uiState.update { it.copy(registerBusy = true, registerError = null) }
        viewModelScope.launch {
            try {
                val msg = UserApi.register(u, em, password, starterPokemon)
                _uiState.update { it.copy(error = null, notice = msg) }
                onRegistered(u, msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(registerError = e.toUserMessage()) }
            } finally {
                _uiState.update { it.copy(registerBusy = false) }
            }
        }
    }

    fun clearRegisterError() {
        _uiState.update { it.copy(registerError = null) }
    }

    fun forgetPassword(
        email: String,
        onSent: (message: String) -> Unit,
    ) {
        if (_uiState.value.forgetBusy) return
        val em = email.trim()
        if (em.isBlank()) {
            _uiState.update {
                it.copy(forgetError = AppStrings.get(R.string.str_forget_password_email_required))
            }
            return
        }
        _uiState.update { it.copy(forgetBusy = true, forgetError = null) }
        viewModelScope.launch {
            try {
                val msg = UserApi.forgetPassword(em)
                _uiState.update { it.copy(error = null, notice = msg) }
                onSent(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(forgetError = e.toUserMessage()) }
            } finally {
                _uiState.update { it.copy(forgetBusy = false) }
            }
        }
    }

    fun clearForgetError() {
        _uiState.update { it.copy(forgetError = null) }
    }
}
