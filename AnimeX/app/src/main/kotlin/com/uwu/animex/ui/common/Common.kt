package com.uwu.animex.ui.common

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.core.network.ConnectivityMonitor
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.ui.background.AnimatedBackground
import com.uwu.animex.ui.background.LocalAnimatedBackgroundActive
import com.uwu.animex.ui.background.rememberActiveBackground
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>

    data class Error(
        val msg: String,
    ) : UiState<Nothing>

    data class Ready<T>(
        val value: T,
    ) : UiState<T>
}

private val loadResultCache =

    object : LinkedHashMap<Any, Any?>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Any, Any?>?): Boolean = size > 24
    }

private val loadLock = Any()

fun clearLoadCache() {
    synchronized(loadLock) { loadResultCache.clear() }
}

@Composable
fun CenterText(
    text: String,
    color: Color = Color.Unspecified,
) = Box(
    Modifier
        .fillMaxSize()
        .padding(top = LocalTopInset.current, bottom = LocalBottomInset.current)
        .padding(24.dp),
    Alignment.Center,
) {
    Text(text, color = color)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ErrorState(
    message: String,
    onRetry: (() -> Unit)?,
    color: Color = Color.Unspecified,
) {
    val cs = MaterialTheme.colorScheme
    AnimatedEmptyState(
        icon = Icons.Outlined.CloudOff,
        title = AppStrings.get(R.string.str_oops_something_went_wrong),
        message = message,
        containerColor = cs.errorContainer,
        accentColor = cs.error,
        iconTint = cs.onError,
        titleColor = color,
        messageColor = if (color == Color.Unspecified) cs.onSurfaceVariant else color,
        messageModifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        action =
            onRetry?.let { retry ->
                {
                    FilledTonalButton(onClick = hapticClick(block = retry), shapes = ButtonDefaults.shapes()) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(AppStrings.get(R.string.str_try_again))
                    }
                }
            },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CompactErrorState(
    title: String,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier,
    detail: String? = null,
    color: Color = Color.Unspecified,
) {
    val cs = MaterialTheme.colorScheme
    val resolvedDetail = detail?.takeIf { it.isNotBlank() && it != title }
    val detailColor = if (color == Color.Unspecified) cs.onSurfaceVariant else color.copy(alpha = 0.8f)
    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(64.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(cs.errorContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.CloudOff,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
                tint = cs.error,
            )
        }
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color,
            textAlign = TextAlign.Center,
        )
        if (resolvedDetail != null) {
            Text(
                resolvedDetail,
                style = MaterialTheme.typography.bodyMedium,
                color = detailColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (onRetry != null) {
            Spacer(Modifier.height(4.dp))
            FilledTonalButton(onClick = hapticClick(block = onRetry), shapes = ButtonDefaults.shapes()) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(AppStrings.get(R.string.str_try_again))
            }
        }
    }
}

@Composable
fun OfflineBanner(
    modifier: Modifier = Modifier,
    suppressed: Boolean = false,
    backdrop: LayerBackdrop? = null,
) {
    val online by ConnectivityMonitor.online.collectAsStateWithLifecycle()
    var dismissed by remember { mutableStateOf(false) }
    LaunchedEffect(online) {
        if (online) dismissed = false
    }
    val topOffset = stableStatusBarTopPadding() + 68.dp

    AnimatedVisibility(
        visible = !online && !suppressed && !dismissed,
        modifier = modifier.padding(top = topOffset),
        enter = fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
    ) {
        FloatingBulletinPill(
            message = AppStrings.get(R.string.str_offline_showing_cached_data),
            onDismiss = { dismissed = true },
            icon = Icons.Outlined.CloudOff,
            accentColor = MaterialTheme.colorScheme.error,
            backdrop = backdrop,
            fromTop = true,
        )
    }
}

val LocalTopInset = compositionLocalOf { 0.dp }

val LocalBottomInset = compositionLocalOf { 0.dp }

val LocalMiniPlayerInset = compositionLocalOf { 0.dp }

val LocalBlurBackdrop = compositionLocalOf<LayerBackdrop?> { null }

@Composable
fun fabClearance(stacked: Dp = 0.dp): Dp = 56.dp + stacked + 16.dp + if (isLandscape()) 16.dp else 8.dp

@Composable
fun fabBottomInset(): Dp = (LocalBottomInset.current - 8.dp).coerceAtLeast(0.dp)

@Composable
fun BlurContentBox(
    pad: PaddingValues,
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val miniInset = LocalMiniPlayerInset.current
    val animatedBgActive = LocalAnimatedBackgroundActive.current
    val renderBackdropBg = !isLandscape() && backdrop != null && animatedBgActive
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    Box(
        modifier
            .fillMaxSize()
            .then(if (renderBackdropBg) Modifier.background(MaterialTheme.colorScheme.background) else Modifier)
            .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
        contentAlignment = contentAlignment,
    ) {
        if (renderBackdropBg) {
            AnimatedBackground(
                type = rememberActiveBackground(),
                enableParallax = appearance.backgroundParallax,
            )
        }
        CompositionLocalProvider(
            LocalTopInset provides pad.calculateTopPadding(),
            LocalBottomInset provides pad.calculateBottomPadding() + miniInset,
            LocalBlurBackdrop provides backdrop,
        ) { content() }
    }
}

@Composable
fun contentTopPadding(): Dp {
    val inset = LocalTopInset.current
    return if (inset > 0.dp) inset + 16.dp else 8.dp
}

@Composable
fun isLandscape(): Boolean = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

@Composable
fun isListScrollingUp(listState: LazyListState): Boolean {
    var previousIndex by remember(listState) { mutableIntStateOf(listState.firstVisibleItemIndex) }
    var previousOffset by remember(listState) { mutableIntStateOf(listState.firstVisibleItemScrollOffset) }
    return remember(listState) {
        derivedStateOf {
            val up =
                if (previousIndex != listState.firstVisibleItemIndex) {
                    previousIndex > listState.firstVisibleItemIndex
                } else {
                    previousOffset >= listState.firstVisibleItemScrollOffset
                }
            previousIndex = listState.firstVisibleItemIndex
            previousOffset = listState.firstVisibleItemScrollOffset
            up
        }
    }.value
}

@Composable
fun isGridScrollingUp(gridState: LazyGridState): Boolean {
    var previousIndex by remember(gridState) { mutableIntStateOf(gridState.firstVisibleItemIndex) }
    var previousOffset by remember(gridState) { mutableIntStateOf(gridState.firstVisibleItemScrollOffset) }
    return remember(gridState) {
        derivedStateOf {
            val up =
                if (previousIndex != gridState.firstVisibleItemIndex) {
                    previousIndex > gridState.firstVisibleItemIndex
                } else {
                    previousOffset >= gridState.firstVisibleItemScrollOffset
                }
            previousIndex = gridState.firstVisibleItemIndex
            previousOffset = gridState.firstVisibleItemScrollOffset
            up
        }
    }.value
}
