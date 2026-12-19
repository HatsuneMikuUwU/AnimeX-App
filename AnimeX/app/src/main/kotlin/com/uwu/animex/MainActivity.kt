package com.uwu.animex

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.core.AppScope
import com.uwu.animex.core.notification.NotificationCadence
import com.uwu.animex.data.local.AppLanguagePrefs
import com.uwu.animex.notifications.discussion.DiscussionNotificationService
import com.uwu.animex.notifications.schedule.EpisodeNotificationService
import kotlinx.coroutines.launch
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.local.ThemeMode
import com.uwu.animex.ui.navigation.App
import com.uwu.animex.ui.navigation.IntentRouter
import com.uwu.animex.ui.player.PipHelper
import com.uwu.animex.ui.theme.AppTheme
import com.uwu.animex.ui.theme.UiScaled
import com.uwu.animex.ui.theme.rememberAppDarkTheme
import com.uwu.animex.ui.util.DisplayRefreshRate

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguagePrefs.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        applyDisplayRefreshRate()
        applyEdgeToEdge(isInitialDarkTheme())
        IntentRouter.handle(this, intent)

        setContent {
            val settings by Appearance.settings.collectAsStateWithLifecycle()
            val dark = rememberAppDarkTheme(settings.mode)

            DisposableEffect(settings.refreshRateHz, settings.refreshRateType) {
                DisplayRefreshRate.apply(this@MainActivity, settings.refreshRateHz, settings.refreshRateType)
                onDispose {}
            }
            DisposableEffect(dark) {
                applyEdgeToEdge(dark)
                onDispose {}
            }

            UiScaled {
                AppTheme(settings = settings, darkTheme = dark) {
                    val windowBg = MaterialTheme.colorScheme.background
                    SideEffect { window.setBackgroundDrawable(ColorDrawable(windowBg.toArgb())) }
                    App()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AppLanguagePrefs.syncFromSystem(this)
        applyDisplayRefreshRate()
        if (NotificationCadence.markOpened(this)) {
            val app = applicationContext
            AppScope.io.launch {
                val _ = runCatching { EpisodeNotificationService.schedule(app) }
                val _ = runCatching { DiscussionNotificationService.sync(app) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        IntentRouter.handle(this, intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        PipHelper.onUserLeaveHint(this)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        PipHelper.setInPip(isInPictureInPictureMode)
    }

    private fun isInitialDarkTheme(): Boolean {
        val systemNight =
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        return when (Appearance.settings.value.mode) {
            ThemeMode.SYSTEM -> systemNight
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
    }

    private fun applyEdgeToEdge(dark: Boolean) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
    }

    private fun applyDisplayRefreshRate() {
        val settings = Appearance.settings.value
        DisplayRefreshRate.apply(this, settings.refreshRateHz, settings.refreshRateType)
    }
}
