@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.toShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.user.BattleBannedPokemon
import com.uwu.animex.data.user.BattleInfo
import com.uwu.animex.data.user.BattlePokemon
import com.uwu.animex.data.user.BattleSliderItem
import com.uwu.animex.data.user.BattleSlot
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserDiskCache
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AppDropdownMenu
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.BadgeStyle
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingGlassButton
import com.uwu.animex.ui.common.FloatingGlassMenuItem
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.ScrollEdgeButtons
import com.uwu.animex.ui.common.ShapedIconBadge
import com.uwu.animex.ui.common.SheetItemSurface
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.AddCircle
import io.github.wolfeleo2.solaricons.lineduotone.CupStar
import io.github.wolfeleo2.solaricons.lineduotone.Filter
import io.github.wolfeleo2.solaricons.lineduotone.ForbiddenCircle
import io.github.wolfeleo2.solaricons.lineduotone.Gamepad
import io.github.wolfeleo2.solaricons.lineduotone.History
import io.github.wolfeleo2.solaricons.lineduotone.InfoCircle
import io.github.wolfeleo2.solaricons.lineduotone.PlayCircle
import io.github.wolfeleo2.solaricons.lineduotone.Star
import io.github.wolfeleo2.solaricons.lineduotone.TagPrice
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PokemonBattleScreen(
    onBack: () -> Unit,
    onOpenArena: (roomId: String, mode: String) -> Unit = { _, _ -> },
    onOpenCollection: () -> Unit = {},
    onOpenBanned: () -> Unit = {},
    onOpenRank: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenShop: () -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val myId = UserSession.userId()

    var menuOpen by remember { mutableStateOf(false) }

    val initialInfo = remember(myId) { UserDiskCache.peekBattleInfo(myId) }
    val initialPokemon = remember(myId) { UserDiskCache.peekBattlePokemonList(myId) }
    val initialSliders = remember { UserDiskCache.peekBattleSliders() }

    var info by remember(myId) { mutableStateOf(initialInfo) }
    var pokemonList by remember(myId) { mutableStateOf(initialPokemon ?: emptyList()) }
    var sliders by remember(myId) { mutableStateOf(initialSliders ?: emptyList()) }

    var loading by remember(myId) { mutableStateOf(initialInfo == null) }
    var refreshing by remember(myId) { mutableStateOf(false) }
    var error by remember(myId) { mutableStateOf<String?>(null) }

    var editingSlotIndex by remember { mutableStateOf<Int?>(null) }
    var showVsSheet by remember { mutableStateOf(false) }
    var showStreamSheet by remember { mutableStateOf(false) }
    var startingMode by remember { mutableStateOf<String?>(null) }
    var actionBusy by remember { mutableStateOf(false) }

    fun loadLobby(isPullRefresh: Boolean) {
        if (isPullRefresh) {
            refreshing = true
        } else if (info == null) {
            loading = true
        }
        error = null
        scope.launch {
            if (!isPullRefresh && info == null) {
                UserDiskCache.readStaleBattleInfo(myId)?.let {
                    info = it
                    loading = false
                }
                UserDiskCache.readStaleBattlePokemonList(myId)?.let {
                    pokemonList = it
                }
                if (sliders.isEmpty()) {
                    UserDiskCache.readStaleBattleSliders()?.let {
                        sliders = it
                    }
                }
            }
            val infoDeferred = async { runSuspendCatching { UserApi.battleInfo(forceRefresh = isPullRefresh) } }
            val listDeferred = async { runSuspendCatching { UserApi.battlePokemonList(forceRefresh = isPullRefresh) } }
            val sliderDeferred = async { runSuspendCatching { UserApi.battleSliders(forceRefresh = isPullRefresh) } }
            infoDeferred.await()
                .onSuccess { info = it }
                .onFailure { if (info == null) error = it.message }
            listDeferred.await()
                .onSuccess { pokemonList = it }
            sliderDeferred.await()
                .onSuccess { sliders = it }
            loading = false
            refreshing = false
        }
    }

    LaunchedEffect(myId) { loadLobby(isPullRefresh = false) }

    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        AppStrings.get(R.string.str_profile_battle),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingButton = {
                    Box {
                        FloatingGlassButton(
                            contentDescription = AppStrings.get(R.string.str_battle_tab_rank),
                            onClick = hapticClick { menuOpen = true },
                            backdrop = backdrop,
                            size = 56.dp,
                        ) {
                            Icon(
                                imageVector = SolarIcons.LineDuotone.Filter.imageVector,
                                contentDescription = null,
                                tint = cs.onSurface,
                            )
                        }
                        AppDropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                        ) {
                            FloatingGlassMenuItem(
                                text = { Text(AppStrings.get(R.string.str_battle_tab_rank)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = SolarIcons.LineDuotone.CupStar.imageVector,
                                        contentDescription = null,
                                        tint = cs.onSurfaceVariant,
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    onOpenRank()
                                },
                            )
                            FloatingGlassMenuItem(
                                text = { Text(AppStrings.get(R.string.str_battle_tab_history)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = SolarIcons.LineDuotone.History.imageVector,
                                        contentDescription = null,
                                        tint = cs.onSurfaceVariant,
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    onOpenHistory()
                                },
                            )
                            FloatingGlassMenuItem(
                                text = { Text(AppStrings.get(R.string.str_battle_stream_menu)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = SolarIcons.LineDuotone.PlayCircle.imageVector,
                                        contentDescription = null,
                                        tint = cs.onSurfaceVariant,
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    showStreamSheet = true
                                },
                            )
                            FloatingGlassMenuItem(
                                text = { Text(AppStrings.get(R.string.str_profile_shop)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = SolarIcons.LineDuotone.TagPrice.imageVector,
                                        contentDescription = null,
                                        tint = cs.onSurfaceVariant,
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    onOpenShop()
                                },
                            )
                        }
                    }
                },
            )
        },
        snackbarHost = { FloatingBulletinHost(snackbar, backdrop = backdrop) },
        containerColor = screenContainerColor(),
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            ExpressivePullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { loadLobby(isPullRefresh = true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                        val currentInfo = info
                        when {
                            loading && currentInfo == null -> PokemonBattlePlaceholder()
                            error != null && currentInfo == null -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    ErrorState(
                                        message = error ?: AppStrings.get(R.string.str_server_returned_error),
                                        onRetry = { loadLobby(isPullRefresh = false) },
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
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        if (sliders.isNotEmpty()) {
                                            item(key = "slider") {
                                                BattleBannerSlider(sliders = sliders)
                                            }
                                        }
                                        if (currentInfo != null) {
                                            item(key = "hero") {
                                                BattleRankHeroCard(info = currentInfo)
                                            }
                                            if (currentInfo.limitMessage.isNotBlank()) {
                                                item(key = "limit_notice") {
                                                    BattleLimitNoticeCard(message = currentInfo.limitMessage)
                                                }
                                            }
                                            item(key = "play_modes") {
                                                BattlePlayModeCard(
                                                    startingMode = startingMode,
                                                    onPlayRank = {
                                                        if (startingMode != null) return@BattlePlayModeCard
                                                        startingMode = "RANK"
                                                        scope.launch {
                                                            runSuspendCatching { UserApi.startBattleRank() }
                                                                .onSuccess { roomId -> onOpenArena(roomId, "RANK") }
                                                                .onFailure { err ->
                                                                    snackbar.show(
                                                                        this,
                                                                        err.message ?: AppStrings.get(R.string.str_server_returned_error),
                                                                    )
                                                                }
                                                            startingMode = null
                                                        }
                                                    },
                                                    onPlayTraining = {
                                                        if (startingMode != null) return@BattlePlayModeCard
                                                        startingMode = "TRAINING"
                                                        scope.launch {
                                                            runSuspendCatching { UserApi.startBattleTraining() }
                                                                .onSuccess { roomId -> onOpenArena(roomId, "TRAINING") }
                                                                .onFailure { err ->
                                                                    snackbar.show(
                                                                        this,
                                                                        err.message ?: AppStrings.get(R.string.str_server_returned_error),
                                                                    )
                                                                }
                                                            startingMode = null
                                                        }
                                                    },
                                                    onOpenVs = {
                                                        if (startingMode == null) showVsSheet = true
                                                    },
                                                )
                                            }
                                            item(key = "team_slots") {
                                                BattleSlotsRow(
                                                    slots = currentInfo.slots,
                                                    onClickSlot = { idx -> editingSlotIndex = idx },
                                                )
                                            }
                                            item(key = "collection_card") {
                                                BattleCollectionCard(
                                                    pokemonList = pokemonList,
                                                    onClick = onOpenCollection,
                                                )
                                            }
                                            item(key = "banned_card") {
                                                BattleBannedCard(
                                                    banned = currentInfo.banned,
                                                    onVoteClick = onOpenBanned,
                                                )
                                            }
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

    // Slot picker bottom sheet
    editingSlotIndex?.let { slotIdx ->
        val sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
        val currentSlots = info?.slots ?: listOf(null, null, null)
        val currentSlot = currentSlots.getOrNull(slotIdx)
        val hasCurrentSlot = currentSlot != null

        fun saveSlotChange(newId: String, newMode: Int) {
            val ids =
                MutableList(3) { i ->
                    currentSlots.getOrNull(i)?.id.orEmpty().ifBlank { "0" }
                }
            val modes =
                MutableList(3) { i ->
                    currentSlots.getOrNull(i)?.mode ?: 0
                }
            ids[slotIdx] = newId
            modes[slotIdx] = newMode
            actionBusy = true
            scope.launch {
                runSuspendCatching {
                    UserApi.battleSaveSlots(ids[0], ids[1], ids[2], modes[0], modes[1], modes[2])
                }.onSuccess { msg ->
                    editingSlotIndex = null
                    snackbar.show(
                        this,
                        msg?.takeIf { it.isNotBlank() } ?: AppStrings.get(R.string.str_battle_slot_saved),
                    )
                    loadLobby(isPullRefresh = true)
                }.onFailure { err ->
                    snackbar.show(
                        this,
                        err.message ?: AppStrings.get(R.string.str_server_returned_error),
                    )
                }
                actionBusy = false
            }
        }

        AppModalBottomSheet(
            modifier = Modifier.statusBarsPadding(),
            onDismissRequest = { if (!actionBusy) editingSlotIndex = null },
            sheetState = sheetState,
        ) {
            BattleSlotPickerSheet(
                slotNumber = slotIdx + 1,
                currentSlotIndex = slotIdx,
                currentSlotMode = currentSlot?.mode ?: 0,
                assignedSlots = currentSlots,
                pokemonList = pokemonList,
                hasCurrentSlot = hasCurrentSlot,
                busy = actionBusy,
                onToggleMode = {
                    val slot = currentSlot ?: return@BattleSlotPickerSheet
                    val nextMode = if (slot.mode == 1) 0 else 1
                    saveSlotChange(slot.id, nextMode)
                },
                onClearSlot = { saveSlotChange("0", 0) },
                onPick = { picked ->
                    val duplicateSlotIdx =
                        currentSlots.indexOfFirst { slot ->
                            slot != null && (slot.id == picked.id || (slot.no.isNotBlank() && slot.no == picked.no))
                        }
                    if (duplicateSlotIdx >= 0 && duplicateSlotIdx != slotIdx) {
                        snackbar.show(scope, AppStrings.get(R.string.str_battle_slot_duplicate))
                        return@BattleSlotPickerSheet
                    }
                    saveSlotChange(picked.id, picked.battleMode)
                },
            )
        }
    }

    // VS Challenge bottom sheet
    if (showVsSheet) {
        val sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
        AppModalBottomSheet(
            modifier = Modifier.statusBarsPadding(),
            onDismissRequest = { if (startingMode == null) showVsSheet = false },
            sheetState = sheetState,
        ) {
            BattleVsChallengeSheet(
                busy = startingMode == "VS",
                onChallenge = { username ->
                    if (startingMode != null || username.isBlank()) return@BattleVsChallengeSheet
                    startingMode = "VS"
                    scope.launch {
                        runSuspendCatching { UserApi.startBattleVs(username) }
                            .onSuccess { roomId ->
                                showVsSheet = false
                                onOpenArena(roomId, "VS")
                            }.onFailure { err ->
                                snackbar.show(
                                    this,
                                    err.message ?: AppStrings.get(R.string.str_server_returned_error),
                                )
                            }
                        startingMode = null
                    }
                },
            )
        }
    }

    // Live Stream spectator bottom sheet
    if (showStreamSheet) {
        val sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
        AppModalBottomSheet(
            modifier = Modifier.statusBarsPadding(),
            onDismissRequest = { showStreamSheet = false },
            sheetState = sheetState,
        ) {
            BattleStreamSheet(
                onWatch = { playerA, playerB ->
                    if (playerA.isBlank() || playerB.isBlank()) return@BattleStreamSheet
                    showStreamSheet = false
                    onOpenArena("$playerA|$playerB", "STREAM")
                },
            )
        }
    }
}

@Composable
private fun BattleLimitNoticeCard(message: String) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .cardBackground()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(42.dp)
                    .clip(MaterialShapes.Cookie9Sided.toShape())
                    .background(cs.tertiaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = SolarIcons.LineDuotone.InfoCircle.imageVector,
                contentDescription = null,
                tint = cs.onTertiaryContainer,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun BattleBannerSlider(sliders: List<BattleSliderItem>) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalPlatformContext.current
    val uriHandler = LocalUriHandler.current
    val pagerState = rememberPagerState(pageCount = { sliders.size })

    LaunchedEffect(sliders) {
        if (sliders.size <= 1) return@LaunchedEffect
        while (true) {
            delay(3500L)
            if (pagerState.isScrollInProgress) continue
            val next = (pagerState.currentPage + 1) % sliders.size
            pagerState.animateScrollToPage(next)
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .aspectRatio(900f / 506f)
                .clip(RoundedCornerShape(26.dp))
                .cardBackground(),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val slide = sliders[page]
            val targetUrl = slide.link.trim().takeIf { it.startsWith("http://") || it.startsWith("https://") }
            val slideModifier =
                if (targetUrl != null) {
                    Modifier.fillMaxSize().clickable(
                        onClick =
                            hapticClick {
                                try {
                                    uriHandler.openUri(targetUrl)
                                } catch (_: Throwable) {
                                    // Ignore invalid external links
                                }
                            },
                    )
                } else {
                    Modifier.fillMaxSize()
                }
            AsyncImage(
                model = ImageRequest.Builder(ctx).data(slide.image).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = slideModifier,
            )
        }

        if (sliders.size > 1) {
            Row(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.35f))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(sliders.size) { index ->
                    val selected = pagerState.currentPage == index
                    Box(
                        modifier =
                            Modifier
                                .height(6.dp)
                                .width(if (selected) 18.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) cs.primary else Color.White.copy(alpha = 0.65f),
                                ),
                    )
                }
            }
        }
    }
}

@Composable
private fun BattleRankHeroCard(info: BattleInfo) {
    val cs = MaterialTheme.colorScheme
    val totalMatches = (info.win + info.lose).coerceAtLeast(0)
    val winRate = if (totalMatches > 0) (info.win * 100) / totalMatches else 0

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .cardBackground()
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(58.dp)
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(cs.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SolarIcons.LineDuotone.Gamepad.imageVector,
                    contentDescription = null,
                    tint = cs.onPrimaryContainer,
                    modifier = Modifier.size(28.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${info.rank.ifBlank { "0" }} BP",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        buildString {
                            append("WR $winRate% \u2022 ${info.coin} ${AppStrings.get(R.string.str_battle_coin)}")
                            if (info.rankInfo.isNotBlank()) {
                                append(" \u2022 ${info.rankInfo}")
                            }
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BattleStatPill(
                label = AppStrings.get(R.string.str_battle_win),
                value = info.win.toString(),
                modifier = Modifier.weight(1f),
            )
            BattleStatPill(
                label = AppStrings.get(R.string.str_battle_lose),
                value = info.lose.toString(),
                modifier = Modifier.weight(1f),
            )
            BattleStatPill(
                label = AppStrings.get(R.string.str_battle_ranking),
                value = if (info.ranking.isNotBlank()) "#${info.ranking}" else "-",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BattleSlotsRow(
    slots: List<BattleSlot?>,
    onClickSlot: (Int) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalPlatformContext.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (i in 0 until 3) {
            val slot = slots.getOrNull(i)
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .cardBackground()
                        .clickable(onClick = hapticClick { onClickSlot(i) })
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(cs.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    if (slot?.spriteUrl != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(ctx).data(slot.spriteUrl).build(),
                            contentDescription = slot.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(46.dp),
                        )
                    } else {
                        Icon(
                            imageVector = SolarIcons.LineDuotone.AddCircle.imageVector,
                            contentDescription = null,
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Text(
                    text = slot?.name ?: AppStrings.get(R.string.fmt_battle_slot_empty, i + 1),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        if (slot != null) {
                            val modeTag = if (slot.mode == 1) "DEF" else "ATK"
                            "Lv.${slot.lv} • $modeTag"
                        } else {
                            AppStrings.get(R.string.str_battle_choose)
                        },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (slot != null) cs.primary else cs.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun BattleCollectionCard(
    pokemonList: List<BattlePokemon>,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalPlatformContext.current
    val totalPoints = remember(pokemonList) { pokemonList.sumOf { it.battlePoint.coerceAtLeast(0) } }
    val preview = remember(pokemonList) { pokemonList.sortedByDescending { it.battleCp }.take(3) }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .cardBackground()
                .clickable(onClick = hapticClick { onClick() })
                .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(42.dp)
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(cs.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SolarIcons.LineDuotone.Star.imageVector,
                    contentDescription = null,
                    tint = cs.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = AppStrings.get(R.string.str_battle_pokemon_collection),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                )
                Text(
                    text =
                        when {
                            pokemonList.isEmpty() -> AppStrings.get(R.string.str_battle_pokemon_empty)
                            totalPoints > 0 -> AppStrings.get(R.string.fmt_battle_collection_summary, pokemonList.size, totalPoints)
                            else -> AppStrings.get(R.string.fmt_battle_collection_count, pokemonList.size)
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                color = cs.secondaryContainer,
                shape = CircleShape,
            ) {
                Text(
                    text = AppStrings.get(R.string.str_battle_manage),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        if (preview.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                preview.forEach { pk ->
                    Row(
                        modifier =
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(cs.surfaceContainerHigh)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (pk.spriteUrl != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(ctx).data(pk.spriteUrl).build(),
                                contentDescription = pk.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Text(
                            text = pk.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BattleBannedCard(
    banned: List<BattleBannedPokemon>,
    onVoteClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalPlatformContext.current
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .cardBackground()
                .clickable(onClick = hapticClick { onVoteClick() })
                .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(42.dp)
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(cs.errorContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SolarIcons.LineDuotone.ForbiddenCircle.imageVector,
                    contentDescription = null,
                    tint = cs.onErrorContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = AppStrings.get(R.string.str_battle_banned_this_week),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                )
                Text(
                    text =
                        if (banned.isEmpty()) {
                            AppStrings.get(R.string.str_battle_banned_none)
                        } else {
                            banned.joinToString(" \u2022 ") { it.name }
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                color = cs.secondaryContainer,
                shape = CircleShape,
            ) {
                Text(
                    text = AppStrings.get(R.string.str_battle_vote),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        if (banned.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                banned.take(3).forEach { pk ->
                    Row(
                        modifier =
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(cs.surfaceContainerHigh)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (pk.spriteUrl != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(ctx).data(pk.spriteUrl).build(),
                                contentDescription = pk.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Text(
                            text = pk.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BattleSlotPickerSheet(
    slotNumber: Int,
    currentSlotIndex: Int,
    currentSlotMode: Int,
    assignedSlots: List<BattleSlot?>,
    pokemonList: List<BattlePokemon>,
    hasCurrentSlot: Boolean,
    busy: Boolean,
    onToggleMode: () -> Unit,
    onClearSlot: () -> Unit,
    onPick: (BattlePokemon) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = AppStrings.get(R.string.fmt_battle_pick_slot, slotNumber),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (hasCurrentSlot) {
                Surface(
                    color = cs.secondaryContainer,
                    shape = CircleShape,
                    modifier =
                        Modifier
                            .clip(CircleShape)
                            .clickable(enabled = !busy, onClick = hapticClick { onToggleMode() }),
                ) {
                    Text(
                        text =
                            if (currentSlotMode == 1) {
                                AppStrings.get(R.string.str_battle_switch_attack)
                            } else {
                                AppStrings.get(R.string.str_battle_switch_defense)
                            },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                Surface(
                    color = cs.errorContainer,
                    shape = CircleShape,
                    modifier =
                        Modifier
                            .clip(CircleShape)
                            .clickable(enabled = !busy, onClick = hapticClick { onClearSlot() }),
                ) {
                    Text(
                        text = AppStrings.get(R.string.str_battle_clear_slot),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
        if (pokemonList.isEmpty()) {
            Text(
                text = AppStrings.get(R.string.str_battle_pokemon_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(380.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                itemsIndexed(pokemonList, key = { i, p -> "pick:${p.id}:$i" }) { index, pk ->
                    val assignedIdx =
                        assignedSlots.indexOfFirst { slot ->
                            slot != null && (slot.id == pk.id || (slot.no.isNotBlank() && slot.no == pk.no))
                        }
                    val badgeText =
                        if (assignedIdx >= 0) {
                            AppStrings.get(R.string.fmt_battle_in_slot, assignedIdx + 1)
                        } else {
                            null
                        }
                    BattlePokemonRow(
                        pokemon = pk,
                        index = index,
                        count = pokemonList.size,
                        trailingBadge = badgeText,
                        dimmed = assignedIdx >= 0 && assignedIdx != currentSlotIndex,
                        onClick = { if (!busy) onPick(pk) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PokemonBattlePlaceholder() {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = LocalTopInset.current + 16.dp,
                ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(900f / 506f)
                    .clip(RoundedCornerShape(26.dp))
                    .defaultPlaceholder(visible = true),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .defaultPlaceholder(visible = true),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(116.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .defaultPlaceholder(visible = true),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) {
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .height(118.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .defaultPlaceholder(visible = true),
                )
            }
        }
        repeat(2) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .defaultPlaceholder(visible = true),
            )
        }
    }
}

@Composable
private fun BattlePlayModeCard(
    startingMode: String?,
    onPlayRank: () -> Unit,
    onPlayTraining: () -> Unit,
    onOpenVs: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .cardBackground()
                .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ShapedIconBadge(
                icon = SolarIcons.LineDuotone.Gamepad.imageVector,
                style = BadgeStyle.Default,
                size = 42.dp,
                iconSize = 22.dp,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = AppStrings.get(R.string.str_battle_play_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                )
                Text(
                    text = AppStrings.get(R.string.str_battle_play_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = hapticClick { onPlayRank() },
                enabled = startingMode == null,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).height(46.dp),
            ) {
                if (startingMode == "RANK") {
                    AppLoadingIndicator(Modifier.size(16.dp), color = cs.onPrimary)
                } else {
                    Text(
                        text = AppStrings.get(R.string.str_battle_mode_rank),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
            FilledTonalButton(
                onClick = hapticClick { onPlayTraining() },
                enabled = startingMode == null,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).height(46.dp),
            ) {
                if (startingMode == "TRAINING") {
                    AppLoadingIndicator(Modifier.size(16.dp), color = cs.onSecondaryContainer)
                } else {
                    Text(
                        text = AppStrings.get(R.string.str_battle_mode_training),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
            OutlinedButton(
                onClick = hapticClick { onOpenVs() },
                enabled = startingMode == null,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.height(46.dp),
            ) {
                Text(
                    text = AppStrings.get(R.string.str_battle_mode_vs),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun BattleVsChallengeSheet(
    busy: Boolean,
    onChallenge: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val usernameState = rememberTextFieldState()
    val username = usernameState.text.toString().trim()

    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
    ) {
        SheetItemSurface(
            shape = groupedItemShape(0, 2),
            container = cs.surfaceContainer,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = AppStrings.get(R.string.str_battle_vs_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
                OutlinedTextField(
                    state = usernameState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    enabled = !busy,
                    label = { Text(AppStrings.get(R.string.str_battle_vs_hint)) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        SheetItemSurface(
            shape = groupedItemShape(1, 2),
            container = cs.surfaceContainer,
        ) {
            Box(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                Button(
                    onClick = hapticClick { onChallenge(username) },
                    enabled = !busy && username.isNotEmpty(),
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    if (busy) {
                        AppLoadingIndicator(Modifier.size(18.dp), color = cs.onPrimary)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = AppStrings.get(R.string.str_battle_vs_start),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun BattleStreamSheet(
    onWatch: (playerA: String, playerB: String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val playerAState = rememberTextFieldState()
    val playerBState = rememberTextFieldState()
    val playerA = playerAState.text.toString().trim()
    val playerB = playerBState.text.toString().trim()

    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
    ) {
        SheetItemSurface(
            shape = groupedItemShape(0, 2),
            container = cs.surfaceContainer,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = AppStrings.get(R.string.str_battle_stream_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
                Text(
                    text = AppStrings.get(R.string.str_battle_stream_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
                OutlinedTextField(
                    state = playerAState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    label = { Text(AppStrings.get(R.string.str_battle_stream_player_a)) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    state = playerBState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    label = { Text(AppStrings.get(R.string.str_battle_stream_player_b)) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        SheetItemSurface(
            shape = groupedItemShape(1, 2),
            container = cs.surfaceContainer,
        ) {
            Box(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                Button(
                    onClick = hapticClick { onWatch(playerA, playerB) },
                    enabled = playerA.isNotEmpty() && playerB.isNotEmpty(),
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(
                        text = AppStrings.get(R.string.str_battle_stream_start),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
