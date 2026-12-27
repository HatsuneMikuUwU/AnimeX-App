package com.uwu.animex.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.data.model.Server
import com.uwu.animex.service.PlaybackSessions
import com.uwu.animex.ui.common.floatingTabBarSpace
import top.yukonga.miuix.kmp.blur.LayerBackdrop

internal const val AUTO_NEXT_SECONDS = 5

val MiniPlayerBarHeight = 76.dp
val MiniPlayerDockedSpace = 86.dp

internal val MiniPlayerCardCorner = 24.dp
internal val MiniPlayerVideoInset = 6.dp
internal val MiniPlayerVideoCorner = 18.dp
internal val DockedMiniVideoWidth = 114.dp
internal val DockedMiniVideoHeight = 64.dp

internal val FloatingMiniWidth = 232.dp
internal val FloatingMiniVideoWidth = FloatingMiniWidth - MiniPlayerVideoInset * 2
internal val FloatingMiniVideoHeight = 124.dp
internal val FloatingMiniBarHeight = 68.dp
internal val FloatingMiniTotalHeight = MiniPlayerVideoInset + FloatingMiniVideoHeight + FloatingMiniBarHeight

internal tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

internal fun setFullscreen(
    activity: Activity?,
    on: Boolean,
) {
    activity ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        activity.window.attributes =
            activity.window.attributes.apply {
                layoutInDisplayCutoutMode =
                    if (on) {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    } else {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
            }
    }
    val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
    if (on) {
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    } else {
        controller.show(WindowInsetsCompat.Type.systemBars())
    }
}

internal fun applyPlayerOrientation(
    activity: Activity?,
    on: Boolean,
) {
    activity ?: return
    activity.requestedOrientation =
        if (on) PlayerPrefs.defaultOrientation.value.activityInfo else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
}

internal class ExoTarget(
    val url: String,
    val subtitle: String,
    val idx: Int,
)

internal fun Server.label(): String {
    if (domain == "animethemes") {
        return name?.takeIf { it.isNotBlank() } ?: quality.orEmpty()
    }
    val source = "AnimeX"
    return listOfNotNull(source, quality).joinToString(" ") + if (isDirect) "" else " · Embed"
}

@Composable
fun PlayerHost(
    hasFloatingBottomBar: Boolean,
    hidden: Boolean = false,
    backdrop: LayerBackdrop? = null,
    onOpenAnime: (String) -> Unit,
    onNeedLogin: () -> Unit,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit = { _, _, _ -> },
) {
    val req = MiniPlayerController.request ?: return
    val expanded = MiniPlayerController.expanded
    val bottomClearance =
        if (hasFloatingBottomBar) {
            floatingTabBarSpace() + 8.dp
        } else {
            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 12.dp
        }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (hidden) 0f else 1f },
    ) {
        if (!hidden || PlaybackSessions.current != null) {
            PlayerScreen(
                epId = req.epId,
                title = req.title,
                movieId = req.movieId,
                epIndex = req.epIndex,
                startAtMs = req.startAtMs,
                directServers = req.directServers,
                initialServerIndex = req.initialServerIndex,
                directPlaylist = req.directPlaylist,
                directPlaylistIndex = req.directPlaylistIndex,
                requestNonce = req.nonce,
                expanded = expanded,
                miniBottomClearance = bottomClearance,
                miniBackdrop = backdrop,
                onMinimize = { MiniPlayerController.minimize() },
                onExpand = { MiniPlayerController.expand() },
                onBack = { MiniPlayerController.close() },
                onOpenAnime = onOpenAnime,
                onNeedLogin = onNeedLogin,
                onOpenProfile = onOpenProfile,
            )
        }
    }
}
