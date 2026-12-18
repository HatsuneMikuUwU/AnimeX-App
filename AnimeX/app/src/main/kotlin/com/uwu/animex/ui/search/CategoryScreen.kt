@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.ExploreItem
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ExploreListPlaceholder
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.UiStateContent
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.viewmodel.CharactersViewModel
import com.uwu.animex.ui.viewmodel.ExploreViewModels
import com.uwu.animex.ui.viewmodel.GenresViewModel
import com.uwu.animex.ui.viewmodel.LoadViewModel
import com.uwu.animex.ui.viewmodel.StudiosViewModel
import com.uwu.animex.ui.viewmodel.TypesViewModel
import com.uwu.animex.ui.viewmodel.YearsViewModel

@Composable
fun CategoryScreen(
    onBack: () -> Unit,
    onFilter: (kind: String, id: String, title: String) -> Unit,
) {
    val vm: GenresViewModel = viewModel(factory = ExploreViewModels.genresFactory())
    ExploreListScaffold(
        title = AppStrings.get(R.string.str_categories),
        onBack = onBack,
        emptyMessage = AppStrings.get(R.string.str_no_categories_found),
        viewModel = vm,
    ) { item ->
        GenreCard(item, modifier = Modifier.fillMaxWidth()) {
            val filterId = item.id?.takeIf { it.isNotBlank() } ?: item.displayName
            onFilter("genre", filterId, item.displayName)
        }
    }
}

@Composable
fun StudioScreen(
    onBack: () -> Unit,
    onFilter: (kind: String, id: String, title: String) -> Unit,
) {
    val vm: StudiosViewModel = viewModel(factory = ExploreViewModels.studiosFactory())
    ExploreListScaffold(
        title = AppStrings.get(R.string.str_studios),
        onBack = onBack,
        emptyMessage = AppStrings.get(R.string.str_no_studios_found),
        viewModel = vm,
        cardHeight = 80.dp,
    ) { item ->
        TypeCard(
            item.displayName,
            modifier = Modifier.fillMaxWidth(),
            supporting = AppStrings.get(R.string.str_anime_studios),
            showTrailing = true,
        ) {
            onFilter("studio", item.displayName, item.displayName)
        }
    }
}

@Composable
fun TypeScreen(
    onBack: () -> Unit,
    onFilter: (kind: String, id: String, title: String) -> Unit,
) {
    val vm: TypesViewModel = viewModel(factory = ExploreViewModels.typesFactory())
    ExploreListScaffold(
        title = AppStrings.get(R.string.str_types),
        onBack = onBack,
        emptyMessage = AppStrings.get(R.string.str_no_types_found),
        viewModel = vm,
        cardHeight = 80.dp,
    ) { item ->
        val label = AppStrings.animeType(item.displayName)
        TypeCard(
            label,
            modifier = Modifier.fillMaxWidth(),
            supporting = AppStrings.get(R.string.str_format),
            showTrailing = true,
        ) {
            onFilter("type", item.displayName, label)
        }
    }
}

@Composable
fun YearScreen(
    onBack: () -> Unit,
    onFilter: (kind: String, id: String, title: String) -> Unit,
) {
    val vm: YearsViewModel = viewModel(factory = ExploreViewModels.yearsFactory())
    ExploreListScaffold(
        title = AppStrings.get(R.string.str_years),
        onBack = onBack,
        emptyMessage = AppStrings.get(R.string.str_no_years_found),
        viewModel = vm,
    ) { item ->
        YearCard(item, modifier = Modifier.fillMaxWidth()) {
            onFilter("year", item.displayName, item.displayName)
        }
    }
}

@Composable
fun CharacterScreen(
    onBack: () -> Unit,
    onOpenTalk: (npcId: String, npcName: String, npcImage: String) -> Unit,
) {
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    if (!animeinAccountEnabled) {
        val backdrop = rememberBlurBackdrop()
        Scaffold(
            topBar = {
                FloatingTopBar(
                    backdrop = backdrop,
                    onBack = onBack,
                    title = {
                        Text(
                            "Karakter",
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
                AnimatedEmptyState(
                    icon = Icons.Outlined.Face,
                    title = "Karakter",
                    message = AppStrings.get(R.string.str_animein_account_disabled_reason),
                )
            }
        }
        return
    }
    val vm: CharactersViewModel = viewModel(factory = ExploreViewModels.charactersFactory())
    ExploreListScaffold(
        title = "Karakter",
        onBack = onBack,
        emptyMessage = "Belum ada karakter",
        viewModel = vm,
    ) { item ->
        CharacterCard(
            name = item.displayName,
            imageUrl = item.imageUrl,
            subtitle = item.subtitle,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val npcId = item.id?.takeIf { it.isNotBlank() } ?: return@CharacterCard
            onOpenTalk(npcId, item.displayName, item.imageUrl.orEmpty())
        }
    }
}

@Composable
private fun ExploreListScaffold(
    title: String,
    onBack: () -> Unit,
    emptyMessage: String,
    viewModel: LoadViewModel<List<ExploreItem>>,
    cardHeight: Dp = 92.dp,
    itemContent: @Composable (ExploreItem) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()

    val backdrop = rememberBlurBackdrop()
    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = { Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        },
        containerColor = screenContainerColor(),
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            ExpressivePullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { viewModel.refresh() },
                errors = viewModel.refreshError,
                modifier = Modifier.fillMaxSize(),
            ) {
                UiStateContent(
                    state = state,
                    onRetry = { viewModel.refresh() },
                    loading = { ExploreListPlaceholder(cardHeight) },
                ) { list ->
                    if (list.isEmpty()) {
                        AnimatedEmptyState(icon = Icons.Outlined.SearchOff, title = emptyMessage)
                    } else {
                        LazyColumn(
                            Modifier.fillMaxSize(),
                            contentPadding =
                                PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 12.dp + LocalTopInset.current,
                                    bottom = 8.dp + LocalBottomInset.current,
                                ),
                        ) {
                            val unique = list.distinctBy { it.id ?: it.displayName }
                            items(
                                unique,
                                key = { it.id ?: it.displayName },
                                contentType = { "category-item" },
                            ) { item ->
                                Box(Modifier.padding(vertical = 4.dp)) {
                                    itemContent(item)
                                }
                            }
                            item { Spacer(Modifier.height(16.dp)) }
                        }
                    }
                }
            }
        }
    }
}
