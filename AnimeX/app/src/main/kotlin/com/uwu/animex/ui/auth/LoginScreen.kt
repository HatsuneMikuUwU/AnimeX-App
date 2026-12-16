package com.uwu.animex.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.user.DefaultAccount
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.RotatingCookieFrame
import com.uwu.animex.ui.common.ShapedIconBadge
import com.uwu.animex.ui.common.SheetItemSurface
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoginScreen(
    onBack: () -> Unit,
    onLoggedIn: () -> Unit,
    onGoogleLogin: () -> Unit = {},
) {
    val identityState = rememberTextFieldState()
    val passwordState = rememberTextFieldState()
    var showPass by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var showRegisterDialog by remember { mutableStateOf(false) }
    var showForgetDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()

    fun doLogin() {
        val identity = identityState.text.toString()
        val password = passwordState.text.toString()
        if (identity.isBlank() || password.isBlank()) {
            error = AppStrings.get(R.string.str_email_username_and_password_are_required)
            return
        }
        busy = true
        error = null
        scope.launch {
            try {
                val profile = UserApi.login(identity.trim(), password)
                UserSession.save(profile)
                onLoggedIn()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.toUserMessage()
            } finally {
                busy = false
            }
        }
    }

    fun useSharedAccount() {
        busy = true
        error = null
        scope.launch {
            try {
                UserSession.save(DefaultAccount.signIn())
                onLoggedIn()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.toUserMessage()
            } finally {
                busy = false
            }
        }
    }

    Scaffold(
        containerColor = screenContainerColor(),
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        AppStrings.get(R.string.str_log_in),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
    ) { pad ->
        BlurContentBox(pad, backdrop, contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(16.dp + LocalTopInset.current))
                RotatingCookieFrame(frameSize = 144.dp, innerSize = 96.dp) {
                    Icon(
                        Icons.Outlined.AccountCircle,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                        tint = cs.onPrimary,
                    )
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    AppStrings.get(R.string.str_log_in_to_account),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    AppStrings.get(R.string.str_use_the_same_account_as_on),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp),
                )
                Spacer(Modifier.height(28.dp))

                LoginField(
                    icon = Icons.Outlined.Person,
                    label = AppStrings.get(R.string.str_email_or_username),
                    state = identityState,
                    index = 0,
                    enabled = !busy,
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                        ),
                )
                LoginField(
                    icon = Icons.Outlined.Lock,
                    label = AppStrings.get(R.string.str_password),
                    state = passwordState,
                    index = 1,
                    enabled = !busy,
                    isPassword = true,
                    showPassword = showPass,
                    trailing = {
                        IconButton(onClick = hapticClick { showPass = !showPass }) {
                            Icon(
                                if (showPass) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (showPass) {
                                    AppStrings.get(
                                        R.string.str_hide_password,
                                    )
                                } else {
                                    AppStrings.get(R.string.str_show_password)
                                },
                            )
                        }
                    },
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                    onKeyboardAction = KeyboardActionHandler { doLogin() },
                )

                AnimatedVisibility(
                    visible = error != null,
                    enter = AppMotion.expandEnter(),
                    exit = AppMotion.expandExit(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(19.dp),
                        color = cs.errorContainer,
                        contentColor = cs.onErrorContainer,
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.ErrorOutline, contentDescription = null)
                            Spacer(Modifier.width(12.dp))
                            Text(error.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                AnimatedVisibility(
                    visible = notice != null,
                    enter = AppMotion.expandEnter(),
                    exit = AppMotion.expandExit(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(19.dp),
                        color = cs.primaryContainer,
                        contentColor = cs.onPrimaryContainer,
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.CheckCircleOutline, contentDescription = null)
                            Spacer(Modifier.width(12.dp))
                            Text(notice.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = hapticClick { doLogin() },
                    shapes = ButtonDefaults.shapes(),
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 56.dp),
                ) {
                    if (busy) {
                        AppLoadingIndicator(Modifier.size(24.dp), color = cs.onPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text(AppStrings.get(R.string.settings_loading_wait))
                    } else {
                        Text(AppStrings.get(R.string.str_log_in), fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = hapticClick(block = onGoogleLogin),
                    shapes = ButtonDefaults.shapes(),
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 56.dp),
                ) {
                    Text(AppStrings.get(R.string.str_log_in_with_google), fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = hapticClick { showRegisterDialog = true },
                    shapes = ButtonDefaults.shapes(),
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 56.dp),
                ) {
                    Text(AppStrings.get(R.string.str_create_new_account))
                }
                if (DefaultAccount.isConfigured) {
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = hapticClick { useSharedAccount() },
                        shapes = ButtonDefaults.shapes(),
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 56.dp),
                    ) {
                        Text(AppStrings.get(R.string.str_use_shared_account))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = hapticClick { showForgetDialog = true }, enabled = !busy) {
                        Text(AppStrings.get(R.string.str_forget_password))
                    }
                    TextButton(onClick = hapticClick(block = onBack), enabled = !busy) {
                        Text(AppStrings.get(R.string.str_later))
                    }
                }
                Spacer(Modifier.height(16.dp + LocalBottomInset.current))
            }
        }
    }

    if (showRegisterDialog) {
        RegisterDialog(
            onDismiss = { showRegisterDialog = false },
            onRegistered = { createdUsername, msg ->
                showRegisterDialog = false
                error = null
                notice = msg
                if (createdUsername.isNotBlank()) {
                    identityState.setTextAndPlaceCursorAtEnd(createdUsername)
                }
            },
        )
    }

    if (showForgetDialog) {
        ForgetPasswordDialog(
            initialEmail = identityState.text
                .toString()
                .takeIf { it.contains("@") }
                .orEmpty(),
            onDismiss = { showForgetDialog = false },
            onSent = { msg ->
                showForgetDialog = false
                error = null
                notice = msg
            },
        )
    }
}

private val STARTER_POKEMONS =
    listOf(
        "152" to "Chikorita",
        "155" to "Cyndaquil",
        "158" to "Totodile",
        "025" to "Pikachu",
    )

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun RegisterDialog(
    onDismiss: () -> Unit,
    onRegistered: (username: String, message: String) -> Unit,
) {
    val usernameState = rememberTextFieldState()
    val emailState = rememberTextFieldState()
    val passState = rememberTextFieldState()
    val confirmState = rememberTextFieldState()
    var selectedPokemon by remember { mutableStateOf("152") }
    var showPass by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun submit() {
        val u = usernameState.text.toString().trim()
        val em = emailState.text.toString().trim()
        val p = passState.text.toString()
        val c = confirmState.text.toString()
        if (u.isBlank() || em.isBlank() || p.isBlank()) {
            err = AppStrings.get(R.string.str_register_fields_required)
            return
        }
        if (p != c) {
            err = AppStrings.get(R.string.str_register_password_mismatch)
            return
        }
        busy = true
        err = null
        scope.launch {
            try {
                val msg = UserApi.register(u, em, p, selectedPokemon)
                onRegistered(u, msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                err = e.toUserMessage()
            } finally {
                busy = false
            }
        }
    }

    AppDialog(
        icon = Icons.Outlined.PersonAdd,
        title = AppStrings.get(R.string.str_register_title),
        onDismiss = { if (!busy) onDismiss() },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    state = usernameState,
                    label = { Text(AppStrings.get(R.string.str_register_username)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    enabled = !busy,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    state = emailState,
                    label = { Text(AppStrings.get(R.string.str_register_email)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedSecureTextField(
                    state = passState,
                    label = { Text(AppStrings.get(R.string.str_password)) },
                    enabled = !busy,
                    textObfuscationMode =
                        if (showPass) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
                    trailingIcon = {
                        IconButton(onClick = hapticClick { showPass = !showPass }) {
                            Icon(
                                if (showPass) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = null,
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedSecureTextField(
                    state = confirmState,
                    label = { Text(AppStrings.get(R.string.str_register_confirm_password)) },
                    enabled = !busy,
                    textObfuscationMode =
                        if (showPass) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    onKeyboardAction = KeyboardActionHandler { submit() },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = AppStrings.get(R.string.str_register_starter_pokemon),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    STARTER_POKEMONS.forEach { (id, name) ->
                        FilterChip(
                            selected = selectedPokemon == id,
                            onClick = hapticClick { selectedPokemon = id },
                            enabled = !busy,
                            label = { Text(name) },
                        )
                    }
                }
                if (err != null) {
                    Text(
                        text = err.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = hapticClick { submit() },
                shapes = ButtonDefaults.shapes(),
                enabled = !busy,
            ) {
                if (busy) {
                    AppLoadingIndicator(Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(AppStrings.get(R.string.str_register_action))
                }
            }
        },
        dismissButton = { DialogCancelButton { if (!busy) onDismiss() } },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ForgetPasswordDialog(
    initialEmail: String,
    onDismiss: () -> Unit,
    onSent: (message: String) -> Unit,
) {
    val emailState = rememberTextFieldState(initialText = initialEmail)
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun submit() {
        val em = emailState.text.toString().trim()
        if (em.isBlank()) {
            err = AppStrings.get(R.string.str_forget_password_email_required)
            return
        }
        busy = true
        err = null
        scope.launch {
            try {
                val msg = UserApi.forgetPassword(em)
                onSent(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                err = e.toUserMessage()
            } finally {
                busy = false
            }
        }
    }

    AppDialog(
        icon = Icons.Outlined.LockReset,
        title = AppStrings.get(R.string.str_forget_password_title),
        onDismiss = { if (!busy) onDismiss() },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = AppStrings.get(R.string.str_forget_password_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    state = emailState,
                    label = { Text(AppStrings.get(R.string.str_register_email)) },
                    leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                    onKeyboardAction = KeyboardActionHandler { submit() },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (err != null) {
                    Text(
                        text = err.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = hapticClick { submit() },
                shapes = ButtonDefaults.shapes(),
                enabled = !busy,
            ) {
                if (busy) {
                    AppLoadingIndicator(Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(AppStrings.get(R.string.str_forget_password_action))
                }
            }
        },
        dismissButton = { DialogCancelButton { if (!busy) onDismiss() } },
    )
}

@Composable
private fun LoginField(
    icon: ImageVector,
    label: String,
    state: TextFieldState,
    index: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    showPassword: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
) {
    val fieldColors =
        OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = Color.Transparent,
            focusedBorderColor = Color.Transparent,
            disabledBorderColor = Color.Transparent,
        )
    SheetItemSurface(shape = groupedItemShape(index, 2), modifier = modifier) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShapedIconBadge(icon, contentDescription = label)
            if (isPassword) {
                OutlinedSecureTextField(
                    state = state,
                    label = { Text(label) },
                    enabled = enabled,
                    textObfuscationMode =
                        if (showPassword) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
                    trailingIcon = trailing,
                    keyboardOptions = keyboardOptions,
                    onKeyboardAction = onKeyboardAction,
                    modifier = Modifier.weight(1f),
                    colors = fieldColors,
                )
            } else {
                OutlinedTextField(
                    state = state,
                    label = { Text(label) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    enabled = enabled,
                    trailingIcon = trailing,
                    keyboardOptions = keyboardOptions,
                    onKeyboardAction = onKeyboardAction,
                    modifier = Modifier.weight(1f),
                    colors = fieldColors,
                )
            }
        }
    }
}
