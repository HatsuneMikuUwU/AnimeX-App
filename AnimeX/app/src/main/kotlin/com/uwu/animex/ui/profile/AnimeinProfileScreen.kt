@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.History
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.user.UserProfile
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogConfirmButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.ShapedIconBadge
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.viewmodel.AnimeinProfileViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowRight
import io.github.wolfeleo2.solaricons.lineduotone.ClapperboardPlay
import io.github.wolfeleo2.solaricons.lineduotone.CupStar
import io.github.wolfeleo2.solaricons.lineduotone.Earth
import io.github.wolfeleo2.solaricons.lineduotone.Eye
import io.github.wolfeleo2.solaricons.boldduotone.MedalRibbonStar
import io.github.wolfeleo2.solaricons.lineduotone.Gallery
import io.github.wolfeleo2.solaricons.lineduotone.UsersGroupRounded
import io.github.wolfeleo2.solaricons.lineduotone.Heart
import io.github.wolfeleo2.solaricons.lineduotone.Letter
import io.github.wolfeleo2.solaricons.lineduotone.Lock
import io.github.wolfeleo2.solaricons.lineduotone.Logout2
import io.github.wolfeleo2.solaricons.lineduotone.SmileCircle
import io.github.wolfeleo2.solaricons.lineduotone.StarsMinimalistic
import io.github.wolfeleo2.solaricons.lineduotone.TrashBinTrash
import io.github.wolfeleo2.solaricons.lineduotone.UserRounded
import kotlinx.coroutines.flow.distinctUntilChanged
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
                                count = 7,
                                icon = SolarIcons.LineDuotone.Heart.imageVector,
                                title = AppStrings.get(R.string.str_favorites),
                                subtitle = AppStrings.get(R.string.str_profile_favorites_subtitle),
                                onClick = onOpenFavorites,
                            )
                            AccountActionRow(
                                index = 1,
                                count = 7,
                                icon = SolarIcons.LineDuotone.HistoryLine.imageVector,
                                title = AppStrings.get(R.string.str_history),
                                subtitle = AppStrings.get(R.string.str_profile_history_subtitle),
                                onClick = onOpenHistory,
                            )
                            AccountActionRow(
                                index = 2,
                                count = 7,
                                icon = SolarIcons.LineDuotone.ClapperboardPlay.imageVector,
                                title = AppStrings.get(R.string.str_cuplix),
                                subtitle = AppStrings.get(R.string.str_profile_cuplix_subtitle),
                                onClick = onOpenCuplix,
                            )
                            AccountActionRow(
                                index = 3,
                                count = 7,
                                icon = SolarIcons.LineDuotone.SmileCircle.imageVector,
                                title = AppStrings.get(R.string.str_waifu_collection),
                                subtitle = AppStrings.get(R.string.str_profile_waifu_subtitle),
                                onClick = onOpenWaifu,
                            )
                            AccountActionRow(
                                index = 4,
                                count = 7,
                                icon = SolarIcons.LineDuotone.Gallery.imageVector,
                                title = AppStrings.get(R.string.str_profile_gallery),
                                subtitle = AppStrings.get(R.string.str_profile_gallery_subtitle),
                                onClick = onOpenGallery,
                            )
                            AccountActionRow(
                                index = 5,
                                count = 7,
                                icon = SolarIcons.BoldDuotone.MedalRibbonStar.imageVector,
                                title = AppStrings.get(R.string.str_profile_medals),
                                subtitle = AppStrings.get(R.string.str_profile_medals_subtitle),
                                onClick = onOpenMedals,
                            )
                            AccountActionRow(
                                index = 6,
                                count = 7,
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
    val big = 36.dp
    val small = 12.dp
    val topLeaning = RoundedCornerShape(topStart = big, topEnd = small, bottomEnd = big, bottomStart = small)
    val topMirrored = RoundedCornerShape(topStart = small, topEnd = big, bottomEnd = small, bottomStart = big)
    val botLeaning = RoundedCornerShape(topStart = small, topEnd = big, bottomEnd = small, bottomStart = big)
    val botMirrored = RoundedCornerShape(topStart = big, topEnd = small, bottomEnd = big, bottomStart = small)

    val favValue =
        when {
            favoriteCount == null -> "—"
            hasMoreFavorites -> "${formatCount(favoriteCount.toLong())}+"
            else -> formatCount(favoriteCount.toLong())
        }

    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HighlightTile(
                SolarIcons.LineDuotone.Heart.imageVector,
                favValue,
                AppStrings.get(R.string.str_favorites),
                cs.primaryContainer,
                cs.onPrimaryContainer,
                topLeaning,
                Modifier.weight(1f).fillMaxHeight(),
            )
            HighlightTile(
                SolarIcons.LineDuotone.Eye.imageVector,
                formatCount(user?.views ?: 0L),
                AppStrings.get(R.string.str_profile_views),
                cs.secondaryContainer,
                cs.onSecondaryContainer,
                topMirrored,
                Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HighlightTile(
                SolarIcons.LineDuotone.StarsMinimalistic.imageVector,
                formatCount(user?.likes ?: 0L),
                AppStrings.get(R.string.str_profile_likes),
                cs.tertiaryContainer,
                cs.onTertiaryContainer,
                botLeaning,
                Modifier.weight(1f).fillMaxHeight(),
            )
            HighlightTile(
                SolarIcons.LineDuotone.CupStar.imageVector,
                formatCount(user?.contribs ?: 0L),
                AppStrings.get(R.string.str_profile_contribs),
                cs.primaryContainer,
                cs.onPrimaryContainer,
                botMirrored,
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
