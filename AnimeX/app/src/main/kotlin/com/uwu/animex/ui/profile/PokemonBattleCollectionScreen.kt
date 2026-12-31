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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import com.uwu.animex.data.user.BattlePokemon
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
import com.uwu.animex.ui.common.ScrollEdgeButtons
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
import io.github.wolfeleo2.solaricons.lineduotone.Filter
import io.github.wolfeleo2.solaricons.lineduotone.MinusCircle
import io.github.wolfeleo2.solaricons.lineduotone.Restart
import io.github.wolfeleo2.solaricons.lineduotone.Star
import kotlinx.coroutines.launch

private enum class BattleCollectionSort {
    CP,
    LEVEL,
    POINTS,
    NAME,
}

@Composable
fun PokemonBattleCollectionScreen(
    onBack: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val myId = UserSession.userId()
    val listState = rememberLazyListState()

    val initialList = remember(myId) { UserDiskCache.peekBattlePokemonList(myId) }
    var pokemonList by remember(myId) { mutableStateOf(initialList ?: emptyList()) }
    var loading by remember(myId) { mutableStateOf(initialList == null) }
    var refreshing by remember(myId) { mutableStateOf(false) }
    var error by remember(myId) { mutableStateOf<String?>(null) }

    var sortName by rememberSaveable { mutableStateOf(BattleCollectionSort.CP.name) }
    val sort = remember(sortName) { runCatching { BattleCollectionSort.valueOf(sortName) }.getOrDefault(BattleCollectionSort.CP) }
    var sortMenuOpen by remember { mutableStateOf(false) }

    var selectedPokemon by remember { mutableStateOf<BattlePokemon?>(null) }
    var actionBusy by remember { mutableStateOf(false) }

    fun load(
        isPullRefresh: Boolean = false,
        forceRefresh: Boolean = isPullRefresh,
    ) {
        if (isPullRefresh) {
            refreshing = true
        } else if (pokemonList.isEmpty()) {
            loading = true
        }
        error = null
        scope.launch {
            if (!forceRefresh && pokemonList.isEmpty()) {
                UserDiskCache.readStaleBattlePokemonList(myId)?.takeIf { it.isNotEmpty() }?.let {
                    pokemonList = it
                    loading = false
                }
            }
            runSuspendCatching { UserApi.battlePokemonList(forceRefresh = forceRefresh) }
                .onSuccess { pokemonList = it }
                .onFailure { if (pokemonList.isEmpty()) error = it.message }
            loading = false
            refreshing = false
        }
    }

    LaunchedEffect(myId) { load(isPullRefresh = false) }

    val sortedList =
        remember(pokemonList, sort) {
            when (sort) {
                BattleCollectionSort.CP -> pokemonList.sortedByDescending { it.battleCp }
                BattleCollectionSort.LEVEL -> pokemonList.sortedWith(compareByDescending<BattlePokemon> { it.battleLv }.thenByDescending { it.battleCp })
                BattleCollectionSort.POINTS -> pokemonList.sortedWith(compareByDescending<BattlePokemon> { it.battlePoint }.thenByDescending { it.battleCp })
                BattleCollectionSort.NAME -> pokemonList.sortedBy { it.name.lowercase() }
            }
        }

    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        text = AppStrings.get(R.string.str_battle_pokemon_collection),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingButton = {
                    Box {
                        FloatingGlassButton(
                            contentDescription = AppStrings.get(R.string.str_battle_sort),
                            onClick = hapticClick { sortMenuOpen = true },
                            backdrop = backdrop,
                            size = 56.dp,
                        ) {
                            Icon(
                                imageVector = SolarIcons.LineDuotone.Filter.imageVector,
                                contentDescription = null,
                                tint = if (sort != BattleCollectionSort.CP) cs.primary else cs.onSurface,
                            )
                        }
                        AppDropdownMenu(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false },
                        ) {
                            listOf(
                                BattleCollectionSort.CP to AppStrings.get(R.string.str_battle_sort_cp),
                                BattleCollectionSort.LEVEL to AppStrings.get(R.string.str_battle_sort_lv),
                                BattleCollectionSort.POINTS to AppStrings.get(R.string.str_battle_sort_points),
                                BattleCollectionSort.NAME to AppStrings.get(R.string.str_battle_sort_name),
                            ).forEach { (itemSort, label) ->
                                val selected = sort == itemSort
                                FloatingGlassMenuItem(
                                    text = { Text(label) },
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
                                        sortMenuOpen = false
                                        sortName = itemSort.name
                                    },
                                )
                            }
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
                onRefresh = { load(isPullRefresh = true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    loading && pokemonList.isEmpty() -> BattleCollectionPlaceholder()
                    error != null && pokemonList.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ErrorState(
                                message = error ?: AppStrings.get(R.string.str_server_returned_error),
                                onRetry = { load(isPullRefresh = false) },
                            )
                        }
                    }
                    pokemonList.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AnimatedEmptyState(
                                icon = SolarIcons.LineDuotone.Star.imageVector,
                                title = AppStrings.get(R.string.str_battle_pokemon_empty),
                            )
                        }
                    }
                    else -> {
                        val topCp = remember(pokemonList) { pokemonList.maxOfOrNull { it.battleCp } ?: 0 }
                        val totalPoints = remember(pokemonList) { pokemonList.sumOf { it.battlePoint.coerceAtLeast(0) } }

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
                                item(key = "collection_summary") {
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(22.dp))
                                                .cardBackground()
                                                .padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        BattleStatPill(
                                            label = AppStrings.get(R.string.str_battle_collection_total),
                                            value = pokemonList.size.toString(),
                                            modifier = Modifier.weight(1f),
                                        )
                                        BattleStatPill(
                                            label = AppStrings.get(R.string.str_battle_collection_top_cp),
                                            value = topCp.toString(),
                                            modifier = Modifier.weight(1f),
                                        )
                                        BattleStatPill(
                                            label = AppStrings.get(R.string.str_battle_collection_points),
                                            value = "+$totalPoints",
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                }

                                item(key = "collection_header") {
                                    BattleSectionHeader(
                                        title = AppStrings.get(R.string.str_battle_pokemon_collection),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                }

                                itemsIndexed(
                                    items = sortedList,
                                    key = { i, p -> "col:${p.id}:$i" },
                                ) { index, pk ->
                                    BattlePokemonRow(
                                        pokemon = pk,
                                        index = index,
                                        count = sortedList.size,
                                        onClick = { selectedPokemon = pk },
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
                            load(isPullRefresh = false, forceRefresh = true)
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
                                load(isPullRefresh = false, forceRefresh = true)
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
                                load(isPullRefresh = false, forceRefresh = true)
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
}

@Composable
internal fun BattleStatPill(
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
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun BattleSectionHeader(
    title: String,
    subtitle: String = "",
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
internal fun BattlePokemonRow(
    pokemon: BattlePokemon,
    index: Int,
    count: Int,
    trailingBadge: String? = null,
    dimmed: Boolean = false,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalPlatformContext.current
    val shape = groupedItemShape(index, count)

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .alpha(if (dimmed) 0.55f else 1f)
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
        when {
            !trailingBadge.isNullOrBlank() -> {
                Surface(color = cs.secondaryContainer, shape = CircleShape) {
                    Text(
                        text = trailingBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            pokemon.battlePoint > 0 -> {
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
    var pendingConfirm by remember(pokemon.id) { mutableStateOf<String?>(null) }
    val spent = addHp + addAtk + addDef + addSpd
    val remaining = (pokemon.battlePoint - spent).coerceAtLeast(0)

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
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

        if (pendingConfirm != null) {
            val isResetConfirm = pendingConfirm == "reset"
            val confirmText =
                if (isResetConfirm) {
                    AppStrings.get(R.string.str_battle_reset_confirm)
                } else if (pokemon.battleUpgrade > 0) {
                    AppStrings.get(R.string.fmt_battle_upgrade_confirm, pokemon.battleUpgrade)
                } else {
                    AppStrings.get(R.string.str_battle_upgrade_confirm_free)
                }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isResetConfirm) cs.errorContainer.copy(alpha = 0.65f) else cs.tertiaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = confirmText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = if (isResetConfirm) cs.onErrorContainer else cs.onTertiaryContainer,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = hapticClick { pendingConfirm = null },
                            enabled = !busy,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.weight(1f).height(42.dp),
                        ) {
                            Text(AppStrings.get(R.string.str_cancel), fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick =
                                hapticClick {
                                    val action = pendingConfirm
                                    pendingConfirm = null
                                    if (action == "reset") onReset() else onUpgrade()
                                },
                            enabled = !busy,
                            shapes = ButtonDefaults.shapes(),
                            colors =
                                if (isResetConfirm) {
                                    ButtonDefaults.buttonColors(
                                        containerColor = cs.error,
                                        contentColor = cs.onError,
                                    )
                                } else {
                                    ButtonDefaults.buttonColors(
                                        containerColor = cs.primary,
                                        contentColor = cs.onPrimary,
                                    )
                                },
                            modifier = Modifier.weight(1f).height(42.dp),
                        ) {
                            Text(AppStrings.get(R.string.str_battle_confirm_action), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = hapticClick { pendingConfirm = "upgrade" },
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
                FilledTonalButton(
                    onClick = hapticClick { pendingConfirm = "reset" },
                    enabled = !busy,
                    shapes = ButtonDefaults.shapes(),
                    colors =
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = cs.errorContainer,
                            contentColor = cs.onErrorContainer,
                        ),
                    modifier = Modifier.height(46.dp),
                ) {
                    Icon(SolarIcons.LineDuotone.Restart.imageVector, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(AppStrings.get(R.string.str_battle_reset))
                }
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
private fun BattleCollectionPlaceholder() {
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
                    .height(84.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .defaultPlaceholder(visible = true),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(7) { i ->
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(66.dp)
                            .clip(groupedItemShape(i, 7))
                            .defaultPlaceholder(visible = true),
                )
            }
        }
    }
}
