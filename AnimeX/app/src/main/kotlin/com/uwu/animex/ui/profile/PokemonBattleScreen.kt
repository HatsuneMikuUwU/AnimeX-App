@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.user.BattleBannedPokemon
import com.uwu.animex.data.user.BattleHistoryEntry
import com.uwu.animex.data.user.BattleInfo
import com.uwu.animex.data.user.BattlePokemon
import com.uwu.animex.data.user.BattleRankEntry
import com.uwu.animex.data.user.BattleSlot
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserDiskCache
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppDropdownMenu
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingGlassButton
import com.uwu.animex.ui.common.FloatingGlassMenuItem
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.BadgeStyle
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
import io.github.wolfeleo2.solaricons.lineduotone.Bolt
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.CupStar
import io.github.wolfeleo2.solaricons.lineduotone.Filter
import io.github.wolfeleo2.solaricons.lineduotone.ForbiddenCircle
import io.github.wolfeleo2.solaricons.lineduotone.Gamepad
import io.github.wolfeleo2.solaricons.lineduotone.History
import io.github.wolfeleo2.solaricons.lineduotone.MinusCircle
import io.github.wolfeleo2.solaricons.lineduotone.Restart
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

private enum class BattleTab {
    LOBBY,
    RANK,
    HISTORY,
}

@Composable
fun PokemonBattleScreen(
    onBack: () -> Unit,
    onOpenUser: (userId: String, username: String?, avatar: String?) -> Unit,
    onOpenArena: (roomId: String, mode: String) -> Unit = { _, _ -> },
) {
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val myId = UserSession.userId()

    var tabName by rememberSaveable { mutableStateOf(BattleTab.LOBBY.name) }
    val tab = remember(tabName) { runCatching { BattleTab.valueOf(tabName) }.getOrDefault(BattleTab.LOBBY) }
    var tabMenuOpen by remember { mutableStateOf(false) }

    val initialInfo = remember(myId) { UserDiskCache.peekBattleInfo(myId) }
    val initialPokemon = remember(myId) { UserDiskCache.peekBattlePokemonList(myId) }
    val initialRank = remember(myId) { UserDiskCache.peekBattleRankList(myId) }
    val initialHistory = remember(myId) { UserDiskCache.peekBattleHistory(myId) }

    var info by remember(myId) { mutableStateOf(initialInfo) }
    var pokemonList by remember(myId) { mutableStateOf(initialPokemon ?: emptyList()) }
    var rankList by remember(myId) { mutableStateOf(initialRank ?: emptyList()) }
    var historyList by remember(myId) { mutableStateOf(initialHistory ?: emptyList()) }

    var loading by remember(myId) { mutableStateOf(initialInfo == null) }
    var refreshing by remember(myId) { mutableStateOf(false) }
    var error by remember(myId) { mutableStateOf<String?>(null) }

    var selectedPokemon by remember { mutableStateOf<BattlePokemon?>(null) }
    var editingSlotIndex by remember { mutableStateOf<Int?>(null) }
    var showBannedVoteSheet by remember { mutableStateOf(false) }
    var showVsSheet by remember { mutableStateOf(false) }
    var startingMode by remember { mutableStateOf<String?>(null) }
    var bannedCandidates by remember { mutableStateOf<List<BattleBannedPokemon>>(emptyList()) }
    var bannedLoading by remember { mutableStateOf(false) }
    var actionBusy by remember { mutableStateOf(false) }

    fun loadTab(
        targetTab: BattleTab,
        isPullRefresh: Boolean,
    ) {
        if (isPullRefresh) {
            refreshing = true
        } else {
            val empty =
                when (targetTab) {
                    BattleTab.LOBBY -> info == null
                    BattleTab.RANK -> rankList.isEmpty()
                    BattleTab.HISTORY -> historyList.isEmpty()
                }
            if (empty) loading = true
        }
        error = null
        scope.launch {
            when (targetTab) {
                BattleTab.LOBBY -> {
                    if (!isPullRefresh && info == null) {
                        UserDiskCache.readStaleBattleInfo(myId)?.let {
                            info = it
                            loading = false
                        }
                        UserDiskCache.readStaleBattlePokemonList(myId)?.let {
                            pokemonList = it
                        }
                    }
                    val infoDeferred = async { runSuspendCatching { UserApi.battleInfo(forceRefresh = isPullRefresh) } }
                    val listDeferred = async { runSuspendCatching { UserApi.battlePokemonList(forceRefresh = isPullRefresh) } }
                    infoDeferred.await()
                        .onSuccess { info = it }
                        .onFailure { if (info == null) error = it.message }
                    listDeferred.await()
                        .onSuccess { pokemonList = it }
                }
                BattleTab.RANK -> {
                    if (!isPullRefresh && rankList.isEmpty()) {
                        UserDiskCache.readStaleBattleRankList(myId)?.takeIf { it.isNotEmpty() }?.let {
                            rankList = it
                            loading = false
                        }
                    }
                    runSuspendCatching { UserApi.battleRankList(forceRefresh = isPullRefresh) }
                        .onSuccess { rankList = it }
                        .onFailure { if (rankList.isEmpty()) error = it.message }
                }
                BattleTab.HISTORY -> {
                    if (!isPullRefresh && historyList.isEmpty()) {
                        UserDiskCache.readStaleBattleHistory(myId)?.takeIf { it.isNotEmpty() }?.let {
                            historyList = it
                            loading = false
                        }
                    }
                    runSuspendCatching { UserApi.battleHistory(forceRefresh = isPullRefresh) }
                        .onSuccess { historyList = it }
                        .onFailure { if (historyList.isEmpty()) error = it.message }
                }
            }
            loading = false
            refreshing = false
        }
    }

    LaunchedEffect(myId, tab) { loadTab(tab, isPullRefresh = false) }

    val tabTitle =
        when (tab) {
            BattleTab.LOBBY -> AppStrings.get(R.string.str_profile_battle)
            BattleTab.RANK -> AppStrings.get(R.string.str_battle_tab_rank)
            BattleTab.HISTORY -> AppStrings.get(R.string.str_battle_tab_history)
        }

    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        tabTitle,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingButton = {
                    Box {
                        FloatingGlassButton(
                            contentDescription = AppStrings.get(R.string.str_battle_switch_tab),
                            onClick = hapticClick { tabMenuOpen = true },
                            backdrop = backdrop,
                            size = 56.dp,
                        ) {
                            Icon(
                                imageVector = SolarIcons.LineDuotone.Filter.imageVector,
                                contentDescription = null,
                                tint = if (tab != BattleTab.LOBBY) cs.primary else cs.onSurface,
                            )
                        }
                        AppDropdownMenu(
                            expanded = tabMenuOpen,
                            onDismissRequest = { tabMenuOpen = false },
                        ) {
                            listOf(
                                Triple(BattleTab.LOBBY, AppStrings.get(R.string.str_battle_tab_lobby), SolarIcons.LineDuotone.Gamepad.imageVector),
                                Triple(BattleTab.RANK, AppStrings.get(R.string.str_battle_tab_rank), SolarIcons.LineDuotone.CupStar.imageVector),
                                Triple(BattleTab.HISTORY, AppStrings.get(R.string.str_battle_tab_history), SolarIcons.LineDuotone.History.imageVector),
                            ).forEach { (itemTab, label, icon) ->
                                val selected = tab == itemTab
                                FloatingGlassMenuItem(
                                    text = { Text(label) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (selected) cs.primary else cs.onSurfaceVariant,
                                        )
                                    },
                                    trailingIcon =
                                        if (selected) {
                                            {
                                                Icon(
                                                    imageVector = SolarIcons.LineDuotone.CheckCircle.imageVector,
                                                    contentDescription = null,
                                                    tint = cs.primary,
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                    onClick = {
                                        tabMenuOpen = false
                                        tabName = itemTab.name
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
        snackbarHost = { FloatingBulletinHost(snackbar) },
        containerColor = screenContainerColor(),
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            ExpressivePullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { loadTab(tab, isPullRefresh = true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                when (tab) {
                    BattleTab.LOBBY -> {
                        val currentInfo = info
                        when {
                            loading && currentInfo == null -> PokemonBattlePlaceholder()
                            error != null && currentInfo == null -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    ErrorState(
                                        message = error ?: AppStrings.get(R.string.str_server_returned_error),
                                        onRetry = { loadTab(BattleTab.LOBBY, isPullRefresh = false) },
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
                                                bottom = LocalBottomInset.current + 16.dp,
                                            ),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        if (currentInfo != null) {
                                            item(key = "hero") {
                                                BattleRankHeroCard(info = currentInfo)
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
                                            item(key = "team_header") {
                                                BattleSectionHeader(
                                                    title = AppStrings.get(R.string.str_battle_team_slots),
                                                    subtitle = AppStrings.get(R.string.str_battle_tap_slot_hint),
                                                )
                                            }
                                            item(key = "team_slots") {
                                                BattleSlotsRow(
                                                    slots = currentInfo.slots,
                                                    onClickSlot = { idx -> editingSlotIndex = idx },
                                                )
                                            }
                                            item(key = "banned_card") {
                                                BattleBannedCard(
                                                    banned = currentInfo.banned,
                                                    onVoteClick = {
                                                        showBannedVoteSheet = true
                                                        if (bannedCandidates.isEmpty()) {
                                                            bannedLoading = true
                                                            scope.launch {
                                                                runSuspendCatching { UserApi.battleBannedList(page = 1) }
                                                                    .onSuccess { bannedCandidates = it }
                                                                bannedLoading = false
                                                            }
                                                        }
                                                    },
                                                )
                                            }
                                        }
                                        item(key = "collection_header") {
                                            BattleSectionHeader(
                                                title = AppStrings.get(R.string.str_battle_pokemon_collection),
                                                subtitle = "${pokemonList.size}",
                                            )
                                        }
                                        if (pokemonList.isEmpty()) {
                                            item(key = "collection_empty") {
                                                Surface(
                                                    shape = RoundedCornerShape(22.dp),
                                                    color = cs.surfaceContainer,
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) {
                                                    Text(
                                                        text = AppStrings.get(R.string.str_battle_pokemon_empty),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = cs.onSurfaceVariant,
                                                        textAlign = TextAlign.Center,
                                                        modifier = Modifier.padding(20.dp),
                                                    )
                                                }
                                            }
                                        } else {
                                            itemsIndexed(
                                                items = pokemonList,
                                                key = { i, p -> "pk:${p.id}:$i" },
                                            ) { index, pk ->
                                                BattlePokemonRow(
                                                    pokemon = pk,
                                                    index = index,
                                                    count = pokemonList.size,
                                                    onClick = { selectedPokemon = pk },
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

                    BattleTab.RANK -> {
                        when {
                            loading && rankList.isEmpty() -> PokemonBattleListPlaceholder()
                            error != null && rankList.isEmpty() -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    ErrorState(
                                        message = error ?: AppStrings.get(R.string.str_server_returned_error),
                                        onRetry = { loadTab(BattleTab.RANK, isPullRefresh = false) },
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
                                                bottom = LocalBottomInset.current + 16.dp,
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

                    BattleTab.HISTORY -> {
                        when {
                            loading && historyList.isEmpty() -> PokemonBattleListPlaceholder()
                            error != null && historyList.isEmpty() -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    ErrorState(
                                        message = error ?: AppStrings.get(R.string.str_server_returned_error),
                                        onRetry = { loadTab(BattleTab.HISTORY, isPullRefresh = false) },
                                    )
                                }
                            }
                            historyList.isEmpty() -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    AnimatedEmptyState(
                                        icon = SolarIcons.LineDuotone.History.imageVector,
                                        title = AppStrings.get(R.string.str_battle_history_empty),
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
                                                bottom = LocalBottomInset.current + 16.dp,
                                            ),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        itemsIndexed(historyList, key = { i, h -> "hist:${h.userId}:${h.time}:$i" }) { index, entry ->
                                            BattleHistoryRow(
                                                entry = entry,
                                                index = index,
                                                count = historyList.size,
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
    }

    // Slot picker bottom sheet
    editingSlotIndex?.let { slotIdx ->
        val sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
        AppModalBottomSheet(
            modifier = Modifier.statusBarsPadding(),
            onDismissRequest = { if (!actionBusy) editingSlotIndex = null },
            sheetState = sheetState,
        ) {
            BattleSlotPickerSheet(
                slotNumber = slotIdx + 1,
                pokemonList = pokemonList,
                busy = actionBusy,
                onPick = { picked ->
                    val currentSlots = info?.slots ?: listOf(null, null, null)
                    val ids =
                        MutableList(3) { i ->
                            currentSlots.getOrNull(i)?.id.orEmpty().ifBlank { "0" }
                        }
                    val modes =
                        MutableList(3) { i ->
                            currentSlots.getOrNull(i)?.mode ?: 0
                        }
                    ids[slotIdx] = picked.id
                    modes[slotIdx] = picked.battleMode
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
                            loadTab(BattleTab.LOBBY, isPullRefresh = true)
                        }.onFailure { err ->
                            snackbar.show(
                                this,
                                err.message ?: AppStrings.get(R.string.str_server_returned_error),
                            )
                        }
                        actionBusy = false
                    }
                },
            )
        }
    }

    // Pokemon stats & upgrade bottom sheet
    selectedPokemon?.let { pk ->
        val sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
        AppModalBottomSheet(
            modifier = Modifier.statusBarsPadding(),
            onDismissRequest = { if (!actionBusy) selectedPokemon = null },
            sheetState = sheetState,
        ) {
            BattlePokemonStatsSheet(
                pokemon = pk,
                busy = actionBusy,
                onApplyStats = { upHp, upAtk, upDef, upSpd ->
                    actionBusy = true
                    scope.launch {
                        runSuspendCatching {
                            UserApi.battleStatusUp(pk.id, upHp, upAtk, upDef, upSpd)
                        }.onSuccess { msg ->
                            selectedPokemon = null
                            snackbar.show(
                                this,
                                msg?.takeIf { it.isNotBlank() } ?: AppStrings.get(R.string.str_battle_status_updated),
                            )
                            loadTab(BattleTab.LOBBY, isPullRefresh = true)
                        }.onFailure { err ->
                            snackbar.show(
                                this,
                                err.message ?: AppStrings.get(R.string.str_server_returned_error),
                            )
                        }
                        actionBusy = false
                    }
                },
                onUpgrade = {
                    actionBusy = true
                    scope.launch {
                        runSuspendCatching { UserApi.battleStatusUpgrade(pk.id) }
                            .onSuccess { msg ->
                                selectedPokemon = null
                                snackbar.show(
                                    this,
                                    msg?.takeIf { it.isNotBlank() } ?: AppStrings.get(R.string.str_battle_upgraded),
                                )
                                loadTab(BattleTab.LOBBY, isPullRefresh = true)
                            }.onFailure { err ->
                                snackbar.show(
                                    this,
                                    err.message ?: AppStrings.get(R.string.str_server_returned_error),
                                )
                            }
                        actionBusy = false
                    }
                },
                onReset = {
                    actionBusy = true
                    scope.launch {
                        runSuspendCatching { UserApi.battleStatusReset(pk.id) }
                            .onSuccess { msg ->
                                selectedPokemon = null
                                snackbar.show(
                                    this,
                                    msg?.takeIf { it.isNotBlank() } ?: AppStrings.get(R.string.str_battle_reset_done),
                                )
                                loadTab(BattleTab.LOBBY, isPullRefresh = true)
                            }.onFailure { err ->
                                snackbar.show(
                                    this,
                                    err.message ?: AppStrings.get(R.string.str_server_returned_error),
                                )
                            }
                        actionBusy = false
                    }
                },
            )
        }
    }

    // Banned vote sheet
    if (showBannedVoteSheet) {
        val sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
        AppModalBottomSheet(
            modifier = Modifier.statusBarsPadding(),
            onDismissRequest = { if (!actionBusy) showBannedVoteSheet = false },
            sheetState = sheetState,
        ) {
            BattleBannedVoteSheet(
                candidates = bannedCandidates,
                loading = bannedLoading,
                busy = actionBusy,
                onVote = { target ->
                    actionBusy = true
                    scope.launch {
                        runSuspendCatching { UserApi.battleVoteBanned(target.id) }
                            .onSuccess { msg ->
                                showBannedVoteSheet = false
                                snackbar.show(
                                    this,
                                    msg?.takeIf { it.isNotBlank() } ?: AppStrings.get(R.string.str_battle_vote_success),
                                )
                                loadTab(BattleTab.LOBBY, isPullRefresh = true)
                            }.onFailure { err ->
                                snackbar.show(
                                    this,
                                    err.message ?: AppStrings.get(R.string.str_server_returned_error),
                                )
                            }
                        actionBusy = false
                    }
                },
            )
        }
    }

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
                .border(1.dp, cs.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(26.dp))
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
                    text = AppStrings.get(R.string.str_battle_season_arena),
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text =
                        buildString {
                            append(info.rank.ifBlank { "Unranked" })
                            if (info.ranking.isNotBlank()) {
                                append(" \u2022 #${info.ranking}")
                            }
                        },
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
private fun BattleStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(16.dp))
                .background(cs.surfaceContainerHigh)
                .padding(vertical = 9.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = cs.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
        )
    }
}

@Composable
private fun BattleSectionHeader(
    title: String,
    subtitle: String,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = cs.primary,
        )
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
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
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for (i in 0 until 3) {
            val slot = slots.getOrNull(i)
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .cardBackground()
                        .border(
                            width = 1.dp,
                            color = if (slot != null) cs.primary.copy(alpha = 0.45f) else cs.outlineVariant.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(22.dp),
                        ).clickable(onClick = hapticClick { onClickSlot(i) })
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
                    text = if (slot != null) "Lv.${slot.lv}" else AppStrings.get(R.string.str_battle_choose),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (slot != null) cs.primary else cs.onSurfaceVariant,
                )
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
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .cardBackground()
                .clickable(onClick = hapticClick { onVoteClick() })
                .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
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
                text = AppStrings.get(R.string.str_battle_banned_title),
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
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
private fun BattlePokemonRow(
    pokemon: BattlePokemon,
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
                .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(cs.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (pokemon.spriteUrl != null) {
                AsyncImage(
                    model = ImageRequest.Builder(ctx).data(pokemon.spriteUrl).build(),
                    contentDescription = pokemon.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(38.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = pokemon.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Lv.${pokemon.battleLv}",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = "CP ${pokemon.battleCp} \u2022 HP ${pokemon.hp} \u2022 ATK ${pokemon.atk} \u2022 DEF ${pokemon.def} \u2022 SPD ${pokemon.spd}",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (pokemon.battlePoint > 0) {
            Surface(color = cs.primaryContainer, shape = CircleShape) {
                Text(
                    text = "+${pokemon.battlePoint} pt",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = cs.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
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
                    contentScale = ContentScale.Fit,
                    modifier =
                        Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(cs.surfaceContainerHigh)
                            .padding(2.dp),
                )
            }
        }
    }
}

@Composable
private fun BattleHistoryRow(
    entry: BattleHistoryEntry,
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
        Surface(
            color = if (entry.isWin) cs.primaryContainer else cs.errorContainer,
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(
                text =
                    AppStrings.get(
                        if (entry.isWin) R.string.str_battle_win else R.string.str_battle_lose,
                    ),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (entry.isWin) cs.onPrimaryContainer else cs.onErrorContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "vs ${entry.username}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = listOf(entry.type, entry.rank, entry.time).filter { it.isNotBlank() }.joinToString(" \u2022 "),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            entry.pokemonUrls.take(3).forEach { url ->
                AsyncImage(
                    model = ImageRequest.Builder(ctx).data(url).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier =
                        Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(cs.surfaceContainerHigh)
                            .padding(2.dp),
                )
            }
        }
    }
}

@Composable
private fun BattleSlotPickerSheet(
    slotNumber: Int,
    pokemonList: List<BattlePokemon>,
    busy: Boolean,
    onPick: (BattlePokemon) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = AppStrings.get(R.string.fmt_battle_pick_slot, slotNumber),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = cs.onSurface,
        )
        if (pokemonList.isEmpty()) {
            Text(
                text = AppStrings.get(R.string.str_battle_pokemon_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(340.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                itemsIndexed(pokemonList, key = { i, p -> "pick:${p.id}:$i" }) { index, pk ->
                    BattlePokemonRow(
                        pokemon = pk,
                        index = index,
                        count = pokemonList.size,
                        onClick = { if (!busy) onPick(pk) },
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun BattlePokemonStatsSheet(
    pokemon: BattlePokemon,
    busy: Boolean,
    onApplyStats: (upHp: Int, upAtk: Int, upDef: Int, upSpd: Int) -> Unit,
    onUpgrade: () -> Unit,
    onReset: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalPlatformContext.current
    var addHp by remember(pokemon.id) { mutableIntStateOf(0) }
    var addAtk by remember(pokemon.id) { mutableIntStateOf(0) }
    var addDef by remember(pokemon.id) { mutableIntStateOf(0) }
    var addSpd by remember(pokemon.id) { mutableIntStateOf(0) }
    val spent = addHp + addAtk + addDef + addSpd
    val remaining = (pokemon.battlePoint - spent).coerceAtLeast(0)

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(cs.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                if (pokemon.spriteUrl != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(ctx).data(pokemon.spriteUrl).build(),
                        contentDescription = pokemon.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(50.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = pokemon.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
                Text(
                    text = "Lv.${pokemon.battleLv} \u2022 CP ${pokemon.battleCp} \u2022 EXP ${pokemon.battleExp}/${pokemon.battleExpMax}",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
            Surface(color = cs.primaryContainer, shape = CircleShape) {
                Text(
                    text = "$remaining pt",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        StatAllocateRow("HP", pokemon.hp, pokemon.hpMax, addHp, remaining > 0) { delta -> addHp = (addHp + delta).coerceAtLeast(0) }
        StatAllocateRow("ATK", pokemon.atk, pokemon.atkMax, addAtk, remaining > 0) { delta -> addAtk = (addAtk + delta).coerceAtLeast(0) }
        StatAllocateRow("DEF", pokemon.def, pokemon.defMax, addDef, remaining > 0) { delta -> addDef = (addDef + delta).coerceAtLeast(0) }
        StatAllocateRow("SPD", pokemon.spd, pokemon.spdMax, addSpd, remaining > 0) { delta -> addSpd = (addSpd + delta).coerceAtLeast(0) }

        Button(
            onClick = hapticClick { onApplyStats(addHp, addAtk, addDef, addSpd) },
            enabled = spent > 0 && !busy,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            if (busy) {
                AppLoadingIndicator(Modifier.size(18.dp), color = cs.onPrimary)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = AppStrings.get(R.string.str_battle_apply_stats),
                fontWeight = FontWeight.SemiBold,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = hapticClick { onUpgrade() },
                enabled = !busy,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).height(46.dp),
            ) {
                Icon(SolarIcons.LineDuotone.Bolt.imageVector, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text =
                        if (pokemon.battleUpgrade > 0) {
                            "${AppStrings.get(R.string.str_battle_upgrade)} (${pokemon.battleUpgrade} Gem)"
                        } else {
                            AppStrings.get(R.string.str_battle_upgrade)
                        },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            OutlinedButton(
                onClick = hapticClick { onReset() },
                enabled = !busy,
                shapes = ButtonDefaults.shapes(),
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.height(46.dp),
            ) {
                Icon(SolarIcons.LineDuotone.Restart.imageVector, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(AppStrings.get(R.string.str_battle_reset))
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun StatAllocateRow(
    label: String,
    current: Int,
    max: Int,
    added: Int,
    canAdd: Boolean,
    onDelta: (Int) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val progress = ((current + added).toFloat() / max.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = cs.onSurfaceVariant,
            modifier = Modifier.width(34.dp),
        )
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.weight(1f).height(7.dp).clip(CircleShape),
            color = cs.primary,
            trackColor = cs.surfaceContainerHighest,
        )
        Text(
            text = if (added > 0) "${current + added} (+$added)" else "$current",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (added > 0) cs.primary else cs.onSurface,
            modifier = Modifier.width(62.dp),
            textAlign = TextAlign.End,
        )
        IconButton(
            onClick = hapticClick { onDelta(-1) },
            enabled = added > 0,
            modifier = Modifier.size(28.dp),
        ) {
            Icon(SolarIcons.LineDuotone.MinusCircle.imageVector, contentDescription = null, modifier = Modifier.size(20.dp))
        }
        IconButton(
            onClick = hapticClick { onDelta(1) },
            enabled = canAdd,
            modifier = Modifier.size(28.dp),
        ) {
            Icon(SolarIcons.LineDuotone.AddCircle.imageVector, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun BattleBannedVoteSheet(
    candidates: List<BattleBannedPokemon>,
    loading: Boolean,
    busy: Boolean,
    onVote: (BattleBannedPokemon) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalPlatformContext.current
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = AppStrings.get(R.string.str_battle_vote_ban_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = cs.onSurface,
        )
        when {
            loading -> {
                Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                    AppLoadingIndicator(Modifier.size(32.dp))
                }
            }
            candidates.isEmpty() -> {
                Text(
                    text = AppStrings.get(R.string.str_battle_banned_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(candidates, key = { i, b -> "ban:${b.id}:$i" }) { index, item ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(groupedItemShape(index, candidates.size))
                                    .cardBackground()
                                    .clickable(enabled = !busy, onClick = hapticClick { onVote(item) })
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(cs.surfaceContainerHigh),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (item.spriteUrl != null) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(ctx).data(item.spriteUrl).build(),
                                        contentDescription = item.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface,
                                )
                                Text(
                                    text = "${item.votes} ${AppStrings.get(R.string.str_battle_votes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                            Surface(color = cs.errorContainer, shape = CircleShape) {
                                Text(
                                    text = AppStrings.get(R.string.str_battle_vote),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .defaultPlaceholder(visible = true),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
        repeat(4) { i ->
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .clip(groupedItemShape(i, 4))
                        .defaultPlaceholder(visible = true),
            )
        }
    }
}

@Composable
private fun PokemonBattleListPlaceholder() {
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

@Composable
private fun BattlePlayModeCard(
    startingMode: String?,
    onPlayRank: () -> Unit,
    onPlayTraining: () -> Unit,
    onOpenVs: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cs.surfaceContainer,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ShapedIconBadge(
                    icon = SolarIcons.LineDuotone.Gamepad.imageVector,
                    style = BadgeStyle.Default,
                    size = 38.dp,
                    iconSize = 20.dp,
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = AppStrings.get(R.string.str_battle_play_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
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
