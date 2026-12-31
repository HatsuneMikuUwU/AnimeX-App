@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.mal

import android.content.Intent
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.data.mal.hasStatsData
import com.uwu.animex.data.mal.toListStats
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
import com.uwu.animex.ui.profile.prettyDate
import com.uwu.animex.ui.viewmodel.MalProfileViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Logout2
import io.github.wolfeleo2.solaricons.lineduotone.Share
import io.github.wolfeleo2.solaricons.lineduotone.SquareShareLine

@Composable
fun MalProfileScreen(
    onBack: () -> Unit = {},
    onOpenDetail: (String) -> Unit = {},
    viewModel: MalProfileViewModel = viewModel(),
) {
    val ctx = LocalContext.current
    val uri = LocalUriHandler.current
    val snackbar = remember { SnackbarHostState() }
    var confirmLogout by remember { mutableStateOf(false) }

    val loggedIn by viewModel.loggedIn.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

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
            title = AppStrings.get(R.string.str_log_out_of_mal),
            text = {
                Text(
                    AppStrings.get(R.string.str_myanimelist_sync_will_pause_until_you) +
                        AppStrings.get(R.string.str_watch_status_saved_on_this_device),
                )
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

    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val userState by viewModel.user.collectAsStateWithLifecycle()
    val libraryItems by viewModel.libraryItems.collectAsStateWithLifecycle()
    val libraryRefreshing by viewModel.libraryRefreshing.collectAsStateWithLifecycle()
    val libraryError by viewModel.libraryError.collectAsStateWithLifecycle()
    val pullRefreshing by viewModel.pullRefreshing.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val mainPagerState = rememberMainPagerState(pagerState)
    val currentPage = mainPagerState.pagerState.currentPage
    LaunchedEffect(currentPage) {
        mainPagerState.syncPage()
    }
    val tab = mainPagerState.selectedPage
    val listStats = remember(libraryItems) { libraryItems.toListStats() }
    val libraryReady =
        libraryItems.hasStatsData() ||
            (libraryItems.isEmpty() && viewModel.libraryLoaded && libraryError == null)
    val libraryFailed = !libraryReady && !libraryRefreshing && libraryError != null
    val libraryLoading = !libraryReady && !libraryFailed
    ProfileScaffold(
        title = "MAL",
        onBack = onBack,
        snackbar = snackbar,
        actions =
            if (loggedIn) {
                (
                    {
                        ProfileActions(
                            openLabel = AppStrings.get(R.string.str_view_profile_on_mal),
                            onOpen = { userState?.name?.let { uri.openUri(Mal.PROFILE_URL + it) } },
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
                title = AppStrings.get(R.string.str_connect_myanimelist),
                description = AppStrings.get(R.string.str_watch_progress_and_anime_status_will),
                buttonText = AppStrings.get(R.string.str_log_in_with_mal),
                busy = busy,
                onLogin = { viewModel.startLogin(ctx) },
            )
        } else {
            val user = userState
            val historyState by viewModel.history.collectAsStateWithLifecycle()
            ProfileContent(
                info =
                    ProfileInfo(
                        name = user?.name,
                        picture = user?.picture,
                        location = user?.location,
                        birthday = user?.birthday?.let { prettyDate(it, "yyyy-MM-dd", "MMM d, yyyy") },
                        gender = user?.gender?.replaceFirstChar { it.uppercase() },
                        timeZone = user?.time_zone,
                        joined = user?.joined_at?.let { prettyDate(it, "yyyy-MM-dd'T'HH:mm:ssXXX", "MMM d, yyyy") },
                        badges =
                            if (user?.is_supporter == true) {
                                listOf(AppStrings.get(R.string.str_supporter))
                            } else {
                                emptyList()
                            },
                    ),
                tab = tab,
                pagerState = mainPagerState.pagerState,
                heroActions =
                    user?.name?.takeIf { it.isNotBlank() }?.let { profileName ->
                        val profileUrl = Mal.PROFILE_URL + profileName
                        listOf(
                            ProfileHeroAction(
                                label = AppStrings.get(R.string.str_open),
                                icon = SolarIcons.LineDuotone.SquareShareLine.imageVector,
                                primary = true,
                                onClick = { uri.openUri(profileUrl) },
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
                                    val _ = runCatching { ctx.startActivity(Intent.createChooser(send, null)) }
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
                        link = { movieId, malId -> viewModel.link(movieId, malId) },
                        snackbar = snackbar,
                        failedMessage = AppStrings.get(R.string.str_failed_to_load_mal_history),
                    )
                },
            ) {
                MalStatsSection(
                    malStats = user?.anime_statistics,
                    s = listStats,
                    libraryLoading = libraryLoading,
                    libraryFailed = libraryFailed,
                    onRetry = { viewModel.retryStats() },
                )
            }
        }
    }
}
