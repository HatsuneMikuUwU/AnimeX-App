@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.user.BattleRankEntry
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserDiskCache
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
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
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.CupStar
import kotlinx.coroutines.launch

@Composable
fun PokemonBattleRankScreen(
    onBack: () -> Unit,
    onOpenUser: (userId: String, username: String?, avatar: String?) -> Unit,
) {
    val backdrop = rememberBlurBackdrop()
    val scope = rememberCoroutineScope()
    val myId = UserSession.userId()

    val initialRank = remember(myId) { UserDiskCache.peekBattleRankList(myId) }
    var rankList by remember(myId) { mutableStateOf(initialRank ?: emptyList()) }
    var loading by remember(myId) { mutableStateOf(initialRank == null) }
    var refreshing by remember(myId) { mutableStateOf(false) }
    var error by remember(myId) { mutableStateOf<String?>(null) }

    fun loadRank(isPullRefresh: Boolean) {
        if (isPullRefresh) {
            refreshing = true
        } else if (rankList.isEmpty()) {
            loading = true
        }
        error = null
        scope.launch {
            if (!isPullRefresh && rankList.isEmpty()) {
                UserDiskCache.readStaleBattleRankList(myId)?.takeIf { it.isNotEmpty() }?.let {
                    rankList = it
                    loading = false
                }
            }
            runSuspendCatching { UserApi.battleRankList(forceRefresh = isPullRefresh) }
                .onSuccess { rankList = it }
                .onFailure { if (rankList.isEmpty()) error = it.message }
            loading = false
            refreshing = false
        }
    }

    LaunchedEffect(myId) { loadRank(isPullRefresh = false) }

    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        AppStrings.get(R.string.str_battle_tab_rank),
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
                onRefresh = { loadRank(isPullRefresh = true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    loading && rankList.isEmpty() -> BattleRankPlaceholder()
                    error != null && rankList.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ErrorState(
                                message = error ?: AppStrings.get(R.string.str_server_returned_error),
                                onRetry = { loadRank(isPullRefresh = false) },
                            )
                        }
                    }
                    rankList.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AnimatedEmptyState(
                                icon = SolarIcons.LineDuotone.CupStar.imageVector,
                                title = AppStrings.get(R.string.str_battle_rank_empty),
                            )
                        }
                    }
                    else -> {
                        val listState = rememberLazyListState()
                        Box(Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                                contentPadding =
                                    PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = LocalTopInset.current + 16.dp,
                                        bottom = LocalBottomInset.current + 20.dp,
                                    ),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                itemsIndexed(rankList, key = { i, r -> "rank:${r.userId}:$i" }) { index, entry ->
                                    BattleRankRow(
                                        entry = entry,
                                        position = index + 1,
                                        index = index,
                                        count = rankList.size,
                                        onClick = {
                                            if (entry.userId.isNotBlank()) {
                                                onOpenUser(entry.userId, entry.username, entry.pokemonUrls.firstOrNull())
                                            }
                                        },
                                    )
                                }
                            }
                            ScrollEdgeButtons(
                                listState = listState,
                                bottomPadding = 16.dp + LocalBottomInset.current,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BattleRankRow(
    entry: BattleRankEntry,
    position: Int,
    index: Int,
    count: Int,
    onClick: () -> Unit,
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
                .clickable(onClick = hapticClick { onClick() })
                .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (position <= 3) cs.primaryContainer else cs.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "#$position",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (position <= 3) cs.onPrimaryContainer else cs.onSurfaceVariant,
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = entry.username,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${entry.rank.ifBlank { "Trainer" }} \u2022 ${entry.bp} BP",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            entry.pokemonUrls.take(3).forEach { url ->
                AsyncImage(
                    model = ImageRequest.Builder(ctx).data(url).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(cs.surfaceContainerHigh),
                )
            }
        }
    }
}

@Composable
private fun BattleRankPlaceholder() {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = LocalTopInset.current + 16.dp,
                ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(8) { i ->
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(66.dp)
                        .clip(groupedItemShape(i, 8))
                        .defaultPlaceholder(visible = true),
            )
        }
    }
}
