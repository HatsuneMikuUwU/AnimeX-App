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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.user.CoinPackage
import com.uwu.animex.data.user.PokemonShopData
import com.uwu.animex.data.user.PokemonShopItem
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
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
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.AddCircle
import io.github.wolfeleo2.solaricons.lineduotone.ArrowRight
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.ClockCircle
import io.github.wolfeleo2.solaricons.lineduotone.DangerCircle
import io.github.wolfeleo2.solaricons.lineduotone.Filter
import io.github.wolfeleo2.solaricons.lineduotone.Star
import io.github.wolfeleo2.solaricons.lineduotone.Stars
import io.github.wolfeleo2.solaricons.lineduotone.TagPrice
import io.github.wolfeleo2.solaricons.lineduotone.TransferHorizontal
import kotlinx.coroutines.launch

private const val COIN_TO_GEM_RATE = 500

private enum class ShopFilter {
    ALL,
    AFFORDABLE,
    COIN_ONLY,
}

@Composable
fun PokemonShopScreen(onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val uriHandler = LocalUriHandler.current
    val myId = UserSession.userId()

    var loading by remember(myId) { mutableStateOf(true) }
    var refreshing by remember(myId) { mutableStateOf(false) }
    var error by remember(myId) { mutableStateOf<String?>(null) }
    var shop by remember(myId) { mutableStateOf(PokemonShopData()) }
    var filterName by rememberSaveable { mutableStateOf(ShopFilter.ALL.name) }
    var filterMenuOpen by remember { mutableStateOf(false) }
    var selectedItem by remember { mutableStateOf<PokemonShopItem?>(null) }
    var buyBusy by remember { mutableStateOf(false) }

    var showExchangeSheet by remember { mutableStateOf(false) }
    var exchangeBusy by remember { mutableStateOf(false) }

    var showBuyCoinSheet by remember { mutableStateOf(false) }
    var coinLoading by remember { mutableStateOf(false) }
    var coinError by remember { mutableStateOf<String?>(null) }
    var coinPackages by remember { mutableStateOf<List<CoinPackage>>(emptyList()) }
    var selectedCoinPkgId by remember { mutableStateOf<String?>(null) }
    var coinPayBusy by remember { mutableStateOf(false) }

    val filter = remember(filterName) { runCatching { ShopFilter.valueOf(filterName) }.getOrDefault(ShopFilter.ALL) }

    fun load(isPullRefresh: Boolean) {
        if (isPullRefresh) {
            refreshing = true
        } else if (shop.items.isEmpty()) {
            loading = true
        }
        error = null
        scope.launch {
            runSuspendCatching { UserApi.shopPokemon() }
                .onSuccess { shop = it }
                .onFailure { error = it.message }
            loading = false
            refreshing = false
        }
    }

    fun loadCoinPackages() {
        coinLoading = true
        coinError = null
        scope.launch {
            runSuspendCatching { UserApi.coinPackages() }
                .onSuccess { list ->
                    coinPackages = list
                    if (selectedCoinPkgId == null || list.none { it.id == selectedCoinPkgId }) {
                        selectedCoinPkgId = list.firstOrNull()?.id
                    }
                }.onFailure { err ->
                    coinError = err.message ?: AppStrings.get(R.string.str_shop_coin_load_failed)
                }
            coinLoading = false
        }
    }

    LaunchedEffect(myId) { load(isPullRefresh = false) }

    val filteredItems =
        remember(shop.items, shop.moneyCoin, shop.moneyGem, filter) {
            when (filter) {
                ShopFilter.ALL -> shop.items
                ShopFilter.AFFORDABLE -> shop.items.filter { it.canAfford(shop.moneyCoin, shop.moneyGem) }
                ShopFilter.COIN_ONLY -> shop.items.filter { it.priceGem <= 0 }
            }
        }

    val counts =
        remember(shop.items, shop.moneyCoin, shop.moneyGem) {
            mapOf(
                ShopFilter.ALL to shop.items.size,
                ShopFilter.AFFORDABLE to shop.items.count { it.canAfford(shop.moneyCoin, shop.moneyGem) },
                ShopFilter.COIN_ONLY to shop.items.count { it.priceGem <= 0 },
            )
        }

    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        AppStrings.get(R.string.str_profile_shop),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingButton = {
                    Box {
                        FloatingGlassButton(
                            contentDescription = AppStrings.get(R.string.str_shop_filter),
                            onClick = hapticClick { filterMenuOpen = true },
                            backdrop = backdrop,
                            size = 56.dp,
                        ) {
                            Icon(
                                imageVector = SolarIcons.LineDuotone.Filter.imageVector,
                                contentDescription = null,
                                tint = if (filter != ShopFilter.ALL) cs.primary else cs.onSurface,
                            )
                        }
                        AppDropdownMenu(
                            expanded = filterMenuOpen,
                            onDismissRequest = { filterMenuOpen = false },
                        ) {
                            ShopFilter.entries.forEach { option ->
                                val isSelected = option == filter
                                val label =
                                    when (option) {
                                        ShopFilter.ALL -> AppStrings.get(R.string.str_shop_filter_all)
                                        ShopFilter.AFFORDABLE -> AppStrings.get(R.string.str_shop_filter_affordable)
                                        ShopFilter.COIN_ONLY -> AppStrings.get(R.string.str_shop_filter_coin_only)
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
                        loading && shop.items.isEmpty() -> {
                            PokemonShopPlaceholder()
                        }
                        error != null && shop.items.isEmpty() -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                ErrorState(
                                    message = error ?: AppStrings.get(R.string.str_server_returned_error),
                                    onRetry = { load(isPullRefresh = false) },
                                )
                            }
                        }
                        shop.items.isEmpty() -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                AnimatedEmptyState(
                                    icon = SolarIcons.LineDuotone.TagPrice.imageVector,
                                    title = AppStrings.get(R.string.str_shop_empty_title),
                                    message = AppStrings.get(R.string.str_shop_empty_desc),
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
                                        key = "shop-wallet-hero",
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        PokemonShopWalletCard(
                                            shop = shop,
                                            onOpenBuyCoin = {
                                                showBuyCoinSheet = true
                                                if (coinPackages.isEmpty() && !coinLoading) {
                                                    loadCoinPackages()
                                                }
                                            },
                                            onOpenExchangeGem = { showExchangeSheet = true },
                                            modifier = Modifier.padding(bottom = 8.dp),
                                        )
                                    }

                                    if (filteredItems.isEmpty()) {
                                        item(
                                            key = "shop-empty-filter",
                                            span = { GridItemSpan(maxLineSpan) },
                                        ) {
                                            Box(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 40.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                AnimatedEmptyState(
                                                    icon = SolarIcons.LineDuotone.TagPrice.imageVector,
                                                    title = AppStrings.get(R.string.str_shop_filter_empty),
                                                )
                                            }
                                        }
                                    } else {
                                        items(
                                            filteredItems,
                                            key = { "${it.id}:${it.no}" },
                                        ) { item ->
                                            PokemonShopTile(
                                                item = item,
                                                affordable = item.canAfford(shop.moneyCoin, shop.moneyGem),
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
        val sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
        AppModalBottomSheet(
            modifier = Modifier.statusBarsPadding(),
            onDismissRequest = { if (!buyBusy) selectedItem = null },
            sheetState = sheetState,
        ) {
            PokemonShopBuySheetContent(
                item = sheetItem,
                moneyCoin = shop.moneyCoin,
                moneyGem = shop.moneyGem,
                moneyCoinText = shop.moneyCoinText,
                moneyGemText = shop.moneyGemText,
                busy = buyBusy,
                onCancel = { if (!buyBusy) selectedItem = null },
                onBuy = {
                    if (buyBusy) return@PokemonShopBuySheetContent
                    buyBusy = true
                    scope.launch {
                        runSuspendCatching { UserApi.buyPokemon(sheetItem.id) }
                            .onSuccess { msg ->
                                selectedItem = null
                                snackbar.show(
                                    this,
                                    msg?.takeIf { it.isNotBlank() }
                                        ?: AppStrings.get(R.string.fmt_shop_buy_success, sheetItem.name),
                                )
                                load(isPullRefresh = true)
                            }.onFailure { err ->
                                snackbar.show(
                                    this,
                                    err.message ?: AppStrings.get(R.string.str_shop_buy_failed),
                                )
                            }
                        buyBusy = false
                    }
                },
            )
        }
    }

    if (showExchangeSheet) {
        val sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
        AppModalBottomSheet(
            modifier = Modifier.statusBarsPadding(),
            onDismissRequest = { if (!exchangeBusy) showExchangeSheet = false },
            sheetState = sheetState,
        ) {
            ExchangeGemSheetContent(
                moneyCoin = shop.moneyCoin,
                moneyCoinText = shop.moneyCoinText,
                moneyGemText = shop.moneyGemText,
                busy = exchangeBusy,
                onCancel = { if (!exchangeBusy) showExchangeSheet = false },
                onExchange = {
                    if (exchangeBusy) return@ExchangeGemSheetContent
                    exchangeBusy = true
                    scope.launch {
                        runSuspendCatching { UserApi.exchangeCoinToGem() }
                            .onSuccess { msg ->
                                showExchangeSheet = false
                                snackbar.show(
                                    this,
                                    msg?.takeIf { it.isNotBlank() }
                                        ?: AppStrings.get(R.string.str_shop_exchange_success),
                                )
                                load(isPullRefresh = true)
                            }.onFailure { err ->
                                snackbar.show(
                                    this,
                                    err.message ?: AppStrings.get(R.string.str_shop_exchange_failed),
                                )
                            }
                        exchangeBusy = false
                    }
                },
            )
        }
    }

    if (showBuyCoinSheet) {
        val sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
        AppModalBottomSheet(
            modifier = Modifier.statusBarsPadding(),
            onDismissRequest = { if (!coinPayBusy) showBuyCoinSheet = false },
            sheetState = sheetState,
        ) {
            CoinTopUpSheetContent(
                packages = coinPackages,
                selectedId = selectedCoinPkgId,
                loading = coinLoading,
                error = coinError,
                paying = coinPayBusy,
                onSelect = { selectedCoinPkgId = it },
                onRetry = { loadCoinPackages() },
                onCancel = { if (!coinPayBusy) showBuyCoinSheet = false },
                onPay = { pkg ->
                    if (coinPayBusy) return@CoinTopUpSheetContent
                    coinPayBusy = true
                    scope.launch {
                        runSuspendCatching { UserApi.createCoinPaymentLink(pkg.id) }
                            .onSuccess { paymentLink ->
                                if (paymentLink.isNotBlank()) {
                                    showBuyCoinSheet = false
                                    runCatching { uriHandler.openUri(paymentLink) }
                                        .onFailure {
                                            snackbar.show(this, AppStrings.get(R.string.str_shop_coin_pay_failed))
                                        }
                                } else {
                                    snackbar.show(this, AppStrings.get(R.string.str_shop_coin_pay_failed))
                                }
                            }.onFailure { err ->
                                snackbar.show(
                                    this,
                                    err.message ?: AppStrings.get(R.string.str_shop_coin_pay_failed),
                                )
                            }
                        coinPayBusy = false
                    }
                },
            )
        }
    }
}

@Composable
private fun PokemonShopWalletCard(
    shop: PokemonShopData,
    onOpenBuyCoin: () -> Unit,
    onOpenExchangeGem: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = cardBackground(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ShapedIconBadge(
                    shape = MaterialShapes.Cookie9Sided.toShape(),
                    style = BadgeStyle.PRIMARY,
                    size = 44.dp,
                ) {
                    Icon(
                        imageVector = SolarIcons.LineDuotone.TagPrice.imageVector,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = AppStrings.get(R.string.str_shop_balance_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (shop.infoReset.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(top = 2.dp),
                        ) {
                            Icon(
                                imageVector = SolarIcons.LineDuotone.ClockCircle.imageVector,
                                contentDescription = null,
                                tint = cs.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = shop.infoReset,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        Text(
                            text = AppStrings.get(R.string.fmt_shop_item_count, shop.items.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ShopCurrencyTile(
                    icon = SolarIcons.LineDuotone.Star.imageVector,
                    label = AppStrings.get(R.string.str_shop_coin_label),
                    value = "${shop.moneyCoinText}C",
                    containerColor = cs.primaryContainer.copy(alpha = 0.5f),
                    contentColor = cs.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
                ShopCurrencyTile(
                    icon = SolarIcons.LineDuotone.Stars.imageVector,
                    label = AppStrings.get(R.string.str_shop_gem_label),
                    value = "${shop.moneyGemText}G",
                    containerColor = cs.tertiaryContainer.copy(alpha = 0.5f),
                    contentColor = cs.onTertiaryContainer,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = hapticClick(onOpenBuyCoin),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).height(42.dp),
                ) {
                    Icon(
                        imageVector = SolarIcons.LineDuotone.AddCircle.imageVector,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = AppStrings.get(R.string.str_shop_buy_coin),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FilledTonalButton(
                    onClick = hapticClick(onOpenExchangeGem),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).height(42.dp),
                ) {
                    Icon(
                        imageVector = SolarIcons.LineDuotone.TransferHorizontal.imageVector,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = AppStrings.get(R.string.str_shop_exchange_gem),
                        style = MaterialTheme.typography.labelLarge,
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
private fun ShopCurrencyTile(
    icon: ImageVector,
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.8f),
                    maxLines = 1,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PokemonShopTile(
    item: PokemonShopItem,
    affordable: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val platformContext = LocalPlatformContext.current

    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = cardBackground(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.formattedNo,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                )
                if (affordable) {
                    Icon(
                        imageVector = SolarIcons.LineDuotone.CheckCircle.imageVector,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            Box(
                modifier =
                    Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(cs.surfaceContainerHighest.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model =
                        ImageRequest
                            .Builder(platformContext)
                            .data(item.spriteUrl)
                            .build(),
                    contentDescription = item.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(56.dp),
                )
            }

            Text(
                text = item.name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = CircleShape,
                    color =
                        if (affordable) {
                            cs.primaryContainer.copy(alpha = 0.7f)
                        } else {
                            cs.surfaceContainerHighest
                        },
                    contentColor =
                        if (affordable) {
                            cs.onPrimaryContainer
                        } else {
                            cs.onSurfaceVariant
                        },
                ) {
                    Text(
                        text = "${item.priceCoin}C",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                if (item.priceGem > 0) {
                    Surface(
                        shape = CircleShape,
                        color = cs.tertiaryContainer.copy(alpha = 0.75f),
                        contentColor = cs.onTertiaryContainer,
                    ) {
                        Text(
                            text = "${item.priceGem}G",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PokemonShopBuySheetContent(
    item: PokemonShopItem,
    moneyCoin: Int,
    moneyGem: Int,
    moneyCoinText: String,
    moneyGemText: String,
    busy: Boolean,
    onCancel: () -> Unit,
    onBuy: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val platformContext = LocalPlatformContext.current
    val enoughCoin = moneyCoin >= item.priceCoin
    val enoughGem = moneyGem >= item.priceGem
    val canBuy = enoughCoin && enoughGem

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(cs.surfaceContainerHighest.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(platformContext).data(item.spriteUrl).build(),
                    contentDescription = item.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(74.dp),
                )
            }
            if (item.evoSpriteUrl != null) {
                Icon(
                    imageVector = SolarIcons.LineDuotone.ArrowRight.imageVector,
                    contentDescription = null,
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Box(
                    modifier =
                        Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(cs.surfaceContainerHighest.copy(alpha = 0.4f)),
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(platformContext).data(item.evoSpriteUrl).build(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(56.dp),
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = item.formattedNo,
                style = MaterialTheme.typography.labelMedium,
                color = cs.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = AppStrings.get(R.string.fmt_shop_buy_confirm, item.name),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ShopCurrencyTile(
                icon = SolarIcons.LineDuotone.Star.imageVector,
                label = AppStrings.get(R.string.str_shop_price_coin),
                value = "${item.priceCoin}C",
                containerColor =
                    if (enoughCoin) {
                        cs.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        cs.errorContainer.copy(alpha = 0.65f)
                    },
                contentColor = if (enoughCoin) cs.onPrimaryContainer else cs.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            if (item.priceGem > 0) {
                ShopCurrencyTile(
                    icon = SolarIcons.LineDuotone.Stars.imageVector,
                    label = AppStrings.get(R.string.str_shop_price_gem),
                    value = "${item.priceGem}G",
                    containerColor =
                        if (enoughGem) {
                            cs.tertiaryContainer.copy(alpha = 0.55f)
                        } else {
                            cs.errorContainer.copy(alpha = 0.65f)
                        },
                    contentColor = if (enoughGem) cs.onTertiaryContainer else cs.onErrorContainer,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = cs.surfaceContainerHighest.copy(alpha = 0.45f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = AppStrings.get(R.string.str_shop_your_balance),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
                Text(
                    text = "${moneyCoinText}C • ${moneyGemText}G",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            }
        }

        if (!canBuy) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = cs.errorContainer.copy(alpha = 0.6f),
                contentColor = cs.onErrorContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = SolarIcons.LineDuotone.DangerCircle.imageVector,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text =
                            when {
                                !enoughCoin && !enoughGem -> AppStrings.get(R.string.str_shop_insufficient_both)
                                !enoughCoin -> AppStrings.get(R.string.str_shop_insufficient_coin)
                                else -> AppStrings.get(R.string.str_shop_insufficient_gem)
                            },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FilledTonalButton(
                onClick = hapticClick(onCancel),
                enabled = !busy,
                shape = CircleShape,
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Text(AppStrings.get(R.string.str_cancel), fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = hapticClick(onBuy),
                enabled = !busy && canBuy,
                shape = CircleShape,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = cs.primary,
                        contentColor = cs.onPrimary,
                    ),
                modifier = Modifier.weight(1.3f).height(48.dp),
            ) {
                if (busy) {
                    AppLoadingIndicator(modifier = Modifier.size(20.dp))
                } else {
                    Text(AppStrings.get(R.string.str_shop_buy_now), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ExchangeGemSheetContent(
    moneyCoin: Int,
    moneyCoinText: String,
    moneyGemText: String,
    busy: Boolean,
    onCancel: () -> Unit,
    onExchange: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val canExchange = moneyCoin >= COIN_TO_GEM_RATE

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
            shape = MaterialShapes.Cookie9Sided.toShape(),
            style = BadgeStyle.TERTIARY,
            size = 56.dp,
        ) {
            Icon(
                imageVector = SolarIcons.LineDuotone.TransferHorizontal.imageVector,
                contentDescription = null,
                modifier = Modifier.size(26.dp),
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = AppStrings.get(R.string.str_shop_exchange_gem),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = AppStrings.get(R.string.str_shop_exchange_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ShopCurrencyTile(
                icon = SolarIcons.LineDuotone.Star.imageVector,
                label = AppStrings.get(R.string.str_shop_coin_label),
                value = "${COIN_TO_GEM_RATE}C",
                containerColor =
                    if (canExchange) {
                        cs.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        cs.errorContainer.copy(alpha = 0.65f)
                    },
                contentColor = if (canExchange) cs.onPrimaryContainer else cs.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = SolarIcons.LineDuotone.ArrowRight.imageVector,
                contentDescription = null,
                tint = cs.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            ShopCurrencyTile(
                icon = SolarIcons.LineDuotone.Stars.imageVector,
                label = AppStrings.get(R.string.str_shop_gem_label),
                value = "1G",
                containerColor = cs.tertiaryContainer.copy(alpha = 0.55f),
                contentColor = cs.onTertiaryContainer,
                modifier = Modifier.weight(1f),
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = cs.surfaceContainerHighest.copy(alpha = 0.45f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = AppStrings.get(R.string.str_shop_your_balance),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
                Text(
                    text = "${moneyCoinText}C • ${moneyGemText}G",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            }
        }

        if (!canExchange) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = cs.errorContainer.copy(alpha = 0.6f),
                contentColor = cs.onErrorContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = SolarIcons.LineDuotone.DangerCircle.imageVector,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = AppStrings.get(R.string.str_shop_exchange_insufficient),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FilledTonalButton(
                onClick = hapticClick(onCancel),
                enabled = !busy,
                shape = CircleShape,
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Text(AppStrings.get(R.string.str_cancel), fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = hapticClick(onExchange),
                enabled = !busy && canExchange,
                shape = CircleShape,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = cs.primary,
                        contentColor = cs.onPrimary,
                    ),
                modifier = Modifier.weight(1.3f).height(48.dp),
            ) {
                if (busy) {
                    AppLoadingIndicator(modifier = Modifier.size(20.dp))
                } else {
                    Text(AppStrings.get(R.string.str_shop_exchange_now), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CoinTopUpSheetContent(
    packages: List<CoinPackage>,
    selectedId: String?,
    loading: Boolean,
    error: String?,
    paying: Boolean,
    onSelect: (String) -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onPay: (CoinPackage) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val platformContext = LocalPlatformContext.current
    val selectedPkg = remember(packages, selectedId) { packages.firstOrNull { it.id == selectedId } ?: packages.firstOrNull() }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ShapedIconBadge(
                shape = MaterialShapes.Cookie9Sided.toShape(),
                style = BadgeStyle.PRIMARY,
                size = 44.dp,
            ) {
                Icon(
                    imageVector = SolarIcons.LineDuotone.Star.imageVector,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = AppStrings.get(R.string.str_shop_buy_coin),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = AppStrings.get(R.string.str_shop_buy_coin_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        when {
            loading && packages.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AppLoadingIndicator(modifier = Modifier.size(32.dp))
                }
            }
            error != null && packages.isEmpty() -> {
                ErrorState(
                    message = error,
                    onRetry = onRetry,
                )
            }
            packages.isEmpty() -> {
                AnimatedEmptyState(
                    icon = SolarIcons.LineDuotone.Star.imageVector,
                    title = AppStrings.get(R.string.str_shop_coin_empty),
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(packages, key = { _, item -> item.id }) { index, pkg ->
                        val isSelected = pkg.id == selectedPkg?.id
                        val shape = groupedItemShape(index = index, count = packages.size)
                        Surface(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(shape)
                                    .clickable(enabled = !paying, onClick = hapticClick { onSelect(pkg.id) }),
                            shape = shape,
                            color =
                                if (isSelected) {
                                    cs.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    cs.surfaceContainerHighest.copy(alpha = 0.5f)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(cs.surfaceContainerHighest.copy(alpha = 0.65f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (pkg.image.isNotBlank()) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(platformContext).data(pkg.image).build(),
                                            contentDescription = pkg.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = SolarIcons.LineDuotone.Star.imageVector,
                                            contentDescription = null,
                                            tint = cs.primary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pkg.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (isSelected) cs.onPrimaryContainer else cs.onSurface,
                                    )
                                    if (pkg.description.isNotBlank()) {
                                        Text(
                                            text = pkg.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color =
                                                if (isSelected) {
                                                    cs.onPrimaryContainer.copy(alpha = 0.8f)
                                                } else {
                                                    cs.onSurfaceVariant
                                                },
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    if (pkg.strikePrice.isNotBlank()) {
                                        Text(
                                            text = pkg.strikePrice,
                                            style = MaterialTheme.typography.labelSmall,
                                            textDecoration = TextDecoration.LineThrough,
                                            color = cs.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                    if (pkg.price.isNotBlank()) {
                                        Text(
                                            text = pkg.price,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isSelected) cs.onPrimaryContainer else cs.primary,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = SolarIcons.LineDuotone.CheckCircle.imageVector,
                                        contentDescription = null,
                                        tint = cs.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FilledTonalButton(
                onClick = hapticClick(onCancel),
                enabled = !paying,
                shape = CircleShape,
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Text(AppStrings.get(R.string.str_cancel), fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = hapticClick { selectedPkg?.let(onPay) },
                enabled = !paying && selectedPkg != null,
                shape = CircleShape,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = cs.primary,
                        contentColor = cs.onPrimary,
                    ),
                modifier = Modifier.weight(1.3f).height(48.dp),
            ) {
                if (paying) {
                    AppLoadingIndicator(modifier = Modifier.size(20.dp))
                } else {
                    Text(AppStrings.get(R.string.str_shop_continue_pay), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PokemonShopPlaceholder() {
    val placeholder = defaultPlaceholder()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 104.dp),
        modifier = Modifier.fillMaxSize(),
        userScrollEnabled = false,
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
        item(span = { GridItemSpan(maxLineSpan) }) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(182.dp)
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(placeholder),
            )
        }
        items(12) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(142.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(placeholder),
            )
        }
    }
}
