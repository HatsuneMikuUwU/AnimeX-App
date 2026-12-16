@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.settings

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.stableNavBarBottomPadding
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

private const val DISCORD_LOGIN_URL = "https://discord.com/login"
private const val DISCORD_CHROME_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/131.0.0.0 Mobile Safari/537.36"

private const val DISCORD_TOKEN_HOOK_JS = """
(function() {
  if (window.__animexDiscordHooked) return;
  window.__animexDiscordHooked = true;
  function looksLikeDiscordToken(s) {
    if (!s || typeof s !== 'string') return false;
    if (s.indexOf('mfa.') === 0 && s.length >= 40) return true;
    var parts = s.split('.');
    return parts.length === 3 && parts[0].length >= 16 && parts[1].length >= 4 && parts[2].length >= 20;
  }
  function sendToken(raw) {
    if (!raw || typeof raw !== 'string') return;
    var clean = raw.replace(/^"|"$/g, '').trim();
    if (looksLikeDiscordToken(clean)) {
      try { window.AnimeXDiscordAuth.onToken(clean); } catch (e) {}
    }
  }
  function isAuthUrl(url) {
    if (!url || typeof url !== 'string') return false;
    return url.indexOf('/auth/login') !== -1 || url.indexOf('/auth/mfa/') !== -1;
  }
  function inspectJson(url, text) {
    if (!isAuthUrl(url)) return;
    if (!text || typeof text !== 'string' || text.indexOf('"token"') === -1) return;
    try {
      var obj = JSON.parse(text);
      if (obj && typeof obj.token === 'string') sendToken(obj.token);
    } catch (e) {}
  }
  function checkStorage() {
    try {
      var direct = window.localStorage && window.localStorage.getItem('token');
      if (direct) { sendToken(direct); return; }
    } catch (e) {}
    try {
      var iframe = document.createElement('iframe');
      iframe.style.display = 'none';
      document.documentElement.appendChild(iframe);
      var tok = iframe.contentWindow && iframe.contentWindow.localStorage && iframe.contentWindow.localStorage.getItem('token');
      iframe.remove();
      if (tok) sendToken(tok);
    } catch (e) {}
  }
  var origFetch = window.fetch;
  if (origFetch) {
    window.fetch = function(input) {
      var reqUrl = typeof input === 'string' ? input : (input && input.url) || '';
      return origFetch.apply(this, arguments).then(function(res) {
        try {
          var finalUrl = (res && res.url) || reqUrl;
          if (isAuthUrl(finalUrl)) {
            res.clone().text().then(function(t) { inspectJson(finalUrl, t); }).catch(function() {});
          }
        } catch (e) {}
        return res;
      });
    };
  }
  var origOpen = XMLHttpRequest.prototype.open;
  var origSend = XMLHttpRequest.prototype.send;
  XMLHttpRequest.prototype.open = function(method, url) {
    this.__animexUrl = url || '';
    return origOpen.apply(this, arguments);
  };
  XMLHttpRequest.prototype.send = function() {
    this.addEventListener('load', function() {
      try { inspectJson(this.__animexUrl || this.responseURL || '', this.responseText); } catch (e) {}
    });
    return origSend.apply(this, arguments);
  };
  var origSetItem = Storage.prototype.setItem;
  if (origSetItem) {
    Storage.prototype.setItem = function(key, value) {
      var res = origSetItem.apply(this, arguments);
      if (key === 'token') sendToken(value);
      return res;
    };
  }
  checkStorage();
})();
"""

private const val DISCORD_CHECK_STORAGE_JS = """
(function() {
  try {
    var direct = window.localStorage && window.localStorage.getItem('token');
    if (direct) return direct;
  } catch (e) {}
  try {
    var iframe = document.createElement('iframe');
    iframe.style.display = 'none';
    document.documentElement.appendChild(iframe);
    var tok = iframe.contentWindow && iframe.contentWindow.localStorage && iframe.contentWindow.localStorage.getItem('token');
    iframe.remove();
    return tok || '';
  } catch (e) {
    return '';
  }
})();
"""

@Composable
internal fun DiscordRpcGroup() {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val cfg by DiscordRpcPrefs.settings.collectAsStateWithLifecycle()
    val rpcStatus by DiscordRpcManager.statusText.collectAsStateWithLifecycle()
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
                when {
                    !cfg.isLoggedIn -> AppStrings.get(R.string.str_discord_rpc_login_required)
                    cfg.enabled && !rpcStatus.isNullOrBlank() -> rpcStatus.orEmpty()
                    else -> AppStrings.get(R.string.str_discord_rpc_enable_desc)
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
            container = if (cfg.isLoggedIn) cs.primaryContainer else itemContainer(),
            content = if (cfg.isLoggedIn) cs.onPrimaryContainer else cs.onSurface,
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
        var showToken by remember { mutableStateOf(false) }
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
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = AppStrings.get(R.string.str_discord_rpc_login_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    FilledTonalButton(
                        onClick =
                            hapticClick {
                                showLoginDialog = false
                                showWebViewLogin = true
                            },
                        enabled = !busy,
                        shapes = ButtonDefaults.shapes(),
                        colors =
                            ButtonDefaults.filledTonalButtonColors(
                                containerColor = cs.secondaryContainer,
                                contentColor = cs.onSecondaryContainer,
                            ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            Icons.Outlined.Language,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(AppStrings.get(R.string.str_discord_rpc_login_webview))
                    }
                    OutlinedSecureTextField(
                        state = tokenState,
                        label = { Text(AppStrings.get(R.string.str_discord_rpc_token_hint)) },
                        textObfuscationMode =
                            if (showToken) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
                        trailingIcon = {
                            IconButton(onClick = hapticClick { showToken = !showToken }) {
                                Icon(
                                    if (showToken) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = null,
                                )
                            }
                        },
                        enabled = !busy,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
        )
    }

    if (showWebViewLogin) {
        DiscordWebViewLoginDialog(
            onDismiss = { showWebViewLogin = false },
            onValidateToken = { candidate ->
                val res = DiscordRpcManager.validateToken(candidate)
                res.onSuccess { user ->
                    DiscordRpcPrefs.setCredentials(candidate, user)
                    showWebViewLogin = false
                    Toast
                        .makeText(
                            ctx,
                            ctx.getString(R.string.fmt_discord_rpc_connected, user),
                            Toast.LENGTH_SHORT,
                        ).show()
                }
                res.isSuccess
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
    onValidateToken: suspend (String) -> Boolean,
) {
    val bgColor = MaterialTheme.colorScheme.background
    val scope = rememberCoroutineScope()
    val verifying = remember { AtomicBoolean(false) }
    var loading by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun looksLikeDiscordToken(s: String): Boolean {
        if (s.startsWith("mfa.") && s.length >= 40) return true
        val parts = s.split('.')
        return parts.size == 3 && parts[0].length >= 16 && parts[1].length >= 4 && parts[2].length >= 20
    }

    fun deliverToken(raw: String?) {
        val clean =
            raw
                .orEmpty()
                .trim()
                .let { s ->
                    if (s.startsWith("\"") && s.endsWith("\"")) {
                        try {
                            JSONObject("{\"t\":$s}").optString("t")
                        } catch (_: Throwable) {
                            s.removeSurrounding("\"")
                        }
                    } else {
                        s
                    }
                }.trim()
                .removeSurrounding("\"")
                .trim()
        if (!looksLikeDiscordToken(clean)) return
        if (!verifying.compareAndSet(false, true)) return
        scope.launch {
            val ok = onValidateToken(clean)
            if (!ok) {
                verifying.set(false)
            }
        }
    }

    BackHandler {
        val wv = webViewRef
        if (wv?.canGoBack() == true) {
            wv.goBack()
        } else {
            onDismiss()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val wv = webViewRef
            webViewRef = null
            if (wv != null) {
                try {
                    wv.stopLoading()
                    wv.removeJavascriptInterface("AnimeXDiscordAuth")
                    wv.destroy()
                } catch (_: Throwable) {
                    // Ignore WebView teardown errors.
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
    ) {
        Scaffold(
            containerColor = bgColor,
            topBar = {
                FloatingTopBar(
                    backdrop = null,
                    onBack = {
                        val wv = webViewRef
                        if (wv?.canGoBack() == true) {
                            wv.goBack()
                        } else {
                            onDismiss()
                        }
                    },
                    title = {
                        Text(
                            text = AppStrings.get(R.string.str_discord_rpc_login_webview),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    trailingIcon = Icons.Outlined.Refresh,
                    trailingDescription = AppStrings.get(R.string.nobar_refresh),
                    onTrailingClick = {
                        loading = true
                        webViewRef?.reload()
                    },
                )
            },
        ) { pad ->
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(pad)
                        .padding(bottom = stableNavBarBottomPadding())
                        .imePadding(),
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        val container =
                            FrameLayout(context).apply {
                                layoutParams =
                                    ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                    )
                                setBackgroundColor(bgColor.toArgb())
                            }
                        val cookies = CookieManager.getInstance()
                        cookies.setAcceptCookie(true)

                        val wv =
                            WebView(context).apply {
                                layoutParams =
                                    FrameLayout.LayoutParams(
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                    )
                                setBackgroundColor(bgColor.toArgb())
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    useWideViewPort = true
                                    loadWithOverviewMode = true
                                    javaScriptCanOpenWindowsAutomatically = true
                                    setSupportMultipleWindows(false)
                                    userAgentString = DISCORD_CHROME_UA
                                }
                                cookies.setAcceptThirdPartyCookies(this, true)

                                val bridge =
                                    object {
                                        @JavascriptInterface
                                        fun onToken(token: String) {
                                            post { deliverToken(token) }
                                        }
                                    }
                                addJavascriptInterface(bridge, "AnimeXDiscordAuth")

                                webChromeClient =
                                    object : WebChromeClient() {
                                        override fun onProgressChanged(
                                            view: WebView?,
                                            newProgress: Int,
                                        ) {
                                            if (newProgress >= 90) {
                                                loading = false
                                            }
                                        }
                                    }

                                webViewClient =
                                    object : WebViewClient() {
                                        override fun onPageStarted(
                                            view: WebView?,
                                            url: String?,
                                            favicon: Bitmap?,
                                        ) {
                                            loading = true
                                            view?.evaluateJavascript(DISCORD_TOKEN_HOOK_JS, null)
                                        }

                                        override fun onPageFinished(
                                            view: WebView?,
                                            url: String?,
                                        ) {
                                            loading = false
                                            view?.evaluateJavascript(DISCORD_TOKEN_HOOK_JS, null)
                                            if (url != null && (url.contains("/channels") || url.contains("/app"))) {
                                                view?.evaluateJavascript(DISCORD_CHECK_STORAGE_JS) { raw ->
                                                    deliverToken(raw)
                                                }
                                            }
                                        }

                                        override fun doUpdateVisitedHistory(
                                            view: WebView?,
                                            url: String?,
                                            isReload: Boolean,
                                        ) {
                                            super.doUpdateVisitedHistory(view, url, isReload)
                                            if (url != null && (url.contains("/channels") || url.contains("/app"))) {
                                                view?.evaluateJavascript(DISCORD_CHECK_STORAGE_JS) { raw ->
                                                    deliverToken(raw)
                                                }
                                            }
                                        }

                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                        ): Boolean = false
                                    }

                                loadUrl(DISCORD_LOGIN_URL)
                            }
                        container.addView(wv)
                        webViewRef = wv
                        container
                    },
                )

                if (loading) {
                    LinearProgressIndicator(
                        modifier =
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth(),
                    )
                }
            }
        }
    }
}
