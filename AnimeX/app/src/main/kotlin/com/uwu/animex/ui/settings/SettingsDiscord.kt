@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.settings

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.discord.DiscordRpcManager
import com.uwu.animex.data.discord.DiscordRpcPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogConfirmButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import kotlinx.coroutines.launch

@Composable
internal fun DiscordRpcGroup() {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val cfg by DiscordRpcPrefs.settings.collectAsStateWithLifecycle()
    var showLoginDialog by rememberSaveable { mutableStateOf(false) }
    var showWebViewLogin by rememberSaveable { mutableStateOf(false) }
    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }
    val itemCount = 5

    SettingGroup(
        icon = Icons.Outlined.Forum,
        title = stringResource(R.string.str_discord_rpc),
        initiallyExpanded = false,
    ) {
        SwitchItem(
            icon = Icons.Outlined.Forum,
            title = AppStrings.get(R.string.str_discord_rpc_enable),
            subtitle =
                if (cfg.isLoggedIn) {
                    AppStrings.get(R.string.str_discord_rpc_enable_desc)
                } else {
                    AppStrings.get(R.string.str_discord_rpc_login_required)
                },
            shape = itemShape(0, itemCount),
            checked = cfg.enabled,
            enabled = true,
            onChange = { on ->
                if (on && !cfg.isLoggedIn) {
                    showLoginDialog = true
                } else {
                    DiscordRpcPrefs.setEnabled(on)
                }
            },
        )
        PrefItem(
            icon = Icons.Outlined.AccountCircle,
            title = AppStrings.get(R.string.str_discord_rpc_account),
            subtitle =
                if (cfg.isLoggedIn) {
                    cfg.username.ifBlank { AppStrings.get(R.string.str_discord_rpc_connected) }
                } else {
                    AppStrings.get(R.string.str_discord_rpc_not_connected)
                },
            shape = itemShape(1, itemCount),
            container = itemContainer(),
            content = cs.onSurface,
            badge = cs.primary,
            badgeTint = cs.onPrimary,
            onClick = {
                if (cfg.isLoggedIn) {
                    showLogoutDialog = true
                } else {
                    showLoginDialog = true
                }
            },
        )
        SwitchItem(
            icon = Icons.Outlined.Schedule,
            title = AppStrings.get(R.string.str_discord_rpc_timestamps),
            subtitle = AppStrings.get(R.string.str_discord_rpc_timestamps_desc),
            shape = itemShape(2, itemCount),
            checked = cfg.showTimestamps,
            enabled = cfg.enabled,
            onChange = DiscordRpcPrefs::setShowTimestamps,
        )
        SwitchItem(
            icon = Icons.Outlined.Image,
            title = AppStrings.get(R.string.str_discord_rpc_artwork),
            subtitle = AppStrings.get(R.string.str_discord_rpc_artwork_desc),
            shape = itemShape(3, itemCount),
            checked = cfg.showArtwork,
            enabled = cfg.enabled,
            onChange = DiscordRpcPrefs::setShowArtwork,
        )
        SwitchItem(
            icon = Icons.Outlined.Subtitles,
            title = AppStrings.get(R.string.str_discord_rpc_episode_title),
            subtitle = AppStrings.get(R.string.str_discord_rpc_episode_title_desc),
            shape = itemShape(4, itemCount),
            checked = cfg.showEpisodeTitle,
            enabled = cfg.enabled,
            onChange = DiscordRpcPrefs::setShowEpisodeTitle,
        )
    }

    if (showLoginDialog) {
        val tokenState = rememberTextFieldState()
        var busy by remember { mutableStateOf(false) }
        AppDialog(
            icon = Icons.Outlined.Forum,
            title = AppStrings.get(R.string.str_discord_rpc_login_title),
            onDismiss = { if (!busy) showLoginDialog = false },
            confirmButton = {
                DialogConfirmButton(
                    label = AppStrings.get(R.string.str_discord_rpc_connect),
                    enabled = !busy && tokenState.text.isNotBlank(),
                ) {
                    val tokenInput = tokenState.text.toString()
                    busy = true
                    scope.launch {
                        val res = DiscordRpcManager.validateToken(tokenInput)
                        busy = false
                        res
                            .onSuccess { user ->
                                DiscordRpcPrefs.setCredentials(tokenInput, user)
                                Toast
                                    .makeText(
                                        ctx,
                                        ctx.getString(R.string.fmt_discord_rpc_connected, user),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                showLoginDialog = false
                            }.onFailure {
                                Toast
                                    .makeText(
                                        ctx,
                                        ctx.getString(R.string.str_discord_rpc_invalid_token),
                                        Toast.LENGTH_LONG,
                                    ).show()
                            }
                    }
                }
            },
            dismissButton = {
                DialogCancelButton(
                    label = AppStrings.get(R.string.action_cancel),
                    onClick = { if (!busy) showLoginDialog = false },
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = AppStrings.get(R.string.str_discord_rpc_login_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = {
                            showLoginDialog = false
                            showWebViewLogin = true
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(AppStrings.get(R.string.str_discord_rpc_login_webview))
                    }
                    OutlinedSecureTextField(
                        state = tokenState,
                        label = { Text(AppStrings.get(R.string.str_discord_rpc_token_hint)) },
                        textObfuscationMode = TextObfuscationMode.Hidden,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
        )
    }

    if (showWebViewLogin) {
        DiscordWebViewLoginDialog(
            onDismiss = { showWebViewLogin = false },
            onTokenCaptured = { captured ->
                showWebViewLogin = false
                scope.launch {
                    val res = DiscordRpcManager.validateToken(captured)
                    res
                        .onSuccess { user ->
                            DiscordRpcPrefs.setCredentials(captured, user)
                            Toast
                                .makeText(
                                    ctx,
                                    ctx.getString(R.string.fmt_discord_rpc_connected, user),
                                    Toast.LENGTH_SHORT,
                                ).show()
                        }.onFailure {
                            Toast
                                .makeText(
                                    ctx,
                                    ctx.getString(R.string.str_discord_rpc_invalid_token),
                                    Toast.LENGTH_LONG,
                                ).show()
                        }
                }
            },
        )
    }

    if (showLogoutDialog) {
        AppDialog(
            icon = Icons.Outlined.AccountCircle,
            title = AppStrings.get(R.string.str_discord_rpc_logout_title),
            onDismiss = { showLogoutDialog = false },
            confirmButton = {
                DialogDestructiveButton(label = AppStrings.get(R.string.str_discord_rpc_logout)) {
                    DiscordRpcPrefs.clearCredentials()
                    showLogoutDialog = false
                }
            },
            dismissButton = {
                DialogCancelButton(
                    label = AppStrings.get(R.string.action_cancel),
                    onClick = { showLogoutDialog = false },
                )
            },
            text = {
                Text(
                    text =
                        AppStrings.get(
                            R.string.fmt_discord_rpc_logout_desc,
                            cfg.username.ifBlank { "Discord" },
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun DiscordWebViewLoginDialog(
    onDismiss: () -> Unit,
    onTokenCaptured: (String) -> Unit,
) {
    var captured by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize().padding(top = 8.dp),
                factory = { context ->
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        CookieManager.getInstance().setAcceptCookie(true)
                        webViewClient =
                            object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val url = request?.url?.toString().orEmpty()
                                    if (url.contains("discord.com/channels") || url.contains("discord.com/app")) {
                                        extractToken(view)
                                    }
                                    return false
                                }

                                override fun onPageFinished(
                                    view: WebView?,
                                    url: String?,
                                ) {
                                    if (url != null && (url.contains("/channels") || url.contains("/app"))) {
                                        extractToken(view)
                                    }
                                }

                                private fun extractToken(view: WebView?) {
                                    if (captured || view == null) return
                                    view.evaluateJavascript(
                                        """
                                        (function() {
                                          try {
                                            var iframe = document.createElement('iframe');
                                            document.body.appendChild(iframe);
                                            var tok = iframe.contentWindow.localStorage.getItem('token');
                                            document.body.removeChild(iframe);
                                            return tok || '';
                                          } catch (e) {
                                            return window.localStorage.getItem('token') || '';
                                          }
                                        })();
                                        """.trimIndent(),
                                    ) { raw ->
                                        val clean = raw.orEmpty().trim().removeSurrounding("\"").replace("\\\"", "").trim()
                                        if (!captured && clean.length > 20 && clean != "null") {
                                            captured = true
                                            onTokenCaptured(clean)
                                        }
                                    }
                                }
                            }
                        loadUrl("https://discord.com/login")
                    }
                },
            )
        }
    }
}
