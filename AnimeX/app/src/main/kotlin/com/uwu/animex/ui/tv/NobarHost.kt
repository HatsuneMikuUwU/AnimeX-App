package com.uwu.animex.ui.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.uwu.animex.ui.common.floatingTabBarSpace
import top.yukonga.miuix.kmp.blur.LayerBackdrop

@Composable
fun NobarHost(
    hasFloatingBottomBar: Boolean,
    hidden: Boolean = false,
    backdrop: LayerBackdrop? = null,
    onOpenDetail: (String) -> Unit,
    onOpenProfile: (userId: String, username: String, avatar: String) -> Unit,
    onNeedLogin: () -> Unit,
) {
    if (!NobarMiniController.isActive) return
    val expanded = NobarMiniController.expanded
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
        NobarScreen(
            onBack = { NobarMiniController.close() },
            onOpenDetail = onOpenDetail,
            onOpenProfile = onOpenProfile,
            onNeedLogin = onNeedLogin,
            expanded = expanded,
            hidden = hidden,
            miniBottomClearance = bottomClearance,
            miniBackdrop = backdrop,
            onMinimize = { NobarMiniController.minimize() },
            onExpand = { NobarMiniController.expand() },
        )
    }
}
