@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.profile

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.user.BattlePokemon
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
import com.uwu.animex.ui.viewmodel.ProfileOtherPokemonViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Gamepad

@Composable
fun ProfileOtherPokemonScreen(
    userId: String,
    username: String = "",
    onBack: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()
    val viewModel: ProfileOtherPokemonViewModel =
        viewModel(
            key = "other_pokemon:$userId",
            factory = ProfileOtherPokemonViewModel.factory(userId = userId),
        )
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    val items = ui.items
    val loading = ui.loading
    val refreshing = ui.refreshing
    val loadingMore = ui.loadingMore
    val hasMore = ui.hasMore
    val error = ui.error

    val screenTitle =
        if (username.isNotBlank()) {
            "${AppStrings.get(R.string.str_profile_pokemon)} \u2022 $username"
        } else {
            AppStrings.get(R.string.str_profile_pokemon)
        }

    fun loadFirstPage(
        isPullRefresh: Boolean,
        forceRefresh: Boolean = isPullRefresh,
    ) = viewModel.loadFirstPage(isPullRefresh = isPullRefresh, forceRefresh = forceRefresh)

    fun loadNextPage() = viewModel.loadNextPage()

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
                                message = error,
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
                                val lastVisible = listState.layoutInfo.visibleItemsInfo
                                    .lastOrNull()
                                    ?.index ?: 0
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
