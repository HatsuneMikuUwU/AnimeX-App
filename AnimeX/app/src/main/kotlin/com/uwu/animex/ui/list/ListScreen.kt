@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.list

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.History
import com.uwu.animex.data.model.ExploreItem
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppBadgedBox
import com.uwu.animex.ui.common.AppDropdownMenu
import com.uwu.animex.ui.common.FloatingGlassMenuDivider
import com.uwu.animex.ui.common.FloatingGlassMenuItem
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ContinueWatchingGrid
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.MovieGrid
import com.uwu.animex.ui.common.PaginatedMovieGrid
import com.uwu.animex.ui.common.SheetOptionItem
import com.uwu.animex.ui.common.UiState
import com.uwu.animex.ui.common.UiStateContent
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.rememberContinueWatching
import com.uwu.animex.ui.cuplix.CuplixClearDialog
import com.uwu.animex.ui.detail.DetailActionButton
import com.uwu.animex.ui.schedule.DAYS
import androidx.compose.foundation.layout.width
import com.uwu.animex.ui.theme.isMiuixUi
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.uwu.animex.ui.util.WindowBlurEffect
import com.uwu.animex.ui.viewmodel.ExploreViewModels
import com.uwu.animex.ui.viewmodel.GenresViewModel
import com.uwu.animex.ui.viewmodel.HomeViewModel
import com.uwu.animex.ui.viewmodel.ScheduleViewModel
import kotlinx.coroutines.delay
import java.util.Calendar

private enum class HistoryPhase { Pending, Empty, Content }

private val TITLES: Map<String, String>
    get() = mapOf(
        "update" to AppStrings.get(R.string.str_new_episodes),
        "hot" to AppStrings.get(R.string.str_trending),
        "new" to AppStrings.get(R.string.str_new_titles),
        "popular" to AppStrings.get(R.string.str_popular),
        "history" to AppStrings.get(R.string.str_continue_watching),
        "waiting" to AppStrings.get(R.string.str_most_anticipated),
        "today" to AppStrings.get(R.string.str_today_s_schedule),
    )

@Composable
fun ListScreen(
    key: String,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onPlay: (episodeId: String, title: String, movieId: String?, epIndex: String?) -> Unit = { _, _, _, _ -> },
) {
    val backdrop = rememberBlurBackdrop()
    var asList by rememberSaveable { mutableStateOf(false) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    val ctx = LocalContext.current
    val allHistory by History.items.collectAsStateWithLifecycle()
    if (confirmClear) {
        CuplixClearDialog(
            title = AppStrings.get(R.string.str_clear_all_history_2),
            message = AppStrings.get(R.string.str_all_anime_in_continue_watching_will),
            onConfirm = {
                confirmClear = false
                History.clear()
                Toast
                    .makeText(
                        ctx,
                        AppStrings.get(R.string.str_removed_from_continue_watching),
                        Toast.LENGTH_SHORT,
                    ).show()
            },
            onDismiss = { confirmClear = false },
        )
    }
    Scaffold(
        containerColor = screenContainerColor(),
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        TITLES[key] ?: AppStrings.get(R.string.str_sign_up),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingIcon =
                    when {
                        key == "history" -> if (allHistory.isNotEmpty()) Icons.Outlined.DeleteSweep else null
                        asList -> Icons.Outlined.GridView
                        else -> Icons.Outlined.ViewAgenda
                    },
                trailingDescription =
                    when {
                        key == "history" -> AppStrings.get(R.string.str_clear_all)
                        asList -> AppStrings.get(R.string.str_grid_view)
                        else -> AppStrings.get(R.string.str_list_view)
                    },
                onTrailingClick = { if (key == "history") confirmClear = true else asList = !asList },
            )
        },
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            if (key == "history") {
                val history = rememberContinueWatching(allHistory)
                var historySettled by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    delay(1_500)
                    historySettled = true
                }
                val phase =
                    when {
                        history.isEmpty() && allHistory.isNotEmpty() && !historySettled -> HistoryPhase.Pending
                        history.isEmpty() -> HistoryPhase.Empty
                        else -> HistoryPhase.Content
                    }
                val transitionState = remember { MutableTransitionState(phase) }
                transitionState.targetState = phase
                rememberTransition(transitionState, label = "history-phase").AnimatedContent(
                    transitionSpec = { AppMotion.fadeThrough() },
                    modifier = Modifier.fillMaxSize(),
                ) { p ->
                    when (p) {
                        HistoryPhase.Pending -> Box(Modifier.fillMaxSize())
                        HistoryPhase.Empty ->
                            AnimatedEmptyState(
                                icon = Icons.Outlined.History,
                                title = AppStrings.get(R.string.str_you_haven_t_watched_anything_yet),
                                message = AppStrings.get(R.string.str_anime_you_watch_will_appear_here),
                            )
                        HistoryPhase.Content ->
                            ContinueWatchingGrid(history, onOpen, onPlay, bottomPad = 16.dp) { movie ->
                                movie.id?.let(History::remove)
                            }
                    }
                }
            } else if (key == "today") {
                val scheduleVm: ScheduleViewModel = viewModel()
                val scheduleState by scheduleVm.state.collectAsStateWithLifecycle()
                val scheduleRefreshing by scheduleVm.isRefreshing.collectAsStateWithLifecycle()
                val todayLabel = remember { DAYS[(Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 5) % 7] }
                ExpressivePullToRefreshBox(
                    isRefreshing = scheduleRefreshing,
                    onRefresh = { scheduleVm.refresh() },
                    errors = scheduleVm.refreshError,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    UiStateContent(state = scheduleState, onRetry = { scheduleVm.refresh() }) { data ->
                        val list = data.filter { it.day.equals(todayLabel, true) }
                        if (list.isEmpty()) {
                            AnimatedEmptyState(
                                icon = Icons.Outlined.EventBusy,
                                title = AppStrings.get(R.string.str_schedule_is_empty),
                            )
                        } else {
                            MovieGrid(list, onOpen, bottomPad = 16.dp, showTime = true, asList = asList)
                        }
                    }
                }
            } else if (key == "waiting") {
                val homeVm: HomeViewModel = viewModel()
                val homeState by homeVm.state.collectAsStateWithLifecycle()
                val homeRefreshing by homeVm.isRefreshing.collectAsStateWithLifecycle()
                ExpressivePullToRefreshBox(
                    isRefreshing = homeRefreshing,
                    onRefresh = { homeVm.refresh() },
                    errors = homeVm.refreshError,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    UiStateContent(state = homeState, onRetry = { homeVm.refresh() }) { data ->
                        if (data.waiting.isEmpty()) {
                            AnimatedEmptyState(
                                icon = Icons.Outlined.SearchOff,
                                title = AppStrings.get(R.string.str_no_results_found),
                            )
                        } else {
                            MovieGrid(data.waiting, onOpen, bottomPad = 16.dp, showReleaseDate = true, asList = asList)
                        }
                    }
                }
            } else {
                PaginatedMovieGrid(
                    loadKey = "list" to key,
                    loader = { page, force ->
                        if (key == "update") {
                            Api.newEpisodes(page = page, force = force)
                        } else {
                            Api.homeMovies(key, page = page, force = force)
                        }
                    },
                    onOpen = onOpen,
                    bottomPad = 16.dp,
                    genreAsChip = key == "update",
                    asList = asList,
                    minFullPage = 20,
                )
            }
        }
    }
}

private val YEAR_SEASONS: List<Pair<String, String>>
    get() =
        listOf(
            "" to AppStrings.get(R.string.str_season_all),
            "spring" to AppStrings.get(R.string.str_season_spring),
            "summer" to AppStrings.get(R.string.str_season_summer),
            "fall" to AppStrings.get(R.string.str_season_fall),
            "winter" to AppStrings.get(R.string.str_season_winter),
        )

private fun seasonIcon(value: String): ImageVector =
    when (value) {
        "spring" -> Icons.Outlined.LocalFlorist
        "summer" -> Icons.Outlined.WbSunny
        "fall" -> Icons.Outlined.Eco
        "winter" -> Icons.Outlined.AcUnit
        else -> Icons.Outlined.CalendarMonth
    }

@Composable
fun FilterListScreen(
    kind: String,
    id: String,
    title: String,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val isYear = kind.equals("year", true) || kind.equals("tahun", true)

    var season by rememberSaveable(kind, id) { mutableStateOf("") }
    var selectedGenreIdsRaw by rememberSaveable(kind, id) { mutableStateOf("") }
    val selectedGenreIds =
        remember(selectedGenreIdsRaw) {
            selectedGenreIdsRaw
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
        }
    var showSeasonSheet by remember { mutableStateOf(false) }
    var asList by rememberSaveable { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    val fabExpanded = isGridScrollingUp(gridState)

    val genresVm: GenresViewModel = viewModel(factory = ExploreViewModels.genresFactory())
    val genresState by genresVm.state.collectAsStateWithLifecycle()
    val genres: List<ExploreItem> =
        if (isYear) {
            when (val s = genresState) {
                is UiState.Ready -> s.value
                else -> emptyList()
            }
        } else {
            emptyList()
        }

    val seasonLabel = YEAR_SEASONS.firstOrNull { it.first == season }?.second ?: AppStrings.get(R.string.str_season_all)
    val baseTitle = title.ifBlank { id }
    val headerTitle = if (isYear && season.isNotBlank()) "$seasonLabel $baseTitle" else baseTitle

    val genreIn = if (isYear) selectedGenreIds.sorted().joinToString(",") else ""
    val loadKey = listOf(kind, id, season, genreIn)
    val backdrop = rememberBlurBackdrop()
    val toolbarActions: (@Composable RowScope.() -> Unit)? =
        if (isYear) {
            {
                GenreFilterButton(
                    genres = genres,
                    selected = selectedGenreIds,
                    onToggle = { gid ->
                        val next = if (gid in selectedGenreIds) selectedGenreIds - gid else selectedGenreIds + gid
                        selectedGenreIdsRaw = next.sorted().joinToString(",")
                    },
                    onClear = { selectedGenreIdsRaw = "" },
                )
                DetailActionButton(enabled = true, onClick = hapticClick { asList = !asList }) {
                    Icon(
                        if (asList) Icons.Outlined.GridView else Icons.Outlined.ViewAgenda,
                        contentDescription = if (asList) {
                            AppStrings.get(
                                R.string.str_grid_view,
                            )
                        } else {
                            AppStrings.get(R.string.str_list_view)
                        },
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        } else {
            null
        }
    Scaffold(
        containerColor = screenContainerColor(),
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        headerTitle,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingIcon = if (isYear) {
                    null
                } else if (asList) {
                    Icons.Outlined.GridView
                } else {
                    Icons.Outlined.ViewAgenda
                },
                trailingDescription = if (asList) {
                    AppStrings.get(
                        R.string.str_grid_view,
                    )
                } else {
                    AppStrings.get(R.string.str_list_view)
                },
                onTrailingClick = { asList = !asList },
                actions = toolbarActions,
            )
        },
        floatingActionButton = {
            if (isYear) {
                if (isMiuixUi()) {
                    MiuixButton(
                        onClick = hapticClick { showSeasonSheet = true },
                        cornerRadius = 16.dp,
                        colors = MiuixButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Icon(
                            seasonIcon(season),
                            contentDescription = AppStrings.get(R.string.str_select_season),
                            modifier = Modifier.size(18.dp),
                            tint = MiuixTheme.colorScheme.onPrimary,
                        )
                        if (fabExpanded) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                seasonLabel,
                                color = MiuixTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                } else {
                    ExtendedFloatingActionButton(
                        onClick = hapticClick { showSeasonSheet = true },
                        expanded = fabExpanded,
                        shape = RoundedCornerShape(16.dp),
                        icon = {
                            Icon(
                                seasonIcon(season),
                                contentDescription = AppStrings.get(R.string.str_select_season),
                            )
                        },
                        text = { Text(seasonLabel) },
                    )
                }
            }
        },
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            PaginatedMovieGrid(
                loadKey = loadKey,
                loader = { page, force ->
                    Api.exploreMovies(
                        kind = kind,
                        idOrName = id,
                        title = title,
                        page = page,
                        force = force,
                        sort = "views",
                        season = if (isYear) season else "",
                        genreIn = genreIn,
                    )
                },
                onOpen = onOpen,
                bottomPad = if (isYear) 88.dp else 16.dp,
                gridState = gridState,
                asList = asList,
            )
        }
    }

    if (isYear && showSeasonSheet) {
        SeasonBottomSheet(
            current = season,
            onDismiss = { showSeasonSheet = false },
            onSelect = { selected ->
                season = selected
                showSeasonSheet = false
            },
        )
    }
}

@Composable
private fun GenreFilterButton(
    genres: List<ExploreItem>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        DetailActionButton(enabled = genres.isNotEmpty(), onClick = hapticClick { open = true }) {
            AppBadgedBox(count = selected.size) {
                Icon(
                    Icons.Outlined.FilterList,
                    contentDescription = AppStrings.get(R.string.str_genre_filter),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        AppDropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.heightIn(max = 420.dp),
        ) {
            if (selected.isNotEmpty()) {
                FloatingGlassMenuItem(
                    text = { Text(AppStrings.get(R.string.str_clear_filter)) },
                    leadingIcon = { Icon(Icons.Outlined.Close, contentDescription = null) },
                    onClick = hapticClick { onClear() },
                )
                FloatingGlassMenuDivider()
            }
            genres.forEach { g ->
                val gid = g.id?.takeIf { it.isNotBlank() } ?: return@forEach
                val on = gid in selected
                FloatingGlassMenuItem(
                    text = { Text(g.displayName, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal) },
                    leadingIcon = {
                        if (on) Icon(Icons.Outlined.Check, contentDescription = null) else Spacer(Modifier.size(20.dp))
                    },
                    onClick = hapticClick { onToggle(gid) },
                )
            }
        }
    }
}

@Composable
internal fun isGridScrollingUp(gridState: LazyGridState): Boolean {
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

@Composable
private fun SeasonBottomSheet(
    current: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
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
        WindowBlurEffect()
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            YEAR_SEASONS.forEachIndexed { index, (value, label) ->
                SheetOptionItem(
                    index = index,
                    count = YEAR_SEASONS.size,
                    icon = seasonIcon(value),
                    label = label,
                    selected = current == value,
                    onClick = { onSelect(value) },
                )
            }
        }
    }
}
