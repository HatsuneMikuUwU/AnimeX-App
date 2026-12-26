@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.nekopoi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.data.nekopoi.NekopoiGenre
import com.uwu.animex.data.nekopoi.NekopoiItem
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.GridPlaceholder
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.contentTopPadding
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.viewmodel.NekopoiBrowseMode
import com.uwu.animex.ui.viewmodel.NekopoiListViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.ClapperboardPlay
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import io.github.wolfeleo2.solaricons.lineduotone.Filter
import io.github.wolfeleo2.solaricons.lineduotone.Magnifier

private val INDEX_LETTERS = listOf("0-9") + ('A'..'Z').map { it.toString() }

@Composable
fun NekopoiListScreen(
    onBack: () -> Unit,
    onOpenItem: (NekopoiItem) -> Unit,
    initialCategory: String = "",
    initialGenreId: Int = 0,
    viewModel: NekopoiListViewModel = viewModel(),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val backdrop = rememberBlurBackdrop()
    val gridState = rememberLazyGridState()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var showGenreSheet by rememberSaveable { mutableStateOf(false) }
    val searchState = rememberTextFieldState(initialText = ui.searchQuery)

    LaunchedEffect(initialCategory, initialGenreId) {
        when {
            initialCategory.isNotBlank() -> viewModel.selectCategory(initialCategory)
            initialGenreId > 0 -> {
                viewModel.ensureGenresLoaded()
                viewModel.applyGenreFilter(setOf(initialGenreId))
            }
        }
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = gridState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 4 && ui.hasMore && !ui.loading && !ui.loadingMore
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.loadMore()
    }

    Scaffold(
        containerColor = screenContainerColor(),
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = {
                    if (searchExpanded) {
                        searchExpanded = false
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
                        if (ui.mode == NekopoiBrowseMode.SEARCH) {
                            searchState.clearText()
                            viewModel.selectRecent()
                        }
                    } else {
                        onBack()
                    }
                },
                title = {
                    if (searchExpanded) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BasicTextField(
                                state = searchState,
                                modifier = Modifier.weight(1f),
                                textStyle =
                                    MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                onKeyboardAction = {
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    viewModel.submitSearch(searchState.text.toString())
                                },
                                lineLimits = TextFieldLineLimits.SingleLine,
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                decorator = { innerTextField ->
                                    Box(contentAlignment = Alignment.CenterStart) {
                                        if (searchState.text.isEmpty()) {
                                            Text(
                                                text = stringResource(R.string.str_nekopoi_search_hint),
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        innerTextField()
                                    }
                                },
                            )
                            if (searchState.text.isNotEmpty()) {
                                IconButton(
                                    onClick =
                                        hapticClick {
                                            searchState.clearText()
                                            viewModel.selectRecent()
                                        },
                                    shapes = IconButtonDefaults.shapes(),
                                ) {
                                    Icon(
                                        SolarIcons.LineDuotone.CloseCircle.imageVector,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    } else {
                        val headerTitle =
                            if (ui.mode == NekopoiBrowseMode.CATEGORY && !ui.selectedCategory.isNullOrBlank()) {
                                ui.selectedCategory.orEmpty()
                            } else {
                                stringResource(R.string.str_nekopoi)
                            }
                        Text(
                            text = headerTitle,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick =
                            hapticClick {
                                if (searchExpanded) {
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    viewModel.submitSearch(searchState.text.toString())
                                } else {
                                    searchExpanded = true
                                }
                            },
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.Magnifier.imageVector,
                            contentDescription = stringResource(R.string.str_nekopoi_search_hint),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(
                        onClick =
                            hapticClick {
                                viewModel.ensureGenresLoaded()
                                showGenreSheet = true
                            },
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.Filter.imageVector,
                            contentDescription = stringResource(R.string.str_nekopoi_genres),
                            tint =
                                if (ui.selectedGenreIds.isNotEmpty()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                        )
                    }
                },
            )
        },
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            ExpressivePullToRefreshBox(
                isRefreshing = ui.refreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    ui.loading && ui.items.isEmpty() -> {
                        GridPlaceholder()
                    }
                    ui.error != null && ui.items.isEmpty() -> {
                        ErrorState(
                            message = ui.error ?: stringResource(R.string.str_nekopoi_load_failed),
                            onRetry = viewModel::refresh,
                        )
                    }
                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(100.dp),
                            state = gridState,
                            modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                            contentPadding =
                                PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = contentTopPadding(),
                                    bottom = 16.dp + LocalBottomInset.current,
                                ),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "mode-chips") {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                ) {
                                    item(key = "chip-recent") {
                                        FilterChip(
                                            selected = ui.mode == NekopoiBrowseMode.RECENT,
                                            onClick = hapticClick { viewModel.selectRecent() },
                                            label = { Text(stringResource(R.string.str_nekopoi_recent)) },
                                        )
                                    }
                                    item(key = "chip-index") {
                                        FilterChip(
                                            selected = ui.mode == NekopoiBrowseMode.INDEX,
                                            onClick = hapticClick { viewModel.selectIndex() },
                                            label = { Text(stringResource(R.string.str_nekopoi_index)) },
                                        )
                                    }
                                    items(ui.categories, key = { "cat-$it" }) { cat ->
                                        FilterChip(
                                            selected =
                                                ui.mode == NekopoiBrowseMode.CATEGORY &&
                                                    ui.selectedCategory == cat,
                                            onClick = hapticClick { viewModel.selectCategory(cat) },
                                            label = { Text(cat) },
                                        )
                                    }
                                }
                            }

                            if (ui.mode == NekopoiBrowseMode.INDEX) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "index-letters") {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                    ) {
                                        items(INDEX_LETTERS, key = { it }) { letter ->
                                            FilterChip(
                                                selected = ui.selectedLetter == letter,
                                                onClick = hapticClick { viewModel.selectIndex(letter) },
                                                label = { Text(letter) },
                                            )
                                        }
                                    }
                                }
                            }

                            if (ui.items.isEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        AnimatedEmptyState(
                                            icon = SolarIcons.LineDuotone.ClapperboardPlay.imageVector,
                                            title = stringResource(R.string.str_nekopoi_empty_title),
                                            message = stringResource(R.string.str_nekopoi_empty_subtitle),
                                        )
                                    }
                                }
                            } else {
                                items(
                                    ui.items,
                                    key = { "${it.type}:${it.id}" },
                                    contentType = { "nekopoi-portrait" },
                                ) { item ->
                                    NekopoiPosterCard(
                                        item = item,
                                        onClick = { onOpenItem(item) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }

                            if (ui.loadingMore) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "loading-more") {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        ContainedLoadingIndicator(Modifier.size(36.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGenreSheet) {
        NekopoiGenreSheet(
            genres = ui.genres,
            loading = ui.genresLoading,
            initialSelected = ui.selectedGenreIds,
            onApply = { selected ->
                showGenreSheet = false
                viewModel.applyGenreFilter(selected)
            },
            onDismiss = { showGenreSheet = false },
        )
    }
}

@Composable
private fun NekopoiGenreSheet(
    genres: List<NekopoiGenre>,
    loading: Boolean,
    initialSelected: Set<Int>,
    onApply: (Set<Int>) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by remember(initialSelected) { mutableStateOf(initialSelected) }
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )

    AppModalBottomSheet(
        modifier = Modifier.statusBarsPadding(),
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(
                text = stringResource(R.string.str_nekopoi_genres),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            if (loading && genres.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ContainedLoadingIndicator(Modifier.size(36.dp))
                }
            } else {
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    item(key = "genre-flow") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            genres.forEach { genre ->
                                val isChecked = genre.id in selected
                                FilterChip(
                                    selected = isChecked,
                                    onClick =
                                        hapticClick {
                                            selected =
                                                if (isChecked) {
                                                    selected - genre.id
                                                } else {
                                                    selected + genre.id
                                                }
                                        },
                                    label = { Text(genre.name) },
                                )
                            }
                        }
                    }
                    item(key = "spacer") { Spacer(Modifier.height(16.dp)) }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = hapticClick { onApply(emptySet()) },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.str_nekopoi_reset))
                }
                Button(
                    onClick = hapticClick { onApply(selected) },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.str_nekopoi_apply))
                }
            }
        }
    }
}
