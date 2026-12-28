@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.player

import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Progress
import com.uwu.animex.data.model.Episode
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.DiscussionListPlaceholder
import com.uwu.animex.ui.common.DiscussionRowPlaceholder
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.UiState
import com.uwu.animex.ui.common.UiStateContent
import com.uwu.animex.ui.common.animateItemExpressive
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.discussion.DiscussionRow
import com.uwu.animex.ui.discussion.ThreadState
import com.uwu.animex.ui.viewmodel.DiscussionViewModel
import com.uwu.animex.ui.viewmodel.PlayerViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowDown
import io.github.wolfeleo2.solaricons.lineduotone.ArrowLeft
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import io.github.wolfeleo2.solaricons.lineduotone.CloudOff
import io.github.wolfeleo2.solaricons.lineduotone.Dialog2
import io.github.wolfeleo2.solaricons.lineduotone.HighQuality
import io.github.wolfeleo2.solaricons.lineduotone.Lock
import io.github.wolfeleo2.solaricons.lineduotone.LockUnlocked
import io.github.wolfeleo2.solaricons.lineduotone.Refresh
import top.yukonga.miuix.kmp.glass.glassPress

@Composable
internal fun OverlayButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    enabled: Boolean = true,
    containerColor: Color = PlayerGlassFill,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = hapticClick(block = onClick),
        enabled = enabled,
        shape = CircleShape,
        color = if (enabled) containerColor else containerColor.copy(alpha = 0.45f),
        border = PlayerGlassBorder,
        interactionSource = interactionSource,
        modifier = modifier.size(size).glassPress(interactionSource = interactionSource),
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
internal fun EmbedTopBar(
    title: String,
    showSources: Boolean,
    locked: Boolean,
    onBack: () -> Unit,
    onSources: () -> Unit,
    onLock: (Boolean) -> Unit,
    showLock: Boolean = true,
    onComment: (() -> Unit)? = null,
    compact: Boolean = false,
) {
    Box(Modifier.fillMaxSize()) {
        if (!locked) {
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .then(if (compact) Modifier else Modifier.safeDrawingPadding())
                    .padding(horizontal = 4.dp, vertical = if (compact) 4.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OverlayButton(onBack) {
                    Icon(
                        if (compact) SolarIcons.LineDuotone.AltArrowDown.imageVector else SolarIcons.LineDuotone.ArrowLeft.imageVector,
                        contentDescription = if (compact) {
                            AppStrings.get(
                                R.string.str_minimize_to_mini_player,
                            )
                        } else {
                            AppStrings.get(R.string.str_back)
                        },
                        tint = Color.White,
                    )
                }
                Text(
                    title,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                )
                if (showSources) {
                    OverlayButton(onSources) {
                        Icon(
                            SolarIcons.LineDuotone.HighQuality.imageVector,
                            contentDescription = AppStrings.get(R.string.str_quality),
                            tint = Color.White,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }
                if (onComment != null) {
                    OverlayButton(onComment) {
                        Icon(
                            SolarIcons.LineDuotone.Dialog2.imageVector,
                            contentDescription = AppStrings.get(R.string.str_episode_comments),
                            tint = Color.White,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }
                if (showLock) {
                    OverlayButton({ onLock(true) }) {
                        Icon(
                            SolarIcons.LineDuotone.LockUnlocked.imageVector,
                            contentDescription = null,
                            tint = Color.White,
                        )
                    }
                }
            }
        } else {
            Box(Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(12.dp)) {
                OverlayButton({ onLock(false) }) {
                    Icon(
                        SolarIcons.LineDuotone.Lock.imageVector,
                        contentDescription = null,
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
internal fun EpisodePanel(
    movieId: String,
    currentEpId: String,
    currentIndex: String?,
    viewModel: PlayerViewModel,
    onPick: (Episode) -> Unit,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(movieId, currentIndex) {
        viewModel.openEpisodeList(movieId, currentIndex)
        viewModel.pinEpisode(movieId, currentIndex)
    }
    val state by viewModel.episodeList.collectAsStateWithLifecycle()
    val episodes =
        remember(state.episodes, state.pinned, state.newestFirst, currentEpId) {
            val pinned = state.pinned?.takeIf { it.id == currentEpId }
            val combined =
                if (pinned != null && state.episodes.none { it.id == currentEpId }) {
                    state.episodes + pinned
                } else {
                    state.episodes
                }
            if (state.newestFirst) {
                combined.sortedByDescending { it.index?.trim()?.toDoubleOrNull() ?: -1.0 }
            } else {
                combined.sortedBy { it.index?.trim()?.toDoubleOrNull() ?: -1.0 }
            }
        }
    val listState = rememberLazyListState()
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 5
        }
    }
    LaunchedEffect(nearEnd, state.hasMore, state.loadingMore, state.loading, state.moreError) {
        if (nearEnd && state.hasMore && !state.loadingMore && !state.loading && !state.moreError) {
            viewModel.loadMoreEpisodes()
        }
    }
    var scrolledToCurrent by remember(currentEpId) { mutableStateOf(false) }
    LaunchedEffect(episodes.size, currentEpId) {
        if (scrolledToCurrent) return@LaunchedEffect
        val i = episodes.indexOfFirst { it.id == currentEpId }
        if (i >= 0) {
            scrolledToCurrent = true
            if (i > 0) listState.scrollToItem(i)
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
    ) {
        Surface(
            modifier =
                Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(340.dp)
                    .pointerInput(Unit) { detectTapGestures { } },
            shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
            color = PlayerGlassPanelFill,
        ) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        AppStrings.get(R.string.str_episode),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    OverlayButton(onClick = onDismiss, size = 36.dp) {
                        Icon(
                            SolarIcons.LineDuotone.CloseCircle.imageVector,
                            contentDescription = AppStrings.get(R.string.str_close),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                val error = state.error
                when {
                    state.loading && episodes.isEmpty() ->
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AppLoadingIndicator(color = Color.White)
                        }
                    error != null && episodes.isEmpty() ->
                        ErrorState(
                            error,
                            { viewModel.openEpisodeList(movieId, currentIndex, force = true) },
                            Color.White,
                        )
                    else ->
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(episodes, key = { i, e -> e.id ?: "i$i" }) { _, ep ->
                                val current = ep.id == currentEpId
                                val rowInteraction = remember { MutableInteractionSource() }
                                Surface(
                                    onClick = hapticClick { onPick(ep) },
                                    shape = RoundedCornerShape(14.dp),
                                    color =
                                        if (current) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                        } else {
                                            Color.White.copy(alpha = 0.06f)
                                        },
                                    interactionSource = rowInteraction,
                                    modifier = Modifier.fillMaxWidth().glassPress(interactionSource = rowInteraction),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "Ep ${ep.index.orEmpty()}",
                                                color = Color.White,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                                            )
                                            ep.title?.takeIf { it.isNotBlank() }?.let {
                                                Text(
                                                    it,
                                                    color = Color(0xB3FFFFFF),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    style = MaterialTheme.typography.bodySmall,
                                                )
                                            }
                                        }
                                        if (Progress.isDone(ep.id)) {
                                            Icon(
                                                SolarIcons.LineDuotone.CheckCircle.imageVector,
                                                contentDescription = null,
                                                tint =
                                                    if (current) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        Color(0xB3FFFFFF)
                                                    },
                                            )
                                        }
                                    }
                                }
                            }
                            if (state.moreError) {
                                item(key = "more-retry") {
                                    TextButton(
                                        onClick = hapticClick { viewModel.loadMoreEpisodes() },
                                        modifier = Modifier.fillMaxWidth(),
                                        shapes = ButtonDefaults.shapes(),
                                    ) {
                                        Text(
                                            AppStrings.get(R.string.str_failed_to_load_more_try_again),
                                            color = Color.White,
                                        )
                                    }
                                }
                            } else if (state.loadingMore) {
                                items(
                                    count = 2,
                                    key = { "more-loading-placeholder-$it" },
                                    contentType = { "episode-placeholder" },
                                ) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(54.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .defaultPlaceholder(),
                                    )
                                }
                            }
                        }
                }
            }
        }
    }
}

@Composable
internal fun CommentsPanel(
    viewModel: DiscussionViewModel,
    onDismiss: () -> Unit,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit = { _, _, _ -> },
) {
    val cs = MaterialTheme.colorScheme
    val state by viewModel.state.collectAsStateWithLifecycle()
    val loadingMore by viewModel.loadingMore.collectAsStateWithLifecycle()
    val hasMore by viewModel.hasMore.collectAsStateWithLifecycle()
    val loadMoreError by viewModel.loadMoreError.collectAsStateWithLifecycle()
    val session by UserSession.user.collectAsStateWithLifecycle()
    val threads = remember { HashMap<String, ThreadState>() }
    val listState = rememberLazyListState()
    val items =
        when (val s = state) {
            is UiState.Ready -> s.value
            else -> emptyList()
        }

    fun threadOf(id: String): ThreadState = threads.getOrPut(id) { ThreadState() }

    fun toggleThread(parent: UserApi.Discussion) {
        val id = parent.id?.takeIf(String::isNotBlank) ?: return
        val thread = threadOf(id)
        if (thread.expanded) {
            thread.expanded = false
            return
        }
        thread.expanded = true
        thread.loading = true
        viewModel.loadReplies(parent) { loaded ->
            thread.replies = loaded
            thread.loading = false
        }
    }

    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(nearEnd, hasMore, loadingMore, loadMoreError, items.size) {
        if (nearEnd && hasMore && !loadingMore && !loadMoreError && items.isNotEmpty()) {
            viewModel.loadMore()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
    ) {
        Surface(
            modifier =
                Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(340.dp)
                    .pointerInput(Unit) { detectTapGestures { } },
            shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
            color = cs.surface.copy(alpha = 0.94f),
        ) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        AppStrings.get(R.string.str_comments),
                        color = cs.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    OverlayButton(
                        onClick = onDismiss,
                        size = 36.dp,
                        containerColor = cs.surfaceContainerHigh.copy(alpha = 0.85f),
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.CloseCircle.imageVector,
                            contentDescription = AppStrings.get(R.string.str_close),
                            tint = cs.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                UiStateContent(
                    state = state,
                    onRetry = { viewModel.refresh() },
                    loading = { DiscussionListPlaceholder() },
                ) { _ ->
                    if (items.isEmpty()) {
                        AnimatedEmptyState(
                            icon = SolarIcons.LineDuotone.Dialog2.imageVector,
                            title = AppStrings.get(R.string.str_no_comments_yet),
                            message = AppStrings.get(R.string.str_no_one_has_commented_on_this),
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(items, key = { index, d -> d.id ?: "item-$index" }) { _, d ->
                                DiscussionRow(
                                    discussion = d,
                                    currentUserId = session?.id,
                                    loggedIn = false,
                                    isEpisode = true,
                                    actionBusy = false,
                                    thread = d.id?.takeIf(String::isNotBlank)?.let(::threadOf),
                                    onToggleReplies = { toggleThread(d) },
                                    onStartReply = {},
                                    onEdit = { _, _, _ -> },
                                    onDelete = { _, _ -> },
                                    onReport = { _, _ -> },
                                    onReact = { _, _ -> },
                                    readOnly = true,
                                    onOpenProfile = onOpenProfile,
                                    modifier = animateItemExpressive(),
                                )
                            }
                            if (loadMoreError) {
                                item(key = "load-more-retry") {
                                    TextButton(
                                        onClick = hapticClick { viewModel.retryLoadMore() },
                                        modifier = Modifier.fillMaxWidth(),
                                        shapes = ButtonDefaults.shapes(),
                                    ) { Text(AppStrings.get(R.string.str_failed_to_load_more_try_again)) }
                                }
                            } else if (loadingMore) {
                                items(count = 2, key = { "load-more-placeholder-$it" }) { index ->
                                    DiscussionRowPlaceholder(fraction = listOf(0.7f, 0.5f)[index % 2])
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PlayerLoadError(
    title: String,
    message: String,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    compact: Boolean = false,
    minimized: Boolean = false,
    extra: @Composable () -> Unit = {},
) {
    if (minimized) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            IconButton(onClick = hapticClick(block = onRetry), shapes = IconButtonDefaults.shapes()) {
                Icon(
                    SolarIcons.LineDuotone.Refresh.imageVector,
                    contentDescription = AppStrings.get(R.string.str_try_again),
                    tint = Color.White,
                )
            }
        }
        return
    }
    Box(Modifier.fillMaxSize()) {
        val cs = MaterialTheme.colorScheme
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .padding(top = if (compact) 48.dp else 24.dp, bottom = if (compact) 8.dp else 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!compact) {
                Box(
                    Modifier
                        .size(64.dp)
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(cs.errorContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        SolarIcons.LineDuotone.CloudOff.imageVector,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                        tint = cs.error,
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
            Text(
                message,
                color = Color.White,
                style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                maxLines = if (compact) 3 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(if (compact) 8.dp else 16.dp))
            val retry: @Composable () -> Unit = {
                Button(
                    onClick = hapticClick(block = onRetry),
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Icon(SolarIcons.LineDuotone.Refresh.imageVector, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(AppStrings.get(R.string.str_try_again))
                }
            }
            if (compact) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    retry()
                    extra()
                }
            } else {
                retry()
                extra()
            }
        }
        EmbedTopBar(
            title = if (compact) "" else title,
            showSources = false,
            locked = false,
            onBack = onBack,
            onSources = {},
            onLock = {},
            showLock = false,
            compact = compact,
        )
    }
}

@Composable
internal fun WebEmbed(url: String) {
    val ctx = LocalContext.current
    val lifecycleOwner: LifecycleOwner = (ctx.findActivity() as? LifecycleOwner) ?: LocalLifecycleOwner.current
    val holder = remember { arrayOfNulls<WebView>(1) }

    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> holder[0]?.onPause()
                    Lifecycle.Event.ON_START -> holder[0]?.onResume()
                    else -> Unit
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    key(url) {
        val originalHost = remember(url) { Uri.parse(url).host }
        AndroidView(
            factory = { c ->
                WebView(c).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.javaScriptCanOpenWindowsAutomatically = false
                    settings.setSupportMultipleWindows(true)
                    webViewClient =
                        object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val target = request?.url ?: return false
                                val scheme = target.scheme?.lowercase()
                                if (scheme != "https") return true
                                return request.isForMainFrame &&
                                    request.hasGesture() &&
                                    !isSameOrSubdomain(target.host, originalHost)
                            }
                        }
                    loadUrl(url)
                    holder[0] = this
                }
            },
            onRelease = {
                if (holder[0] === it) holder[0] = null
                it.stopLoading()
                it.loadUrl("about:blank")
                it.onPause()
                it.destroy()
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private fun isSameOrSubdomain(
    candidate: String?,
    base: String?,
): Boolean {
    val c = candidate?.lowercase()?.trim('.').orEmpty()
    val b = base?.lowercase()?.trim('.').orEmpty()
    if (c.isEmpty() || b.isEmpty()) return false
    return c == b || c.endsWith(".$b") || b.endsWith(".$c")
}
