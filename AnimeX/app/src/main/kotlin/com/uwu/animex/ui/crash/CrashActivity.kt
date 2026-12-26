@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.uwu.animex.ui.crash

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
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.MainActivity
import com.uwu.animex.R
import com.uwu.animex.core.crash.CrashLogManager
import com.uwu.animex.data.local.AppLanguagePrefs
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.local.ThemeMode
import com.uwu.animex.ui.background.AnimatedBackground
import com.uwu.animex.ui.background.BackgroundType
import com.uwu.animex.ui.background.LocalAnimatedBackgroundActive
import com.uwu.animex.ui.background.rememberActiveBackground
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.isLandscape
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.theme.AppTheme
import com.uwu.animex.ui.theme.UiScaled
import com.uwu.animex.ui.theme.rememberAppDarkTheme
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Bug
import io.github.wolfeleo2.solaricons.lineduotone.Copy
import io.github.wolfeleo2.solaricons.lineduotone.Refresh
import io.github.wolfeleo2.solaricons.lineduotone.Share
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import java.io.File

class CrashActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguagePrefs.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLanguagePrefs.init(this)
        Appearance.init(this)

        val systemNight =
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val startDark =
            when (Appearance.settings.value.mode) {
                ThemeMode.SYSTEM -> systemNight
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { startDark },
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { startDark },
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        val logPath = intent.getStringExtra(EXTRA_LOG_PATH)
        val logFile = logPath?.let(::File)?.takeIf { it.exists() }
        val logText =
            logFile?.let(CrashLogManager::readLog)
                ?: intent.getStringExtra(EXTRA_LOG_TEXT)
                ?: getString(R.string.crash_log_empty)

        setContent {
            val settings by Appearance.settings.collectAsStateWithLifecycle()
            val dark = rememberAppDarkTheme(settings.mode)
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
                onDispose {}
            }

            UiScaled {
                AppTheme(settings = settings, darkTheme = dark) {
                    val windowBg = MaterialTheme.colorScheme.background
                    SideEffect { window.setBackgroundDrawable(ColorDrawable(windowBg.toArgb())) }

                    val backgroundActive = settings.backgroundType != BackgroundType.NONE
                    val screenHandlesBlurBg =
                        !isLandscape() &&
                            settings.blur &&
                            isRuntimeShaderSupported()

                    CompositionLocalProvider(
                        LocalAnimatedBackgroundActive provides backgroundActive,
                        LocalContentColor provides MaterialTheme.colorScheme.onBackground,
                    ) {
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                            if (backgroundActive && !screenHandlesBlurBg) {
                                AnimatedBackground(
                                    type = rememberActiveBackground(),
                                    enableParallax = settings.backgroundParallax,
                                )
                            }
                            CrashScreen(
                                logFileName = logFile?.name,
                                logText = logText,
                                onCopy = { CrashLogManager.copyToClipboard(this@CrashActivity, logText) },
                                onShare = {
                                    val share = CrashLogManager.createShareIntent(this@CrashActivity, logFile, logText)
                                    startActivity(Intent.createChooser(share, getString(R.string.str_share)))
                                },
                                onRestart = {
                                    val restart =
                                        Intent(this@CrashActivity, MainActivity::class.java).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                        }
                                    startActivity(restart)
                                    finish()
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_LOG_PATH = "extra_crash_log_path"
        const val EXTRA_LOG_TEXT = "extra_crash_log_text"
    }
}

@Composable
private fun CrashScreen(
    logFileName: String?,
    logText: String,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onRestart: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()
    val snackbar = remember { SnackbarHostState() }
    val snackScope = rememberCoroutineScope()
    val copiedMsg = stringResource(R.string.crash_log_copied)

    val triggerCopy: () -> Unit = {
        onCopy()
        snackbar.show(snackScope, copiedMsg)
    }

    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onRestart,
                actions = {
                    IconButton(
                        onClick = hapticClick(block = triggerCopy),
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.Copy.imageVector,
                            contentDescription = stringResource(R.string.crash_log_copy),
                        )
                    }
                    IconButton(
                        onClick = hapticClick(block = onShare),
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.Share.imageVector,
                            contentDescription = stringResource(R.string.str_share),
                        )
                    }
                },
            )
        },
        snackbarHost = { FloatingBulletinHost(snackbar, backdrop = backdrop) },
        containerColor = screenContainerColor(),
    ) { pad ->
        BlurContentBox(pad, backdrop, contentAlignment = Alignment.TopCenter) {
            val topInset = LocalTopInset.current
            val bottomInset = LocalBottomInset.current

            Column(
                modifier =
                    Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
            ) {
                Spacer(Modifier.height(topInset + 16.dp))

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = cs.surfaceContainer,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(52.dp)
                                    .clip(MaterialShapes.Cookie9Sided.toShape())
                                    .background(cs.errorContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = SolarIcons.LineDuotone.Bug.imageVector,
                                contentDescription = null,
                                tint = cs.onErrorContainer,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.crash_screen_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.crash_screen_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                            if (!logFileName.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = logFileName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier =
                                        Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(cs.surfaceContainerHighest)
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Surface(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    shape = RoundedCornerShape(24.dp),
                    color = cs.surfaceContainer,
                    tonalElevation = 1.dp,
                ) {
                    SelectionContainer {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .horizontalScroll(rememberScrollState())
                                    .padding(14.dp),
                        ) {
                            Text(
                                text = logText,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = cs.onSurface,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = hapticClick(block = triggerCopy),
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.Copy.imageVector,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.crash_log_copy))
                    }
                    FilledTonalButton(
                        onClick = hapticClick(block = onShare),
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.Share.imageVector,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.str_share))
                    }
                }

                Spacer(Modifier.height(8.dp))

                Button(
                    onClick = hapticClick(block = onRestart),
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Icon(
                        SolarIcons.LineDuotone.Refresh.imageVector,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.crash_screen_restart))
                }

                Spacer(Modifier.height(bottomInset + 16.dp))
            }
        }
    }
}
