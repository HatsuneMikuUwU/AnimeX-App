@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.profile

import com.uwu.animex.core.cache.UserDiskCache
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.user.BattlePokemon
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.ScrollEdgeButtons
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Gamepad
import kotlinx.coroutines.launch

@Composable
fun ProfileOtherPokemonScreen(
    userId: String,
    username: String = "",
    onBack: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()
    val scope = rememberCoroutineScope()
    val myId = UserSession.userId().orEmpty().ifBlank { "0" }
    val firstPageCacheKey = "other:$myId:${userId.trim()}:1"
    val initialItems = remember(firstPageCacheKey) { UserDiskCache.peekOtherPokemon(firstPageCacheKey) }

    var items by remember(userId) { mutableStateOf(initialItems ?: emptyList()) }
    var page by remember(userId) { mutableIntStateOf(1) }
    var loading by remember(userId) { mutableStateOf(initialItems == null) }
    var refreshing by remember(userId) { mutableStateOf(false) }
    var loadingMore by remember(userId) { mutableStateOf(false) }
    var hasMore by remember(userId) { mutableStateOf(true) }
    var error by remember(userId) { mutableStateOf<String?>(null) }

    val screenTitle =
        if (username.isNotBlank()) {
            "${AppStrings.get(R.string.str_profile_pokemon)} \u2022 $username"
        } else {
            AppStrings.get(R.string.str_profile_pokemon)
        }

    fun loadFirstPage(
        isPullRefresh: Boolean,
        forceRefresh: Boolean = isPullRefresh,
    ) {
        if (isPullRefresh) {
            refreshing = true
        } else if (items.isEmpty()) {
            loading = true
        }
        error = null
        scope.launch {
            if (!forceRefresh && items.isEmpty()) {
                UserDiskCache.readStaleOtherPokemon(firstPageCacheKey)?.takeIf { it.isNotEmpty() }?.let { stale ->
                    items = stale
                    loading = false
                }
            }
            runSuspendCatching {
                UserApi.otherProfilePokemon(targetUserId = userId, page = 1, forceRefresh = forceRefresh)
            }.onSuccess { list ->
                items = list
                page = 1
                hasMore = list.size >= 10
            }.onFailure { err ->
                if (items.isEmpty()) {
                    error = err.toUserMessage()
                }
            }
            loading = false
            refreshing = false
        }
    }

    fun loadNextPage() {
        if (loading || refreshing || loadingMore || !hasMore) return
        val nextPage = page + 1
        loadingMore = true
        scope.launch {
            runSuspendCatching {
                UserApi.otherProfilePokemon(targetUserId = userId, page = nextPage, forceRefresh = false)
            }.onSuccess { more ->
                if (more.isEmpty()) {
                    hasMore = false
                } else {
                    val existing = items.map { "${it.id}:${it.no}" }.toSet()
                    val filtered = more.filter { "${it.id}:${it.no}" !in existing }
                    items = items + filtered
                    page = nextPage
                    hasMore = more.size >= 10 && filtered.isNotEmpty()
                }
            }.onFailure {
                hasMore = false
            }
            loadingMore = false
        }
    }

    LaunchedEffect(userId) { loadFirstPage(isPullRefresh = false) }

    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        screenTitle,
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
                onRefresh = { loadFirstPage(isPullRefresh = true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    loading && items.isEmpty() -> {
                        OtherPokemonPlaceholder()
                    }
                    error != null && items.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ErrorState(
                                message = error ?: AppStrings.get(R.string.str_server_returned_error),
                                onRetry = { loadFirstPage(isPullRefresh = false, forceRefresh = true) },
                            )
                        }
                    }
                    items.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AnimatedEmptyState(
                                icon = SolarIcons.LineDuotone.Gamepad.imageVector,
                                title = AppStrings.get(R.string.str_profile_pokemon_empty),
                            )
                        }
                    }
                    else -> {
                        val listState = rememberLazyListState()
                        val shouldLoadMore by remember {
                            derivedStateOf {
                                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                                val total = listState.layoutInfo.totalItemsCount
                                total > 0 && lastVisible >= total - 4
                            }
                        }
                        LaunchedEffect(shouldLoadMore) {
                            if (shouldLoadMore) loadNextPage()
                        }

                        Box(Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                                contentPadding =
                                    PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = LocalTopInset.current + 16.dp,
                                        bottom = LocalBottomInset.current + 16.dp,
                                    ),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                itemsIndexed(items, key = { i, p -> "${p.id}:${p.no}:$i" }) { index, pokemon ->
                                    OtherPokemonRow(
                                        pokemon = pokemon,
                                        index = index,
                                        count = items.size,
                                    )
                                }
                                if (loadingMore) {
                                    item(key = "loading_more") {
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 16.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            AppLoadingIndicator(modifier = Modifier.size(28.dp))
                                        }
                                    }
                                }
                            }
                            ScrollEdgeButtons(listState = listState)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OtherPokemonRow(
    pokemon: BattlePokemon,
    index: Int,
    count: Int,
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalPlatformContext.current
    val shape = groupedItemShape(index, count)

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .cardBackground()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(cs.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            val spriteUrl = pokemon.spriteUrl
            if (!spriteUrl.isNullOrBlank()) {
                val request =
                    remember(spriteUrl) {
                        ImageRequest
                            .Builder(ctx)
                            .data(spriteUrl)
                            .build()
                    }
                AsyncImage(
                    model = request,
                    contentDescription = pokemon.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(48.dp),
                )
            } else {
                Icon(
                    SolarIcons.LineDuotone.Gamepad.imageVector,
                    contentDescription = null,
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = pokemon.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = cs.secondaryContainer,
                ) {
                    Text(
                        text = pokemon.formattedNo,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Lv.${pokemon.battleLv}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.primary,
                )
                if (pokemon.battleCp > 0) {
                    Text(
                        text = "CP ${pokemon.battleCp}",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                    )
                }
            }

            if (pokemon.hp > 0 || pokemon.atk > 0 || pokemon.def > 0 || pokemon.spd > 0) {
                Text(
                    text = "HP ${pokemon.hp} \u2022 ATK ${pokemon.atk} \u2022 DEF ${pokemon.def} \u2022 SPD ${pokemon.spd}",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun OtherPokemonPlaceholder() {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = LocalTopInset.current + 16.dp,
                    bottom = LocalBottomInset.current + 16.dp,
                ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(7) { i ->
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                        .clip(groupedItemShape(i, 7))
                        .defaultPlaceholder(true),
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}
