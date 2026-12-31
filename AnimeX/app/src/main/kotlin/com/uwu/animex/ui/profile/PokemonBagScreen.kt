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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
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
import com.uwu.animex.data.user.PokemonBagData
import com.uwu.animex.data.user.PokemonBagItem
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
import com.uwu.animex.ui.common.PokemonAvatar
import com.uwu.animex.ui.common.BadgeStyle
import com.uwu.animex.ui.common.ScrollEdgeButtons
import com.uwu.animex.ui.common.ShapedIconBadge
import com.uwu.animex.ui.common.SheetItemSurface
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.ArrowRight
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.Filter
import io.github.wolfeleo2.solaricons.lineduotone.Lock
import io.github.wolfeleo2.solaricons.lineduotone.Star
import io.github.wolfeleo2.solaricons.lineduotone.UserCircle
import kotlinx.coroutines.launch

private enum class BagFilter {
    ALL,
    OWNED,
    LOCKED,
}

@Composable
fun PokemonBagScreen(onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    val myId = UserSession.userId()
    val initialBag = remember(myId) { UserDiskCache.peekPokemonBag(myId) }
    var loading by remember(myId) { mutableStateOf(initialBag == null) }
    var refreshing by remember(myId) { mutableStateOf(false) }
    var error by remember(myId) { mutableStateOf<String?>(null) }
    var bag by remember(myId) { mutableStateOf(initialBag ?: PokemonBagData()) }
    var filterName by rememberSaveable { mutableStateOf(BagFilter.ALL.name) }
    var filterMenuOpen by remember { mutableStateOf(false) }
    var selectedItem by remember { mutableStateOf<PokemonBagItem?>(null) }
    var actionBusy by remember { mutableStateOf(false) }

    val filter = remember(filterName) { runCatching { BagFilter.valueOf(filterName) }.getOrDefault(BagFilter.ALL) }

    fun load(
        isPullRefresh: Boolean,
        forceRefresh: Boolean = isPullRefresh,
    ) {
        if (isPullRefresh) {
            refreshing = true
        } else if (bag.items.isEmpty()) {
            loading = true
        }
        error = null
        scope.launch {
            if (!forceRefresh && bag.items.isEmpty()) {
                UserDiskCache.readStalePokemonBag(myId)?.takeIf { it.items.isNotEmpty() }?.let { stale ->
                    bag = stale
                    loading = false
                }
            }
            runSuspendCatching { UserApi.bagPokemon(forceRefresh = forceRefresh) }
                .onSuccess { bag = it }
                .onFailure { error = it.message }
            loading = false
            refreshing = false
        }
    }

    LaunchedEffect(myId) { load(isPullRefresh = false) }

    val filteredItems =
        remember(bag.items, filter) {
            when (filter) {
                BagFilter.ALL -> bag.items
                BagFilter.OWNED -> bag.items.filter { it.isOwn }
                BagFilter.LOCKED -> bag.items.filter { !it.isOwn }
            }
        }

    fun isActivePokemon(item: PokemonBagItem): Boolean {
        val activeClean = bag.activeNo.trim()
        if (activeClean.isEmpty()) return false
        val itemClean = item.no.trim()
        val aInt = activeClean.toIntOrNull()
        return itemClean == activeClean || (aInt != null && itemClean.toIntOrNull() == aInt)
    }

    val counts =
        remember(bag.items) {
            mapOf(
                BagFilter.ALL to bag.items.size,
                BagFilter.OWNED to bag.items.count { it.isOwn },
                BagFilter.LOCKED to bag.items.count { !it.isOwn },
            )
        }

    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        AppStrings.get(R.string.str_profile_bag),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingButton = {
                    Box {
                        FloatingGlassButton(
                            contentDescription = AppStrings.get(R.string.str_bag_filter),
                            onClick = hapticClick { filterMenuOpen = true },
                            backdrop = backdrop,
                            size = 56.dp,
                        ) {
                            Icon(
                                imageVector = SolarIcons.LineDuotone.Filter.imageVector,
                                contentDescription = null,
                                tint = if (filter != BagFilter.ALL) cs.primary else cs.onSurface,
                            )
                        }
                        AppDropdownMenu(
                            expanded = filterMenuOpen,
                            onDismissRequest = { filterMenuOpen = false },
                        ) {
                            BagFilter.entries.forEach { option ->
                                val isSelected = option == filter
                                val label =
                                    when (option) {
                                        BagFilter.ALL -> AppStrings.get(R.string.str_bag_filter_all)
                                        BagFilter.OWNED -> AppStrings.get(R.string.str_bag_filter_owned)
                                        BagFilter.LOCKED -> AppStrings.get(R.string.str_bag_filter_locked)
                                    }
                                val count = counts.getValue(option)
                                FloatingGlassMenuItem(
                                    text = {
                                        Text(
                                            text = label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    trailingContent =
                                        if (count > 0) {
                                            {
                                                Surface(
                                                    shape = CircleShape,
                                                    color =
                                                        if (isSelected) {
                                                            cs.primary
                                                        } else {
                                                            cs.secondaryContainer
                                                        },
                                                    contentColor =
                                                        if (isSelected) {
                                                            cs.onPrimary
                                                        } else {
                                                            cs.onSecondaryContainer
                                                        },
                                                ) {
                                                    Text(
                                                        text = count.toString(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier =
                                                            Modifier.padding(
                                                                horizontal = 7.dp,
                                                                vertical = 2.dp,
                                                            ),
                                                    )
                                                }
                                            }
                                        } else {
                                            null
                                        },
                                    trailingIcon =
                                        if (isSelected) {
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
                                        filterMenuOpen = false
                                        filterName = option.name
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
        containerColor = screenContainerColor(),
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            Box(Modifier.fillMaxSize()) {
                ExpressivePullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = { load(isPullRefresh = true) },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when {
                        loading && bag.items.isEmpty() -> {
                            PokemonBagPlaceholder()
                        }
                        error != null && bag.items.isEmpty() -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                ErrorState(
                                    message = error ?: AppStrings.get(R.string.str_server_returned_error),
                                    onRetry = { load(isPullRefresh = false) },
                                )
                            }
                        }
                        bag.items.isEmpty() -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                AnimatedEmptyState(
                                    icon = SolarIcons.LineDuotone.UserCircle.imageVector,
                                    title = AppStrings.get(R.string.str_bag_empty_title),
                                    message = AppStrings.get(R.string.str_bag_empty_desc),
                                )
                            }
                        }
                        else -> {
                            val gridState = rememberLazyGridState()
                            Box(Modifier.fillMaxSize()) {
                                LazyVerticalGrid(
                                    state = gridState,
                                    columns = GridCells.Adaptive(minSize = 104.dp),
                                    modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                                    contentPadding =
                                        PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = LocalTopInset.current + 16.dp,
                                            bottom = LocalBottomInset.current + 16.dp,
                                        ),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    item(
                                        key = "active-pokemon-hero",
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        ActivePokemonHeroCard(
                                            bag = bag,
                                            modifier = Modifier.padding(bottom = 8.dp),
                                        )
                                    }

                                    if (filteredItems.isEmpty()) {
                                        item(
                                            key = "empty-filter",
                                            span = { GridItemSpan(maxLineSpan) },
                                        ) {
                                            Box(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 40.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                AnimatedEmptyState(
                                                    icon = SolarIcons.LineDuotone.UserCircle.imageVector,
                                                    title = AppStrings.get(R.string.str_bag_filter_empty),
                                                )
                                            }
                                        }
                                    } else {
                                        items(
                                            filteredItems,
                                            key = { "${it.id}:${it.no}" },
                                        ) { item ->
                                            PokemonBagTile(
                                                item = item,
                                                active = isActivePokemon(item),
                                                onClick = hapticClick { selectedItem = item },
                                            )
                                        }
                                    }
                                }
                                ScrollEdgeButtons(
                                    gridState = gridState,
                                    backdrop = backdrop,
                                    bottomPadding = 16.dp + LocalBottomInset.current,
                                )
                            }
                        }
                    }
                }

                FloatingBulletinHost(
                    hostState = snackbar,
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 24.dp + LocalBottomInset.current),
                )
            }
        }
    }

    val sheetItem = selectedItem
    if (sheetItem != null) {
        val active = isActivePokemon(sheetItem)
        val evoTarget =
            remember(sheetItem, bag.items) {
                val targetNo = sheetItem.noPokemonEvo.trim()
                if (targetNo.isBlank() || targetNo == "0") {
                    null
                } else {
                    val tInt = targetNo.toIntOrNull()
                    bag.items.firstOrNull {
                        it.no.trim() == targetNo || (tInt != null && it.no.trim().toIntOrNull() == tInt)
                    }
                }
            }
        val sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
        AppModalBottomSheet(
            modifier = Modifier.statusBarsPadding(),
            onDismissRequest = { if (!actionBusy) selectedItem = null },
            sheetState = sheetState,
        ) {
            PokemonDetailSheetContent(
                item = sheetItem,
                evoTarget = evoTarget,
                active = active,
                busy = actionBusy,
                onEquip = {
                    if (actionBusy) return@PokemonDetailSheetContent
                    actionBusy = true
                    scope.launch {
                        runSuspendCatching { UserApi.usePokemon(sheetItem.id, sheetItem.no) }
                            .onSuccess { msg ->
                                bag = bag.copy(activeNo = sheetItem.no)
                                selectedItem = null
                                snackbar.show(
                                    this,
                                    msg?.takeIf { it.isNotBlank() }
                                        ?: AppStrings.get(R.string.fmt_bag_equipped, sheetItem.name),
                                )
                            }.onFailure { err ->
                                snackbar.show(
                                    this,
                                    err.message ?: AppStrings.get(R.string.str_bag_action_failed),
                                )
                            }
                        actionBusy = false
                    }
                },
                onEvolve = {
                    if (actionBusy) return@PokemonDetailSheetContent
                    actionBusy = true
                    scope.launch {
                        runSuspendCatching { UserApi.evolvePokemon(sheetItem.id) }
                            .onSuccess { msg ->
                                selectedItem = null
                                snackbar.show(
                                    this,
                                    msg?.takeIf { it.isNotBlank() }
                                        ?: AppStrings.get(R.string.str_bag_evolve_success),
                                )
                                load(isPullRefresh = false, forceRefresh = true)
                            }.onFailure { err ->
                                snackbar.show(
                                    this,
                                    err.message ?: AppStrings.get(R.string.str_bag_action_failed),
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
private fun ActivePokemonHeroCard(
    bag: PokemonBagData,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val active = bag.activeItem
    val spriteUrl =
        remember(active, bag.activeNo) {
            active?.spriteUrl ?: PokemonAvatar.resolveUrl(bag.activeNo)
        }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .cardBackground()
                .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(64.dp)
                    .clip(MaterialShapes.Cookie9Sided.toShape())
                    .background(cs.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (spriteUrl != null) {
                PokemonSprite(
                    url = spriteUrl,
                    contentDescription = active?.name ?: bag.activeNo,
                    modifier = Modifier.size(48.dp),
                )
            } else {
                Icon(
                    imageVector = SolarIcons.LineDuotone.UserCircle.imageVector,
                    contentDescription = null,
                    tint = cs.onPrimaryContainer,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = AppStrings.get(R.string.str_bag_active_label),
                style = MaterialTheme.typography.labelMedium,
                color = cs.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = active?.name ?: bag.activeNo.takeIf { it.isNotBlank() }?.let { "#$it" } ?: "-",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = AppStrings.get(R.string.fmt_bag_owned_progress, bag.ownedCount, bag.items.size),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PokemonBagTile(
    item: PokemonBagItem,
    active: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val borderMod =
        if (active) {
            Modifier.border(BorderStroke(1.5.dp, cs.primary), shape)
        } else {
            Modifier
        }

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .cardBackground()
                .then(borderMod)
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 12.dp),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .alpha(if (item.isOwn) 1f else 0.45f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(56.dp)
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(if (active) cs.primaryContainer else cs.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                val url = item.spriteUrl
                if (url != null) {
                    PokemonSprite(
                        url = url,
                        contentDescription = item.name,
                        modifier = Modifier.size(42.dp),
                    )
                }
            }
            Text(
                text = item.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                color = if (active) cs.primary else cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = item.formattedNo,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
            )
        }

        if (active) {
            Icon(
                imageVector = SolarIcons.LineDuotone.CheckCircle.imageVector,
                contentDescription = AppStrings.get(R.string.str_bag_status_active),
                tint = cs.primary,
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(18.dp),
            )
        } else if (!item.isOwn) {
            Icon(
                imageVector = SolarIcons.LineDuotone.Lock.imageVector,
                contentDescription = AppStrings.get(R.string.str_bag_status_locked),
                tint = cs.onSurfaceVariant.copy(alpha = 0.7f),
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(16.dp),
            )
        } else if (item.canEvolve) {
            Icon(
                imageVector = SolarIcons.LineDuotone.Star.imageVector,
                contentDescription = AppStrings.get(R.string.str_bag_evolve),
                tint = cs.tertiary,
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(16.dp),
            )
        }
    }
}

@Composable
private fun PokemonDetailSheetContent(
    item: PokemonBagItem,
    evoTarget: PokemonBagItem?,
    active: Boolean,
    busy: Boolean,
    onEquip: () -> Unit,
    onEvolve: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val totalCount =
        when {
            !item.isOwn -> 2
            item.canEvolve -> 4
            else -> 2
        }
    var idx = 0

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
    ) {
        // 1. Preview card (matching SettingsAppIconSheet / SheetItemSurface grouped structure)
        SheetItemSurface(
            shape = groupedItemShape(idx++, totalCount),
            container = cs.surfaceContainer,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(92.dp)
                            .clip(MaterialShapes.Cookie9Sided.toShape())
                            .background(if (active) cs.primaryContainer else cs.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    item.spriteUrl?.let { url ->
                        PokemonSprite(
                            url = url,
                            contentDescription = item.name,
                            modifier = Modifier.size(68.dp),
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = item.formattedNo,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                }

                Surface(
                    shape = CircleShape,
                    color =
                        when {
                            active -> cs.primaryContainer
                            item.isOwn -> cs.secondaryContainer
                            else -> cs.surfaceContainerHighest
                        },
                    contentColor =
                        when {
                            active -> cs.onPrimaryContainer
                            item.isOwn -> cs.onSecondaryContainer
                            else -> cs.onSurfaceVariant
                        },
                ) {
                    Text(
                        text =
                            when {
                                active -> AppStrings.get(R.string.str_bag_status_active)
                                item.isOwn -> AppStrings.get(R.string.str_bag_status_owned)
                                else -> AppStrings.get(R.string.str_bag_status_locked)
                            },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }
        }

        // 2. Evolution info card (when available)
        if (item.isOwn && item.canEvolve) {
            SheetItemSurface(
                shape = groupedItemShape(idx++, totalCount),
                container = cs.surfaceContainer,
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item.spriteUrl?.let { url ->
                        PokemonSprite(url = url, contentDescription = item.name, modifier = Modifier.size(36.dp))
                    }
                    Icon(
                        imageVector = SolarIcons.LineDuotone.ArrowRight.imageVector,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    item.evoSpriteUrl?.let { url ->
                        PokemonSprite(
                            url = url,
                            contentDescription = evoTarget?.name ?: item.noPokemonEvo,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = AppStrings.get(R.string.str_bag_evolve_available),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                        )
                        val targetLabel = evoTarget?.name ?: "#${item.noPokemonEvo}"
                        val costParts =
                            buildList {
                                if (item.priceCoin > 0) add("${item.priceCoin} Coin")
                                if (item.priceGem > 0) add("${item.priceGem} Gem")
                            }
                        Text(
                            text =
                                if (costParts.isNotEmpty()) {
                                    "$targetLabel \u2022 ${costParts.joinToString(" / ")}"
                                } else {
                                    targetLabel
                                },
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // 3. Action rows (matching SheetOptionItem / EpisodeActionSheet style)
        if (item.isOwn) {
            SheetItemSurface(
                shape = groupedItemShape(idx++, totalCount),
                onClick = onEquip,
                enabled = !active && !busy,
                container = if (active) cs.primaryContainer else cs.surfaceContainer,
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ShapedIconBadge(
                        icon =
                            if (active) {
                                SolarIcons.LineDuotone.CheckCircle.imageVector
                            } else {
                                SolarIcons.LineDuotone.UserCircle.imageVector
                            },
                        style = if (active) BadgeStyle.Selected else BadgeStyle.Default,
                    )
                    Text(
                        text =
                            AppStrings.get(
                                if (active) R.string.str_bag_status_active else R.string.str_bag_use_avatar,
                            ),
                        modifier = Modifier.weight(1f).padding(start = 16.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) cs.onPrimaryContainer else cs.onSurface,
                    )
                    if (busy) {
                        AppLoadingIndicator(
                            Modifier.size(18.dp),
                            color = if (active) cs.onPrimaryContainer else cs.primary,
                        )
                    } else if (active) {
                        Icon(
                            imageVector = SolarIcons.LineDuotone.CheckCircle.imageVector,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                        )
                    }
                }
            }

            if (item.canEvolve) {
                SheetItemSurface(
                    shape = groupedItemShape(idx++, totalCount),
                    onClick = onEvolve,
                    enabled = !busy,
                    container = cs.surfaceContainer,
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ShapedIconBadge(
                            icon = SolarIcons.LineDuotone.Star.imageVector,
                            style = BadgeStyle.Tertiary,
                        )
                        Text(
                            text = AppStrings.get(R.string.str_bag_evolve),
                            modifier = Modifier.weight(1f).padding(start = 16.dp),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Normal,
                            color = cs.tertiary,
                        )
                        if (busy) {
                            AppLoadingIndicator(Modifier.size(18.dp), color = cs.tertiary)
                        }
                    }
                }
            }
        } else {
            SheetItemSurface(
                shape = groupedItemShape(idx++, totalCount),
                container = cs.surfaceContainer,
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    ShapedIconBadge(
                        icon = SolarIcons.LineDuotone.Lock.imageVector,
                        style = BadgeStyle.Default,
                    )
                    Text(
                        text = AppStrings.get(R.string.str_bag_locked_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun PokemonSprite(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalPlatformContext.current
    val request =
        remember(url, ctx) {
            ImageRequest
                .Builder(ctx)
                .data(url)
                .build()
        }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier,
    )
}

@Composable
private fun PokemonBagPlaceholder() {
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
                    .height(96.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .defaultPlaceholder(visible = true),
        )
        repeat(4) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(3) {
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(126.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .defaultPlaceholder(visible = true),
                    )
                }
            }
        }
    }
}
