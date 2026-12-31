package com.uwu.animex.ui.anilist

import android.content.Intent
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.data.anilist.AniList
import com.uwu.animex.data.anilist.AniListUser
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import com.uwu.animex.ui.navigation.rememberMainPagerState
import com.uwu.animex.ui.profile.LoginPrompt
import com.uwu.animex.ui.profile.ProfileActions
import com.uwu.animex.ui.profile.ProfileContent
import com.uwu.animex.ui.profile.ProfileHeroAction
import com.uwu.animex.ui.profile.ProfileHistorySection
import com.uwu.animex.ui.profile.ProfileInfo
import com.uwu.animex.ui.profile.ProfileScaffold
import com.uwu.animex.ui.profile.ProfileTabState
import com.uwu.animex.ui.viewmodel.AniListProfileViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Logout2
import io.github.wolfeleo2.solaricons.lineduotone.Share
import io.github.wolfeleo2.solaricons.lineduotone.SquareShareLine
import java.util.Locale

@Composable
fun AniListProfileScreen(
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit = {},
    viewModel: AniListProfileViewModel = viewModel(),
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val snackbar = remember { SnackbarHostState() }
    val loggedIn by viewModel.loggedIn.collectAsStateWithLifecycle()
    val user by viewModel.user.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val statsLoading by viewModel.statsLoading.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val pullRefreshing by viewModel.pullRefreshing.collectAsStateWithLifecycle()
    var confirmLogout by remember { mutableStateOf(false) }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val mainPagerState = rememberMainPagerState(pagerState)
    val currentPage = mainPagerState.pagerState.currentPage
    LaunchedEffect(currentPage) {
        mainPagerState.syncPage()
    }
    val tab = mainPagerState.selectedPage

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    if (confirmLogout) {
        AppDialog(
            icon = SolarIcons.LineDuotone.Logout2.imageVector,
            onDismiss = { confirmLogout = false },
            title = AppStrings.get(R.string.str_log_out_of_anilist),
            text = {
                Text(AppStrings.get(R.string.str_anilist_sync_will_pause_until_you))
            },
            confirmButton = {
                DialogDestructiveButton(AppStrings.get(R.string.str_log_out)) {
                    viewModel.logout()
                    confirmLogout = false
                }
            },
            dismissButton = { DialogCancelButton { confirmLogout = false } },
        )
    }

    ProfileScaffold(
        title = "AniList",
        onBack = onBack,
        snackbar = snackbar,
        actions =
            if (loggedIn) {
                (
                    {
                        ProfileActions(
                            openLabel = AppStrings.get(R.string.str_view_profile_on_anilist),
                            onOpen = { user?.name?.let { uriHandler.openUri(AniList.PROFILE_URL + it) } },
                            onLogout = { confirmLogout = true },
                        )
                    }
                )
            } else {
                null
            },
        tabs = if (loggedIn) ProfileTabState(tab) { mainPagerState.animateToPage(it) } else null,
        refreshing = pullRefreshing,
        onRefresh = if (loggedIn) ({ viewModel.refreshAll() }) else null,
    ) {
        if (!loggedIn) {
            LoginPrompt(
                title = AppStrings.get(R.string.str_connect_anilist),
                description =
                    AppStrings.get(R.string.str_watch_progress_status_and_ratings_will) +
                        AppStrings.get(R.string.str_your_mal_account_is_also_connected),
                buttonText = AppStrings.get(R.string.str_log_in_with_anilist),
                busy = busy,
                onLogin = { viewModel.startLogin(context) },
            )
        } else {
            val u = user
            val historyState by viewModel.history.collectAsStateWithLifecycle()
            ProfileContent(
                info =
                    ProfileInfo(
                        name = u?.name,
                        picture = u?.avatar,
                        banner = u?.bannerImage,
                        bio = u?.about,
                        joined = u?.createdAt?.let { formatEpochSeconds(it, "MMM d, yyyy") },
                        badges = buildAniListBadges(u),
                    ),
                tab = tab,
                pagerState = mainPagerState.pagerState,
                heroActions =
                    u?.name?.takeIf { it.isNotBlank() }?.let { profileName ->
                        val profileUrl = AniList.PROFILE_URL + profileName
                        listOf(
                            ProfileHeroAction(
                                label = AppStrings.get(R.string.str_open),
                                icon = SolarIcons.LineDuotone.SquareShareLine.imageVector,
                                primary = true,
                                onClick = { uriHandler.openUri(profileUrl) },
                            ),
                            ProfileHeroAction(
                                label = AppStrings.get(R.string.str_share),
                                icon = SolarIcons.LineDuotone.Share.imageVector,
                                onClick = {
                                    val send =
                                        Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, profileUrl)
                                        }
                                    val _ = runCatching { context.startActivity(Intent.createChooser(send, null)) }
                                },
                            ),
                        )
                    }.orEmpty(),
                historyContent = {
                    ProfileHistorySection(
                        state = historyState,
                        onLoad = { viewModel.refreshHistory() },
                        onOpenDetail = onOpenDetail,
                        movieIdFor = { viewModel.movieIdFor(it) },
                        link = { movieId, aniId -> viewModel.link(movieId, aniId) },
                        snackbar = snackbar,
                        failedMessage = AppStrings.get(R.string.str_failed_to_load_anilist_history),
                    )
                },
            ) {
                AniListStatsSection(
                    stats = u?.stats,
                    favourites = u?.favourites,
                    loading = statsLoading,
                    onRetry = { viewModel.refreshUser() },
                    onOpenUrl = { url -> val _ = runCatching { uriHandler.openUri(url) } },
                )
            }
        }
    }
}

private fun formatEpochSeconds(
    seconds: Long,
    pattern: String,
): String? =
    runCatching {
        java.text.SimpleDateFormat(pattern, Locale.getDefault()).format(java.util.Date(seconds * 1000))
    }.getOrNull()?.takeIf { it.isNotBlank() }

private fun buildAniListBadges(user: AniListUser?): List<String> {
    if (user == null) return emptyList()
    val out = ArrayList<String>()
    val donatorBadge = user.donatorBadge?.takeIf { it.isNotBlank() }
    if (donatorBadge != null) {
        out.add(donatorBadge)
    } else if ((user.donatorTier ?: 0) > 0) {
        out.add(AppStrings.get(R.string.str_donator))
    }
    user.moderatorRoles.orEmpty().forEach { role ->
        val label =
            role
                .lowercase(Locale.US)
                .split('_')
                .filter { it.isNotBlank() }
                .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
        if (label.isNotBlank() && label !in out) out.add(label)
    }
    return out
}
