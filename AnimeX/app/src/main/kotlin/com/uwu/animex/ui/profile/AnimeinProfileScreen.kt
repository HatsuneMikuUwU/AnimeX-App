@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Stars
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.data.api.AniZipInfo
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.ArtworkOverride
import com.uwu.animex.data.local.History
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.user.AnimeinHistoryItem
import com.uwu.animex.data.user.UserProfile
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.DetailActionButton
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogConfirmButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import com.uwu.animex.ui.common.EpisodeMetaChip
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.ShapedIconBadge
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.resolvedPoster
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.viewmodel.AnimeinProfileViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import top.yukonga.miuix.kmp.squircle.squircleClip
import java.text.NumberFormat
import java.util.Locale

private const val LOAD_MORE_THRESHOLD_PX = 400

private enum class AccountDialog {
    USERNAME,
    EMAIL,
    PASSWORD,
}

@Composable
fun AnimeinProfileScreen(
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onOpenDetail: (String) -> Unit = {},
    onPlay: (String, String, String?, String?) -> Unit = { _, _, _, _ -> },
    onPlayCuplix: (Cuplix) -> Unit = {},
    viewModel: AnimeinProfileViewModel = viewModel(),
) {
    val cs = MaterialTheme.colorScheme
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val loggedIn by viewModel.loggedIn.collectAsStateWithLifecycle()
    val user by viewModel.user.collectAsStateWithLifecycle()
    val artworkOverrides by viewModel.artworkOverrides.collectAsStateWithLifecycle()
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg -> snackbar.show(scope, msg) }
    }

    var confirmLogout by remember { mutableStateOf(false) }
    var activeDialog by remember { mutableStateOf<AccountDialog?>(null) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var deleteCuplixTarget by remember { mutableStateOf<Cuplix?>(null) }

    LaunchedEffect(loggedIn, tab) {
        if (loggedIn) {
            viewModel.onTabSelected(tab)
        }
    }

    LaunchedEffect(loggedIn, tab, ui.myCuplixHasMore, ui.myCuplixLoading, ui.myCuplixLoadingMore, scrollState) {
        if (!loggedIn || tab != 3 || !ui.myCuplixHasMore || ui.myCuplixLoading || ui.myCuplixLoadingMore) {
            return@LaunchedEffect
        }
        snapshotFlow {
            scrollState.maxValue > 0 && scrollState.value >= scrollState.maxValue - LOAD_MORE_THRESHOLD_PX
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd) {
                viewModel.loadMoreMyCuplix()
            }
        }
    }

    LaunchedEffect(loggedIn, tab, ui.favHasMore, ui.favLoading, ui.favLoadingMore, scrollState) {
        if (!loggedIn || tab != 1 || !ui.favHasMore || ui.favLoading || ui.favLoadingMore) return@LaunchedEffect
        snapshotFlow {
            scrollState.maxValue > 0 && scrollState.value >= scrollState.maxValue - LOAD_MORE_THRESHOLD_PX
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd) {
                viewModel.loadMoreFavorites()
            }
        }
    }

    if (confirmLogout) {
        var logoutAllDevices by remember { mutableStateOf(false) }
        AppDialog(
            icon = Icons.AutoMirrored.Outlined.Logout,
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
                icon = Icons.Outlined.Person,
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
                icon = Icons.Outlined.Email,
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

    deleteCuplixTarget?.let { target ->
        val clipId = target.id.orEmpty()
        val busy = clipId in ui.deletingCuplixIds
        AppDialog(
            icon = Icons.Outlined.Delete,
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

    val animeinTabs =
        remember {
            listOf(
                ProfileTab(
                    AppStrings.get(R.string.str_statistics),
                    Icons.Outlined.BarChart,
                    Icons.Filled.BarChart,
                ),
                ProfileTab(
                    AppStrings.get(R.string.str_favorites),
                    Icons.Outlined.FavoriteBorder,
                    Icons.Filled.Favorite,
                ),
                ProfileTab(
                    AppStrings.get(R.string.str_history),
                    Icons.Outlined.History,
                    Icons.Filled.History,
                ),
                ProfileTab(
                    AppStrings.get(R.string.str_cuplix),
                    Icons.Outlined.Movie,
                    Icons.Filled.Movie,
                ),
            )
        }

    ProfileScaffold(
        title = "Animein",
        onBack = onBack,
        snackbar = snackbar,
        actions =
            if (loggedIn) {
                {
                    DetailActionButton(enabled = true, onClick = hapticClick { confirmLogout = true }) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = AppStrings.get(R.string.str_log_out),
                            tint = cs.error,
                        )
                    }
                }
            } else {
                null
            },
        tabs = if (loggedIn) ProfileTabState(tab) { tab = it } else null,
        tabItems = animeinTabs,
        refreshing = ui.pullRefreshing,
        onRefresh = if (loggedIn) ({ viewModel.refresh(tab) }) else null,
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
                tab = if (tab == 0) 0 else 1,
                scrollState = scrollState,
                historyContent = {
                    AnimatedContent(
                        targetState = tab,
                        transitionSpec = { AppMotion.fadeThrough() },
                        label = "animein-subtab",
                    ) { currentTab ->
                        if (currentTab == 3) {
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
                        } else if (currentTab == 2) {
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
                        } else {
                            AnimeinMovieListSection(
                                items = ui.favorites,
                                artworkOverrides = artworkOverrides,
                                loading = ui.favLoading,
                                loaded = ui.favLoaded,
                                error = ui.favError,
                                loadingMore = ui.favLoadingMore,
                                emptyIcon = Icons.Outlined.FavoriteBorder,
                                emptyTitle = AppStrings.get(R.string.str_no_animein_favorites),
                                emptyDescription = AppStrings.get(R.string.str_no_animein_favorites_desc),
                                errorMessage = AppStrings.get(R.string.str_failed_to_load_animein_favorites),
                                onRetry = { viewModel.retryFavorites() },
                                onOpenDetail = onOpenDetail,
                            )
                        }
                    }
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    AnimeinStatsSection(
                        user = u,
                        favoriteCount = if (ui.favLoaded) ui.favorites.size else null,
                        hasMoreFavorites = ui.favHasMore,
                    )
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
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HighlightTile(
                Icons.Outlined.FavoriteBorder,
                favValue,
                AppStrings.get(R.string.str_favorites),
                cs.primaryContainer,
                cs.onPrimaryContainer,
                topLeaning,
                Modifier.weight(1f),
            )
            HighlightTile(
                Icons.Outlined.Visibility,
                formatCount(user?.views ?: 0L),
                AppStrings.get(R.string.str_profile_views),
                cs.secondaryContainer,
                cs.onSecondaryContainer,
                topMirrored,
                Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HighlightTile(
                Icons.Outlined.Stars,
                formatCount(user?.likes ?: 0L),
                AppStrings.get(R.string.str_profile_likes),
                cs.tertiaryContainer,
                cs.onTertiaryContainer,
                botLeaning,
                Modifier.weight(1f),
            )
            HighlightTile(
                Icons.Outlined.EmojiEvents,
                formatCount(user?.contribs ?: 0L),
                AppStrings.get(R.string.str_profile_contribs),
                cs.primaryContainer,
                cs.onPrimaryContainer,
                botMirrored,
                Modifier.weight(1f),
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
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            AppStrings.get(R.string.str_animein_account_settings),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = cs.primary,
            modifier = Modifier.padding(start = 8.dp, bottom = 6.dp),
        )
        AccountActionRow(
            index = 0,
            count = 4,
            icon = Icons.Outlined.Person,
            title = AppStrings.get(R.string.str_change_username),
            subtitle = user?.username.orEmpty().ifBlank { "—" },
            onClick = onEditUsername,
        )
        AccountActionRow(
            index = 1,
            count = 4,
            icon = Icons.Outlined.Email,
            title = AppStrings.get(R.string.str_change_email),
            subtitle = user?.email.orEmpty().ifBlank { "—" },
            onClick = onEditEmail,
        )
        AccountActionRow(
            index = 2,
            count = 4,
            icon = Icons.Outlined.Lock,
            title = AppStrings.get(R.string.str_change_password),
            subtitle = AppStrings.get(R.string.str_change_password_subtitle),
            onClick = onEditPassword,
        )
        Row(
            Modifier
                .fillMaxWidth()
                .hapticClick(enabled = !shareBusy) {
                    onToggleShareFavorites(!(user?.shareFavorites == true))
                }.clip(groupedItemShape(3, 4))
                .cardBackground()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ShapedIconBadge(icon = Icons.Outlined.Public)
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

@Composable
private fun AccountActionRow(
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
            .clip(groupedItemShape(index, count))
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
        icon = Icons.Outlined.Lock,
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

@Composable
internal fun AnimeinMovieListSection(
    items: List<Movie>,
    artworkOverrides: Map<String, ArtworkOverride>,
    loading: Boolean,
    loaded: Boolean,
    error: String?,
    loadingMore: Boolean,
    emptyIcon: ImageVector,
    emptyTitle: String,
    emptyDescription: String,
    errorMessage: String,
    onRetry: () -> Unit,
    onOpenDetail: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    AnimatedContent(
        targetState = Triple(items.isEmpty(), loading || (!loaded && error == null), error),
        transitionSpec = { AppMotion.fadeThrough() },
        label = "animein-movie-list",
    ) { (empty, isLoading, err) ->
        when {
            empty && isLoading -> {
                AnimeinMovieListPlaceholder()
            }
            empty && err != null -> {
                StatsPlaceholder(
                    loading = false,
                    onRetry = onRetry,
                    message = errorMessage,
                )
            }
            empty -> {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        emptyIcon,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = cs.onSurfaceVariant,
                    )
                    Text(
                        emptyTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        emptyDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            else -> {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items.forEachIndexed { index, movie ->
                        val metaChips =
                            listOfNotNull(
                                movie.type
                                    ?.trim()
                                    ?.takeIf { it.isNotEmpty() && !it.equals("null", true) && it != "-" }
                                    ?.let(AppStrings::animeType),
                                movie.status
                                    ?.trim()
                                    ?.takeIf { it.isNotEmpty() && !it.equals("null", true) && it != "-" }
                                    ?.let(AppStrings::airingStatus),
                                movie.year
                                    ?.trim()
                                    ?.takeIf { it.isNotEmpty() && !it.equals("null", true) && it != "-" },
                            )
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .hapticClick {
                                    movie.id?.takeIf { it.isNotBlank() }?.let(onOpenDetail)
                                }.clip(groupedItemShape(index, items.size))
                                .cardBackground()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Poster(
                                movie.resolvedPoster(artworkOverrides),
                                Modifier.size(48.dp, 68.dp),
                                12.dp,
                                keepPrevious = true,
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    movie.title.orEmpty(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (metaChips.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(top = 2.dp),
                                    ) {
                                        metaChips.forEach { info ->
                                            EpisodeMetaChip(
                                                label = info,
                                                containerColor = cs.surfaceContainerHighest,
                                                contentColor = cs.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (loadingMore) {
                        repeat(2) { i ->
                            AnimeinMoviePlaceholderRow(index = i, count = 2)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimeinHistoryListSection(
    items: List<AnimeinHistoryItem>,
    movies: List<Movie>,
    aniZipMap: Map<String, AniZipInfo>,
    artworkOverrides: Map<String, ArtworkOverride>,
    loading: Boolean,
    loaded: Boolean,
    error: String?,
    removingIds: Set<String>,
    onRetry: () -> Unit,
    onOpenMovie: (String) -> Unit,
    onOpenItem: (AnimeinHistoryItem) -> Unit,
    onRemoveItem: (AnimeinHistoryItem) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val isEmpty = items.isEmpty() && movies.isEmpty()
    val latestEpisodeByMovie =
        remember(items) {
            buildMap<String, String> {
                items.forEach { ep ->
                    val mid = ep.id_movie?.trim()?.takeIf { it.isNotEmpty() } ?: return@forEach
                    val idx = ep.index?.trim()?.takeIf { it.isNotEmpty() } ?: return@forEach
                    putIfAbsent(mid, idx)
                }
            }
        }
    AnimatedContent(
        targetState = Triple(isEmpty, loading || (!loaded && error == null), error),
        transitionSpec = { AppMotion.fadeThrough() },
        label = "animein-history-list",
    ) { (empty, isLoading, err) ->
        when {
            empty && isLoading -> {
                AnimeinHistoryListPlaceholder()
            }
            empty && err != null -> {
                StatsPlaceholder(
                    loading = false,
                    onRetry = onRetry,
                    message = AppStrings.get(R.string.str_failed_to_load_animein_history),
                )
            }
            empty -> {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Outlined.History,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = cs.onSurfaceVariant,
                    )
                    Text(
                        AppStrings.get(R.string.str_no_animein_history),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        AppStrings.get(R.string.str_no_animein_history_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            else -> {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (items.isNotEmpty()) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(
                                items = items,
                                key = { it.id_history ?: "${it.id_movie}-${it.id}-${it.key_time_stream}" },
                            ) { item ->
                                val hid = item.id_history.orEmpty()
                                val epNum = item.index?.trim()?.toIntOrNull()
                                val aniZipEp =
                                    if (epNum != null) {
                                        item.id_movie
                                            ?.let { aniZipMap[it] }
                                            ?.episodes
                                            ?.get(epNum)
                                    } else {
                                        null
                                    }
                                val overrideArt = item.id_movie?.let { artworkOverrides[it] }
                                val thumbUrl =
                                    aniZipEp?.image?.takeIf { it.isNotBlank() }
                                        ?: item.image?.takeIf { it.isNotBlank() }
                                        ?: overrideArt?.cover?.takeIf { it.isNotBlank() }
                                        ?: overrideArt?.poster?.takeIf { it.isNotBlank() }
                                val epIdx = item.index?.trim()?.takeIf { it.isNotBlank() }
                                val removing = hid in removingIds
                                Row(
                                    modifier =
                                        Modifier
                                            .width(220.dp)
                                            .hapticClick(enabled = !removing) { onOpenItem(item) }
                                            .squircleClip(16.dp)
                                            .cardBackground()
                                            .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(Modifier.size(72.dp, 48.dp)) {
                                        Poster(
                                            url = thumbUrl,
                                            modifier = Modifier.size(72.dp, 48.dp),
                                            radius = 10.dp,
                                            keepPrevious = true,
                                        )
                                        if (epIdx != null) {
                                            Box(
                                                modifier =
                                                    Modifier
                                                        .align(Alignment.BottomStart)
                                                        .padding(3.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color.Black.copy(alpha = 0.72f))
                                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                            ) {
                                                Text(
                                                    text = "Ep $epIdx",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = item.movie?.takeIf { it.isNotBlank() } ?: item.title.orEmpty(),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val sub =
                                            item.key_time_stream?.takeIf { it.isNotBlank() }
                                                ?: epIdx?.let { "Episode $it" }
                                                ?: ""
                                        if (sub.isNotBlank()) {
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (hid.isNotBlank()) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .clickable(
                                                        enabled = !removing,
                                                        onClick = hapticClick { onRemoveItem(item) },
                                                    ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                Icons.Outlined.Close,
                                                contentDescription = AppStrings.get(R.string.str_remove_from_history),
                                                modifier = Modifier.size(16.dp),
                                                tint = cs.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (movies.isNotEmpty()) {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            movies.forEachIndexed { index, movie ->
                                val mid = movie.id?.takeIf { it.isNotBlank() }
                                val epIdx =
                                    movie.episode_index?.trim()?.takeIf { it.isNotEmpty() }
                                        ?: mid?.let { latestEpisodeByMovie[it] }
                                val metaChips =
                                    listOfNotNull(
                                        movie.type
                                            ?.trim()
                                            ?.takeIf { it.isNotEmpty() && !it.equals("null", true) && it != "-" }
                                            ?.let(AppStrings::animeType),
                                        movie.status
                                            ?.trim()
                                            ?.takeIf { it.isNotEmpty() && !it.equals("null", true) && it != "-" }
                                            ?.let(AppStrings::airingStatus),
                                        movie.year
                                            ?.trim()
                                            ?.takeIf { it.isNotEmpty() && !it.equals("null", true) && it != "-" },
                                        movie.views
                                            ?.trim()
                                            ?.takeIf { it.isNotEmpty() && !it.equals("null", true) && it != "-" },
                                    )
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .hapticClick(enabled = mid != null) { mid?.let(onOpenMovie) }
                                        .clip(groupedItemShape(index, movies.size))
                                        .cardBackground()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Poster(
                                        movie.resolvedPoster(artworkOverrides),
                                        Modifier.size(48.dp, 68.dp),
                                        12.dp,
                                        keepPrevious = true,
                                    )
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            movie.title.orEmpty(),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (epIdx != null || metaChips.isNotEmpty()) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.padding(top = 2.dp),
                                            ) {
                                                if (epIdx != null) {
                                                    EpisodeMetaChip(
                                                        label = "Episode $epIdx",
                                                        containerColor = cs.primaryContainer,
                                                        contentColor = cs.onPrimaryContainer,
                                                    )
                                                }
                                                metaChips.forEach { info ->
                                                    EpisodeMetaChip(
                                                        label = info,
                                                        containerColor = cs.surfaceContainerHighest,
                                                        contentColor = cs.onSurfaceVariant,
                                                    )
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
        }
    }
}

@Composable
private fun AnimeinMovieListPlaceholder(count: Int = 6) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(count) { index ->
            AnimeinMoviePlaceholderRow(index = index, count = count)
        }
    }
}

@Composable
private fun AnimeinMoviePlaceholderRow(
    index: Int,
    count: Int,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(groupedItemShape(index, count))
            .cardBackground()
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(48.dp, 68.dp).clip(RoundedCornerShape(12.dp)).defaultPlaceholder())
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Placeholder title",
                Modifier.fillMaxWidth(0.72f).defaultPlaceholder(),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(46.dp, 18.dp).clip(RoundedCornerShape(8.dp)).defaultPlaceholder())
                Box(Modifier.size(58.dp, 18.dp).clip(RoundedCornerShape(8.dp)).defaultPlaceholder())
                Box(Modifier.size(38.dp, 18.dp).clip(RoundedCornerShape(8.dp)).defaultPlaceholder())
            }
        }
    }
}

@Composable
private fun AnimeinHistoryListPlaceholder(count: Int = 6) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(count) { index ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(groupedItemShape(index, count))
                    .cardBackground()
                    .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(92.dp, 56.dp).clip(RoundedCornerShape(12.dp)).defaultPlaceholder())
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Placeholder anime",
                        Modifier.fillMaxWidth(0.76f).defaultPlaceholder(),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                    )
                    Text(
                        "Ep 1 • Placeholder episode",
                        Modifier.fillMaxWidth(0.56f).defaultPlaceholder(),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 2.dp)) {
                        Box(Modifier.size(44.dp, 18.dp).clip(RoundedCornerShape(8.dp)).defaultPlaceholder())
                        Box(Modifier.size(64.dp, 18.dp).clip(RoundedCornerShape(8.dp)).defaultPlaceholder())
                    }
                }
                Box(Modifier.size(24.dp).clip(RoundedCornerShape(12.dp)).defaultPlaceholder())
            }
        }
    }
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
private fun AnimeinMyCuplixSection(
    items: List<Cuplix>,
    loading: Boolean,
    loaded: Boolean,
    loadingMore: Boolean,
    error: String?,
    deletingIds: Set<String>,
    onRetry: () -> Unit,
    onPlay: (Cuplix) -> Unit,
    onDelete: (Cuplix) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    AnimatedContent(
        targetState = Triple(items.isEmpty(), loading || (!loaded && error == null), error),
        transitionSpec = { AppMotion.fadeThrough() },
        label = "animein-my-cuplix-list",
    ) { (empty, isLoading, err) ->
        when {
            empty && isLoading -> AnimeinHistoryListPlaceholder()
            empty && err != null ->
                StatsPlaceholder(
                    loading = false,
                    onRetry = onRetry,
                    message = AppStrings.get(R.string.str_failed_to_load_cuplix),
                )
            empty ->
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Outlined.Movie,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = cs.onSurfaceVariant,
                    )
                    Text(
                        AppStrings.get(R.string.str_no_my_cuplix),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        AppStrings.get(R.string.str_no_my_cuplix_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            else ->
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items.forEachIndexed { index, clip ->
                        val cid = clip.id.orEmpty()
                        val deleting = cid in deletingIds
                        val shape = groupedItemShape(index, items.size)
                        val thumb = clip.url_thumbnail?.takeIf { it.isNotBlank() } ?: clip.poster
                        val sub =
                            listOfNotNull(
                                clip.anime?.takeIf { it.isNotBlank() },
                                clip.episode?.takeIf { it.isNotBlank() }?.let { "Ep $it" },
                            ).joinToString(" • ")
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .hapticClick(enabled = !deleting) { onPlay(clip) }
                                .clip(shape)
                                .cardBackground()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Poster(
                                url = thumb,
                                modifier = Modifier.width(64.dp).aspectRatio(0.75f),
                                radius = 10.dp,
                                keepPrevious = true,
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = clip.caption?.takeIf { it.isNotBlank() } ?: clip.anime.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                clip.count_likes?.takeIf { it.isNotBlank() }?.let { likes ->
                                    Text(
                                        text = "♥ $likes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.primary,
                                    )
                                }
                            }
                            if (cid.isNotBlank()) {
                                IconButton(
                                    enabled = !deleting,
                                    onClick = hapticClick { onDelete(clip) },
                                ) {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = AppStrings.get(R.string.action_delete),
                                        tint = cs.error,
                                    )
                                }
                            }
                        }
                    }
                    if (loadingMore) {
                        AnimeinHistoryListPlaceholder()
                    }
                }
        }
    }
}
