@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.user.ExploreCharacter
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.squircle.squircleSurface

@Composable
fun ExploreCharScreen(
    onBack: () -> Unit,
    onOpenTalk: (npcId: String, npcName: String, npcImage: String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val backdrop = rememberBlurBackdrop()
    val gridState = rememberLazyGridState()
    val queryState = rememberTextFieldState()

    var items by remember { mutableStateOf<List<ExploreCharacter>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var page by remember { mutableIntStateOf(0) }
    var hasMore by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load(isPullRefresh: Boolean = false) {
        scope.launch {
            if (isPullRefresh) refreshing = true else loading = true
            error = null
            runSuspendCatching { UserApi.exploreCharacters(page = 0) }
                .onSuccess { list ->
                    items = list
                    page = 0
                    hasMore = list.size >= 10
                }.onFailure { err ->
                    error = err.message ?: "Gagal memuat daftar karakter"
                }
            loading = false
            refreshing = false
        }
    }

    fun loadMore() {
        if (loadingMore || !hasMore) return
        scope.launch {
            loadingMore = true
            val nextPage = page + 1
            runSuspendCatching { UserApi.exploreCharacters(page = nextPage) }
                .onSuccess { more ->
                    val existing = items.map { it.id }.toSet()
                    val fresh = more.filter { it.id !in existing }
                    if (fresh.isEmpty()) {
                        hasMore = false
                    } else {
                        items = items + fresh
                        page = nextPage
                        hasMore = more.size >= 10
                    }
                }.onFailure {
                    hasMore = false
                }
            loadingMore = false
        }
    }

    LaunchedEffect(Unit) { load() }

    val query = queryState.text.toString().trim()
    val filtered =
        remember(items, query) {
            if (query.isEmpty()) {
                items
            } else {
                items.filter { ch ->
                    ch.displayName.contains(query, ignoreCase = true) ||
                        ch.name.contains(query, ignoreCase = true) ||
                        ch.description.contains(query, ignoreCase = true)
                }
            }
        }

    LaunchedEffect(gridState, hasMore, loadingMore, query) {
        if (query.isNotEmpty() || !hasMore || loadingMore) return@LaunchedEffect
        snapshotFlow {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = gridState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 4
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd) loadMore()
        }
    }

    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        "Explore Karakter",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
        containerColor = screenContainerColor(),
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            ExpressivePullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { load(isPullRefresh = true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    loading && items.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            LoadingIndicator()
                        }
                    }
                    error != null && items.isEmpty() -> {
                        ErrorState(
                            message = "Gagal memuat karakter",
                            detail = error,
                            onRetry = { load() },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    items.isEmpty() -> {
                        AnimatedEmptyState(
                            icon = Icons.Outlined.Face,
                            title = "Belum ada karakter",
                            message = "Karakter Animein belum tersedia saat ini.",
                        )
                    }
                    else -> {
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Adaptive(minSize = 156.dp),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding =
                                PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 12.dp + LocalTopInset.current,
                                    bottom = 24.dp + LocalBottomInset.current,
                                ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item(key = "search-bar", span = { GridItemSpan(maxLineSpan) }) {
                                OutlinedTextField(
                                    state = queryState,
                                    placeholder = { Text("Cari karakter...") },
                                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                                    trailingIcon =
                                        if (query.isNotEmpty()) {
                                            {
                                                IconButton(onClick = { queryState.clearText() }) {
                                                    Icon(Icons.Outlined.Close, contentDescription = "Hapus")
                                                }
                                            }
                                        } else {
                                            null
                                        },
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                )
                            }

                            if (filtered.isEmpty()) {
                                item(key = "empty-filter", span = { GridItemSpan(maxLineSpan) }) {
                                    Box(
                                        Modifier.fillMaxWidth().padding(vertical = 48.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Karakter \"$query\" tidak ditemukan",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            } else {
                                items(filtered, key = { it.id }) { ch ->
                                    ExploreCharCard(
                                        character = ch,
                                        onClick = {
                                            onOpenTalk(ch.id, ch.displayName, ch.image.orEmpty())
                                        },
                                    )
                                }
                            }

                            if (loadingMore) {
                                item(key = "loading-more", span = { GridItemSpan(maxLineSpan) }) {
                                    Box(
                                        Modifier.fillMaxWidth().height(56.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        LoadingIndicator(Modifier.size(28.dp))
                                    }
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
private fun ExploreCharCard(
    character: ExploreCharacter,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val isLocked =
        character.keyStatus.equals("locked", ignoreCase = true) ||
            character.keyStatus.equals("lock", ignoreCase = true)

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
                .hapticClick(onClick = onClick)
                .squircleSurface(color = cs.surfaceContainerHigh, cornerRadius = 22.dp),
    ) {
        AsyncImage(
            model = character.image,
            contentDescription = character.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.08f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.84f),
                        ),
                    ),
                ),
        )
        Surface(
            color =
                if (isLocked) {
                    cs.surfaceContainerHighest.copy(alpha = 0.88f)
                } else {
                    cs.primaryContainer.copy(alpha = 0.90f)
                },
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = if (isLocked) Icons.Outlined.Lock else Icons.Outlined.ChatBubbleOutline,
                    contentDescription = null,
                    tint = if (isLocked) cs.onSurfaceVariant else cs.onPrimaryContainer,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = if (isLocked) "Terkunci" else "Talk",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isLocked) cs.onSurfaceVariant else cs.onPrimaryContainer,
                )
            }
        }
        Column(
            modifier =
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = character.displayName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (character.description.isNotBlank()) {
                Text(
                    text = character.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
