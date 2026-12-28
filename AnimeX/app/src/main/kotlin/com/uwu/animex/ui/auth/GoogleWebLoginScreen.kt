@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.auth

import android.annotation.SuppressLint
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.WavyLinearProgress
import com.uwu.animex.ui.viewmodel.GoogleWebLoginViewModel

private const val ANIMEIN_WEB_LOGIN_URL = "https://animeinweb.com/login"
private const val CHROME_MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/126.0.0.0 Mobile Safari/537.36"

private const val AUTH_INTERCEPT_JS = """
(function() {
  if (window.__animexHooked) return;
  window.__animexHooked = true;
  function tryForward(text) {
    if (!text || typeof text !== 'string') return;
    var trimmed = text.trim();
    if (trimmed.charAt(0) === '{' && trimmed.indexOf('"access_token"') !== -1) {
      try { window.AnimeXAuth.onAuthPayload(trimmed); } catch (e) {}
    }
  }
  function scanStorage(storage) {
    try {
      var directAccess = null;
      var directRefresh = null;
      var userObj = null;
      for (var i = 0; i < storage.length; i++) {
        var k = storage.key(i);
        var v = storage.getItem(k);
        if (!v) continue;
        if (v.indexOf('access_token') !== -1) {
          tryForward(v);
        }
        var lk = (k || '').toLowerCase();
        if (lk === 'access_token' || lk === 'accesstoken') {
          directAccess = v;
        } else if (lk === 'refresh_token' || lk === 'refreshtoken') {
          directRefresh = v;
        } else if (lk === 'user' || lk === 'auth_user' || lk === 'profile') {
          try { userObj = JSON.parse(v); } catch (e) {}
        }
      }
      if (directAccess) {
        var payload = { access_token: directAccess };
        if (directRefresh) payload.refresh_token = directRefresh;
        if (userObj) payload.user = userObj;
        tryForward(JSON.stringify(payload));
      }
    } catch (e) {}
  }
  var origFetch = window.fetch;
  if (origFetch) {
    window.fetch = function() {
      return origFetch.apply(this, arguments).then(function(res) {
        try {
          res.clone().text().then(tryForward).catch(function() {});
        } catch (e) {}
        return res;
      });
    };
  }
  var origOpen = XMLHttpRequest.prototype.open;
  var origSend = XMLHttpRequest.prototype.send;
  XMLHttpRequest.prototype.open = function() {
    this.__animexUrl = arguments[1] || '';
    return origOpen.apply(this, arguments);
  };
  XMLHttpRequest.prototype.send = function() {
    this.addEventListener('load', function() {
      try { tryForward(this.responseText); } catch (e) {}
    });
    return origSend.apply(this, arguments);
  };
  var origSetItem = Storage.prototype.setItem;
  if (origSetItem) {
    Storage.prototype.setItem = function(key, value) {
      var res = origSetItem.apply(this, arguments);
      try { scanStorage(this); } catch (e) {}
      return res;
    };
  }
  scanStorage(window.localStorage);
  scanStorage(window.sessionStorage);
})();
"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GoogleWebLoginScreen(
    onBack: () -> Unit,
    onLoggedIn: () -> Unit,
    viewModel: GoogleWebLoginViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnLoggedIn by rememberUpdatedState(onLoggedIn)

    var hostContainer by remember { mutableStateOf<FrameLayout?>(null) }
    var mainWebView by remember { mutableStateOf<WebView?>(null) }
    var popupWebView by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.loggedIn.collect {
            currentOnLoggedIn()
        }
    }

    fun closePopup() {
        val popup = popupWebView ?: return
        popupWebView = null
        hostContainer?.removeView(popup)
        val _ = runCatching {
            popup.stopLoading()
            popup.destroy()
        }
    }

    BackHandler {
        when {
            popupWebView != null -> {
                val popup = popupWebView
                if (popup?.canGoBack() == true) popup.goBack() else closePopup()
            }
            mainWebView?.canGoBack() == true -> mainWebView?.goBack()
            else -> onBack()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            closePopup()
            mainWebView?.let { wv ->
                val _ = runCatching {
                    wv.stopLoading()
                    wv.removeJavascriptInterface("AnimeXAuth")
                    wv.destroy()
                }
            }
            mainWebView = null
        }
    }

    Scaffold(
        containerColor = screenContainerColor(),
        topBar = {
            FloatingTopBar(
                backdrop = null,
                onBack = {
                    if (popupWebView != null) closePopup() else onBack()
                },
                title = {
                    Text(
                        stringResource(R.string.str_log_in_with_google),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
    ) { pad ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .padding(top = LocalTopInset.current, bottom = LocalBottomInset.current)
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
                        }
                    viewModel.prepareWebViewSession()
                    val cookies = CookieManager.getInstance()
                    cookies.setAcceptCookie(true)

                    fun configureSettings(wv: WebView) {
                        wv.settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            allowFileAccess = false
                            allowContentAccess = false
                            javaScriptCanOpenWindowsAutomatically = true
                            setSupportMultipleWindows(true)
                            userAgentString = CHROME_MOBILE_UA
                        }
                        cookies.setAcceptThirdPartyCookies(wv, true)
                    }

                    val bridge =
                        object {
                            @JavascriptInterface
                            fun onAuthPayload(json: String) {
                                viewModel.handleAuthPayload(json)
                            }
                        }

                    val wv =
                        WebView(context).apply {
                            layoutParams =
                                FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                )
                            configureSettings(this)
                            addJavascriptInterface(bridge, "AnimeXAuth")
                            webViewClient =
                                object : WebViewClient() {
                                    override fun onPageStarted(
                                        view: WebView?,
                                        url: String?,
                                        favicon: android.graphics.Bitmap?,
                                    ) {
                                        viewModel.setLoading(true)
                                        view?.evaluateJavascript(AUTH_INTERCEPT_JS, null)
                                    }

                                    override fun onPageFinished(
                                        view: WebView?,
                                        url: String?,
                                    ) {
                                        viewModel.setLoading(false)
                                        view?.evaluateJavascript(AUTH_INTERCEPT_JS, null)
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): Boolean {
                                        val scheme = request?.url?.scheme?.lowercase()
                                        return scheme != "https" && scheme != "http"
                                    }
                                }
                            webChromeClient =
                                object : WebChromeClient() {
                                    override fun onCreateWindow(
                                        view: WebView?,
                                        isDialog: Boolean,
                                        isUserGesture: Boolean,
                                        resultMsg: Message?,
                                    ): Boolean {
                                        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                        closePopup()
                                        val popup =
                                            WebView(context).apply {
                                                layoutParams =
                                                    FrameLayout.LayoutParams(
                                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                                    )
                                                configureSettings(this)
                                                webViewClient =
                                                    object : WebViewClient() {
                                                        override fun onPageFinished(
                                                            v: WebView?,
                                                            u: String?,
                                                        ) {
                                                            viewModel.setLoading(false)
                                                        }
                                                    }
                                                webChromeClient =
                                                    object : WebChromeClient() {
                                                        override fun onCloseWindow(window: WebView?) {
                                                            closePopup()
                                                        }
                                                    }
                                            }
                                        popupWebView = popup
                                        container.addView(popup)
                                        transport.webView = popup
                                        resultMsg.sendToTarget()
                                        return true
                                    }

                                    override fun onCloseWindow(window: WebView?) {
                                        closePopup()
                                    }
                                }
                            loadUrl(ANIMEIN_WEB_LOGIN_URL)
                        }

                    container.addView(wv)
                    hostContainer = container
                    mainWebView = wv
                    container
                },
            )

            if (state.loading) {
                WavyLinearProgress(
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth(),
                )
            }
        }
    }
}
