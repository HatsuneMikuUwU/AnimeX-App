@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Stars
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.user.OtherUserProfile
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.DetailActionButton
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import com.uwu.animex.ui.common.DialogOptionRow
import com.uwu.animex.ui.common.PokemonAvatar
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.viewmodel.AnimeinUserProfileViewModel
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun AnimeinUserProfileScreen(
    userId: String,
    initialUsername: String? = null,
    initialAvatar: String? = null,
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenWaifu: (userId: String, username: String) -> Unit = { _, _ -> },
    onNeedLogin: () -> Unit,
    viewModel: AnimeinUserProfileViewModel =
        viewModel(
            factory = AnimeinUserProfileViewModel.factory(userId),
            key = userId,
        ),
) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val scrollState = rememberScrollState()
    val animeinAccountEnabled by viewModel.animeinAccountEnabled.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val loggedIn = session?.isAuthenticated == true
    val isSelf = loggedIn && !session?.id.isNullOrBlank() && session?.id == userId
    val artworkOverrides by viewModel.artworkOverrides.collectAsStateWithLifecycle()
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg -> snackbar.show(scope, msg) }
    }

    var tab by rememberSaveable(userId) { mutableIntStateOf(0) }
    var reportDialog by remember(userId) { mutableStateOf(false) }
    var reportReasonIndex by remember(userId) { mutableIntStateOf(0) }
    var reportCustomReason by remember(userId) { mutableStateOf("") }

    LaunchedEffect(tab, ui.favLoaded, ui.favHasMore, scrollState) {
        if (tab != 1 || !ui.favLoaded || !ui.favHasMore) return@LaunchedEffect
        snapshotFlow {
            scrollState.maxValue > 0 && scrollState.value >= scrollState.maxValue - 400
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd) {
                viewModel.loadMoreFavorites()
            }
        }
    }

    val resolvedTitle =
        ui.profile?.username?.takeIf { it.isNotBlank() }
            ?: initialUsername?.takeIf { it.isNotBlank() }
            ?: AppStrings.get(R.string.str_user)
    val resolvedAvatar =
        remember(ui.profile?.image, initialAvatar, Api.activeDomain) {
            ui.profile?.image?.takeIf { it.isNotBlank() }
                ?: PokemonAvatar.resolveUrl(initialAvatar)
                ?: initialAvatar?.takeIf { it.isNotBlank() }
        }

    val userTabs =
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
            )
        }

    val reportReasons =
        remember {
            listOf(
                AppStrings.get(R.string.str_report_reason_spam),
                AppStrings.get(R.string.str_report_reason_inappropriate),
                AppStrings.get(R.string.str_report_reason_harassment),
                AppStrings.get(R.string.str_report_reason_other),
            )
        }

    ProfileScaffold(
        title = null,
        onBack = onBack,
        snackbar = snackbar,
        actions =
            if (animeinAccountEnabled && !isSelf && ui.profile != null) {
                {
                    val liked = ui.profile?.likedByMe == true
                    DetailActionButton(
                        enabled = !ui.likeBusy,
                        onClick =
                            hapticClick {
                                if (!loggedIn) {
                                    onNeedLogin()
                                    return@hapticClick
                                }
                                viewModel.toggleLike()
                            },
                    ) {
                        Icon(
                            if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = AppStrings.get(R.string.str_like),
                            tint = if (liked) cs.primary else cs.onSurface,
                        )
                    }
                    DetailActionButton(
                        enabled = !ui.reportBusy,
                        onClick =
                            hapticClick {
                                if (!loggedIn) {
                                    onNeedLogin()
                                    return@hapticClick
                                }
                                reportReasonIndex = 0
                                reportCustomReason = ""
                                reportDialog = true
                            },
                    ) {
                        Icon(
                            Icons.Outlined.Flag,
                            contentDescription = AppStrings.get(R.string.str_report),
                            tint = cs.onSurface,
                        )
                    }
                }
            } else {
                null
            },
        tabs = ProfileTabState(tab) { tab = it },
        tabItems = userTabs,
        refreshing = ui.pullRefreshing,
        onRefresh = { viewModel.refresh() },
    ) {
        val current = ui.profile
        if (current == null && ui.profileError != null) {
            StatsPlaceholder(
                loading = false,
                onRetry = { viewModel.retryProfile() },
                message = AppStrings.get(R.string.str_failed_to_load_profile),
                detail = ui.profileError,
            )
        } else {
            ProfileContent(
                info =
                    ProfileInfo(
                        name = resolvedTitle,
                        picture = resolvedAvatar,
                        joined = current?.dateJoin?.let(::formatAnimeinJoinDate),
                    ),
                tab = tab,
                scrollState = scrollState,
                historyContent = {
                    AnimeinMovieListSection(
                        items = ui.favorites,
                        artworkOverrides = artworkOverrides,
                        loading = ui.favLoading,
                        loaded = ui.favLoaded,
                        error = ui.favError,
                        loadingMore = ui.favLoadingMore,
                        emptyIcon = Icons.Outlined.FavoriteBorder,
                        emptyTitle = AppStrings.get(R.string.str_no_animein_favorites),
                        emptyDescription = AppStrings.get(R.string.str_no_public_favorites_desc),
                        errorMessage = AppStrings.get(R.string.str_failed_to_load_animein_favorites),
                        onRetry = { viewModel.retryFavorites() },
                        onOpenDetail = onOpenDetail,
                    )
                },
            ) {
                if (current == null && ui.profileLoading) {
                    StatsPlaceholder(
                        loading = true,
                        onRetry = {},
                        message = AppStrings.get(R.string.str_failed_to_load_profile),
                    )
                } else if (current != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        OtherUserStatsSection(
                            profile = current,
                            loadedFavorites = if (ui.favLoaded) ui.favorites.size else null,
                            hasMoreFavorites = ui.favHasMore,
                        )
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            AccountActionRow(
                                index = 0,
                                count = 1,
                                icon = Icons.Outlined.FavoriteBorder,
                                title = "Koleksi Waifu",
                                subtitle = "Lihat koleksi Waifu milik $resolvedTitle",
                                onClick = { onOpenWaifu(userId, resolvedTitle) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (reportDialog) {
        val isOther = reportReasonIndex == reportReasons.lastIndex
        AppDialog(
            icon = Icons.Outlined.Flag,
            title = AppStrings.get(R.string.str_report_profile),
            onDismiss = { if (!ui.reportBusy) reportDialog = false },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    reportReasons.forEachIndexed { index, label ->
                        DialogOptionRow(
                            label = label,
                            selected = reportReasonIndex == index,
                            onClick = { if (!ui.reportBusy) reportReasonIndex = index },
                        )
                    }
                    if (isOther) {
                        val reasonState = rememberTextFieldState(initialText = reportCustomReason)
                        LaunchedEffect(reasonState) {
                            snapshotFlow { reasonState.text.toString() }.collect { reportCustomReason = it }
                        }
                        OutlinedTextField(
                            state = reasonState,
                            placeholder = { Text(AppStrings.get(R.string.str_report_reason_hint)) },
                            lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 3),
                            enabled = !ui.reportBusy,
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        )
                    }
                }
            },
            confirmButton = {
                DialogDestructiveButton(AppStrings.get(R.string.str_report)) {
                    if (ui.reportBusy) return@DialogDestructiveButton
                    val reason =
                        if (isOther) {
                            reportCustomReason.trim().ifEmpty { reportReasons[reportReasonIndex] }
                        } else {
                            reportReasons[reportReasonIndex]
                        }
                    viewModel.reportProfile(reason) {
                        reportDialog = false
                    }
                }
            },
            dismissButton = { DialogCancelButton { if (!ui.reportBusy) reportDialog = false } },
        )
    }
}

@Composable
private fun OtherUserStatsSection(
    profile: OtherUserProfile,
    loadedFavorites: Int?,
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
            profile.favoriteCount > 0 -> formatCount(profile.favoriteCount.toLong())
            loadedFavorites == null -> "—"
            hasMoreFavorites -> "${formatCount(loadedFavorites.toLong())}+"
            else -> formatCount(loadedFavorites.toLong())
        }

    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
                formatCount(profile.views),
                AppStrings.get(R.string.str_profile_views),
                cs.secondaryContainer,
                cs.onSecondaryContainer,
                topMirrored,
                Modifier.weight(1f),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HighlightTile(
                Icons.Outlined.Stars,
                formatCount(profile.likes),
                AppStrings.get(R.string.str_profile_likes),
                cs.tertiaryContainer,
                cs.onTertiaryContainer,
                botLeaning,
                Modifier.weight(1f),
            )
            HighlightTile(
                Icons.Outlined.EmojiEvents,
                formatCount(profile.contribs),
                AppStrings.get(R.string.str_profile_contribs),
                cs.primaryContainer,
                cs.onPrimaryContainer,
                botMirrored,
                Modifier.weight(1f),
            )
        }
    }
}
