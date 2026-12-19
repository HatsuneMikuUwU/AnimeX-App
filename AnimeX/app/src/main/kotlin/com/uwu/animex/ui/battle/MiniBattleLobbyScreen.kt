@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.battle

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.uwu.animex.R
import com.uwu.animex.data.battle.BattleBannedPokemon
import com.uwu.animex.data.battle.BattleHistoryEntry
import com.uwu.animex.data.battle.BattleInfo
import com.uwu.animex.data.battle.BattleMode
import com.uwu.animex.data.battle.BattlePokemon
import com.uwu.animex.data.battle.BattleRankEntry
import com.uwu.animex.data.battle.BattleSliderItem
import com.uwu.animex.data.battle.BattleSlot
import com.uwu.animex.data.battle.MiniBattleApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingGlassMenu
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.contentTopPadding
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.viewmodel.MatchmakingState
import com.uwu.animex.ui.viewmodel.MiniBattleLobbyEvent
import com.uwu.animex.ui.viewmodel.MiniBattleLobbyViewModel
import top.yukonga.miuix.kmp.squircle.squircleClip

private enum class LobbySheet {
    LEADERBOARD,
    HISTORY,
    BANNED,
    VS_INPUT,
    STREAM_INPUT,
}

@Composable
fun MiniBattleLobbyScreen(
    onBack: () -> Unit,
    onOpenLogin: () -> Unit,
    onEnterArena: (roomId: String, mode: BattleMode) -> Unit,
    viewModel: MiniBattleLobbyViewModel = viewModel(),
) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val loggedIn by UserSession.loggedIn.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val backdrop = rememberBlurBackdrop()
    val listState = rememberLazyListState()

    var activeSheet by remember { mutableStateOf<LobbySheet?>(null) }
    var pickingSlotIndex by remember { mutableStateOf<Int?>(null) }
    var inspectingPokemon by remember { mutableStateOf<BattlePokemon?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(loggedIn) {
        if (loggedIn && ui.pokemons.isEmpty() && !ui.loading) {
            viewModel.loadInitial(refresh = false)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { ev ->
            when (ev) {
                is MiniBattleLobbyEvent.Toast -> {
                    Toast.makeText(context, ev.message, Toast.LENGTH_SHORT).show()
                }

                is MiniBattleLobbyEvent.EnterArena -> {
                    onEnterArena(ev.roomId, ev.mode)
                }
            }
        }
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 3 && ui.pokemonHasMore && !ui.loading && !ui.loadingMorePokemon
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.loadMorePokemon()
    }

    Scaffold(
        containerColor = screenContainerColor(),
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        text = stringResource(R.string.str_mini_battle),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    if (loggedIn) {
                        IconButton(
                            onClick = {
                                viewModel.loadLeaderboard(reset = true)
                                activeSheet = LobbySheet.LEADERBOARD
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EmojiEvents,
                                contentDescription = stringResource(R.string.str_battle_leaderboard),
                            )
                        }
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreHoriz,
                                    contentDescription = stringResource(R.string.str_more),
                                )
                            }
                            FloatingGlassMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                backdrop = backdrop,
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.str_battle_history)) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.History, contentDescription = null)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        viewModel.loadHistory(reset = true)
                                        activeSheet = LobbySheet.HISTORY
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.gallery_status_banned)) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.Block, contentDescription = null)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        viewModel.loadBannedData(resetCandidates = true)
                                        activeSheet = LobbySheet.BANNED
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.str_battle_stream_title)) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.LiveTv, contentDescription = null)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        activeSheet = LobbySheet.STREAM_INPUT
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            if (!loggedIn) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AnimatedEmptyState(
                            icon = Icons.Outlined.SportsEsports,
                            title = stringResource(R.string.str_mini_battle),
                            message = stringResource(R.string.str_battle_login_required),
                        )
                        Button(onClick = onOpenLogin) {
                            Text(stringResource(R.string.str_battle_sign_in))
                        }
                    }
                }
            } else {
                ExpressivePullToRefreshBox(
                    isRefreshing = ui.refreshing,
                    onRefresh = { viewModel.loadInitial(refresh = true) },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when {
                        ui.loading && ui.pokemons.isEmpty() -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                ContainedLoadingIndicator()
                            }
                        }

                        ui.error != null && ui.pokemons.isEmpty() -> {
                            ErrorState(
                                message = ui.error ?: stringResource(R.string.str_battle_load_failed),
                                onRetry = { viewModel.loadInitial(refresh = false) },
                            )
                        }

                        else -> {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                                contentPadding =
                                    PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = contentTopPadding() + 8.dp,
                                        bottom = 24.dp + LocalBottomInset.current,
                                    ),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                if (ui.sliders.isNotEmpty()) {
                                    item(key = "sliders") {
                                        BattleSliderRow(sliders = ui.sliders)
                                    }
                                }
                                item(key = "stats") {
                                    BattleProfileCard(info = ui.info)
                                }
                                item(key = "modes") {
                                    BattleModesCard(
                                        onRank = { viewModel.startMatchmaking(BattleMode.RANK) },
                                        onTraining = { viewModel.startMatchmaking(BattleMode.TRAINING) },
                                        onVs = { activeSheet = LobbySheet.VS_INPUT },
                                    )
                                }
                                item(key = "slots") {
                                    BattleTeamSlotsCard(
                                        slots = ui.draftSlots,
                                        dirty = ui.slotsDirty,
                                        saving = ui.savingSlots,
                                        limitMessage = ui.info.limitMessage,
                                        onPickSlot = { pickingSlotIndex = it },
                                        onToggleMode = viewModel::toggleSlotMode,
                                        onSave = viewModel::saveSlots,
                                    )
                                }
                                if (ui.info.banned.isNotEmpty()) {
                                    item(key = "banned-strip") {
                                        BannedStripCard(
                                            banned = ui.info.banned,
                                            onOpenBanned = {
                                                viewModel.loadBannedData(resetCandidates = true)
                                                activeSheet = LobbySheet.BANNED
                                            },
                                        )
                                    }
                                }
                                item(key = "roster-header") {
                                    Text(
                                        text = stringResource(R.string.str_battle_my_roster),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 4.dp),
                                    )
                                }
                                if (ui.pokemons.isEmpty()) {
                                    item(key = "roster-empty") {
                                        AnimatedEmptyState(
                                            icon = Icons.Outlined.SportsEsports,
                                            title = stringResource(R.string.str_battle_roster_empty),
                                        )
                                    }
                                } else {
                                    items(ui.pokemons, key = { "pk:${it.id}" }) { pokemon ->
                                        BattlePokemonRow(
                                            pokemon = pokemon,
                                            onClick = { inspectingPokemon = pokemon },
                                        )
                                    }
                                }
                                if (ui.loadingMorePokemon) {
                                    item(key = "roster-loading") {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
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
    }

    if (ui.matchmaking.active) {
        MatchmakingDialog(
            state = ui.matchmaking,
            onCancel = viewModel::cancelMatchmaking,
        )
    }

    pickingSlotIndex?.let { slotIdx ->
        SlotPickerSheet(
            slotIndex = slotIdx,
            pokemons = ui.pokemons,
            onSelect = { pk ->
                viewModel.assignSlot(slotIdx, pk)
                pickingSlotIndex = null
            },
            onDismiss = { pickingSlotIndex = null },
        )
    }

    inspectingPokemon?.let { selected ->
        val latest = ui.pokemons.firstOrNull { it.id == selected.id } ?: selected
        PokemonDetailSheet(
            pokemon = latest,
            updating = ui.updatingPokemon,
            onApplyUp = { hp, atk, def, spd ->
                viewModel.applyStatusUp(latest.id, hp, atk, def, spd)
            },
            onUpgrade = { viewModel.upgradePokemon(latest.id) },
            onReset = { viewModel.resetPokemonStatus(latest.id) },
            onDismiss = { inspectingPokemon = null },
        )
    }

    when (activeSheet) {
        LobbySheet.LEADERBOARD ->
            LeaderboardSheet(
                items = ui.rankList,
                loading = ui.loadingRank,
                hasMore = ui.rankHasMore,
                onLoadMore = { viewModel.loadLeaderboard(reset = false) },
                onDismiss = { activeSheet = null },
            )

        LobbySheet.HISTORY ->
            HistorySheet(
                items = ui.historyList,
                loading = ui.loadingHistory,
                hasMore = ui.historyHasMore,
                onLoadMore = { viewModel.loadHistory(reset = false) },
                onDismiss = { activeSheet = null },
            )

        LobbySheet.BANNED ->
            BannedSheet(
                now = ui.bannedNow,
                next = ui.bannedNext,
                candidates = ui.bannedCandidates,
                loading = ui.loadingBanned,
                hasMore = ui.bannedHasMore,
                votingId = ui.votingBannedId,
                onLoadMore = { viewModel.loadBannedData(resetCandidates = false) },
                onVote = viewModel::voteBanned,
                onDismiss = { activeSheet = null },
            )

        LobbySheet.VS_INPUT ->
            VsChallengeDialog(
                onStart = { username ->
                    activeSheet = null
                    viewModel.startMatchmaking(BattleMode.VS, vsUsername = username)
                },
                onDismiss = { activeSheet = null },
            )

        LobbySheet.STREAM_INPUT ->
            StreamWatchDialog(
                onStart = { playerA, playerB ->
                    activeSheet = null
                    viewModel.startStreamWatch(playerA, playerB)
                },
                onDismiss = { activeSheet = null },
            )

        null -> Unit
    }
}

@Composable
private fun BattleSliderRow(sliders: List<BattleSliderItem>) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(sliders, key = { "sl:${it.id}" }) { slider ->
            AsyncImage(
                model = slider.image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .width(260.dp)
                        .aspectRatio(16f / 7f)
                        .squircleClip(18.dp),
            )
        }
    }
}

@Composable
private fun StreamWatchDialog(
    onStart: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var playerA by remember { mutableStateOf("") }
    var playerB by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.str_battle_stream_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.str_battle_stream_desc),
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = playerA,
                    onValueChange = { playerA = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.str_battle_stream_player_a)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = playerB,
                    onValueChange = { playerB = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.str_battle_stream_player_b)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onStart(playerA.trim(), playerB.trim()) },
                enabled = playerA.trim().isNotEmpty() && playerB.trim().isNotEmpty(),
            ) {
                Text(stringResource(R.string.str_battle_stream_watch))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.str_cancel))
            }
        },
    )
}

@Composable
private fun BattleProfileCard(info: BattleInfo) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .squircleClip(22.dp)
                .cardBackground()
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = stringResource(R.string.fmt_battle_rank, info.rank),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                if (info.rankInfo.isNotBlank()) {
                    Text(
                        text = info.rankInfo,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.primaryContainer,
            ) {
                Text(
                    text = "#${info.ranking}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatPill(
                label = stringResource(R.string.str_battle_win),
                value = info.win,
                modifier = Modifier.weight(1f),
            )
            StatPill(
                label = stringResource(R.string.str_battle_lose),
                value = info.lose,
                modifier = Modifier.weight(1f),
            )
            StatPill(
                label = stringResource(R.string.str_battle_coin),
                value = info.coin,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier =
            modifier
                .squircleClip(14.dp)
                .background(cs.surfaceContainerHighest.copy(alpha = 0.65f))
                .padding(vertical = 8.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
        )
    }
}

@Composable
private fun BattleModesCard(
    onRank: () -> Unit,
    onTraining: () -> Unit,
    onVs: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = onRank,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 8.dp),
        ) {
            Icon(Icons.Outlined.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.str_battle_mode_rank), maxLines = 1)
        }
        FilledTonalButton(
            onClick = onTraining,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 8.dp),
        ) {
            Icon(Icons.Outlined.SmartToy, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.str_battle_mode_training), maxLines = 1)
        }
        OutlinedButton(
            onClick = onVs,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 8.dp),
        ) {
            Icon(Icons.Outlined.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.str_battle_mode_vs), maxLines = 1)
        }
    }
}

@Composable
private fun BattleTeamSlotsCard(
    slots: List<BattleSlot>,
    dirty: Boolean,
    saving: Boolean,
    limitMessage: String,
    onPickSlot: (Int) -> Unit,
    onToggleMode: (Int) -> Unit,
    onSave: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .squircleClip(22.dp)
                .cardBackground()
                .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.str_battle_team_slots),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            if (dirty) {
                FilledTonalButton(
                    onClick = onSave,
                    enabled = !saving,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.str_save))
                }
            }
        }
        if (limitMessage.isNotBlank()) {
            Text(
                text = limitMessage,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            slots.forEach { slot ->
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .squircleClip(16.dp)
                            .background(cs.surfaceContainerHighest.copy(alpha = 0.6f))
                            .hapticClick { onPickSlot(slot.index) }
                            .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (slot.isEmpty) {
                        Box(
                            modifier =
                                Modifier
                                    .size(56.dp)
                                    .squircleClip(14.dp)
                                    .border(1.dp, cs.outlineVariant, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, tint = cs.onSurfaceVariant)
                        }
                        Text(
                            text = stringResource(R.string.fmt_battle_slot_n, slot.index),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                        )
                    } else {
                        AsyncImage(
                            model = MiniBattleApi.pokemonGifUrl(slot.no),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(56.dp),
                        )
                        Text(
                            text = slot.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Lv.${slot.lv}",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (slot.isDefense) cs.secondaryContainer else cs.primaryContainer,
                        modifier = Modifier.hapticClick { onToggleMode(slot.index) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = if (slot.isDefense) Icons.Outlined.Shield else Icons.Outlined.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = if (slot.isDefense) cs.onSecondaryContainer else cs.onPrimaryContainer,
                            )
                            Text(
                                text =
                                    if (slot.isDefense) {
                                        stringResource(R.string.str_battle_stance_def)
                                    } else {
                                        stringResource(R.string.str_battle_stance_atk)
                                    },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (slot.isDefense) cs.onSecondaryContainer else cs.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BannedStripCard(
    banned: List<BattleBannedPokemon>,
    onOpenBanned: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .squircleClip(18.dp)
                .cardBackground()
                .hapticClick(onClick = onOpenBanned)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Outlined.Block, contentDescription = null, tint = cs.error)
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.str_battle_banned_now),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = banned.joinToString(", ") { it.name },
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BattlePokemonRow(
    pokemon: BattlePokemon,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .squircleClip(18.dp)
                .cardBackground()
                .hapticClick(onClick = onClick)
                .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AsyncImage(
            model = MiniBattleApi.pokemonGifUrl(pokemon.no),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(54.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = pokemon.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Surface(shape = RoundedCornerShape(8.dp), color = cs.primaryContainer) {
                    Text(
                        text = "Lv.${pokemon.lv}",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                if (pokemon.point > 0) {
                    Surface(shape = RoundedCornerShape(8.dp), color = cs.tertiaryContainer) {
                        Text(
                            text = "+${pokemon.point} PT",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Text(
                text = "HP ${pokemon.hp} • ATK ${pokemon.atk} • DEF ${pokemon.def} • SPD ${pokemon.spd}",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            LinearProgressIndicator(
                progress = { (pokemon.exp.toFloat() / pokemon.expMax.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(4.dp).squircleClip(2.dp),
            )
        }
    }
}

@Composable
private fun MatchmakingDialog(
    state: MatchmakingState,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.str_battle_matchmaking)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ContainedLoadingIndicator()
                Text(
                    text = state.statusMessage.ifBlank { stringResource(R.string.str_battle_searching) },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.str_cancel))
            }
        },
    )
}

@Composable
private fun VsChallengeDialog(
    onStart: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var username by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.str_battle_vs_title)) },
        text = {
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                singleLine = true,
                label = { Text(stringResource(R.string.str_battle_vs_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onStart(username.trim()) },
                enabled = username.trim().isNotEmpty(),
            ) {
                Text(stringResource(R.string.str_battle_challenge))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.str_cancel))
            }
        },
    )
}

@Composable
private fun SlotPickerSheet(
    slotIndex: Int,
    pokemons: List<BattlePokemon>,
    onSelect: (BattlePokemon?) -> Unit,
    onDismiss: () -> Unit,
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
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.fmt_battle_pick_slot, slotIndex),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                TextButton(onClick = { onSelect(null) }) {
                    Text(stringResource(R.string.str_battle_clear_slot))
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(pokemons, key = { "pick:${it.id}" }) { pk ->
                    BattlePokemonRow(pokemon = pk, onClick = { onSelect(pk) })
                }
            }
        }
    }
}

@Composable
private fun PokemonDetailSheet(
    pokemon: BattlePokemon,
    updating: Boolean,
    onApplyUp: (hp: Int, atk: Int, def: Int, spd: Int) -> Unit,
    onUpgrade: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    var addHp by remember(pokemon.id, pokemon.point) { mutableIntStateOf(0) }
    var addAtk by remember(pokemon.id, pokemon.point) { mutableIntStateOf(0) }
    var addDef by remember(pokemon.id, pokemon.point) { mutableIntStateOf(0) }
    var addSpd by remember(pokemon.id, pokemon.point) { mutableIntStateOf(0) }
    var confirmUpgrade by remember(pokemon.id) { mutableStateOf(false) }
    var confirmReset by remember(pokemon.id) { mutableStateOf(false) }
    val used = addHp + addAtk + addDef + addSpd
    val remaining = (pokemon.point - used).coerceAtLeast(0)

    AppModalBottomSheet(
        modifier = Modifier.statusBarsPadding(),
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AsyncImage(
                    model = MiniBattleApi.pokemonGifUrl(pokemon.no),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(72.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "${pokemon.name} (Lv.${pokemon.lv})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "EXP ${pokemon.exp} / ${pokemon.expMax} • PT $remaining",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            StatAdjustRow("HP", pokemon.hp, pokemon.hpMax, addHp, remaining > 0) { addHp = it }
            StatAdjustRow("ATK", pokemon.atk, pokemon.atkMax, addAtk, remaining > 0) { addAtk = it }
            StatAdjustRow("DEF", pokemon.def, pokemon.defMax, addDef, remaining > 0) { addDef = it }
            StatAdjustRow("SPD", pokemon.spd, pokemon.spdMax, addSpd, remaining > 0) { addSpd = it }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { onApplyUp(addHp, addAtk, addDef, addSpd) },
                    enabled = used > 0 && !updating,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.str_battle_apply_stats))
                }
                if (pokemon.upgradeCost > 0) {
                    FilledTonalButton(
                        onClick = { confirmUpgrade = true },
                        enabled = !updating,
                    ) {
                        Text(stringResource(R.string.fmt_battle_upgrade, pokemon.upgradeCost))
                    }
                }
                OutlinedButton(
                    onClick = { confirmReset = true },
                    enabled = !updating,
                ) {
                    Text(stringResource(R.string.str_battle_reset))
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (confirmUpgrade) {
        AlertDialog(
            onDismissRequest = { confirmUpgrade = false },
            title = { Text(stringResource(R.string.str_battle_upgrade_confirm_title)) },
            text = { Text(stringResource(R.string.fmt_battle_upgrade_confirm_desc, pokemon.upgradeCost)) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmUpgrade = false
                        onUpgrade()
                    },
                ) {
                    Text(stringResource(R.string.str_battle_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmUpgrade = false }) {
                    Text(stringResource(R.string.str_cancel))
                }
            },
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.str_battle_reset_confirm_title)) },
            text = { Text(stringResource(R.string.str_battle_reset_confirm_desc)) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmReset = false
                        onReset()
                    },
                ) {
                    Text(stringResource(R.string.str_battle_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) {
                    Text(stringResource(R.string.str_cancel))
                }
            },
        )
    }
}

@Composable
private fun StatAdjustRow(
    label: String,
    current: Int,
    max: Int,
    delta: Int,
    canAdd: Boolean,
    onDeltaChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(38.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = if (delta > 0) "$current (+$delta) / $max" else "$current / $max",
                style = MaterialTheme.typography.bodySmall,
            )
            LinearProgressIndicator(
                progress = { ((current + delta).toFloat() / max.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(5.dp).squircleClip(3.dp),
            )
        }
        FilledTonalIconButton(
            onClick = { onDeltaChange((delta - 1).coerceAtLeast(0)) },
            enabled = delta > 0,
            modifier = Modifier.size(32.dp),
        ) {
            Icon(Icons.Outlined.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
        }
        FilledTonalIconButton(
            onClick = { onDeltaChange(delta + 1) },
            enabled = canAdd && current + delta < max,
            modifier = Modifier.size(32.dp),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun LeaderboardSheet(
    items: List<BattleRankEntry>,
    loading: Boolean,
    hasMore: Boolean,
    onLoadMore: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    val listState = rememberLazyListState()
    val shouldLoadMore by remember(items.size, hasMore, loading) {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && last >= total - 3 && hasMore && !loading
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }
    AppModalBottomSheet(
        modifier = Modifier.statusBarsPadding(),
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(
                text = stringResource(R.string.str_battle_leaderboard),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                itemsIndexed(items, key = { idx, it -> "rk:$idx:${it.userId}" }) { idx, item ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .squircleClip(16.dp)
                                .cardBackground()
                                .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "#${idx + 1}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(34.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = item.username,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Rank ${item.rank} • ${item.bp} BP",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            item.teamImages.take(3).forEach { img ->
                                AsyncImage(
                                    model = img,
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                    }
                }
                if (loading) {
                    item(key = "rk-loading") {
                        Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                            ContainedLoadingIndicator(Modifier.size(32.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySheet(
    items: List<BattleHistoryEntry>,
    loading: Boolean,
    hasMore: Boolean,
    onLoadMore: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    val listState = rememberLazyListState()
    val shouldLoadMore by remember(items.size, hasMore, loading) {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && last >= total - 3 && hasMore && !loading
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }
    AppModalBottomSheet(
        modifier = Modifier.statusBarsPadding(),
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(
                text = stringResource(R.string.str_battle_history),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                itemsIndexed(items, key = { idx, it -> "his:$idx:${it.time}" }) { _, item ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .squircleClip(16.dp)
                                .cardBackground()
                                .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "vs ${item.username}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = listOf(item.type, item.time).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = item.status.ifBlank { "-" },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                if (loading) {
                    item(key = "his-loading") {
                        Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                            ContainedLoadingIndicator(Modifier.size(32.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BannedSheet(
    now: List<BattleBannedPokemon>,
    next: List<BattleBannedPokemon>,
    candidates: List<BattleBannedPokemon>,
    loading: Boolean,
    hasMore: Boolean,
    votingId: String?,
    onLoadMore: () -> Unit,
    onVote: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    val listState = rememberLazyListState()
    val shouldLoadMore by remember(candidates.size, hasMore, loading) {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && last >= total - 3 && hasMore && !loading
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }
    AppModalBottomSheet(
        modifier = Modifier.statusBarsPadding(),
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(
                text = stringResource(R.string.str_battle_banned_vote),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                if (now.isNotEmpty()) {
                    item(key = "ban-now") {
                        Text(
                            text = "${stringResource(R.string.str_battle_banned_now)}: ${now.joinToString { it.name }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                if (next.isNotEmpty()) {
                    item(key = "ban-next") {
                        Text(
                            text =
                                "${stringResource(R.string.str_battle_banned_next)}: " +
                                    next.joinToString { it.name },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(candidates, key = { "ban:${it.id}" }) { pk ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .squircleClip(16.dp)
                                .cardBackground()
                                .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AsyncImage(
                            model = MiniBattleApi.pokemonGifUrl(pk.no),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(40.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(pk.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "${pk.votes} votes",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FilledTonalButton(
                            onClick = { onVote(pk.id) },
                            enabled = votingId == null,
                        ) {
                            Text(stringResource(R.string.str_battle_vote))
                        }
                    }
                }
                if (loading) {
                    item(key = "ban-loading") {
                        Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                            ContainedLoadingIndicator(Modifier.size(32.dp))
                        }
                    }
                }
            }
        }
    }
}
