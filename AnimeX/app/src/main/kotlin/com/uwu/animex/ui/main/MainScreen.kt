@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExpandedFullScreenSearchBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.data.anilist.AniList
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.local.SearchHistory
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.mal.MalLibrary
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.data.tracker.SyncSource
import com.uwu.animex.data.tracker.SyncSourcePref
import com.uwu.animex.notifications.subscription.NotificationHistory
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.bookmark.BookmarkScreen
import com.uwu.animex.ui.common.AnimatedNavIcon
import com.uwu.animex.ui.common.AppBadgedBox
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.FloatingGlassButton
import com.uwu.animex.ui.common.FloatingTabBarOverlay
import com.uwu.animex.ui.common.LocalBlurBackdrop
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalMiniPlayerInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.PaginatedMovieGrid
import com.uwu.animex.ui.common.UiState
import com.uwu.animex.ui.common.floatingTabBarSpace
import com.uwu.animex.ui.common.floatingTopBarSpace
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.icon
import com.uwu.animex.ui.common.isLandscape
import com.uwu.animex.ui.common.label
import com.uwu.animex.ui.common.rememberHapticAction
import com.uwu.animex.ui.common.stableStatusBarTopPadding
import com.uwu.animex.ui.home.HomeScreen
import com.uwu.animex.ui.profile.AccountAvatar
import com.uwu.animex.ui.schedule.ScheduleScreen
import com.uwu.animex.ui.schedule.rememberNewReleaseCount
import com.uwu.animex.ui.search.ExploreScreen
import com.uwu.animex.ui.search.SearchHistoryList
import com.uwu.animex.ui.theme.GlassStyle
import com.uwu.animex.ui.theme.UiScaled
import com.uwu.animex.ui.theme.barGlass
import com.uwu.animex.ui.theme.isProgressiveBlurActive
import com.uwu.animex.ui.theme.progressiveBlurEffect
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.theme.resolveGlassStyle
import com.uwu.animex.ui.theme.topScrim
import com.uwu.animex.ui.update.UpdateBanner
import com.uwu.animex.ui.viewmodel.BookmarkViewModel
import com.uwu.animex.ui.viewmodel.ExploreViewModel
import com.uwu.animex.ui.viewmodel.ExploreViewModels
import com.uwu.animex.ui.viewmodel.HomeViewModel
import com.uwu.animex.ui.viewmodel.ScheduleViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.uwu.animex.ui.common.stableNavBarBottomPadding
import com.uwu.animex.ui.theme.isMiuixUi
import top.yukonga.miuix.kmp.basic.NavigationBar as MiuixNavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem as MiuixNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationRail as MiuixNavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem as MiuixNavigationRailItem
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class NavItem(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

private const val SCHEDULE_TAB = 1

private const val BOOKMARK_TAB = 3

private val MAIN_FADE_EXTRA = 16.dp

@Composable
private fun rememberNavItems(): List<NavItem> =
    listOf(
        NavItem(stringResource(R.string.nav_home), Icons.Outlined.Home, Icons.Filled.Home),
        NavItem(stringResource(R.string.nav_schedule), Icons.Outlined.DateRange, Icons.Filled.DateRange),
        NavItem(stringResource(R.string.nav_explore), Icons.Outlined.Explore, Icons.Filled.Explore),
        NavItem(stringResource(R.string.nav_bookmark), Icons.Outlined.BookmarkBorder, Icons.Filled.Bookmark),
    )

private const val PRELOAD_HOME_TIMEOUT_MS = 3_000L

private var coldStartRevalidated = false

@Composable
private fun NavIcon(
    item: NavItem,
    selected: Boolean,
    badge: Int,
) {
    AppBadgedBox(count = badge) {
        AnimatedNavIcon(selected, item.icon, item.label, selectedIcon = item.selectedIcon)
    }
}

@Composable
private fun PreloadTabData(syncSource: SyncSource): Int {
    val homeVm: HomeViewModel = viewModel()
    var preloadOthers by remember { mutableStateOf(false) }
    LaunchedEffect(homeVm) {
        withTimeoutOrNull(PRELOAD_HOME_TIMEOUT_MS) { homeVm.state.first { it !is UiState.Loading } }
        preloadOthers = true
    }
    var newReleases = 0
    if (preloadOthers) {
        val scheduleVm: ScheduleViewModel = viewModel()
        newReleases = rememberNewReleaseCount(scheduleVm)
        val exploreVm: ExploreViewModel = viewModel(factory = ExploreViewModels.exploreFactory())
        val bookmarkVm: BookmarkViewModel = viewModel()
        LaunchedEffect(syncSource) { bookmarkVm.refresh() }
        LaunchedEffect(Unit) {
            if (coldStartRevalidated) return@LaunchedEffect
            coldStartRevalidated = true
            homeVm.revalidate()
            scheduleVm.revalidate()
            exploreVm.revalidate()
            bookmarkVm.revalidate()
        }
    }
    return newReleases
}

@Composable
fun MainScreen(
    onOpen: (String) -> Unit,
    onMore: (String) -> Unit,
    onFilter: (kind: String, id: String, title: String) -> Unit = { _, _, _ -> },
    onOpenCategory: () -> Unit = {},
    onOpenStudio: () -> Unit = {},
    onOpenYear: () -> Unit = {},
    onOpenType: () -> Unit = {},
    onPlay: (episodeId: String, title: String, movieId: String?, epIndex: String?) -> Unit = { _, _, _, _ -> },
    onPlayCuplix: (Cuplix) -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenUpdate: () -> Unit = {},
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var previousTab by rememberSaveable { mutableIntStateOf(0) }
    val tabStateHolder = rememberSaveableStateHolder()
    val malLoggedIn by Mal.loggedIn.collectAsStateWithLifecycle()
    val aniListLoggedIn by AniList.loggedIn.collectAsStateWithLifecycle()
    val syncPref by SyncSourcePref.source.collectAsStateWithLifecycle()
    val syncSource = SyncSourcePref.effective(syncPref, malLoggedIn, aniListLoggedIn)

    val newReleases = PreloadTabData(syncSource)
    val historyCount = NotificationHistory.items
        .collectAsStateWithLifecycle()
        .value.size
    LaunchedEffect(malLoggedIn) {
        if (malLoggedIn) MalLibrary.refresh()
    }

    val textFieldState = rememberTextFieldState()
    val searchBarState = rememberSearchBarState()
    val searchExpandHaptic = rememberHapticAction()
    LaunchedEffect(searchBarState) {
        var wasExpanded = searchBarState.currentValue == SearchBarValue.Expanded
        snapshotFlow { searchBarState.currentValue }
            .collect { value ->
                val expanded = value == SearchBarValue.Expanded
                if (expanded && !wasExpanded) {
                    searchExpandHaptic()
                }
                wasExpanded = expanded
            }
    }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var barHeightPx by rememberSaveable { mutableStateOf(0f) }
    val statusBarTop = stableStatusBarTopPadding()
    val estimatedBarHeight = floatingTopBarSpace()
    var query by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { if (it.isBlank()) query = "" }
    }

    fun submit(text: String) {
        val q = text.trim()
        if (q.isEmpty()) return
        query = q
        SearchHistory.record(q)
        scope.launch { searchBarState.animateToCollapsed() }
    }

    fun clearSearch() {
        textFieldState.clearText()
        query = ""
    }

    val hasSearchText = textFieldState.text.isNotEmpty() || query.isNotBlank()

    BackHandler(
        enabled = hasSearchText && searchBarState.currentValue != SearchBarValue.Expanded,
    ) { clearSearch() }

    val hideProfile =
        searchBarState.targetValue == SearchBarValue.Expanded ||
            textFieldState.text.isNotEmpty() ||
            query.isNotBlank()

    val inputField: @Composable () -> Unit = {
        val searchSubmitHaptic = rememberHapticAction()
        SearchBarDefaults.InputField(
            textFieldState = textFieldState,
            searchBarState = searchBarState,
            onSearch = { q ->
                searchSubmitHaptic()
                submit(q)
            },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasSearchText) {
                        IconButton(onClick = hapticClick { clearSearch() }, shapes = IconButtonDefaults.shapes()) {
                            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.search_clear))
                        }
                    }
                    if (!hideProfile) {
                        IconButton(
                            onClick = hapticClick(block = onOpenProfile),
                            shapes = IconButtonDefaults.shapes(),
                        ) { AccountAvatar() }
                    }
                }
            },
            placeholder = {
                Text(
                    stringResource(R.string.search_placeholder),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
    }

    val miuix = isMiuixUi()
    val landscape = isLandscape()
    val baseNav = rememberNavItems()
    val navItems =
        baseNav.mapIndexed { i, item ->
            if (i == BOOKMARK_TAB && syncSource != SyncSource.LOCAL) {
                NavItem(syncSource.label, Icons.Outlined.AccountCircle, Icons.Filled.AccountCircle)
            } else {
                item
            }
        }
    val topInset =
        when {
            landscape -> 0.dp
            barHeightPx > 0f -> maxOf(with(density) { barHeightPx.toDp() }, estimatedBarHeight)
            else -> estimatedBarHeight
        }
    val selectTab: (Int) -> Unit = { i ->
        if (i != tab) {
            previousTab = tab
            tab = i
        }
        if (query.isNotBlank()) clearSearch()
    }

    val backdrop = rememberBlurBackdrop()
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    Scaffold(containerColor = screenContainerColor()) { _ ->
        val miuixNavBarSpace = stableNavBarBottomPadding() + 68.dp
        val bottomInset = (if (landscape) 0.dp else if (miuix) miuixNavBarSpace else floatingTabBarSpace() + 8.dp) + LocalMiniPlayerInset.current
        Row(Modifier.fillMaxSize()) {
            if (landscape) {
                if (miuix) {
                    MiuixNavigationRail(
                        header = {
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MiuixTheme.colorScheme.tertiaryContainer)
                                    .clickable(onClick = hapticClick { scope.launch { searchBarState.animateToExpanded() } }),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Outlined.Search,
                                    contentDescription = stringResource(R.string.search_action),
                                    tint = MiuixTheme.colorScheme.primary,
                                )
                            }
                        },
                    ) {
                        navItems.forEachIndexed { i, item ->
                            MiuixNavigationRailItem(
                                selected = tab == i,
                                onClick = hapticClick { selectTab(i) },
                                icon = if (tab == i) item.selectedIcon else item.icon,
                                label = item.label,
                            )
                        }
                        MiuixNavigationRailItem(
                            selected = false,
                            onClick = hapticClick(block = onOpenNotifications),
                            icon = Icons.Outlined.Notifications,
                            label = stringResource(R.string.nav_notifications),
                        )
                        MiuixNavigationRailItem(
                            selected = false,
                            onClick = hapticClick(block = onOpenProfile),
                            icon = Icons.Outlined.AccountCircle,
                            label = stringResource(R.string.nav_profile),
                        )
                    }
                } else {
                    NavigationRail(
                        containerColor = Color.Transparent,
                        header = {
                            FloatingActionButton(
                                onClick = { scope.launch { searchBarState.animateToExpanded() } },
                            ) {
                                Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.search_action))
                            }
                        },
                    ) {
                        Column(
                            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            navItems.forEachIndexed { i, item ->
                                NavigationRailItem(
                                    selected = tab == i,
                                    onClick = hapticClick { selectTab(i) },
                                    icon = { NavIcon(item, tab == i, if (i == SCHEDULE_TAB) newReleases else 0) },
                                    label = { Text(item.label) },
                                )
                            }
                            NavigationRailItem(
                                selected = false,
                                onClick = hapticClick(block = onOpenNotifications),
                                icon = {
                                    AppBadgedBox(count = historyCount) {
                                        Icon(Icons.Outlined.Notifications, contentDescription = null)
                                    }
                                },
                                label = { Text(stringResource(R.string.nav_notifications)) },
                            )
                            NavigationRailItem(
                                selected = false,
                                onClick = hapticClick(block = onOpenProfile),
                                icon = { AccountAvatar() },
                                label = { Text(stringResource(R.string.nav_profile)) },
                            )
                        }
                    }
                }
            }

            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(
                        if (landscape) {
                            Modifier.windowInsetsPadding(
                                WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Top + WindowInsetsSides.End + WindowInsetsSides.Bottom,
                                ),
                            )
                        } else {
                            Modifier
                        },
                    ),
            ) {
                CompositionLocalProvider(
                    LocalTopInset provides topInset,
                    LocalBottomInset provides bottomInset,
                    LocalBlurBackdrop provides (if (!landscape) backdrop else null),
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .then(if (!landscape && backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
                    ) {
                        AnimatedContent(
                            targetState = tab,
                            transitionSpec = {
                                AppMotion.fadeThrough()
                            },
                            label = "main-tab",
                            modifier = Modifier.fillMaxSize(),
                        ) { currentTab ->
                            tabStateHolder.SaveableStateProvider(key = currentTab) {
                                when (currentTab) {
                                    0 -> HomeScreen(onOpen, onMore, onPlay, onPlayCuplix)
                                    1 -> ScheduleScreen(onOpen)
                                    2 ->
                                        ExploreScreen(
                                            onFilter = onFilter,
                                            onOpen = onOpen,
                                            onOpenCategory = onOpenCategory,
                                            onOpenStudio = onOpenStudio,
                                            onOpenYear = onOpenYear,
                                            onOpenType = onOpenType,
                                        )
                                    else -> BookmarkScreen(onOpen)
                                }
                            }
                        }
                        var shownQuery by remember { mutableStateOf(query) }
                        if (query.isNotBlank()) shownQuery = query
                        androidx.compose.animation.AnimatedVisibility(
                            visible = query.isNotBlank(),
                            enter = AppMotion.fadeEnter(),
                            exit = AppMotion.fadeExit(),
                        ) {
                            val activeQuery = shownQuery
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background),
                            ) {
                                if (landscape) {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable(
                                                onClick = { scope.launch { searchBarState.animateToExpanded() } },
                                            ).padding(start = 16.dp, top = 8.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Outlined.Search, contentDescription = null)
                                        Text(
                                            activeQuery,
                                            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        IconButton(
                                            onClick = hapticClick { clearSearch() },
                                            shapes = IconButtonDefaults.shapes(),
                                        ) {
                                            Icon(
                                                Icons.Outlined.Close,
                                                contentDescription = stringResource(R.string.search_clear),
                                            )
                                        }
                                    }
                                }
                                PaginatedMovieGrid(
                                    loadKey = "search" to activeQuery,
                                    loader = { page, force -> Api.search(activeQuery, page = page, force = force) },
                                    onOpen = onOpen,
                                )
                            }
                        }
                    }
                }

                if (!landscape) {
                    val bg = MaterialTheme.colorScheme.background
                    val fadeHeight = maxOf(floatingTabBarSpace() + MAIN_FADE_EXTRA, topInset + 16.dp)
                    val fadeBrush = remember(bg) { topScrim(bg) }
                    val useProgressiveBlur = isProgressiveBlurActive(backdrop)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(fadeHeight)
                            .then(
                                if (useProgressiveBlur) {
                                    Modifier.progressiveBlurEffect(backdrop, ProgressiveBlur.Top)
                                } else {
                                    Modifier.background(fadeBrush)
                                },
                            ),
                    )
                }

                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = topInset + 16.dp),
                ) {
                    UpdateBanner(onOpenDetails = onOpenUpdate)
                }

                if (!landscape) {
                    if (miuix) {
                        val miuixColors = MiuixTheme.colorScheme
                        Column(
                            Modifier
                                .onSizeChanged { barHeightPx = it.height.toFloat() }
                                .fillMaxWidth()
                                .padding(top = statusBarTop + 8.dp)
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = navItems[tab.coerceIn(0, navItems.lastIndex)].label,
                                    modifier = Modifier.weight(1f),
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = miuixColors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                IconButton(onClick = hapticClick(block = onOpenNotifications)) {
                                    AppBadgedBox(count = historyCount) {
                                        Icon(
                                            Icons.Outlined.Notifications,
                                            contentDescription = stringResource(R.string.notifications_center_cd),
                                            tint = miuixColors.onSurface,
                                        )
                                    }
                                }
                                IconButton(onClick = hapticClick(block = onOpenProfile)) {
                                    AccountAvatar()
                                }
                            }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(miuixColors.surfaceContainerHigh)
                                    .clickable(onClick = hapticClick { scope.launch { searchBarState.animateToExpanded() } })
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Outlined.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = miuixColors.onSurfaceVariantActions,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text =
                                        if (query.isNotBlank()) {
                                            query
                                        } else {
                                            stringResource(R.string.search_placeholder)
                                        },
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color =
                                        if (query.isNotBlank()) {
                                            miuixColors.onSurface
                                        } else {
                                            miuixColors.onSurfaceVariantSummary
                                        },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (hasSearchText) {
                                    Icon(
                                        Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.search_clear),
                                        modifier =
                                            Modifier
                                                .size(18.dp)
                                                .clickable(onClick = hapticClick { clearSearch() }),
                                        tint = miuixColors.onSurfaceVariantActions,
                                    )
                                }
                            }
                        }
                    } else {
                        val searchGlassStyle = resolveGlassStyle(backdrop, appearance.barEffect)
                        Row(
                            Modifier
                                .onSizeChanged { barHeightPx = it.height.toFloat() }
                                .fillMaxWidth()
                                .padding(top = statusBarTop + 8.dp)
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SearchBar(
                                state = searchBarState,
                                inputField = inputField,
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .barGlass(
                                            style = searchGlassStyle,
                                            backdrop = backdrop,
                                            shape = SearchBarDefaults.inputFieldShape,
                                            container = MaterialTheme.colorScheme.surfaceContainer,
                                            drawFlatBackground = false,
                                        ),
                                colors =
                                    SearchBarDefaults.colors(
                                        containerColor =
                                            if (searchGlassStyle == GlassStyle.Flat) {
                                                MaterialTheme.colorScheme.surfaceContainer
                                            } else {
                                                Color.Transparent
                                            },
                                    ),
                            )
                            FloatingGlassButton(
                                contentDescription = stringResource(R.string.notifications_center_cd),
                                onClick = hapticClick(block = onOpenNotifications),
                                backdrop = backdrop,
                                size = 56.dp,
                            ) {
                                AppBadgedBox(count = historyCount) {
                                    Icon(
                                        Icons.Outlined.Notifications,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }

                if (!landscape) {
                    if (miuix) {
                        val miuixColors = MiuixTheme.colorScheme
                        val barBg =
                            if (appearance.amoled && miuixColors.surface == Color.Black) {
                                Color.Black.copy(alpha = 0.94f)
                            } else {
                                miuixColors.surface.copy(alpha = 0.94f)
                            }
                        MiuixNavigationBar(
                            modifier = Modifier.align(Alignment.BottomCenter),
                            color = barBg,
                            showDivider = true,
                        ) {
                            navItems.forEachIndexed { i, item ->
                                val selected = tab == i
                                val badgeCount = if (i == SCHEDULE_TAB) newReleases else 0
                                MiuixNavigationBarItem(
                                    selected = selected,
                                    onClick = hapticClick { selectTab(i) },
                                    icon = if (selected) item.selectedIcon else item.icon,
                                    label = item.label,
                                    badge =
                                        if (badgeCount > 0) {
                                            {
                                                Box(
                                                    Modifier
                                                        .size(8.dp)
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(miuixColors.primary),
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                )
                            }
                        }
                    } else {
                        FloatingTabBarOverlay(
                            items = navItems,
                            selectedIndex = { tab.coerceIn(0, navItems.lastIndex) },
                            onSelected = selectTab,
                            backdrop = backdrop,
                            fadeExtra = MAIN_FADE_EXTRA,
                            label = { it.label },
                            icon = { item, i -> NavIcon(item, tab == i, if (i == SCHEDULE_TAB) newReleases else 0) },
                        )
                    }
                }
            }
        }
        ExpandedFullScreenSearchBar(
            state = searchBarState,
            inputField = { UiScaled { inputField() } },
        ) {
            UiScaled {
                SearchHistoryList(
                    typed = textFieldState.text.toString(),
                    onPick = {
                        textFieldState.setTextAndPlaceCursorAtEnd(it)
                        submit(it)
                    },
                    onFill = { textFieldState.setTextAndPlaceCursorAtEnd(it) },
                    onOpenSuggestion = { movie ->
                        val id = movie.id
                        if (id.isNullOrBlank()) {
                            val t = movie.title.orEmpty()
                            textFieldState.setTextAndPlaceCursorAtEnd(t)
                            submit(t)
                        } else {
                            movie.title?.let { SearchHistory.record(it) }
                            clearSearch()
                            scope.launch { searchBarState.animateToCollapsed() }
                            onOpen(id)
                        }
                    },
                )
            }
        }
    }
}
