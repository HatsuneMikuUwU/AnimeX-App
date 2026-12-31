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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserDiskCache
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.ScrollEdgeButtons
import com.uwu.animex.ui.common.SheetItemSurface
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

@Composable
fun PokemonBattleBannedScreen(
    onBack: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val ctx = LocalPlatformContext.current
    val listState = rememberLazyListState()

    val initialNow = remember { UserDiskCache.peekBattleBanned("now") }
    val initialNext = remember { UserDiskCache.peekBattleBanned("next") }
    val initialCandidates = remember { UserDiskCache.peekBattleBanned("list_p1") }

    var nowBanned by remember { mutableStateOf(initialNow ?: emptyList()) }
    var nextBanned by remember { mutableStateOf(initialNext ?: emptyList()) }
    var candidates by remember { mutableStateOf(initialCandidates ?: emptyList()) }
    var loading by remember {
        mutableStateOf(initialNow == null && initialNext == null && initialCandidates == null)
    }
    var refreshing by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(true) }
    var currentPage by remember { mutableIntStateOf(1) }
    var error by remember { mutableStateOf<String?>(null) }
    var votingId by remember { mutableStateOf<String?>(null) }
    var pendingVotePokemon by remember { mutableStateOf<BattleBannedPokemon?>(null) }

    fun load(
        isPullRefresh: Boolean = false,
        forceRefresh: Boolean = isPullRefresh,
    ) {
        scope.launch {
            val hasData = nowBanned.isNotEmpty() || nextBanned.isNotEmpty() || candidates.isNotEmpty()
            if (isPullRefresh) {
                refreshing = true
            } else if (!hasData) {
                loading = true
            }
            error = null
            if (!forceRefresh && !hasData) {
                var restored = false
                UserDiskCache.readStaleBattleBanned("now")?.let {
                    nowBanned = it
                    restored = true
                }
                UserDiskCache.readStaleBattleBanned("next")?.let {
                    nextBanned = it
                    restored = true
                }
                UserDiskCache.readStaleBattleBanned("list_p1")?.let {
                    candidates = it
                    restored = true
                }
                if (restored) loading = false
            }
            val nowDeferred = async { runSuspendCatching { UserApi.battleBannedNow(forceRefresh = forceRefresh) } }
            val nextDeferred = async { runSuspendCatching { UserApi.battleBannedNext(forceRefresh = forceRefresh) } }
            val listDeferred = async { runSuspendCatching { UserApi.battleBannedList(1, forceRefresh = forceRefresh) } }

            val nowRes = nowDeferred.await()
            val nextRes = nextDeferred.await()
            val listRes = listDeferred.await()

            nowRes.onSuccess { nowBanned = it }
            nextRes.onSuccess { nextBanned = it }
            listRes.onSuccess { list ->
                candidates = list
                currentPage = 1
                hasMore = list.isNotEmpty()
            }

            if (nowRes.isFailure && nextRes.isFailure && listRes.isFailure) {
                error = listRes.exceptionOrNull()?.message ?: AppStrings.get(R.string.str_server_returned_error)
            }
            loading = false
            refreshing = false
        }
    }

    fun loadMore() {
        if (loading || refreshing || loadingMore || !hasMore) return
        val nextPage = currentPage + 1
        loadingMore = true
        scope.launch {
            runSuspendCatching { UserApi.battleBannedList(nextPage) }
                .onSuccess { nextItems ->
                    val existingIds = candidates.map { it.id }.toHashSet()
                    val uniqueNew = nextItems.filter { existingIds.add(it.id) }
                    if (uniqueNew.isEmpty()) {
                        hasMore = false
                    } else {
                        candidates = candidates + uniqueNew
                        currentPage = nextPage
                    }
                }.onFailure {
                    hasMore = false
                }
            loadingMore = false
        }
    }

    LaunchedEffect(Unit) {
        load(isPullRefresh = false)
    }

    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        text = AppStrings.get(R.string.str_battle_banned_title),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
        snackbarHost = { FloatingBulletinHost(snackbar, backdrop = backdrop) },
        containerColor = screenContainerColor(),
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            ExpressivePullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { load(isPullRefresh = true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    loading && nowBanned.isEmpty() && nextBanned.isEmpty() && candidates.isEmpty() -> {
                        BattleBannedPlaceholder()
                    }
                    error != null && nowBanned.isEmpty() && candidates.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ErrorState(
                                message = error ?: AppStrings.get(R.string.str_server_returned_error),
                                onRetry = { load(isPullRefresh = false) },
                            )
                        }
                    }
                    else -> {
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
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                item(key = "sec_now_header") {
                                    BattleSectionHeader(
                                        title = AppStrings.get(R.string.str_battle_banned_this_week),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                }
                                item(key = "sec_now_cards") {
                                    BannedSummaryRow(
                                        items = nowBanned,
                                        emptyText = AppStrings.get(R.string.str_battle_banned_none),
                                        showVotes = false,
                                    )
                                    Spacer(Modifier.height(10.dp))
                                }

                                item(key = "sec_next_header") {
                                    BattleSectionHeader(
                                        title = AppStrings.get(R.string.str_battle_banned_next_week),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                }
                                item(key = "sec_next_cards") {
                                    BannedSummaryRow(
                                        items = nextBanned,
                                        emptyText = AppStrings.get(R.string.str_battle_banned_next_empty),
                                        showVotes = true,
                                    )
                                    Spacer(Modifier.height(10.dp))
                                }

                                item(key = "sec_vote_header") {
                                    BattleSectionHeader(
                                        title = AppStrings.get(R.string.str_battle_vote_ban_title),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                }

                                if (candidates.isEmpty()) {
                                    item(key = "sec_vote_empty") {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(22.dp))
                                                    .cardBackground()
                                                    .padding(16.dp),
                                        ) {
                                            Text(
                                                text = AppStrings.get(R.string.str_battle_banned_none),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = cs.onSurfaceVariant,
                                            )
                                        }
                                    }
                                } else {
                                    itemsIndexed(candidates, key = { i, b -> "vote:${b.id}:$i" }) { index, item ->
                                        val isVotingThis = votingId == item.id
                                        Row(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .clip(groupedItemShape(index, candidates.size))
                                                    .cardBackground()
                                                    .clickable(
                                                        enabled = votingId == null,
                                                        onClick = hapticClick { pendingVotePokemon = item },
                                                    )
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
                                                if (item.spriteUrl != null) {
                                                    AsyncImage(
                                                        model = ImageRequest.Builder(ctx).data(item.spriteUrl).build(),
                                                        contentDescription = item.name,
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier.size(38.dp),
                                                    )
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = item.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = cs.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "${item.votes} ${AppStrings.get(R.string.str_battle_votes)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = cs.onSurfaceVariant,
                                                )
                                            }
                                            Surface(
                                                color = if (isVotingThis) cs.primaryContainer else cs.errorContainer,
                                                shape = CircleShape,
                                            ) {
                                                Text(
                                                    text = AppStrings.get(R.string.str_battle_vote),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isVotingThis) cs.onPrimaryContainer else cs.onErrorContainer,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                                )
                                            }
                                        }
                                    }
                                    if (hasMore) {
                                        item(key = "sec_vote_load_more") {
                                            LaunchedEffect(currentPage, candidates.size) {
                                                loadMore()
                                            }
                                            if (loadingMore) {
                                                Box(
                                                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    AppLoadingIndicator(Modifier.size(24.dp))
                                                }
                                            }
                                        }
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

    pendingVotePokemon?.let { target ->
        val sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
        val isBusy = votingId != null
        AppModalBottomSheet(
            modifier = Modifier.statusBarsPadding(),
            onDismissRequest = { if (!isBusy) pendingVotePokemon = null },
            sheetState = sheetState,
        ) {
            BattleVoteConfirmSheet(
                pokemon = target,
                busy = isBusy,
                onCancel = { if (!isBusy) pendingVotePokemon = null },
                onConfirm = {
                    if (isBusy) return@BattleVoteConfirmSheet
                    votingId = target.id
                    scope.launch {
                        runSuspendCatching { UserApi.battleVoteBanned(target.id) }
                            .onSuccess { msg ->
                                pendingVotePokemon = null
                                snackbar.show(
                                    this,
                                    msg?.takeIf { it.isNotBlank() }
                                        ?: AppStrings.get(R.string.str_battle_vote_success),
                                )
                                load(isPullRefresh = false, forceRefresh = true)
                            }.onFailure { err ->
                                snackbar.show(
                                    this,
                                    err.message ?: AppStrings.get(R.string.str_server_returned_error),
                                )
                            }
                        votingId = null
                    }
                },
            )
        }
    }
}

@Composable
private fun BattleVoteConfirmSheet(
    pokemon: BattleBannedPokemon,
    busy: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalPlatformContext.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
    ) {
        SheetItemSurface(
            shape = groupedItemShape(0, 2),
            container = cs.surfaceContainer,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(cs.errorContainer.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (pokemon.spriteUrl != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(ctx).data(pokemon.spriteUrl).build(),
                            contentDescription = pokemon.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(42.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = AppStrings.get(R.string.str_battle_vote_confirm_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                    )
                    Text(
                        text = AppStrings.get(R.string.fmt_battle_vote_confirm_msg, pokemon.name),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
        SheetItemSurface(
            shape = groupedItemShape(1, 2),
            container = cs.surfaceContainer,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = hapticClick { onCancel() },
                    enabled = !busy,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f).height(46.dp),
                ) {
                    Text(
                        text = AppStrings.get(R.string.str_battle_vote_confirm_no),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Button(
                    onClick = hapticClick { onConfirm() },
                    enabled = !busy,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f).height(46.dp),
                ) {
                    if (busy) {
                        AppLoadingIndicator(Modifier.size(16.dp), color = cs.onPrimary)
                    } else {
                        Text(
                            text = AppStrings.get(R.string.str_battle_vote_confirm_yes),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BannedSummaryRow(
    items: List<BattleBannedPokemon>,
    emptyText: String,
    showVotes: Boolean,
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalPlatformContext.current
    if (items.isEmpty()) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .cardBackground()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }
        return
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items.take(3).forEach { pk ->
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .cardBackground()
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(cs.errorContainer.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (pk.spriteUrl != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(ctx).data(pk.spriteUrl).build(),
                            contentDescription = pk.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(42.dp),
                        )
                    }
                }
                Text(
                    text = pk.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                if (showVotes && pk.votes > 0) {
                    Text(
                        text = "${pk.votes} ${AppStrings.get(R.string.str_battle_votes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.error,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun BattleBannedPlaceholder() {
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
        Box(
            modifier =
                Modifier
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .width(140.dp)
                    .height(18.dp)
                    .clip(CircleShape)
                    .defaultPlaceholder(visible = true),
        )
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(3) {
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .height(104.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .defaultPlaceholder(visible = true),
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        Box(
            modifier =
                Modifier
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .width(152.dp)
                    .height(18.dp)
                    .clip(CircleShape)
                    .defaultPlaceholder(visible = true),
        )
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(3) {
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .height(122.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .defaultPlaceholder(visible = true),
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier =
                    Modifier
                        .width(132.dp)
                        .height(18.dp)
                        .clip(CircleShape)
                        .defaultPlaceholder(visible = true),
            )
            Box(
                modifier =
                    Modifier
                        .width(24.dp)
                        .height(14.dp)
                        .clip(CircleShape)
                        .defaultPlaceholder(visible = true),
            )
        }
        Spacer(Modifier.height(4.dp))
        repeat(6) { i ->
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(66.dp)
                        .clip(groupedItemShape(i, 6))
                        .defaultPlaceholder(visible = true),
            )
        }
    }
}
