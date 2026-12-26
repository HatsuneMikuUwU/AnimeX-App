@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.uwu.animex.R
import com.uwu.animex.data.user.WaifuItem
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.fabBottomInset
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.viewmodel.WaifuViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.ArrowDown
import io.github.wolfeleo2.solaricons.lineduotone.ArrowUp
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.Eye
import io.github.wolfeleo2.solaricons.lineduotone.EyeClosed
import io.github.wolfeleo2.solaricons.lineduotone.Heart
import kotlinx.coroutines.flow.distinctUntilChanged
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleSurface

@Composable
fun WaifuScreen(
    userId: String = "",
    username: String = "",
    onBack: () -> Unit,
    onOpenCharacterTalk: ((npcId: String, npcName: String, npcImage: String) -> Unit)? = null,
    viewModel: WaifuViewModel =
        viewModel(
            factory = WaifuViewModel.factory(userId),
            key = "waifu:$userId",
        ),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val backdrop = rememberBlurBackdrop()

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbar.show(this, msg)
        }
    }

    val screenTitle =
        if (ui.isSelf) {
            stringResource(R.string.str_waifu_collection)
        } else if (username.isNotBlank()) {
            stringResource(R.string.fmt_waifu_user_title, username)
        } else {
            stringResource(R.string.str_waifu_collection)
        }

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
            Box(Modifier.fillMaxSize()) {
                ExpressivePullToRefreshBox(
                    isRefreshing = ui.refreshing,
                    onRefresh = { viewModel.load(isPullRefresh = true) },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when {
                        ui.loading && ui.editedItems.isEmpty() && ui.otherItems.isEmpty() -> {
                            if (ui.isSelf) {
                                SelfWaifuListPlaceholder()
                            } else {
                                OtherWaifuGridPlaceholder()
                            }
                        }
                        ui.error != null && ui.editedItems.isEmpty() && ui.otherItems.isEmpty() -> {
                            ErrorState(
                                message = ui.error ?: stringResource(R.string.str_waifu_load_failed),
                                onRetry = { viewModel.load() },
                            )
                        }
                        ui.isSelf -> {
                            if (ui.editedItems.isEmpty()) {
                                AnimatedEmptyState(
                                    icon = SolarIcons.LineDuotone.Heart.imageVector,
                                    title = stringResource(R.string.str_waifu_empty_title),
                                    message = stringResource(R.string.str_waifu_empty_mine_desc),
                                )
                            } else {
                                SelfWaifuList(
                                    items = ui.editedItems,
                                    saving = ui.saving,
                                    onMove = viewModel::moveItem,
                                    onToggleVisible = viewModel::toggleVisible,
                                    onOpenTalk = onOpenCharacterTalk,
                                )
                            }
                        }
                        else -> {
                            if (ui.otherItems.isEmpty()) {
                                AnimatedEmptyState(
                                    icon = SolarIcons.LineDuotone.Heart.imageVector,
                                    title = stringResource(R.string.str_waifu_empty_other_title),
                                    message = stringResource(R.string.str_waifu_empty_other_desc),
                                )
                            } else {
                                OtherWaifuGrid(
                                    items = ui.otherItems,
                                    loadingMore = ui.otherLoadingMore,
                                    hasMore = ui.otherHasMore,
                                    onLoadMore = viewModel::loadMoreOther,
                                    onOpenTalk = onOpenCharacterTalk,
                                )
                            }
                        }
                    }
                }

                if (ui.hasChanges) {
                    ExtendedFloatingActionButton(
                        onClick = hapticClick { viewModel.saveChanges() },
                        expanded = !ui.saving,
                        shape = RoundedCornerShape(16.dp),
                        icon = {
                            if (ui.saving) {
                                AppLoadingIndicator(
                                    Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            } else {
                                Icon(
                                    SolarIcons.LineDuotone.CheckCircle.imageVector,
                                    contentDescription = stringResource(R.string.str_save),
                                )
                            }
                        },
                        text = {
                            Text(
                                stringResource(
                                    if (ui.saving) R.string.str_waifu_saving else R.string.str_waifu_save_order,
                                ),
                            )
                        },
                        modifier =
                            Modifier
                                .align(Alignment.BottomEnd)
                                .padding(16.dp)
                                .padding(bottom = fabBottomInset()),
                    )
                }

                FloatingBulletinHost(
                    hostState = snackbar,
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 84.dp + LocalBottomInset.current),
                )
            }
        }
    }
}

@Composable
private fun SelfWaifuList(
    items: List<WaifuItem>,
    saving: Boolean,
    onMove: (Int, Int) -> Unit,
    onToggleVisible: (Int, Boolean) -> Unit,
    onOpenTalk: ((npcId: String, npcName: String, npcImage: String) -> Unit)?,
) {
    val cs = MaterialTheme.colorScheme
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp + LocalTopInset.current,
                bottom = 96.dp + LocalBottomInset.current,
            ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item(key = "waifu-hint") {
            Text(
                text = stringResource(R.string.str_waifu_manage_hint),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, end = 6.dp, bottom = 10.dp),
            )
        }
        itemsIndexed(items, key = { _, item -> item.id }, contentType = { _, _ -> "waifu" }) { index, item ->
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(groupedItemShape(index, items.size))
                        .cardBackground()
                        .then(
                            if (onOpenTalk != null) {
                                Modifier.hapticClick {
                                    onOpenTalk(item.id, item.displayName, item.image.orEmpty())
                                }
                            } else {
                                Modifier
                            },
                        ).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = item.image,
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .size(width = 52.dp, height = 68.dp)
                            .alpha(if (item.isVisible) 1f else 0.45f)
                            .squircleSurface(color = cs.surfaceContainerHighest, cornerRadius = 14.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (item.isVisible) cs.onSurface else cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector =
                                if (item.isVisible) SolarIcons.LineDuotone.Eye.imageVector else SolarIcons.LineDuotone.EyeClosed.imageVector,
                            contentDescription = null,
                            tint = if (item.isVisible) cs.primary else cs.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text =
                                stringResource(
                                    if (item.isVisible) R.string.str_waifu_visible else R.string.str_waifu_hidden,
                                ),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = hapticClick { onMove(index, index - 1) },
                        enabled = !saving && index > 0,
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.ArrowUp.imageVector,
                            contentDescription = stringResource(R.string.str_move_up),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = hapticClick { onMove(index, index + 1) },
                        enabled = !saving && index < items.lastIndex,
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.ArrowDown.imageVector,
                            contentDescription = stringResource(R.string.str_move_down),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Switch(
                    checked = item.isVisible,
                    enabled = !saving,
                    onCheckedChange = { onToggleVisible(index, it) },
                )
            }
        }
    }
}

@Composable
private fun OtherWaifuGrid(
    items: List<WaifuItem>,
    loadingMore: Boolean,
    hasMore: Boolean,
    onLoadMore: () -> Unit,
    onOpenTalk: ((npcId: String, npcName: String, npcImage: String) -> Unit)?,
) {
    val cs = MaterialTheme.colorScheme
    val gridState = rememberLazyGridState()

    LaunchedEffect(gridState, hasMore, loadingMore) {
        if (!hasMore || loadingMore) return@LaunchedEffect
        snapshotFlow {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index ?: 0
            val total = gridState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 4
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd) onLoadMore()
        }
    }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = 148.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp + LocalTopInset.current,
                bottom = 16.dp + LocalBottomInset.current,
            ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(items, key = { it.id }) { item ->
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.74f)
                        .then(
                            if (onOpenTalk != null) {
                                Modifier.hapticClick {
                                    onOpenTalk(item.id, item.displayName, item.image.orEmpty())
                                }
                            } else {
                                Modifier
                            },
                        ).squircleSurface(color = cs.surfaceContainerHigh, cornerRadius = 20.dp),
            ) {
                AsyncImage(
                    model = item.image,
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.18f),
                                    Color.Black.copy(alpha = 0.78f),
                                ),
                            ),
                        ),
                )
                Column(
                    modifier =
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp),
                ) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (loadingMore) {
            items(2, key = { "waifu-load-more-$it" }) {
                OtherWaifuCardPlaceholder()
            }
        }
    }
}

@Composable
private fun SelfWaifuListPlaceholder(count: Int = 6) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp + LocalTopInset.current,
                bottom = 96.dp + LocalBottomInset.current,
            ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        userScrollEnabled = false,
    ) {
        item(key = "waifu-hint-ph") {
            Text(
                text = "Placeholder hint text",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                modifier =
                    Modifier
                        .fillMaxWidth(0.78f)
                        .padding(start = 6.dp, end = 6.dp, bottom = 10.dp)
                        .defaultPlaceholder(),
            )
        }
        items(count, key = { "waifu-self-ph-$it" }) { index ->
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(groupedItemShape(index, count))
                        .cardBackground()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(width = 52.dp, height = 68.dp)
                            .squircleClip(14.dp)
                            .defaultPlaceholder(),
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Placeholder name",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth(0.62f).defaultPlaceholder(),
                    )
                    Text(
                        text = "Tampil di profil",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth(0.42f).defaultPlaceholder(),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier =
                        Modifier
                            .size(width = 48.dp, height = 28.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .defaultPlaceholder(),
                )
            }
        }
    }
}

@Composable
private fun OtherWaifuGridPlaceholder(count: Int = 8) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 148.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp + LocalTopInset.current,
                bottom = 16.dp + LocalBottomInset.current,
            ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        userScrollEnabled = false,
    ) {
        items(count, key = { "waifu-other-ph-$it" }) {
            OtherWaifuCardPlaceholder()
        }
    }
}

@Composable
private fun OtherWaifuCardPlaceholder() {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.74f)
                .squircleClip(20.dp)
                .defaultPlaceholder(),
    )
}
