@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.uwu.animex.R
import com.uwu.animex.data.anilist.AniList
import com.uwu.animex.data.api.AnimeNewsApi
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.local.SearchHistory
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.mal.MalLibrary
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.data.tracker.SyncSource
import com.uwu.animex.data.tracker.SyncSourcePref
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.notifications.subscription.AnimeinInboxBadge
import com.uwu.animex.notifications.subscription.NotificationHistory
import com.uwu.animex.ui.background.AnimatedBackground
import com.uwu.animex.ui.background.LocalAnimatedBackgroundActive
import com.uwu.animex.ui.background.rememberActiveBackground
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
import com.uwu.animex.ui.common.rememberHapticAction
import com.uwu.animex.ui.common.stableNavBarBottomPadding
import com.uwu.animex.ui.common.stableStatusBarTopPadding
import com.uwu.animex.ui.home.HomeScreen
import com.uwu.animex.ui.navigation.rememberMainPagerState
import com.uwu.animex.ui.profile.AccountAvatar
import com.uwu.animex.ui.schedule.ScheduleScreen
import com.uwu.animex.ui.schedule.rememberNewReleaseCount
import com.uwu.animex.ui.search.ExploreScreen
import com.uwu.animex.ui.search.SearchHistoryList
import com.uwu.animex.ui.theme.GlassStyle
import com.uwu.animex.ui.theme.LocalWindowLayoutInfo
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
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.ArrowLeft
import io.github.wolfeleo2.solaricons.lineduotone.Bell
import io.github.wolfeleo2.solaricons.lineduotone.Bookmark
import io.github.wolfeleo2.solaricons.lineduotone.CalendarRange
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import io.github.wolfeleo2.solaricons.lineduotone.Compass
import io.github.wolfeleo2.solaricons.lineduotone.Dialog2
import io.github.wolfeleo2.solaricons.lineduotone.Home2
import io.github.wolfeleo2.solaricons.lineduotone.Magnifier
import io.github.wolfeleo2.solaricons.lineduotone.Settings
import io.github.wolfeleo2.solaricons.lineduotone.Tv
import io.github.wolfeleo2.solaricons.lineduotone.UserCircle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.layerBackdrop
import io.github.wolfeleo2.solaricons.boldduotone.Bookmark as BookmarkBold
import io.github.wolfeleo2.solaricons.boldduotone.CalendarRange as CalendarRangeBold
import io.github.wolfeleo2.solaricons.boldduotone.Compass as CompassBold
import io.github.wolfeleo2.solaricons.boldduotone.Home2 as Home2Bold
import io.github.wolfeleo2.solaricons.boldduotone.UserCircle as UserCircleBold

private data class NavItem(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val useAccountAvatar: Boolean = false,
)

private const val SCHEDULE_TAB = 1

private const val BOOKMARK_TAB = 3

private val MAIN_FADE_EXTRA = 16.dp

@Composable
private fun rememberNavItems(): List<NavItem> =
    listOf(
        NavItem(
            stringResource(R.string.nav_home),
            SolarIcons.LineDuotone.Home2.imageVector,
            SolarIcons.BoldDuotone.Home2Bold.imageVector,
        ),
        NavItem(
            stringResource(R.string.nav_schedule),
            SolarIcons.LineDuotone.CalendarRange.imageVector,
            SolarIcons.BoldDuotone.CalendarRangeBold.imageVector,
        ),
        NavItem(
            stringResource(R.string.nav_explore),
            SolarIcons.LineDuotone.Compass.imageVector,
            SolarIcons.BoldDuotone.CompassBold.imageVector,
        ),
        NavItem(
            stringResource(R.string.nav_bookmark),
            SolarIcons.LineDuotone.Bookmark.imageVector,
            SolarIcons.BoldDuotone.BookmarkBold.imageVector,
        ),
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
        if (item.useAccountAvatar) {
            AnimatedNavIcon(selected = selected) {
                AccountAvatar(size = 24.dp, selected = selected)
            }
        } else {
            AnimatedNavIcon(selected, item.icon, item.label, selectedIcon = item.selectedIcon)
        }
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
            launch { AnimeNewsApi.revalidate() }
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
    onOpenExploreChar: () -> Unit = {},
    onOpenCharTalk: (npcId: String, npcName: String, npcImage: String) -> Unit = { _, _, _ -> },
    onOpenUser: (userId: String, username: String, avatar: String) -> Unit = { _, _, _ -> },
    onPlay: (episodeId: String, title: String, movieId: String?, epIndex: String?) -> Unit = { _, _, _, _ -> },
    onPlayCuplix: (Cuplix) -> Unit = {},
    onOpenManra: (String) -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenGlobalChat: () -> Unit = {},
    onOpenNobar: () -> Unit = {},
    onOpenUpdate: () -> Unit = {},
    isAtRoot: Boolean = true,
) {
    val tabStateHolder = rememberSaveableStateHolder()
    val malLoggedIn by Mal.loggedIn.collectAsStateWithLifecycle()
    val aniListLoggedIn by AniList.loggedIn.collectAsStateWithLifecycle()
    val syncPref by SyncSourcePref.source.collectAsStateWithLifecycle()
    val syncSource = SyncSourcePref.effective(syncPref, malLoggedIn, aniListLoggedIn)

    val newReleases = PreloadTabData(syncSource)
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val animeinSession by UserSession.user.collectAsStateWithLifecycle()
    val animeinLoggedIn = animeinAccountEnabled && animeinSession?.isAuthenticated == true
    val historyCount = NotificationHistory.items
        .collectAsStateWithLifecycle()
        .value.size
    val inboxUnreadCount by AnimeinInboxBadge.unreadCount.collectAsStateWithLifecycle()
    val totalNotifCount = historyCount + (if (animeinLoggedIn) inboxUnreadCount else 0)
    LaunchedEffect(animeinLoggedIn) {
        if (animeinLoggedIn) {
            AnimeinInboxBadge.refreshIfLoggedIn()
        } else {
            AnimeinInboxBadge.clear()
        }
    }
    LaunchedEffect(malLoggedIn) {
        if (malLoggedIn) MalLibrary.refresh(silent = MalLibrary.items.value.isNotEmpty())
    }

    val textFieldState = rememberTextFieldState()
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    val searchExpandHaptic = rememberHapticAction()
    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            searchExpandHaptic()
        }
    }
    val density = LocalDensity.current
    var barHeightPx by rememberSaveable { mutableStateOf(0f) }
    val statusBarTop = stableStatusBarTopPadding()
    val estimatedBarHeight = floatingTopBarSpace()
    var query by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect {
            if (it.isBlank() || (query.isNotBlank() && it.trim() != query)) {
                query = ""
            }
        }
    }

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    fun closeSearch() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        textFieldState.clearText()
        query = ""
        searchExpanded = false
    }

    fun submit(text: String) {
        val q = text.trim()
        if (q.isEmpty()) return
        query = q
        SearchHistory.record(q)
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    fun clearSearch() {
        textFieldState.clearText()
        query = ""
    }

    val hasSearchText = textFieldState.text.isNotEmpty() || query.isNotBlank()

    BackHandler(
        enabled = isAtRoot && hasSearchText && !searchExpanded,
    ) { clearSearch() }

    BackHandler(
        enabled = isAtRoot && searchExpanded,
    ) { closeSearch() }

    val renderExpandedSearchContent: @Composable (FocusRequester) -> Unit = { pillFocusRequester ->
        val searchSubmitHaptic = rememberHapticAction()
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        pillFocusRequester.requestFocus()
                        keyboardController?.show()
                    },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = hapticClick { closeSearch() },
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    SolarIcons.LineDuotone.ArrowLeft.imageVector,
                    contentDescription = stringResource(R.string.str_back),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            BasicTextField(
                state = textFieldState,
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(start = 4.dp, end = if (hasSearchText) 4.dp else 12.dp)
                        .focusRequester(pillFocusRequester),
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = {
                    searchSubmitHaptic()
                    submit(textFieldState.text.toString())
                },
                lineLimits = TextFieldLineLimits.SingleLine,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorator = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (textFieldState.text.isEmpty()) {
                            Text(
                                stringResource(R.string.search_placeholder),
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
            if (hasSearchText) {
                IconButton(
                    onClick = hapticClick { clearSearch() },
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
    }

    val landscape = LocalWindowLayoutInfo.current.useNavigationRail
    val baseNav = rememberNavItems()
    val navItems =
        baseNav.mapIndexed { i, item ->
            if (i == BOOKMARK_TAB && syncSource != SyncSource.LOCAL) {
                NavItem(
                    label = syncSource.label,
                    icon = SolarIcons.LineDuotone.UserCircle.imageVector,
                    selectedIcon = SolarIcons.BoldDuotone.UserCircleBold.imageVector,
                    useAccountAvatar = true,
                )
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
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { navItems.size })
    val mainPagerState = rememberMainPagerState(pagerState)
    val currentPage = mainPagerState.pagerState.currentPage
    LaunchedEffect(currentPage) {
        mainPagerState.syncPage()
    }
    val tab = mainPagerState.selectedPage
    val selectTab: (Int) -> Unit = { i ->
        if (i != tab) {
            mainPagerState.animateToPage(i)
        }
        if (query.isNotBlank()) clearSearch()
    }

    val tabBackEventState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = tabBackEventState,
        isBackEnabled = isAtRoot && !searchExpanded && !hasSearchText && tab != 0,
        onBackCompleted = { selectTab(0) },
    )

    val backdrop = rememberBlurBackdrop()
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    Scaffold(containerColor = screenContainerColor()) { _ ->
        val navBottomInset = if (landscape) 0.dp else stableNavBarBottomPadding() + 8.dp
        val bottomInset = (if (landscape) 0.dp else floatingTabBarSpace() + 8.dp) + LocalMiniPlayerInset.current
        Row(Modifier.fillMaxSize()) {
            if (landscape) {
                NavigationRail(
                    containerColor = Color.Transparent,
                    header = {
                        FloatingActionButton(
                            onClick = { searchExpanded = true },
                        ) {
                            Icon(SolarIcons.LineDuotone.Magnifier.imageVector, contentDescription = null)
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
                        if (animeinAccountEnabled) {
                            NavigationRailItem(
                                selected = false,
                                onClick = hapticClick(block = onOpenGlobalChat),
                                icon = {
                                    Icon(SolarIcons.LineDuotone.Dialog2.imageVector, contentDescription = null)
                                },
                                label = { Text(stringResource(R.string.nav_global_chat)) },
                            )
                            NavigationRailItem(
                                selected = false,
                                onClick = hapticClick(block = onOpenNobar),
                                icon = {
                                    Icon(SolarIcons.LineDuotone.Tv.imageVector, contentDescription = null)
                                },
                                label = { Text(stringResource(R.string.nobar_title)) },
                            )
                        }
                        NavigationRailItem(
                            selected = false,
                            onClick = hapticClick(block = onOpenNotifications),
                            icon = {
                                AppBadgedBox(count = totalNotifCount) {
                                    Icon(SolarIcons.LineDuotone.Bell.imageVector, contentDescription = null)
                                }
                            },
                            label = { Text(stringResource(R.string.nav_notifications)) },
                        )
                        NavigationRailItem(
                            selected = false,
                            onClick = hapticClick(block = onOpenProfile),
                            icon = {
                                Icon(SolarIcons.LineDuotone.Settings.imageVector, contentDescription = null)
                            },
                            label = { Text(stringResource(R.string.nav_settings)) },
                        )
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
                    val renderBackdropBg = !landscape && backdrop != null && LocalAnimatedBackgroundActive.current
                    Box(
                        Modifier
                            .fillMaxSize()
                            .then(if (!landscape && backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
                    ) {
                        if (renderBackdropBg) {
                            AnimatedBackground(
                                type = rememberActiveBackground(),
                                enableParallax = appearance.backgroundParallax,
                            )
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !searchExpanded,
                            enter =
                                fadeIn(tween(220, delayMillis = 60, easing = LinearOutSlowInEasing)) +
                                    scaleIn(tween(280, easing = AppMotion.EaseOutQuint), initialScale = 0.96f),
                            exit =
                                fadeOut(tween(110, easing = FastOutLinearInEasing)) +
                                    scaleOut(tween(180, easing = FastOutLinearInEasing), targetScale = 0.96f),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            HorizontalPager(
                                state = mainPagerState.pagerState,
                                userScrollEnabled = true,
                                overscrollEffect = null,
                                beyondViewportPageCount = 1,
                                modifier = Modifier.fillMaxSize(),
                            ) { currentTab ->
                                tabStateHolder.SaveableStateProvider(key = currentTab) {
                                    when (currentTab) {
                                        0 -> HomeScreen(onOpen, onMore, onPlay, onPlayCuplix, onOpenManra)
                                        1 -> ScheduleScreen(onOpen)
                                        2 ->
                                            ExploreScreen(
                                                onFilter = onFilter,
                                                onOpen = onOpen,
                                                onOpenCategory = onOpenCategory,
                                                onOpenStudio = onOpenStudio,
                                                onOpenYear = onOpenYear,
                                                onOpenType = onOpenType,
                                                onOpenExploreChar = onOpenExploreChar,
                                                onOpenCharTalk = onOpenCharTalk,
                                            )
                                        else -> BookmarkScreen(onOpen)
                                    }
                                }
                            }
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = searchExpanded,
                            enter =
                                fadeIn(tween(220, delayMillis = 50, easing = LinearOutSlowInEasing)) +
                                    slideInVertically(tween(280, easing = AppMotion.EaseOutQuint)) { it / 16 },
                            exit =
                                fadeOut(tween(110, easing = FastOutLinearInEasing)) +
                                    slideOutVertically(tween(180, easing = FastOutLinearInEasing)) { it / 16 },
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            val motionScheme = MaterialTheme.motionScheme
                            AnimatedContent(
                                targetState = query.isNotBlank(),
                                transitionSpec = { AppMotion.crossfade(motionScheme) },
                                label = "search-body",
                                modifier = Modifier.fillMaxSize(),
                            ) { showingResults ->
                                if (showingResults) {
                                    CompositionLocalProvider(
                                        LocalTopInset provides (if (landscape) 72.dp else topInset),
                                        LocalBottomInset provides (navBottomInset + LocalMiniPlayerInset.current),
                                    ) {
                                        PaginatedMovieGrid(
                                            loadKey = "search" to query,
                                            loader = { page, force -> Api.search(query, page = page, force = force) },
                                            onOpen = onOpen,
                                        )
                                    }
                                } else {
                                    SearchHistoryList(
                                        typed = textFieldState.text.toString(),
                                        onPick = {
                                            textFieldState.setTextAndPlaceCursorAtEnd(it)
                                            submit(it)
                                        },
                                        onFill = { textFieldState.setTextAndPlaceCursorAtEnd(it) },
                                        onOpenUser = { uid, uname, avatar ->
                                            closeSearch()
                                            onOpenUser(uid, uname, avatar)
                                        },
                                        onOpenSuggestion = { movie ->
                                            val id = movie.id
                                            if (id.isNullOrBlank()) {
                                                val t = movie.title.orEmpty()
                                                textFieldState.setTextAndPlaceCursorAtEnd(t)
                                                submit(t)
                                            } else {
                                                movie.title?.let { SearchHistory.record(it) }
                                                onOpen(id)
                                            }
                                        },
                                        topContentPadding = if (landscape) 72.dp else topInset + 16.dp,
                                    )
                                }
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

                if (!searchExpanded) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = topInset + 16.dp),
                    ) {
                        UpdateBanner(onOpenDetails = onOpenUpdate)
                    }
                }

                if (!landscape) {
                    val searchGlassStyle = resolveGlassStyle(backdrop, appearance.barEffect)
                    val portraitFocusRequester = remember { FocusRequester() }
                    LaunchedEffect(searchExpanded) {
                        if (searchExpanded && query.isBlank()) {
                            portraitFocusRequester.requestFocus()
                            keyboardController?.show()
                        }
                    }
                    Box(
                        Modifier
                            .onSizeChanged { barHeightPx = it.height.toFloat() }
                            .fillMaxWidth()
                            .padding(top = statusBarTop + 8.dp)
                            .padding(horizontal = 16.dp),
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !searchExpanded,
                            enter =
                                fadeIn(tween(200, delayMillis = 80, easing = LinearOutSlowInEasing)) +
                                    scaleIn(tween(260, easing = AppMotion.EaseOutQuint), initialScale = 0.85f),
                            exit =
                                fadeOut(tween(120, easing = FastOutLinearInEasing)) +
                                    scaleOut(tween(180, easing = FastOutLinearInEasing), targetScale = 0.85f),
                            modifier = Modifier.align(Alignment.CenterStart),
                        ) {
                            FloatingGlassButton(
                                contentDescription = stringResource(R.string.nav_settings),
                                onClick = hapticClick(block = onOpenProfile),
                                backdrop = backdrop,
                                size = 56.dp,
                            ) {
                                Icon(
                                    SolarIcons.LineDuotone.Settings.imageVector,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        Row(
                            modifier =
                                Modifier
                                    .align(Alignment.CenterEnd)
                                    .height(56.dp)
                                    .barGlass(
                                        style = searchGlassStyle,
                                        backdrop = backdrop,
                                        shape = CircleShape,
                                        container = MaterialTheme.colorScheme.surfaceContainer,
                                        drawFlatBackground = true,
                                    ).clip(CircleShape)
                                    .animateContentSize(
                                        animationSpec =
                                            tween(
                                                durationMillis = AppMotion.AOIGRAM_TOOLBAR_MS,
                                                easing = AppMotion.EaseOutQuint,
                                            ),
                                        alignment = Alignment.CenterEnd,
                                    ).then(if (searchExpanded) Modifier.fillMaxWidth() else Modifier)
                                    .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (searchExpanded) {
                                renderExpandedSearchContent(portraitFocusRequester)
                            } else {
                                IconButton(
                                    onClick = hapticClick { searchExpanded = true },
                                    shapes = IconButtonDefaults.shapes(),
                                ) {
                                    Icon(
                                        SolarIcons.LineDuotone.Magnifier.imageVector,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                if (animeinAccountEnabled) {
                                    IconButton(
                                        onClick = hapticClick(block = onOpenGlobalChat),
                                        shapes = IconButtonDefaults.shapes(),
                                    ) {
                                        Icon(
                                            SolarIcons.LineDuotone.Dialog2.imageVector,
                                            contentDescription = stringResource(R.string.global_chat_title),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    IconButton(
                                        onClick = hapticClick(block = onOpenNobar),
                                        shapes = IconButtonDefaults.shapes(),
                                    ) {
                                        Icon(
                                            SolarIcons.LineDuotone.Tv.imageVector,
                                            contentDescription = stringResource(R.string.nobar_title),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = hapticClick(block = onOpenNotifications),
                                    shapes = IconButtonDefaults.shapes(),
                                ) {
                                    AppBadgedBox(count = totalNotifCount) {
                                        Icon(
                                            SolarIcons.LineDuotone.Bell.imageVector,
                                            contentDescription = stringResource(R.string.notifications_center_cd),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (searchExpanded) {
                    val landscapeFocusRequester = remember { FocusRequester() }
                    LaunchedEffect(Unit) {
                        landscapeFocusRequester.requestFocus()
                        keyboardController?.show()
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, start = 16.dp, end = 16.dp)
                            .height(56.dp)
                            .barGlass(
                                style = GlassStyle.Flat,
                                backdrop = null,
                                shape = CircleShape,
                                container = MaterialTheme.colorScheme.surfaceContainer,
                                drawFlatBackground = true,
                            ).clip(CircleShape)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        renderExpandedSearchContent(landscapeFocusRequester)
                    }
                }

                if (!landscape) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !searchExpanded,
                        enter =
                            fadeIn(tween(200, delayMillis = 60, easing = LinearOutSlowInEasing)) +
                                slideInVertically(tween(260, easing = AppMotion.EaseOutQuint)) { it / 3 },
                        exit =
                            fadeOut(tween(120, easing = FastOutLinearInEasing)) +
                                slideOutVertically(tween(180, easing = FastOutLinearInEasing)) { it / 3 },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            FloatingTabBarOverlay(
                                items = navItems,
                                selectedIndex = { tab.coerceIn(0, navItems.lastIndex) },
                                onSelected = selectTab,
                                backdrop = backdrop,
                                fadeExtra = MAIN_FADE_EXTRA,
                                label = { it.label },
                                icon = { item, i ->
                                    NavIcon(
                                        item,
                                        tab == i,
                                        if (i ==
                                            SCHEDULE_TAB
                                        ) {
                                            newReleases
                                        } else {
                                            0
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
