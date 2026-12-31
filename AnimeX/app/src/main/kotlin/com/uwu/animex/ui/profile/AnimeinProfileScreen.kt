@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.profile

import com.uwu.animex.core.cache.UserDiskCache
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.History
import com.uwu.animex.data.model.AnimeinLoveUser
import com.uwu.animex.data.model.AnimeinMedal
import com.uwu.animex.data.model.AnimeinProfileGalleryItem
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserProfile
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.AppDropdownMenu
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogConfirmButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.DetailActionButton
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingGlassButton
import com.uwu.animex.ui.common.FloatingGlassMenuItem
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.ScrollEdgeButtons
import com.uwu.animex.ui.common.ShapedIconBadge
import com.uwu.animex.ui.common.SteadyAsyncImage
import com.uwu.animex.ui.common.UserAvatar
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.viewmodel.AnimeinProfileViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.boldduotone.MedalRibbonStar
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowRight
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.ClapperboardPlay
import io.github.wolfeleo2.solaricons.lineduotone.CupStar
import io.github.wolfeleo2.solaricons.lineduotone.Earth
import io.github.wolfeleo2.solaricons.lineduotone.Eye
import io.github.wolfeleo2.solaricons.lineduotone.Filter
import io.github.wolfeleo2.solaricons.lineduotone.Gallery
import io.github.wolfeleo2.solaricons.lineduotone.Gamepad
import io.github.wolfeleo2.solaricons.lineduotone.Heart
import io.github.wolfeleo2.solaricons.lineduotone.Letter
import io.github.wolfeleo2.solaricons.lineduotone.Lock
import io.github.wolfeleo2.solaricons.lineduotone.Logout2
import io.github.wolfeleo2.solaricons.lineduotone.Restart
import io.github.wolfeleo2.solaricons.lineduotone.SmileCircle
import io.github.wolfeleo2.solaricons.lineduotone.Star
import io.github.wolfeleo2.solaricons.lineduotone.StarShine
import io.github.wolfeleo2.solaricons.lineduotone.StarsMinimalistic
import io.github.wolfeleo2.solaricons.lineduotone.TagPrice
import io.github.wolfeleo2.solaricons.lineduotone.TrashBinTrash
import io.github.wolfeleo2.solaricons.lineduotone.UserRounded
import io.github.wolfeleo2.solaricons.lineduotone.UserCircle
import io.github.wolfeleo2.solaricons.lineduotone.UsersGroupRounded
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.squircle.squircleClip
import java.text.NumberFormat
import java.util.Locale
import io.github.wolfeleo2.solaricons.lineduotone.History as HistoryLine

internal const val LOAD_MORE_THRESHOLD_PX = 400

private enum class AccountDialog {
    USERNAME,
    EMAIL,
    PASSWORD,
}

@Composable
fun AnimeinProfileScreen(
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onOpenFavorites: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenCuplix: () -> Unit = {},
    onOpenWaifu: () -> Unit = {},
    onOpenGallery: () -> Unit = {},
    onOpenMedals: () -> Unit = {},
    onOpenLove: () -> Unit = {},
    onOpenBag: () -> Unit = {},
    onOpenBattle: () -> Unit = {},
    onOpenShop: () -> Unit = {},
    viewModel: AnimeinProfileViewModel = viewModel(),
) {
    val cs = MaterialTheme.colorScheme
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val loggedIn by viewModel.loggedIn.collectAsStateWithLifecycle()
    val user by viewModel.user.collectAsStateWithLifecycle()
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg -> snackbar.show(scope, msg) }
    }

    var confirmLogout by remember { mutableStateOf(false) }
    var activeDialog by remember { mutableStateOf<AccountDialog?>(null) }

    if (confirmLogout) {
        var logoutAllDevices by remember { mutableStateOf(false) }
        AppDialog(
            icon = SolarIcons.LineDuotone.Logout2.imageVector,
            onDismiss = { confirmLogout = false },
            title = AppStrings.get(R.string.str_log_out_of_animein),
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(AppStrings.get(R.string.str_animein_logout_desc))
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { logoutAllDevices = !logoutAllDevices }
                                .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        androidx.compose.material3.Checkbox(
                            checked = logoutAllDevices,
                            onCheckedChange = { logoutAllDevices = it },
                        )
                        Text(
                            text = AppStrings.get(R.string.str_log_out_all_devices),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            },
            confirmButton = {
                DialogDestructiveButton(
                    if (logoutAllDevices) {
                        AppStrings.get(R.string.str_log_out_all_devices)
                    } else {
                        AppStrings.get(R.string.str_log_out)
                    },
                ) {
                    confirmLogout = false
                    viewModel.logout(logoutAllDevices)
                }
            },
            dismissButton = { DialogCancelButton { confirmLogout = false } },
        )
    }

    when (activeDialog) {
        AccountDialog.USERNAME -> {
            SingleFieldDialog(
                icon = SolarIcons.LineDuotone.UserRounded.imageVector,
                title = AppStrings.get(R.string.str_change_username),
                initial = user?.username.orEmpty(),
                busy = ui.accountBusy,
                onDismiss = { if (!ui.accountBusy) activeDialog = null },
                onSubmit = { value ->
                    viewModel.updateUsername(value) { activeDialog = null }
                },
            )
        }
        AccountDialog.EMAIL -> {
            SingleFieldDialog(
                icon = SolarIcons.LineDuotone.Letter.imageVector,
                title = AppStrings.get(R.string.str_change_email),
                initial = user?.email.orEmpty(),
                keyboardType = KeyboardType.Email,
                busy = ui.accountBusy,
                onDismiss = { if (!ui.accountBusy) activeDialog = null },
                onSubmit = { value ->
                    viewModel.updateEmail(value) { activeDialog = null }
                },
            )
        }
        AccountDialog.PASSWORD -> {
            PasswordChangeDialog(
                busy = ui.accountBusy,
                onDismiss = { if (!ui.accountBusy) activeDialog = null },
                onSubmit = { oldPass, newPass ->
                    viewModel.updatePassword(oldPass, newPass) { activeDialog = null }
                },
            )
        }
        null -> Unit
    }

    ProfileScaffold(
        title = "Animein",
        onBack = onBack,
        snackbar = snackbar,
        trailingIcon = if (loggedIn) SolarIcons.LineDuotone.Logout2.imageVector else null,
        trailingDescription = AppStrings.get(R.string.str_log_out),
        trailingTint = cs.error,
        onTrailingClick = { confirmLogout = true },
        tabs = null,
        refreshing = ui.pullRefreshing,
        onRefresh = if (loggedIn) ({ viewModel.refresh(0) }) else null,
    ) {
        if (!loggedIn) {
            LoginPrompt(
                title = AppStrings.get(R.string.str_connect_animein),
                description = AppStrings.get(R.string.str_connect_animein_desc),
                buttonText = AppStrings.get(R.string.settings_animein_login),
                busy = false,
                onLogin = onLogin,
            )
        } else {
            val u = user
            ProfileContent(
                info =
                    ProfileInfo(
                        name = u?.username,
                        picture = u?.image,
                        email = u?.email,
                        joined = u?.dateJoin?.let(::formatAnimeinJoinDate),
                        badges =
                            u?.rankBattle?.takeIf { it > 0 }?.let { listOf("Rank #$it") }
                                ?: emptyList(),
                    ),
                tab = 0,
                scrollState = scrollState,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(28.dp)) {
                    AnimeinStatsSection(
                        user = u,
                        favoriteCount = if (ui.favLoaded) ui.favorites.size else null,
                        hasMoreFavorites = ui.favHasMore,
                    )
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        SectionTitle(AppStrings.get(R.string.str_profile_collection_activity))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            AccountActionRow(
                                index = 0,
                                count = 10,
                                icon = SolarIcons.LineDuotone.Heart.imageVector,
                                title = AppStrings.get(R.string.str_favorites),
                                subtitle = AppStrings.get(R.string.str_profile_favorites_subtitle),
                                onClick = onOpenFavorites,
                            )
                            AccountActionRow(
                                index = 1,
                                count = 10,
                                icon = SolarIcons.LineDuotone.HistoryLine.imageVector,
                                title = AppStrings.get(R.string.str_history),
                                subtitle = AppStrings.get(R.string.str_profile_history_subtitle),
                                onClick = onOpenHistory,
                            )
                            AccountActionRow(
                                index = 2,
                                count = 10,
                                icon = SolarIcons.LineDuotone.ClapperboardPlay.imageVector,
                                title = AppStrings.get(R.string.str_cuplix),
                                subtitle = AppStrings.get(R.string.str_profile_cuplix_subtitle),
                                onClick = onOpenCuplix,
                            )
                            AccountActionRow(
                                index = 3,
                                count = 10,
                                icon = SolarIcons.LineDuotone.Gamepad.imageVector,
                                title = AppStrings.get(R.string.str_profile_battle),
                                subtitle = AppStrings.get(R.string.str_profile_battle_subtitle),
                                onClick = onOpenBattle,
                            )
                            AccountActionRow(
                                index = 4,
                                count = 10,
                                icon = SolarIcons.LineDuotone.UserCircle.imageVector,
                                title = AppStrings.get(R.string.str_profile_bag),
                                subtitle = AppStrings.get(R.string.str_profile_bag_subtitle),
                                onClick = onOpenBag,
                            )
                            AccountActionRow(
                                index = 5,
                                count = 10,
                                icon = SolarIcons.LineDuotone.TagPrice.imageVector,
                                title = AppStrings.get(R.string.str_profile_shop),
                                subtitle = AppStrings.get(R.string.str_profile_shop_subtitle),
                                onClick = onOpenShop,
                            )
                            AccountActionRow(
                                index = 6,
                                count = 10,
                                icon = SolarIcons.LineDuotone.SmileCircle.imageVector,
                                title = AppStrings.get(R.string.str_waifu_collection),
                                subtitle = AppStrings.get(R.string.str_profile_waifu_subtitle),
                                onClick = onOpenWaifu,
                            )
                            AccountActionRow(
                                index = 7,
                                count = 10,
                                icon = SolarIcons.LineDuotone.Gallery.imageVector,
                                title = AppStrings.get(R.string.str_profile_gallery),
                                subtitle = AppStrings.get(R.string.str_profile_gallery_subtitle),
                                onClick = onOpenGallery,
                            )
                            AccountActionRow(
                                index = 8,
                                count = 10,
                                icon = SolarIcons.BoldDuotone.MedalRibbonStar.imageVector,
                                title = AppStrings.get(R.string.str_profile_medals),
                                subtitle = AppStrings.get(R.string.str_profile_medals_subtitle),
                                onClick = onOpenMedals,
                            )
                            AccountActionRow(
                                index = 9,
                                count = 10,
                                icon = SolarIcons.LineDuotone.UsersGroupRounded.imageVector,
                                title = AppStrings.get(R.string.str_profile_love_list),
                                subtitle = AppStrings.get(R.string.str_profile_love_list_subtitle),
                                onClick = onOpenLove,
                            )
                        }
                    }
                    AnimeinAccountSettingsSection(
                        user = u,
                        shareBusy = ui.shareBusy,
                        onEditUsername = { activeDialog = AccountDialog.USERNAME },
                        onEditEmail = { activeDialog = AccountDialog.EMAIL },
                        onEditPassword = { activeDialog = AccountDialog.PASSWORD },
                        onToggleShareFavorites = { next -> viewModel.setFavoriteShare(next) },
                    )
                }
            }
        }
    }
}

@Composable
fun AnimeinFavoritesScreen(
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    viewModel: AnimeinProfileViewModel = viewModel(),
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val artworkOverrides by viewModel.artworkOverrides.collectAsStateWithLifecycle()
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg -> snackbar.show(scope, msg) }
    }

    LaunchedEffect(ui.favHasMore, ui.favLoading, ui.favLoadingMore, scrollState) {
        if (!ui.favHasMore || ui.favLoading || ui.favLoadingMore) return@LaunchedEffect
        snapshotFlow {
            scrollState.maxValue > 0 && scrollState.value >= scrollState.maxValue - LOAD_MORE_THRESHOLD_PX
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd) viewModel.loadMoreFavorites()
        }
    }

    ProfileScaffold(
        title = AppStrings.get(R.string.str_favorites),
        onBack = onBack,
        snackbar = snackbar,
        tabs = null,
        refreshing = ui.pullRefreshing,
        onRefresh = { viewModel.refresh(1) },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(top = LocalTopInset.current + 16.dp, bottom = LocalBottomInset.current + 16.dp),
        ) {
            AnimeinMovieListSection(
                items = ui.favorites,
                artworkOverrides = artworkOverrides,
                loading = ui.favLoading,
                loaded = ui.favLoaded,
                error = ui.favError,
                loadingMore = ui.favLoadingMore,
                emptyIcon = SolarIcons.LineDuotone.Heart.imageVector,
                emptyTitle = AppStrings.get(R.string.str_no_animein_favorites),
                emptyDescription = AppStrings.get(R.string.str_no_animein_favorites_desc),
                errorMessage = AppStrings.get(R.string.str_failed_to_load_animein_favorites),
                onRetry = { viewModel.retryFavorites() },
                onOpenDetail = onOpenDetail,
            )
        }
    }
}

@Composable
fun AnimeinHistoryScreen(
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onPlay: (String, String, String?, String?) -> Unit,
    viewModel: AnimeinProfileViewModel = viewModel(),
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val artworkOverrides by viewModel.artworkOverrides.collectAsStateWithLifecycle()
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.onTabSelected(2)
        viewModel.messages.collect { msg -> snackbar.show(scope, msg) }
    }

    ProfileScaffold(
        title = AppStrings.get(R.string.str_history),
        onBack = onBack,
        snackbar = snackbar,
        tabs = null,
        refreshing = ui.pullRefreshing,
        onRefresh = { viewModel.refresh(2) },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(top = LocalTopInset.current + 16.dp, bottom = LocalBottomInset.current + 16.dp),
        ) {
            AnimeinHistoryListSection(
                items = ui.history,
                movies = ui.historyMovies,
                aniZipMap = ui.historyAniZip,
                artworkOverrides = artworkOverrides,
                loading = ui.histLoading,
                loaded = ui.histLoaded,
                error = ui.histError,
                removingIds = ui.removingHistoryIds,
                onRetry = { viewModel.retryHistory() },
                onOpenMovie = onOpenDetail,
                onOpenItem = { item ->
                    val epId = item.id?.takeIf { it.isNotBlank() }
                    val movieId = item.id_movie?.takeIf { it.isNotBlank() }
                    if (epId != null) {
                        val epIdx = item.index?.takeIf { it.isNotBlank() }
                        val movieTitle = item.movie?.takeIf { it.isNotBlank() }
                        val fullTitle =
                            when {
                                movieTitle != null && epIdx != null -> "$movieTitle - Ep $epIdx"
                                movieTitle != null -> movieTitle
                                else -> item.title.orEmpty()
                            }
                        if (movieId != null) {
                            History.stage(
                                Movie(id = movieId, title = movieTitle, image_poster = item.image),
                                epIdx,
                                epId,
                            )
                        }
                        onPlay(epId, fullTitle, movieId, epIdx)
                    } else if (movieId != null) {
                        onOpenDetail(movieId)
                    }
                },
                onRemoveItem = { item -> viewModel.removeHistoryItem(item) },
            )
        }
    }
}

@Composable
fun AnimeinMyCuplixScreen(
    onBack: () -> Unit,
    onPlayCuplix: (Cuplix) -> Unit,
    viewModel: AnimeinProfileViewModel = viewModel(),
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var deleteCuplixTarget by remember { mutableStateOf<Cuplix?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.onTabSelected(3)
        viewModel.messages.collect { msg -> snackbar.show(scope, msg) }
    }

    LaunchedEffect(ui.myCuplixHasMore, ui.myCuplixLoading, ui.myCuplixLoadingMore, scrollState) {
        if (!ui.myCuplixHasMore || ui.myCuplixLoading || ui.myCuplixLoadingMore) return@LaunchedEffect
        snapshotFlow {
            scrollState.maxValue > 0 && scrollState.value >= scrollState.maxValue - LOAD_MORE_THRESHOLD_PX
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd) viewModel.loadMoreMyCuplix()
        }
    }

    deleteCuplixTarget?.let { target ->
        val clipId = target.id.orEmpty()
        val busy = clipId in ui.deletingCuplixIds
        AppDialog(
            icon = SolarIcons.LineDuotone.TrashBinTrash.imageVector,
            onDismiss = { if (!busy) deleteCuplixTarget = null },
            title = AppStrings.get(R.string.str_delete_cuplix_confirm),
            text = { Text(AppStrings.get(R.string.str_this_action_cannot_be_undone)) },
            confirmButton = {
                DialogDestructiveButton(AppStrings.get(R.string.action_delete)) {
                    viewModel.deleteMyCuplix(clipId) { deleteCuplixTarget = null }
                }
            },
            dismissButton = { DialogCancelButton { if (!busy) deleteCuplixTarget = null } },
        )
    }

    ProfileScaffold(
        title = AppStrings.get(R.string.str_cuplix),
        onBack = onBack,
        snackbar = snackbar,
        tabs = null,
        refreshing = ui.pullRefreshing,
        onRefresh = { viewModel.refresh(3) },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(top = LocalTopInset.current + 16.dp, bottom = LocalBottomInset.current + 16.dp),
        ) {
            AnimeinMyCuplixSection(
                items = ui.myCuplix,
                loading = ui.myCuplixLoading,
                loaded = ui.myCuplixLoaded,
                loadingMore = ui.myCuplixLoadingMore,
                error = ui.myCuplixError,
                deletingIds = ui.deletingCuplixIds,
                onRetry = { viewModel.retryMyCuplix() },
                onPlay = onPlayCuplix,
                onDelete = { clip -> deleteCuplixTarget = clip },
            )
        }
    }
}

@Composable
private fun AnimeinStatsSection(
    user: UserProfile?,
    favoriteCount: Int?,
    hasMoreFavorites: Boolean,
) {
    val cs = MaterialTheme.colorScheme
    val favValue =
        when {
            favoriteCount == null -> "0"
            hasMoreFavorites -> "${formatCount(favoriteCount.toLong())}+"
            else -> formatCount(favoriteCount.toLong())
        }

    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HighlightTile(
                SolarIcons.LineDuotone.Heart.imageVector,
                favValue,
                AppStrings.get(R.string.str_favorites),
                cs.primaryContainer,
                cs.onPrimaryContainer,
                BentoTileShape,
                Modifier.weight(1f).fillMaxHeight(),
            )
            HighlightTile(
                SolarIcons.LineDuotone.Eye.imageVector,
                formatCount(user?.views ?: 0L),
                AppStrings.get(R.string.str_profile_views),
                cs.secondaryContainer,
                cs.onSecondaryContainer,
                BentoTileShape,
                Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HighlightTile(
                SolarIcons.LineDuotone.StarsMinimalistic.imageVector,
                formatCount(user?.likes ?: 0L),
                AppStrings.get(R.string.str_profile_likes),
                cs.tertiaryContainer,
                cs.onTertiaryContainer,
                BentoTileShape,
                Modifier.weight(1f).fillMaxHeight(),
            )
            HighlightTile(
                SolarIcons.LineDuotone.CupStar.imageVector,
                formatCount(user?.contribs ?: 0L),
                AppStrings.get(R.string.str_profile_contribs),
                cs.primaryContainer,
                cs.onPrimaryContainer,
                BentoTileShape,
                Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HighlightTile(
                SolarIcons.LineDuotone.TagPrice.imageVector,
                formatCount(user?.moneyCoin ?: 0L),
                AppStrings.get(R.string.str_profile_coin),
                cs.secondaryContainer,
                cs.onSecondaryContainer,
                BentoTileShape,
                Modifier.weight(1f).fillMaxHeight(),
            )
            HighlightTile(
                SolarIcons.LineDuotone.StarShine.imageVector,
                formatCount(user?.moneyGem ?: 0L),
                AppStrings.get(R.string.str_profile_gem),
                cs.tertiaryContainer,
                cs.onTertiaryContainer,
                BentoTileShape,
                Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun AnimeinAccountSettingsSection(
    user: UserProfile?,
    shareBusy: Boolean,
    onEditUsername: () -> Unit,
    onEditEmail: () -> Unit,
    onEditPassword: () -> Unit,
    onToggleShareFavorites: (Boolean) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 16.dp)) {
        SectionTitle(AppStrings.get(R.string.str_animein_account_settings))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AccountActionRow(
                index = 0,
                count = 4,
                icon = SolarIcons.LineDuotone.UserRounded.imageVector,
                title = AppStrings.get(R.string.str_change_username),
                subtitle = user?.username.orEmpty().ifBlank { "—" },
                onClick = onEditUsername,
            )
            AccountActionRow(
                index = 1,
                count = 4,
                icon = SolarIcons.LineDuotone.Letter.imageVector,
                title = AppStrings.get(R.string.str_change_email),
                subtitle = user?.email.orEmpty().ifBlank { "—" },
                onClick = onEditEmail,
            )
            AccountActionRow(
                index = 2,
                count = 4,
                icon = SolarIcons.LineDuotone.Lock.imageVector,
                title = AppStrings.get(R.string.str_change_password),
                subtitle = AppStrings.get(R.string.str_change_password_subtitle),
                onClick = onEditPassword,
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .hapticClick(enabled = !shareBusy) {
                        onToggleShareFavorites(!(user?.shareFavorites == true))
                    }.clip(groupedShape(3, 4))
                    .cardBackground()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ShapedIconBadge(icon = SolarIcons.LineDuotone.Earth.imageVector)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        AppStrings.get(R.string.str_share_favorites),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                    )
                    Text(
                        AppStrings.get(R.string.str_share_favorites_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = user?.shareFavorites == true,
                    enabled = !shareBusy,
                    onCheckedChange = onToggleShareFavorites,
                )
            }
        }
    }
}

@Composable
internal fun AccountActionRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .hapticClick(onClick = onClick)
            .clip(groupedShape(index, count))
            .cardBackground()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ShapedIconBadge(icon = icon)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }
        Icon(
            SolarIcons.LineDuotone.AltArrowRight.imageVector,
            contentDescription = null,
            tint = cs.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SingleFieldDialog(
    icon: ImageVector,
    title: String,
    initial: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    val state = rememberTextFieldState(initialText = initial)
    AppDialog(
        icon = icon,
        onDismiss = onDismiss,
        title = title,
        text = {
            OutlinedTextField(
                state = state,
                lineLimits = TextFieldLineLimits.SingleLine,
                enabled = !busy,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            DialogConfirmButton(
                label = AppStrings.get(R.string.str_save),
                enabled =
                    !busy &&
                        state.text
                            .toString()
                            .trim()
                            .isNotEmpty(),
                onClick = { onSubmit(state.text.toString().trim()) },
            )
        },
        dismissButton = { DialogCancelButton(onClick = onDismiss) },
    )
}

@Composable
private fun PasswordChangeDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (oldPassword: String, newPassword: String) -> Unit,
) {
    val oldPass = rememberTextFieldState()
    val newPass = rememberTextFieldState()
    AppDialog(
        icon = SolarIcons.LineDuotone.Lock.imageVector,
        onDismiss = onDismiss,
        title = AppStrings.get(R.string.str_change_password),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedSecureTextField(
                    state = oldPass,
                    label = { Text(AppStrings.get(R.string.str_current_password)) },
                    enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedSecureTextField(
                    state = newPass,
                    label = { Text(AppStrings.get(R.string.str_new_password)) },
                    enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            DialogConfirmButton(
                label = AppStrings.get(R.string.str_save),
                enabled = !busy && oldPass.text.isNotEmpty() && newPass.text.isNotEmpty(),
                onClick = { onSubmit(oldPass.text.toString(), newPass.text.toString()) },
            )
        },
        dismissButton = { DialogCancelButton(onClick = onDismiss) },
    )
}

internal fun formatCount(value: Long): String =
    runCatching { NumberFormat.getIntegerInstance(Locale.getDefault()).format(value) }
        .getOrDefault(value.toString())

internal fun formatAnimeinJoinDate(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return trimmed
    val patterns = listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd", "dd-MM-yyyy")
    for (p in patterns) {
        val parsed = prettyDate(trimmed, p, "MMM d, yyyy")
        if (parsed != trimmed) return parsed
    }
    return trimmed
}

@Composable
fun ProfileGalleryScreen(
    userId: String = "",
    username: String = "",
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()
    val scope = rememberCoroutineScope()
    val resolvedTargetId = userId.ifBlank { UserSession.userId().orEmpty() }
    val screenTitle =
        if (username.isNotBlank()) {
            "${AppStrings.get(R.string.str_profile_gallery)} \u2022 $username"
        } else {
            AppStrings.get(R.string.str_profile_gallery)
        }

    val cacheKey = "${UserSession.userId().orEmpty().ifBlank { "0" }}:$resolvedTargetId"
    val initialItems =
        remember(cacheKey) {
            if (resolvedTargetId.isBlank()) null else UserDiskCache.peekProfileGallery(cacheKey)
        }
    var loading by remember(resolvedTargetId) { mutableStateOf(initialItems == null) }
    var refreshing by remember(resolvedTargetId) { mutableStateOf(false) }
    var error by remember(resolvedTargetId) { mutableStateOf<String?>(null) }
    var items by remember(resolvedTargetId) { mutableStateOf(initialItems ?: emptyList()) }
    var filterTab by remember(resolvedTargetId) { mutableIntStateOf(0) } // 0=All, 1=Posters, 2=Covers
    var filterMenuOpen by remember { mutableStateOf(false) }

    fun load(isPullRefresh: Boolean) {
        if (resolvedTargetId.isBlank()) {
            loading = false
            refreshing = false
            items = emptyList()
            return
        }
        if (isPullRefresh) {
            refreshing = true
        } else if (items.isEmpty()) {
            loading = true
        }
        error = null
        scope.launch {
            if (!isPullRefresh && items.isEmpty()) {
                UserDiskCache.readStaleProfileGallery(cacheKey)?.takeIf { it.isNotEmpty() }?.let { stale ->
                    items = stale
                    loading = false
                }
            }
            runSuspendCatching { UserApi.profileGallery(resolvedTargetId, forceRefresh = isPullRefresh) }
                .onSuccess { items = it }
                .onFailure { error = it.message }
            loading = false
            refreshing = false
        }
    }

    LaunchedEffect(resolvedTargetId) { load(isPullRefresh = false) }

    val filtered =
        remember(items, filterTab) {
            when (filterTab) {
                1 -> items.filter { it.type == "poster" }
                2 -> items.filter { it.type == "cover" }
                else -> items
            }
        }

    val filterOptions =
        listOf(
            0 to AppStrings.get(R.string.str_gallery_all),
            1 to AppStrings.get(R.string.str_gallery_posters),
            2 to AppStrings.get(R.string.str_gallery_covers),
        )

    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        screenTitle,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingButton = {
                    Box {
                        FloatingGlassButton(
                            contentDescription = "Filter",
                            onClick = hapticClick { filterMenuOpen = true },
                            backdrop = backdrop,
                            size = 56.dp,
                        ) {
                            Icon(
                                imageVector = SolarIcons.LineDuotone.Filter.imageVector,
                                contentDescription = null,
                                tint = if (filterTab != 0) cs.primary else cs.onSurface,
                            )
                        }
                        AppDropdownMenu(
                            expanded = filterMenuOpen,
                            onDismissRequest = { filterMenuOpen = false },
                        ) {
                            filterOptions.forEach { (index, label) ->
                                val selected = filterTab == index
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
                                        filterMenuOpen = false
                                        filterTab = index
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
            ExpressivePullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { load(isPullRefresh = true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    loading && items.isEmpty() -> {
                        AnimeinGalleryPlaceholder()
                    }
                    error != null && items.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ErrorState(
                                message = error ?: AppStrings.get(R.string.str_server_returned_error),
                                onRetry = { load(isPullRefresh = false) },
                            )
                        }
                    }
                    filtered.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AnimatedEmptyState(
                                icon = SolarIcons.LineDuotone.Gallery.imageVector,
                                title = AppStrings.get(R.string.str_profile_gallery_empty),
                            )
                        }
                    }
                    else -> {
                        val gridState = rememberLazyGridState()
                        Box(Modifier.fillMaxSize()) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                state = gridState,
                                modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                                contentPadding =
                                    PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = LocalTopInset.current + 16.dp,
                                        bottom = LocalBottomInset.current + 16.dp,
                                    ),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(filtered, key = { "${it.type}:${it.id}" }) { item ->
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(if (item.type == "cover") 16f / 10f else 0.72f)
                                            .squircleClip(18.dp)
                                            .background(cs.surfaceContainerHigh)
                                            .hapticClick {
                                                if (item.movieId.isNotBlank()) {
                                                    onOpenDetail(item.movieId)
                                                }
                                            },
                                    ) {
                                        SteadyAsyncImage(
                                            url = item.image,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        if (item.adminChoice) {
                                            Surface(
                                                color = cs.primary,
                                                shape = CircleShape,
                                                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                                            ) {
                                                Icon(
                                                    SolarIcons.LineDuotone.Star.imageVector,
                                                    contentDescription = null,
                                                    tint = cs.onPrimary,
                                                    modifier = Modifier.padding(4.dp).size(12.dp),
                                                )
                                            }
                                        }
                                        if (item.point > 0) {
                                            Surface(
                                                color = cs.surface.copy(alpha = 0.82f),
                                                shape = CircleShape,
                                                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                                            ) {
                                                Text(
                                                    "${item.point} pts",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = cs.onSurface,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            ScrollEdgeButtons(
                                gridState = gridState,
                                bottomPadding = 16.dp + LocalBottomInset.current,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileMedalsScreen(
    userId: String = "",
    username: String = "",
    onBack: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()
    val scope = rememberCoroutineScope()
    val myId = UserSession.userId().orEmpty()
    val isSelf = userId.isBlank() || userId == myId
    val screenTitle =
        if (!isSelf && username.isNotBlank()) {
            "${AppStrings.get(R.string.str_profile_medals)} \u2022 $username"
        } else {
            AppStrings.get(R.string.str_profile_medals)
        }

    val cacheKey =
        if (isSelf) {
            "self:${myId.ifBlank { "0" }}"
        } else {
            "other:${myId.ifBlank { "0" }}:${userId.trim()}"
        }
    val initialMedals = remember(cacheKey) { UserDiskCache.peekMedals(cacheKey) }
    val snackbar = remember { SnackbarHostState() }
    var loading by remember(userId) { mutableStateOf(initialMedals == null) }
    var refreshing by remember(userId) { mutableStateOf(false) }
    var calculating by remember(userId) { mutableStateOf(false) }
    var error by remember(userId) { mutableStateOf<String?>(null) }
    var medals by remember(userId) { mutableStateOf(initialMedals ?: emptyList()) }

    fun load(
        isPullRefresh: Boolean,
        forceRefresh: Boolean = isPullRefresh,
    ) {
        if (isPullRefresh) {
            refreshing = true
        } else if (medals.isEmpty()) {
            loading = true
        }
        error = null
        scope.launch {
            if (!forceRefresh && medals.isEmpty()) {
                UserDiskCache.readStaleMedals(cacheKey)?.takeIf { it.isNotEmpty() }?.let { stale ->
                    medals = stale
                    loading = false
                }
            }
            runSuspendCatching {
                if (isSelf) {
                    UserApi.myMedals(forceRefresh = forceRefresh)
                } else {
                    UserApi.otherProfileMedals(userId, forceRefresh = forceRefresh)
                }
            }.onSuccess { medals = it }
                .onFailure { error = it.message }
            loading = false
            refreshing = false
        }
    }

    LaunchedEffect(userId) { load(isPullRefresh = false) }

    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        screenTitle,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    if (isSelf && UserSession.isLoggedIn()) {
                        DetailActionButton(
                            enabled = !calculating,
                            onClick =
                                hapticClick {
                                    if (calculating) return@hapticClick
                                    calculating = true
                                    scope.launch {
                                        runSuspendCatching { UserApi.calculateMedals() }
                                            .onSuccess { msg ->
                                                snackbar.show(
                                                    scope,
                                                    msg?.takeIf { it.isNotBlank() }
                                                        ?: AppStrings.get(R.string.str_profile_medals_recalculated),
                                                )
                                                load(isPullRefresh = false, forceRefresh = true)
                                            }.onFailure { err ->
                                                snackbar.show(
                                                    scope,
                                                    err.message ?: AppStrings.get(R.string.str_server_returned_error),
                                                )
                                            }
                                        calculating = false
                                    }
                                },
                        ) {
                            Icon(
                                SolarIcons.LineDuotone.Restart.imageVector,
                                contentDescription = AppStrings.get(R.string.str_profile_medals_recalculate),
                                tint = cs.onSurface,
                            )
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
                onRefresh = { load(isPullRefresh = true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    loading && medals.isEmpty() -> {
                        AnimeinMedalsPlaceholder()
                    }
                    error != null && medals.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ErrorState(
                                message = error ?: AppStrings.get(R.string.str_server_returned_error),
                                onRetry = { load(isPullRefresh = false) },
                            )
                        }
                    }
                    medals.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AnimatedEmptyState(
                                icon = SolarIcons.BoldDuotone.MedalRibbonStar.imageVector,
                                title = AppStrings.get(R.string.str_profile_medals_empty),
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
                                itemsIndexed(medals, key = { i, m -> "${m.id}:$i" }) { index, medal ->
                                    val shape = groupedItemShape(index, medals.size)
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(shape)
                                            .cardBackground()
                                            .alpha(if (medal.active) 1f else 0.58f)
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(
                                            Modifier
                                                .size(44.dp)
                                                .clip(MaterialShapes.Cookie9Sided.toShape())
                                                .background(
                                                    if (medal.active) {
                                                        cs.primaryContainer
                                                    } else {
                                                        cs.surfaceContainerHighest
                                                    },
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (!medal.image.isNullOrBlank()) {
                                                SteadyAsyncImage(
                                                    url = medal.image,
                                                    contentDescription = medal.name,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            } else {
                                                Icon(
                                                    SolarIcons.BoldDuotone.MedalRibbonStar.imageVector,
                                                    contentDescription = null,
                                                    tint = if (medal.active) cs.onPrimaryContainer else cs.onSurfaceVariant,
                                                    modifier = Modifier.size(22.dp),
                                                )
                                            }
                                        }
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                medal.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = cs.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (medal.desc.isNotBlank()) {
                                                Text(
                                                    medal.desc,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = cs.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            if (medal.progress.isNotBlank()) {
                                                Text(
                                                    medal.progress,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = cs.primary,
                                                )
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
}

@Composable
fun ProfileLoveScreen(
    onBack: () -> Unit,
    onOpenUser: (userId: String, username: String?, avatar: String?) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) } // 0=lopers (who loved me), 1=loping (who I loved)
    var filterMenuOpen by remember { mutableStateOf(false) }
    val myId = UserSession.userId().orEmpty().ifBlank { "0" }
    fun loveCacheKey(
        targetTab: Int,
        pageIndex: Int = 0,
    ): String = "$myId:${if (targetTab == 1) "loping" else "lopers"}:$pageIndex"

    val initialUsers = remember(myId, tab) { UserDiskCache.peekLoveUsers(loveCacheKey(tab)) }
    var loading by remember { mutableStateOf(initialUsers == null) }
    var refreshing by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(!initialUsers.isNullOrEmpty()) }
    var page by remember { mutableIntStateOf(0) }
    var requestToken by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var users by remember { mutableStateOf(initialUsers ?: emptyList()) }

    fun load(
        targetTab: Int,
        isPullRefresh: Boolean,
    ) {
        val token = ++requestToken
        val key = loveCacheKey(targetTab)
        val cachedMem = if (isPullRefresh) null else UserDiskCache.peekLoveUsers(key)
        if (cachedMem != null) {
            users = cachedMem
            page = 0
            hasMore = cachedMem.isNotEmpty()
            loading = false
        } else if (isPullRefresh) {
            refreshing = true
        } else {
            users = emptyList()
            loading = true
        }
        loadingMore = false
        error = null
        scope.launch {
            if (!isPullRefresh && cachedMem == null) {
                UserDiskCache.readStaleLoveUsers(key)?.takeIf { it.isNotEmpty() }?.let { stale ->
                    if (token == requestToken) {
                        users = stale
                        page = 0
                        hasMore = true
                        loading = false
                    }
                }
            }
            runSuspendCatching { UserApi.loveUsers(loping = targetTab == 1, page = 0, forceRefresh = isPullRefresh) }
                .onSuccess { fetched ->
                    if (token != requestToken) return@onSuccess
                    users = fetched
                    page = 0
                    hasMore = fetched.isNotEmpty()
                }.onFailure {
                    if (token != requestToken) return@onFailure
                    error = it.message
                }
            if (token == requestToken) {
                loading = false
                refreshing = false
            }
        }
    }

    fun loadMore(targetTab: Int) {
        if (loading || refreshing || loadingMore || !hasMore) return
        val token = requestToken
        val nextPage = page + 1
        loadingMore = true
        scope.launch {
            runSuspendCatching { UserApi.loveUsers(loping = targetTab == 1, page = nextPage) }
                .onSuccess { fetched ->
                    if (token != requestToken) return@onSuccess
                    val seen = users.mapTo(HashSet()) { it.userId.ifBlank { it.id } }
                    val fresh = fetched.filter { u -> seen.add(u.userId.ifBlank { u.id }) }
                    if (fresh.isEmpty()) {
                        hasMore = false
                    } else {
                        users = users + fresh
                        page = nextPage
                        hasMore = true
                    }
                }.onFailure {
                    if (token != requestToken) return@onFailure
                    hasMore = false
                }
            if (token == requestToken) {
                loadingMore = false
            }
        }
    }

    LaunchedEffect(tab) { load(tab, isPullRefresh = false) }

    val tabOptions =
        listOf(
            0 to AppStrings.get(R.string.str_profile_love_received),
            1 to AppStrings.get(R.string.str_profile_love_given),
        )

    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        AppStrings.get(R.string.str_profile_love_list),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingButton = {
                    Box {
                        FloatingGlassButton(
                            contentDescription = "Filter",
                            onClick = hapticClick { filterMenuOpen = true },
                            backdrop = backdrop,
                            size = 56.dp,
                        ) {
                            Icon(
                                imageVector = SolarIcons.LineDuotone.Filter.imageVector,
                                contentDescription = null,
                                tint = if (tab != 0) cs.primary else cs.onSurface,
                            )
                        }
                        AppDropdownMenu(
                            expanded = filterMenuOpen,
                            onDismissRequest = { filterMenuOpen = false },
                        ) {
                            tabOptions.forEach { (index, label) ->
                                val selected = tab == index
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
                                        filterMenuOpen = false
                                        tab = index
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
            ExpressivePullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { load(tab, isPullRefresh = true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    loading && users.isEmpty() -> {
                        AnimeinLoveListPlaceholder()
                    }
                    error != null && users.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ErrorState(
                                message = error ?: AppStrings.get(R.string.str_server_returned_error),
                                onRetry = { load(tab, isPullRefresh = false) },
                            )
                        }
                    }
                    users.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AnimatedEmptyState(
                                icon = SolarIcons.LineDuotone.Heart.imageVector,
                                title = AppStrings.get(R.string.str_profile_love_empty),
                            )
                        }
                    }
                    else -> {
                        val listState = rememberLazyListState()
                        val shouldLoadMore by remember {
                            derivedStateOf {
                                val info = listState.layoutInfo
                                val total = info.totalItemsCount
                                if (total == 0) return@derivedStateOf false
                                val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                                lastVisible >= total - 4
                            }
                        }
                        LaunchedEffect(shouldLoadMore, hasMore, loadingMore, users.size, tab) {
                            if (shouldLoadMore && hasMore && !loadingMore) {
                                loadMore(tab)
                            }
                        }
                        val totalItems = users.size + if (loadingMore) 2 else 0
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
                                itemsIndexed(users, key = { i, u -> "${u.userId}:$i" }) { index, user ->
                                    val shape = groupedItemShape(index, totalItems)
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(shape)
                                            .cardBackground()
                                            .hapticClick {
                                                if (user.userId.isNotBlank()) {
                                                    onOpenUser(user.userId, user.username, user.avatar)
                                                }
                                            }.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        UserAvatar(
                                            username = user.username,
                                            size = 40.dp,
                                            pokemon = user.avatar,
                                        )
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                user.username,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = cs.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val meta =
                                                buildList {
                                                    if (!user.rank.isNullOrBlank()) add("Rank #${user.rank}")
                                                    if (user.likes > 0L) add("${formatCount(user.likes)} love")
                                                    if (user.views > 0L) add("${formatCount(user.views)} views")
                                                }.joinToString(" \u2022 ")
                                            if (meta.isNotBlank()) {
                                                Text(
                                                    meta,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = cs.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                                if (loadingMore) {
                                    items(2, key = { "love-load-more-$it" }) { idx ->
                                        AnimeinLoveListPlaceholderRow(
                                            shape = groupedItemShape(users.size + idx, totalItems),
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
}

@Composable
private fun AnimeinGalleryPlaceholder(count: Int = 6) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        userScrollEnabled = false,
        contentPadding =
            PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = LocalTopInset.current + 16.dp,
                bottom = LocalBottomInset.current + 16.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(count) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.72f)
                    .squircleClip(18.dp)
                    .defaultPlaceholder(),
            )
        }
    }
}

@Composable
private fun AnimeinMedalsPlaceholder(count: Int = 6) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        userScrollEnabled = false,
        contentPadding =
            PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = LocalTopInset.current + 16.dp,
                bottom = LocalBottomInset.current + 16.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(count) { index ->
            val shape = groupedItemShape(index, count)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .cardBackground()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(44.dp).clip(MaterialShapes.Cookie9Sided.toShape()).defaultPlaceholder())
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Placeholder medal",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.fillMaxWidth(0.55f).defaultPlaceholder(),
                        maxLines = 1,
                    )
                    Text(
                        "Placeholder description",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth(0.82f).defaultPlaceholder(),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimeinLoveListPlaceholder(count: Int = 6) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        userScrollEnabled = false,
        contentPadding =
            PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = LocalTopInset.current + 16.dp,
                bottom = LocalBottomInset.current + 16.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(count) { index ->
            AnimeinLoveListPlaceholderRow(shape = groupedItemShape(index, count))
        }
    }
}

@Composable
private fun AnimeinLoveListPlaceholderRow(shape: Shape) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .cardBackground()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).defaultPlaceholder())
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Placeholder user",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.fillMaxWidth(0.48f).defaultPlaceholder(),
                maxLines = 1,
            )
            Text(
                "Rank #1 • 100 love",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth(0.64f).defaultPlaceholder(),
                maxLines = 1,
            )
        }
    }
}
