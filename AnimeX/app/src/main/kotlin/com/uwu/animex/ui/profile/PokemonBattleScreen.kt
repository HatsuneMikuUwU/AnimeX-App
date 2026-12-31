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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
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
import com.uwu.animex.data.user.BattleInfo
import com.uwu.animex.data.user.BattlePokemon
import com.uwu.animex.data.user.BattleSliderItem
import com.uwu.animex.data.user.BattleSlot
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserDiskCache
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.AppDropdownMenu
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.BadgeStyle
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogConfirmButton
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
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowRight
import io.github.wolfeleo2.solaricons.lineduotone.Bolt
import io.github.wolfeleo2.solaricons.lineduotone.CupStar
import io.github.wolfeleo2.solaricons.lineduotone.Filter
import io.github.wolfeleo2.solaricons.lineduotone.ForbiddenCircle
import io.github.wolfeleo2.solaricons.lineduotone.History
import io.github.wolfeleo2.solaricons.lineduotone.InfoCircle
import io.github.wolfeleo2.solaricons.lineduotone.Play
import io.github.wolfeleo2.solaricons.lineduotone.PlayCircle
import io.github.wolfeleo2.solaricons.lineduotone.Star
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
) {
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val myId = UserSession.userId()

    var menuOpen by remember { mutableStateOf(false) }

    val initialInfo = remember(myId) { UserDiskCache.peekBattleInfo(myId) }
    val initialPokemon = remember(myId) { UserDiskCache.peekBattlePokemonList(myId) }
    val initialSliders = remember(myId) { UserDiskCache.peekBattleSliders() }

    var info by remember(myId) { mutableStateOf(initialInfo) }
    var pokemonList by remember(myId) { mutableStateOf(initialPokemon ?: emptyList()) }
    var sliders by remember(myId) { mutableStateOf(initialSliders ?: emptyList()) }

    var loading by remember(myId) { mutableStateOf(initialInfo == null) }
    var refreshing by remember(myId) { mutableStateOf(false) }
    var error by remember(myId) { mutableStateOf<String?>(null) }

    var editingSlotIndex by remember { mutableStateOf<Int?>(null) }
    var showVsSheet by remember { mutableStateOf(false) }
    var showStreamSheet by remember { mutableStateOf(false) }
    var pendingConfirmMode by remember { mutableStateOf<String?>(null) }
    var startingMode by remember { mutableStateOf<String?>(null) }
    var actionBusy by remember { mutableStateOf(false) }

    fun loadLobby(
        isPullRefresh: Boolean,
        forceRefresh: Boolean = isPullRefresh,
    ) {
        if (isPullRefresh) {
            refreshing = true
        } else if (info == null) {
            loading = true
        }
        error = null
        scope.launch {
            if (!forceRefresh && info == null) {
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
            val infoDeferred = async { runSuspendCatching { UserApi.battleInfo(forceRefresh = forceRefresh) } }
            val listDeferred = async { runSuspendCatching { UserApi.battlePokemonList(forceRefresh = forceRefresh) } }
            val sliderDeferred = async { runSuspendCatching { UserApi.battleSliders(forceRefresh = forceRefresh) } }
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
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (sliders.isNotEmpty()) {
                                    item(key = "slider") {
                                        BattleBannerSlider(sliders = sliders)
                                    }
                                }
                                if (currentInfo != null) {
                                    item(key = "arena_stage") {
                                        BattleArenaStageCard(
                                            info = currentInfo,
                                            onClickSlot = { idx -> editingSlotIndex = idx },
                                            onOpenRank = onOpenRank,
                                        )
                                    }
                                    if (currentInfo.limitMessage.isNotBlank()) {
                                        item(key = "limit_notice") {
                                            BattleLimitNoticeCard(message = currentInfo.limitMessage)
                                        }
                                    }
                                    item(key = "play_bar") {
                                        BattleArenaPlayBar(
                                            startingMode = startingMode,
                                            onPlayRank = {
                                                if (startingMode == null) pendingConfirmMode = "RANK"
                                            },
                                            onPlayTraining = {
                                                if (startingMode == null) pendingConfirmMode = "TRAINING"
                                            },
                                            onOpenVs = {
                                                if (startingMode == null) showVsSheet = true
                                            },
                                        )
                                    }
                                    item(key = "arena_menu") {
                                        BattleArenaMenuGroup(
                                            pokemonList = pokemonList,
                                            banned = currentInfo.banned,
                                            onOpenCollection = onOpenCollection,
                                            onOpenBanned = onOpenBanned,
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

    // Confirmation dialog for Rank & Training battle
    pendingConfirmMode?.let { mode ->
        val isRank = mode == "RANK"
        val currentCoin = info?.coin?.ifBlank { "0" } ?: "0"
        AppDialog(
            icon = if (isRank) SolarIcons.LineDuotone.CupStar.imageVector else SolarIcons.LineDuotone.Play.imageVector,
            title =
                AppStrings.get(
                    if (isRank) R.string.str_battle_confirm_rank_title else R.string.str_battle_confirm_training_title,
                ),
            onDismiss = { pendingConfirmMode = null },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text =
                            AppStrings.get(
                                if (isRank) {
                                    R.string.str_battle_confirm_rank_message
                                } else {
                                    R.string.str_battle_confirm_training_message
                                },
                            ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cs.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = AppStrings.get(R.string.str_battle_confirm_coin_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = cs.onSurfaceVariant,
                            )
                            Text(
                                text = currentCoin,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = cs.primary,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                DialogConfirmButton(AppStrings.get(R.string.str_battle_confirm_start)) {
                    pendingConfirmMode = null
                    if (startingMode != null) return@DialogConfirmButton
                    startingMode = mode
                    scope.launch {
                        runSuspendCatching {
                            if (isRank) UserApi.startBattleRank() else UserApi.startBattleTraining()
                        }.onSuccess { roomId ->
                            onOpenArena(roomId, mode)
                        }.onFailure { err ->
                            snackbar.show(
                                this,
                                err.message ?: AppStrings.get(R.string.str_server_returned_error),
                            )
                        }
                        startingMode = null
                    }
                }
            },
            dismissButton = { DialogCancelButton { pendingConfirmMode = null } },
        )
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
                    loadLobby(isPullRefresh = false, forceRefresh = true)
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
private fun BattleArenaStageCard(
    info: BattleInfo,
    onClickSlot: (Int) -> Unit,
    onOpenRank: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalPlatformContext.current
    val totalMatches = (info.win + info.lose).coerceAtLeast(0)
    val winRate = if (totalMatches > 0) (info.win * 100) / totalMatches else 0
    val filledCount = info.slots.take(3).count { it != null }
    val rankingLabel =
        if (info.ranking.isNotBlank()) {
            "${AppStrings.get(R.string.str_battle_ranking)} #${info.ranking}"
        } else {
            "${AppStrings.get(R.string.str_battle_ranking)} #0"
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .cardBackground()
                .background(
                    Brush.verticalGradient(
                        colors =
                            listOf(
                                cs.primaryContainer.copy(alpha = 0.42f),
                                Color.Transparent,
                            ),
                    ),
                )
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header: BP + Win Rate + Ranking Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "${info.rank.ifBlank { "0" }} BP",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        buildString {
                            append("WR $winRate%")
                            if (info.rankInfo.isNotBlank()) {
                                append(" \u2022 ${info.rankInfo}")
                            }
                        },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Surface(
                color = cs.primary.copy(alpha = 0.16f),
                shape = CircleShape,
                modifier =
                    Modifier
                        .clip(CircleShape)
                        .clickable(onClick = hapticClick { onOpenRank() }),
            ) {
                Text(
                    text = rankingLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.primary,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        // Center Squad Stage Podium (3 interactive team slots)
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(cs.surface.copy(alpha = 0.48f))
                    .padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (i in 0 until 3) {
                val slot = info.slots.getOrNull(i)
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = hapticClick { onClickSlot(i) })
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(64.dp)
                                .clip(if (slot != null) RoundedCornerShape(22.dp) else CircleShape)
                                .background(
                                    if (slot != null) {
                                        cs.primary.copy(alpha = 0.14f)
                                    } else {
                                        cs.surfaceContainerHighest.copy(alpha = 0.55f)
                                    },
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (slot?.spriteUrl != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(ctx).data(slot.spriteUrl).build(),
                                contentDescription = slot.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(54.dp),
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
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text =
                            if (slot != null) {
                                val modeTag = if (slot.mode == 1) "DEF" else "ATK"
                                "Lv.${slot.lv} \u2022 $modeTag"
                            } else {
                                AppStrings.get(R.string.str_battle_choose)
                            },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (slot != null) FontWeight.Bold else FontWeight.Medium,
                        color = if (slot != null) cs.primary else cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }

        // Compact 3-stat strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StageStatChip(
                value = info.win.toString(),
                label = AppStrings.get(R.string.str_battle_win),
                modifier = Modifier.weight(1f),
            )
            StageStatChip(
                value = info.lose.toString(),
                label = AppStrings.get(R.string.str_battle_lose),
                modifier = Modifier.weight(1f),
            )
            StageStatChip(
                value = "$filledCount/3",
                label = AppStrings.get(R.string.str_battle_team_ready),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StageStatChip(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(16.dp))
                .background(cs.surfaceContainerHighest)
                .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = cs.onSurface,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BattleArenaPlayBar(
    startingMode: String?,
    onPlayRank: () -> Unit,
    onPlayTraining: () -> Unit,
    onOpenVs: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val outer = 27.dp
    val inner = 8.dp
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Button(
            onClick = hapticClick { onPlayRank() },
            enabled = startingMode == null,
            shape = RoundedCornerShape(topStart = outer, bottomStart = outer, topEnd = inner, bottomEnd = inner),
            contentPadding = PaddingValues(horizontal = 16.dp),
            modifier = Modifier.weight(1.5f).height(54.dp),
        ) {
            if (startingMode == "RANK") {
                AppLoadingIndicator(Modifier.size(18.dp), color = cs.onPrimary)
            } else {
                Icon(
                    imageVector = SolarIcons.LineDuotone.Play.imageVector,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = AppStrings.get(R.string.str_battle_mode_rank),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }

        FilledTonalButton(
            onClick = hapticClick { onPlayTraining() },
            enabled = startingMode == null,
            shape = RoundedCornerShape(inner),
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = Modifier.weight(0.95f).height(54.dp),
        ) {
            if (startingMode == "TRAINING") {
                AppLoadingIndicator(Modifier.size(16.dp), color = cs.onSecondaryContainer)
            } else {
                Text(
                    text = AppStrings.get(R.string.str_battle_mode_training),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }

        FilledTonalButton(
            onClick = hapticClick { onOpenVs() },
            enabled = startingMode == null,
            shape = RoundedCornerShape(topStart = inner, bottomStart = inner, topEnd = outer, bottomEnd = outer),
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = Modifier.weight(0.65f).height(54.dp),
        ) {
            Text(
                text = AppStrings.get(R.string.str_battle_mode_vs),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BattleArenaMenuGroup(
    pokemonList: List<BattlePokemon>,
    banned: List<BattleBannedPokemon>,
    onOpenCollection: () -> Unit,
    onOpenBanned: () -> Unit,
) {
    val totalPoints = remember(pokemonList) { pokemonList.sumOf { it.battlePoint.coerceAtLeast(0) } }
    val collectionSubtitle =
        when {
            pokemonList.isEmpty() -> AppStrings.get(R.string.str_battle_pokemon_empty)
            totalPoints > 0 -> AppStrings.get(R.string.fmt_battle_collection_summary, pokemonList.size, totalPoints)
            else -> AppStrings.get(R.string.fmt_battle_collection_count, pokemonList.size)
        }
    val bannedSubtitle =
        if (banned.isEmpty()) {
            AppStrings.get(R.string.str_battle_banned_none)
        } else {
            banned.joinToString(" \u2022 ") { it.name }
        }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ArenaMenuRow(
            icon = SolarIcons.LineDuotone.Star.imageVector,
            badgeStyle = BadgeStyle.Default,
            title = AppStrings.get(R.string.str_battle_pokemon_collection),
            subtitle = collectionSubtitle,
            shape = groupedItemShape(0, 2),
            onClick = onOpenCollection,
        )
        ArenaMenuRow(
            icon = SolarIcons.LineDuotone.ForbiddenCircle.imageVector,
            badgeStyle = BadgeStyle.Error,
            title = AppStrings.get(R.string.str_battle_banned_this_week),
            subtitle = bannedSubtitle,
            shape = groupedItemShape(1, 2),
            onClick = onOpenBanned,
            previewSprites = banned.take(3).map { it.name to it.spriteUrl },
        )
    }
}

@Composable
private fun ArenaMenuRow(
    icon: ImageVector,
    badgeStyle: BadgeStyle,
    title: String,
    subtitle: String,
    shape: Shape,
    onClick: () -> Unit,
    previewSprites: List<Pair<String, String?>> = emptyList(),
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalPlatformContext.current
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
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
            ShapedIconBadge(
                icon = icon,
                style = badgeStyle,
                size = 42.dp,
                iconSize = 22.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = SolarIcons.LineDuotone.AltArrowRight.imageVector,
                contentDescription = null,
                tint = cs.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }

        if (previewSprites.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                previewSprites.forEach { (name, spriteUrl) ->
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
                        if (spriteUrl != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(ctx).data(spriteUrl).build(),
                                contentDescription = name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Text(
                            text = name,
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
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ShapedIconBadge(
            icon = SolarIcons.LineDuotone.Bolt.imageVector,
            style = BadgeStyle.Selected,
        )

        Text(
            text = AppStrings.get(R.string.fmt_battle_pick_slot, slotNumber),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = cs.onSurface,
            textAlign = TextAlign.Center,
        )

        if (pokemonList.isEmpty()) {
            Text(
                text = AppStrings.get(R.string.str_battle_pokemon_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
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

        if (hasCurrentSlot) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = hapticClick { onToggleMode() },
                    enabled = !busy,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Text(
                        text =
                            if (currentSlotMode == 1) {
                                AppStrings.get(R.string.str_battle_switch_attack)
                            } else {
                                AppStrings.get(R.string.str_battle_switch_defense)
                            },
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FilledTonalButton(
                    onClick = hapticClick { onClearSlot() },
                    enabled = !busy,
                    shape = CircleShape,
                    colors =
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = cs.errorContainer,
                            contentColor = cs.onErrorContainer,
                        ),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Text(
                        text = AppStrings.get(R.string.str_battle_clear_slot),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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
        verticalArrangement = Arrangement.spacedBy(10.dp),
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
                    .height(258.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .defaultPlaceholder(visible = true),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .weight(1.5f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(topStart = 27.dp, bottomStart = 27.dp, topEnd = 8.dp, bottomEnd = 8.dp))
                        .defaultPlaceholder(visible = true),
            )
            Box(
                modifier =
                    Modifier
                        .weight(0.95f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .defaultPlaceholder(visible = true),
            )
            Box(
                modifier =
                    Modifier
                        .weight(0.65f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 27.dp, bottomEnd = 27.dp))
                        .defaultPlaceholder(visible = true),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(2) { i ->
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(78.dp)
                            .clip(groupedItemShape(i, 2))
                            .defaultPlaceholder(visible = true),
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
