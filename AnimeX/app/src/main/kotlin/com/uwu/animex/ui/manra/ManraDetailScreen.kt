@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.manra

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import coil3.compose.AsyncImage
import com.uwu.animex.R
import com.uwu.animex.data.api.AniZip
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.manra.ManraCast
import com.uwu.animex.data.manra.ManraChapter
import com.uwu.animex.data.manra.ManraDetail
import com.uwu.animex.data.manra.ManraMode
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AnimatedNavIcon
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.DetailActionButton
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.ExpressiveChip
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingTabBarOverlay
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.ManraDetailPlaceholder
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.floatingTabBarSpace
import com.uwu.animex.ui.common.floatingTopBarSpace
import com.uwu.animex.ui.common.fmtNum
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.rememberHideStats
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.common.stableNavBarBottomPadding
import com.uwu.animex.ui.detail.ExpandableSynopsis
import com.uwu.animex.ui.detail.StripItem
import com.uwu.animex.ui.detail.StripTile
import com.uwu.animex.ui.navigation.LocalIsTopNavEntry
import com.uwu.animex.ui.navigation.rememberMainPagerState
import com.uwu.animex.ui.theme.LocalWindowLayoutInfo
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.viewmodel.ManraDetailViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.boldduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.Book2
import io.github.wolfeleo2.solaricons.lineduotone.BranchingPathsUp
import io.github.wolfeleo2.solaricons.lineduotone.Eye
import io.github.wolfeleo2.solaricons.lineduotone.Heart
import io.github.wolfeleo2.solaricons.lineduotone.InfoCircle
import io.github.wolfeleo2.solaricons.lineduotone.Lock
import io.github.wolfeleo2.solaricons.lineduotone.Play
import io.github.wolfeleo2.solaricons.lineduotone.PlayCircle
import io.github.wolfeleo2.solaricons.lineduotone.Restart
import io.github.wolfeleo2.solaricons.lineduotone.RestartCircle
import io.github.wolfeleo2.solaricons.lineduotone.Rss
import io.github.wolfeleo2.solaricons.lineduotone.UserRounded
import io.github.wolfeleo2.solaricons.lineduotone.UsersGroupRounded
import top.yukonga.miuix.kmp.squircle.squircleClip
import io.github.wolfeleo2.solaricons.boldduotone.Book2 as Book2Bold
import io.github.wolfeleo2.solaricons.boldduotone.Heart as HeartBold
import io.github.wolfeleo2.solaricons.boldduotone.InfoCircle as InfoCircleBold
import io.github.wolfeleo2.solaricons.boldduotone.UsersGroupRounded as UsersGroupRoundedBold

private data class ManraDetailTab(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

@Composable
fun ManraDetailScreen(
    manraId: String,
    onBack: () -> Unit,
    onNeedLogin: () -> Unit,
    onPlayChapter: (
        manraId: String,
        chapterId: String,
        manraTitle: String,
        chapterTitle: String,
        chapterIds: List<String>,
        chapterIndex: Int,
        startFromBeginning: Boolean,
    ) -> Unit,
    onOpenCast: (castId: String, npcId: String, castName: String, castImage: String) -> Unit,
) {
    val viewModel: ManraDetailViewModel =
        viewModel(
            factory = ManraDetailViewModel.factory(manraId),
            key = "manra-detail-$manraId",
        )
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val backdrop = rememberBlurBackdrop()
    val loggedIn by UserSession.loggedIn.collectAsStateWithLifecycle()

    val detail = ui.detail
    val loading = ui.loading
    val refreshing = ui.refreshing
    val error = ui.error
    val likeBusy = ui.likeBusy
    val resetBusy = ui.resetBusy
    var choiceReplayTarget by remember(manraId) { mutableStateOf<Pair<ManraChapter, Int>?>(null) }
    var confirmResetTarget by remember(manraId) { mutableStateOf<Pair<ManraChapter, Int>?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg -> snackbar.show(scope, msg) }
    }

    val infoTabLabel = stringResource(R.string.str_notif_type_info)
    val chapterTabLabel = stringResource(R.string.str_manra_tab_chapters)
    val castTabLabel = stringResource(R.string.str_manra_tab_casts)
    val tabs =
        remember(infoTabLabel, chapterTabLabel, castTabLabel) {
            listOf(
                ManraDetailTab(
                    infoTabLabel,
                    SolarIcons.LineDuotone.InfoCircle.imageVector,
                    SolarIcons.BoldDuotone.InfoCircleBold.imageVector,
                ),
                ManraDetailTab(
                    chapterTabLabel,
                    SolarIcons.LineDuotone.Book2.imageVector,
                    SolarIcons.BoldDuotone.Book2Bold.imageVector,
                ),
                ManraDetailTab(
                    castTabLabel,
                    SolarIcons.LineDuotone.UsersGroupRounded.imageVector,
                    SolarIcons.BoldDuotone.UsersGroupRoundedBold.imageVector,
                ),
            )
        }

    LaunchedEffect(manraId, loggedIn) {
        viewModel.load(force = false)
    }

    fun launchChapter(
        d: ManraDetail,
        chapter: ManraChapter,
        index: Int,
        startFromBeginning: Boolean,
    ) {
        val allChapterIds = d.chapters.map { it.id }.ifEmpty { listOf(chapter.id) }
        val resolvedIdx =
            d.chapters
                .indexOfFirst { it.id == chapter.id }
                .takeIf { it >= 0 }
                ?: index.coerceIn(0, (allChapterIds.size - 1).coerceAtLeast(0))
        onPlayChapter(
            d.id,
            chapter.id,
            d.title,
            "${chapter.indexLabel} ${chapter.title}",
            allChapterIds,
            resolvedIdx,
            startFromBeginning,
        )
    }

    fun onChapterClick(
        d: ManraDetail,
        chapter: ManraChapter,
        index: Int,
    ) {
        if (chapter.locked) {
            snackbar.show(scope, AppStrings.get(R.string.str_manra_chapter_locked))
            return
        }
        if (d.mode == ManraMode.CHOICE && chapter.finished) {
            choiceReplayTarget = chapter to index
        } else {
            launchChapter(d, chapter, index, startFromBeginning = false)
        }
    }

    fun toggleLike() {
        if (!loggedIn) {
            onNeedLogin()
            return
        }
        viewModel.toggleLike()
    }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
    val mainPagerState = rememberMainPagerState(pagerState)
    val currentPage = mainPagerState.pagerState.currentPage
    LaunchedEffect(currentPage) {
        mainPagerState.syncPage()
    }
    LaunchedEffect(manraId) {
        if (pagerState.currentPage != 0) {
            pagerState.scrollToPage(0)
            mainPagerState.syncPage()
        }
    }
    val selectedTab = mainPagerState.selectedPage
    val isTopEntry = LocalIsTopNavEntry.current
    var wasHidden by remember(manraId) { mutableStateOf(false) }
    LaunchedEffect(isTopEntry, manraId) {
        if (!isTopEntry) {
            wasHidden = true
        } else if (wasHidden) {
            wasHidden = false
            viewModel.load(force = true, silent = true)
        }
    }
    val tabBackEventState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = tabBackEventState,
        isBackEnabled = isTopEntry && selectedTab != 0,
        onBackCompleted = { mainPagerState.animateToPage(0) },
    )

    val useNavRail = LocalWindowLayoutInfo.current.useNavigationRail
    val hasTabs = error == null || detail != null
    val showBar = hasTabs && !useNavRail
    val topBarSpace = floatingTopBarSpace()
    val navBottom = stableNavBarBottomPadding()
    val contentPad =
        PaddingValues(
            top = topBarSpace,
            bottom = if (showBar) floatingTabBarSpace() + 8.dp else navBottom,
        )

    Row(Modifier.fillMaxSize()) {
        if (useNavRail && hasTabs) {
            NavigationRail(containerColor = Color.Transparent) {
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    tabs.forEachIndexed { i, item ->
                        NavigationRailItem(
                            selected = selectedTab == i,
                            onClick = hapticClick { if (detail != null) mainPagerState.animateToPage(i) },
                            icon = {
                                AnimatedNavIcon(
                                    selectedTab == i,
                                    item.icon,
                                    item.label,
                                    selectedIcon = item.selectedIcon,
                                )
                            },
                            label = { Text(item.label) },
                        )
                    }
                }
            }
        }
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(screenContainerColor()),
        ) {
            BlurContentBox(contentPad, backdrop) {
                ExpressivePullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = { viewModel.load(force = true) },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when {
                        loading && detail == null -> {
                            ManraDetailPlaceholder()
                        }
                        error != null && detail == null -> {
                            ErrorState(
                                message = error,
                                onRetry = { viewModel.load(force = true) },
                            )
                        }
                        detail != null -> {
                            val d = detail
                            HorizontalPager(
                                state = mainPagerState.pagerState,
                                userScrollEnabled = true,
                                overscrollEffect = null,
                                beyondViewportPageCount = 1,
                                modifier = Modifier.fillMaxSize(),
                            ) { tab ->
                                when (tab) {
                                    0 ->
                                        ManraInfoTab(
                                            d = d,
                                            onStartReading = { idx -> onChapterClick(d, d.chapters[idx], idx) },
                                        )
                                    1 ->
                                        ManraChaptersTab(
                                            chapters = d.chapters,
                                            onChapterClick = { ch, idx -> onChapterClick(d, ch, idx) },
                                        )
                                    else ->
                                        ManraCastsTab(
                                            casts = d.casts,
                                            onCastClick = { cast ->
                                                if (cast.locked) {
                                                    snackbar.show(scope, AppStrings.get(R.string.str_manra_cast_locked))
                                                } else {
                                                    onOpenCast(
                                                        cast.castId,
                                                        cast.npcId,
                                                        cast.fullName,
                                                        cast.imageUrl.orEmpty(),
                                                    )
                                                }
                                            },
                                        )
                                }
                            }
                        }
                    }
                }
            }

            if (showBar) {
                FloatingTabBarOverlay(
                    items = tabs,
                    selectedIndex = { selectedTab },
                    onSelected = { if (detail != null) mainPagerState.animateToPage(it) },
                    backdrop = backdrop,
                    label = { it.label },
                    icon = { item, i ->
                        AnimatedNavIcon(selectedTab == i, item.icon, item.label, selectedIcon = item.selectedIcon)
                    },
                )
            }

            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                modifier = Modifier.align(Alignment.TopCenter),
                actions = {
                    val active = detail
                    val liked = active?.liked == true
                    DetailActionButton(
                        enabled = active != null && !likeBusy,
                        onClick = hapticClick { toggleLike() },
                    ) {
                        Icon(
                            imageVector = if (liked) SolarIcons.BoldDuotone.HeartBold.imageVector else SolarIcons.LineDuotone.Heart.imageVector,
                            contentDescription = stringResource(R.string.str_like),
                            tint = if (liked) cs.error else cs.onSurface,
                        )
                    }
                },
            )

            FloatingBulletinHost(
                hostState = snackbar,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = topBarSpace),
            )
        }
    }

    choiceReplayTarget?.let { (chapter, idx) ->
        val d = detail
        if (d != null) {
            AppModalBottomSheet(onDismissRequest = { choiceReplayTarget = null }) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "${chapter.indexLabel} ${chapter.title}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.str_manra_choice_replay_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                    Button(
                        onClick =
                            hapticClick {
                                choiceReplayTarget = null
                                launchChapter(d, chapter, idx, startFromBeginning = true)
                            },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(SolarIcons.LineDuotone.Restart.imageVector, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.str_manra_read_again))
                    }
                    FilledTonalButton(
                        onClick =
                            hapticClick {
                                choiceReplayTarget = null
                                confirmResetTarget = chapter to idx
                            },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors =
                            ButtonDefaults.filledTonalButtonColors(
                                containerColor = cs.errorContainer,
                                contentColor = cs.onErrorContainer,
                            ),
                    ) {
                        Icon(SolarIcons.LineDuotone.RestartCircle.imageVector, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.str_manra_replay_reset))
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }

    confirmResetTarget?.let { (chapter, idx) ->
        val d = detail
        if (d != null) {
            AppDialog(
                icon = SolarIcons.LineDuotone.RestartCircle.imageVector,
                title = stringResource(R.string.str_manra_replay_reset),
                onDismiss = { if (!resetBusy) confirmResetTarget = null },
                text = { Text(stringResource(R.string.str_manra_reset_confirm)) },
                confirmButton = {
                    Button(
                        enabled = !resetBusy,
                        onClick =
                            hapticClick {
                                if (!loggedIn) {
                                    confirmResetTarget = null
                                    onNeedLogin()
                                    return@hapticClick
                                }
                                viewModel.resetChapterProgress(chapter.id) {
                                    confirmResetTarget = null
                                    launchChapter(d, chapter, idx, startFromBeginning = true)
                                }
                            },
                    ) {
                        Text(stringResource(R.string.action_reset))
                    }
                },
                dismissButton = {
                    TextButton(
                        enabled = !resetBusy,
                        onClick = hapticClick { confirmResetTarget = null },
                    ) {
                        Text(stringResource(R.string.str_cancel))
                    }
                },
            )
        }
    }
}

@Composable
private fun ManraInfoTab(
    d: ManraDetail,
    onStartReading: (Int) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val hideStats = rememberHideStats()
    val coverUrl = d.imageCover ?: d.imagePoster
    val genres =
        remember(d.genres) {
            d.genres
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }
    val firstPlayableIdx = remember(d.chapters) { d.chapters.indexOfFirst { !it.locked } }
    val modeLabel =
        stringResource(
            if (d.mode == ManraMode.CHOICE) R.string.str_manra_mode_choice else R.string.str_manra_mode_story,
        )
    val statusLabel =
        d.status
            .trim()
            .takeIf { it.isNotEmpty() && it != "-" }
            ?.let { raw ->
                AppStrings.airingStatus(raw.lowercase().replaceFirstChar { it.titlecase() })
            }
    val metaLines =
        listOfNotNull(
            (
                if (d.mode ==
                    ManraMode.CHOICE
                ) {
                    SolarIcons.LineDuotone.BranchingPathsUp.imageVector
                } else {
                    SolarIcons.LineDuotone.Book2.imageVector
                }
            ) to
                modeLabel,
            statusLabel?.let { SolarIcons.LineDuotone.Rss.imageVector to it },
            d.chapters.size
                .takeIf { it > 0 }
                ?.let { SolarIcons.LineDuotone.Book2.imageVector to stringResource(R.string.fmt_manra_chapters, it) },
        )

    val viewsDigits = d.views.filter { it.isDigit() }.ifBlank { d.views }
    val likesDigits = d.likes.filter { it.isDigit() }.ifBlank { d.likes }
    val stripPalette =
        listOf(
            cs.primaryContainer to cs.onPrimaryContainer,
            cs.secondaryContainer to cs.onSecondaryContainer,
            cs.tertiaryContainer to cs.onTertiaryContainer,
        )
    val rawStripItems =
        listOfNotNull(
            if (!hideStats && viewsDigits.isNotBlank()) {
                StripItem(
                    label = AppStrings.get(R.string.str_views),
                    value = fmtNum(viewsDigits),
                    icon = SolarIcons.LineDuotone.PlayCircle.imageVector,
                    container = cs.primaryContainer,
                    content = cs.onPrimaryContainer,
                )
            } else {
                null
            },
            if (!hideStats && likesDigits.isNotBlank()) {
                StripItem(
                    label = stringResource(R.string.str_like),
                    value = fmtNum(likesDigits),
                    icon = SolarIcons.LineDuotone.Heart.imageVector,
                    container = cs.secondaryContainer,
                    content = cs.onSecondaryContainer,
                )
            } else {
                null
            },
            d.author.takeIf { it.isNotBlank() && it != "-" }?.let { author ->
                StripItem(
                    label = stringResource(R.string.str_manra_author),
                    value = author,
                    icon = SolarIcons.LineDuotone.UserRounded.imageVector,
                    container = cs.tertiaryContainer,
                    content = cs.onTertiaryContainer,
                )
            },
            if (d.chapters.isNotEmpty()) {
                StripItem(
                    label = stringResource(R.string.str_manra_tab_chapters),
                    value = d.chapters.size.toString(),
                    icon = SolarIcons.LineDuotone.Book2.imageVector,
                    container = cs.surfaceContainer,
                    content = cs.onSurface,
                    colored = false,
                )
            } else {
                null
            },
            if (d.casts.isNotEmpty()) {
                StripItem(
                    label = stringResource(R.string.str_manra_tab_casts),
                    value = d.casts.size.toString(),
                    icon = SolarIcons.LineDuotone.UsersGroupRounded.imageVector,
                    container = cs.surfaceContainer,
                    content = cs.onSurface,
                    colored = false,
                )
            } else {
                null
            },
        )
    val styledStripItems =
        rawStripItems.mapIndexed { index, item ->
            val colors = stripPalette.getOrNull(index)
            if (colors != null) {
                item.copy(container = colors.first, content = colors.second, colored = true)
            } else {
                item.copy(container = cs.surfaceContainer, content = cs.onSurface, colored = false)
            }
        }

    LazyColumn(
        modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
        contentPadding =
            PaddingValues(
                top = 8.dp + LocalTopInset.current,
                bottom = 8.dp + LocalBottomInset.current,
            ),
    ) {
        item(key = "header") {
            Column(Modifier.fillMaxWidth()) {
                Poster(
                    url = coverUrl,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp)
                            .aspectRatio(16f / 9f),
                    radius = 28.dp,
                    keepPrevious = true,
                )
                Row(Modifier.padding(16.dp)) {
                    Poster(
                        url = d.imagePoster ?: d.imageCover,
                        modifier = Modifier.size(120.dp, 180.dp),
                        radius = 18.dp,
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = d.title,
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Column(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            metaLines.forEach { (icon, text) ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                        tint = cs.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                if (genres.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(genres, key = { it }, contentType = { "genre" }) { g ->
                            ExpressiveChip(
                                label = g,
                                onClick = {},
                                modifier = Modifier,
                                hapticEnabled = false,
                            )
                        }
                    }
                }

                if (firstPlayableIdx >= 0) {
                    Button(
                        onClick = hapticClick { onStartReading(firstPlayableIdx) },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 56.dp),
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.Play.imageVector,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.str_manra_start_reading))
                    }
                }

                if (styledStripItems.isNotEmpty()) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp)
                                .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        styledStripItems.forEachIndexed { index, item ->
                            StripTile(item)
                            if (index < styledStripItems.lastIndex) {
                                Spacer(Modifier.width(8.dp))
                            }
                        }
                    }
                }

                if (d.synopsis.isNotBlank() && d.synopsis != "-") {
                    ExpandableSynopsis(
                        text = d.synopsis,
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ManraChaptersTab(
    chapters: List<ManraChapter>,
    onChapterClick: (ManraChapter, Int) -> Unit,
) {
    if (chapters.isEmpty()) {
        AnimatedEmptyState(
            icon = SolarIcons.LineDuotone.Book2.imageVector,
            title = stringResource(R.string.str_manra_chapters_empty),
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
        contentPadding =
            PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp + LocalTopInset.current,
                bottom = 8.dp + LocalBottomInset.current,
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(chapters, key = { _, ch -> "ch-${ch.id}" }) { idx, chapter ->
            ManraChapterRow(
                chapter = chapter,
                onClick = { onChapterClick(chapter, idx) },
            )
        }
    }
}

@Composable
private fun ManraCastsTab(
    casts: List<ManraCast>,
    onCastClick: (ManraCast) -> Unit,
) {
    if (casts.isEmpty()) {
        AnimatedEmptyState(
            icon = SolarIcons.LineDuotone.UsersGroupRounded.imageVector,
            title = stringResource(R.string.str_manra_casts_empty),
        )
        return
    }
    val rows = remember(casts) { casts.chunked(2) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
        contentPadding =
            PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp + LocalTopInset.current,
                bottom = 8.dp + LocalBottomInset.current,
            ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(rows, key = { rIdx, _ -> "cast-row-$rIdx" }) { _, pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pair.forEach { cast ->
                    ManraCastCard(
                        cast = cast,
                        onClick = { onCastClick(cast) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ManraChapterRow(
    chapter: ManraChapter,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer),
        modifier =
            modifier
                .fillMaxWidth()
                .alpha(if (chapter.locked) 0.6f else 1f)
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = hapticClick(block = onClick)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .width(92.dp)
                        .aspectRatio(16f / 10f)
                        .squircleClip(14.dp)
                        .background(cs.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                if (!chapter.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = chapter.imageUrl,
                        contentDescription = chapter.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        SolarIcons.LineDuotone.Book2.imageVector,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant.copy(alpha = 0.5f),
                    )
                }
                Surface(
                    modifier = Modifier.align(Alignment.TopStart).padding(5.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                ) {
                    Text(
                        text = chapter.indexLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                if (chapter.locked) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(SolarIcons.LineDuotone.Lock.imageVector, contentDescription = null, tint = Color.White)
                    }
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = chapter.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (chapter.releaseDate.isNotBlank() && chapter.releaseDate != "-") {
                        val formattedDate =
                            remember(chapter.releaseDate) {
                                AniZip.formatDate(chapter.releaseDate) ?: chapter.releaseDate
                            }
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.Eye.imageVector,
                            contentDescription = null,
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = fmtNum(chapter.views),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.Heart.imageVector,
                            contentDescription = null,
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = fmtNum(chapter.likes),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            }
            if (chapter.finished) {
                Icon(
                    SolarIcons.BoldDuotone.CheckCircle.imageVector,
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun ManraCastCard(
    cast: ManraCast,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier =
            modifier
                .alpha(if (cast.locked) 0.6f else 1f)
                .squircleClip(20.dp)
                .cardBackground()
                .clickable(onClick = hapticClick(block = onClick))
                .padding(8.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.8f)
                    .squircleClip(12.dp)
                    .background(cs.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (!cast.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = cast.imageUrl,
                    contentDescription = cast.fullName,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    SolarIcons.LineDuotone.UserRounded.imageVector,
                    contentDescription = null,
                    tint = cs.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(32.dp),
                )
            }
            Surface(
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                shape = CircleShape,
                color = cs.secondaryContainer.copy(alpha = 0.92f),
            ) {
                Text(
                    text = cast.role,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSecondaryContainer,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    maxLines = 1,
                )
            }
            if (cast.locked) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(SolarIcons.LineDuotone.Lock.imageVector, contentDescription = null, tint = Color.White)
                }
            }
        }
        Column(
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = cast.fullName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    SolarIcons.LineDuotone.Heart.imageVector,
                    contentDescription = null,
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = fmtNum(cast.likes),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }
    }
}
