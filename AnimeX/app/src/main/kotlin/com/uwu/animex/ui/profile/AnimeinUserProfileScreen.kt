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
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.ArtworkOverrides
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.user.OtherUserProfile
import com.uwu.animex.data.user.UserApi
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import com.uwu.animex.data.user.AnimeinExtraApi
import com.uwu.animex.data.user.CollectionCreatureItem
import com.uwu.animex.data.user.MedalItem
import com.uwu.animex.data.user.ProfileGalleryItem
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import com.uwu.animex.ui.common.DialogOptionRow
import com.uwu.animex.ui.common.PokemonAvatar
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.detail.DetailActionButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun AnimeinUserProfileScreen(
    userId: String,
    initialUsername: String? = null,
    initialAvatar: String? = null,
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onNeedLogin: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val scrollState = rememberScrollState()
    val session by UserSession.user.collectAsStateWithLifecycle()
    val loggedIn = session?.isAuthenticated == true
    val isSelf = loggedIn && !session?.id.isNullOrBlank() && session?.id == userId
    val artworkOverrides by ArtworkOverrides.overrides.collectAsStateWithLifecycle()

    var tab by rememberSaveable(userId) { mutableIntStateOf(0) }
    var profile by remember(userId) { mutableStateOf<OtherUserProfile?>(null) }
    var profileLoading by remember(userId) { mutableStateOf(true) }
    var profileError by remember(userId) { mutableStateOf<String?>(null) }
    var likeBusy by remember(userId) { mutableStateOf(false) }
    var reportDialog by remember(userId) { mutableStateOf(false) }
    var reportBusy by remember(userId) { mutableStateOf(false) }
    var reportReasonIndex by remember(userId) { mutableIntStateOf(0) }
    var reportCustomReason by remember(userId) { mutableStateOf("") }
    var collectionDialog by remember(userId) { mutableStateOf(false) }
    var colLoading by remember(userId) { mutableStateOf(false) }
    var colMedals by remember(userId) { mutableStateOf<List<MedalItem>>(emptyList()) }
    var colGallery by remember(userId) { mutableStateOf<List<ProfileGalleryItem>>(emptyList()) }
    var colPokemon by remember(userId) { mutableStateOf<List<CollectionCreatureItem>>(emptyList()) }
    var colWaifu by remember(userId) { mutableStateOf<List<CollectionCreatureItem>>(emptyList()) }
    var pullRefreshing by remember(userId) { mutableStateOf(false) }

    var favorites by remember(userId) { mutableStateOf<List<Movie>>(emptyList()) }
    var favLoading by remember(userId) { mutableStateOf(false) }
    var favLoadingMore by remember(userId) { mutableStateOf(false) }
    var favLoaded by remember(userId) { mutableStateOf(false) }
    var favHasMore by remember(userId) { mutableStateOf(false) }
    var favPage by remember(userId) { mutableIntStateOf(0) }
    var favError by remember(userId) { mutableStateOf<String?>(null) }

    suspend fun loadProfile(silent: Boolean = false) {
        if (!silent) {
            profileLoading = true
            profileError = null
        }
        try {
            profile = UserApi.fetchOtherProfile(userId)
            profileError = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (profile == null) {
                profileError = e.toUserMessage()
            } else {
                snackbar.show(scope, e.toUserMessage())
            }
        } finally {
            profileLoading = false
        }
    }

    suspend fun loadFavorites(
        reset: Boolean,
        silent: Boolean = false,
    ) {
        if (reset && favLoading) return
        if (!reset && (favLoading || favLoadingMore || !favHasMore)) return
        val nextPage = if (reset) 0 else favPage + 1
        if (reset) {
            if (!silent) {
                favLoading = true
                favError = null
            }
        } else {
            favLoadingMore = true
        }
        try {
            val pageItems = UserApi.otherProfileFavorites(userId, nextPage)
            val nextList =
                if (reset) {
                    pageItems
                } else {
                    val existing = favorites.mapNotNull { it.id }.toSet()
                    favorites + pageItems.filter { it.id == null || it.id !in existing }
                }
            val nextHasMore = pageItems.size >= 15
            favorites = nextList
            favPage = nextPage
            favHasMore = nextHasMore
            favLoaded = true
            favError = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (reset && favorites.isEmpty()) {
                favError = e.toUserMessage()
            } else {
                snackbar.show(scope, e.toUserMessage())
            }
        } finally {
            favLoading = false
            favLoadingMore = false
        }
    }

    LaunchedEffect(userId) {
        coroutineScope {
            launch { loadProfile() }
            launch { loadFavorites(reset = true) }
            if (loggedIn && !isSelf) {
                launch { val _ = runSuspendCatching { UserApi.viewOtherProfile(userId) } }
            }
        }
    }

    LaunchedEffect(tab, favLoaded, favHasMore, scrollState) {
        if (tab != 1 || !favLoaded || !favHasMore) return@LaunchedEffect
        snapshotFlow {
            scrollState.maxValue > 0 && scrollState.value >= scrollState.maxValue - 400
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd && !favLoading && !favLoadingMore && favHasMore) {
                loadFavorites(reset = false)
            }
        }
    }

    val resolvedTitle =
        profile?.username?.takeIf { it.isNotBlank() }
            ?: initialUsername?.takeIf { it.isNotBlank() }
            ?: AppStrings.get(R.string.str_user)
    val resolvedAvatar =
        remember(profile?.image, initialAvatar, Api.activeDomain) {
            profile?.image?.takeIf { it.isNotBlank() }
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
            if (!isSelf && profile != null) {
                {
                    val liked = profile?.likedByMe == true
                    DetailActionButton(
                        enabled = !likeBusy,
                        onClick =
                            hapticClick {
                                if (!loggedIn) {
                                    onNeedLogin()
                                    return@hapticClick
                                }
                                val cur = profile ?: return@hapticClick
                                val nextLiked = !cur.likedByMe
                                val nextLikes = (cur.likes + if (nextLiked) 1L else -1L).coerceAtLeast(0L)
                                profile = cur.copy(likedByMe = nextLiked, likes = nextLikes)
                                likeBusy = true
                                scope.launch {
                                    try {
                                        UserApi.likeOtherProfile(userId, nextLiked)
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        profile = cur
                                        snackbar.show(scope, e.toUserMessage())
                                    } finally {
                                        likeBusy = false
                                    }
                                }
                            },
                    ) {
                        Icon(
                            if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = AppStrings.get(R.string.str_like),
                            tint = if (liked) cs.primary else cs.onSurface,
                        )
                    }
                    DetailActionButton(
                        enabled = !reportBusy,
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
        refreshing = pullRefreshing,
        onRefresh = {
            scope.launch {
                pullRefreshing = true
                try {
                    coroutineScope {
                        launch { loadProfile(silent = profile != null) }
                        launch { loadFavorites(reset = true, silent = favLoaded) }
                    }
                } finally {
                    pullRefreshing = false
                }
            }
        },
    ) {
        val current = profile
        if (current == null && profileError != null) {
            StatsPlaceholder(
                loading = false,
                onRetry = { scope.launch { loadProfile() } },
                message = AppStrings.get(R.string.str_failed_to_load_profile),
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
                        items = favorites,
                        artworkOverrides = artworkOverrides,
                        loading = favLoading,
                        loaded = favLoaded,
                        error = favError,
                        loadingMore = favLoadingMore,
                        emptyIcon = Icons.Outlined.FavoriteBorder,
                        emptyTitle = AppStrings.get(R.string.str_no_animein_favorites),
                        emptyDescription = AppStrings.get(R.string.str_no_public_favorites_desc),
                        errorMessage = AppStrings.get(R.string.str_failed_to_load_animein_favorites),
                        onRetry = { scope.launch { loadFavorites(reset = true) } },
                        onOpenDetail = onOpenDetail,
                    )
                },
            ) {
                if (current == null && profileLoading) {
                    StatsPlaceholder(
                        loading = true,
                        onRetry = {},
                        message = AppStrings.get(R.string.str_failed_to_load_profile),
                    )
                } else if (current != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        OtherUserStatsSection(
                            profile = current,
                            loadedFavorites = if (favLoaded) favorites.size else null,
                            hasMoreFavorites = favHasMore,
                        )
                        FilledTonalButton(
                            onClick = hapticClick {
                                collectionDialog = true
                                colLoading = true
                                scope.launch {
                                    coroutineScope {
                                        launch { colMedals = runCatching { AnimeinExtraApi.profileMedals(userId) }.getOrDefault(emptyList()) }
                                        launch { colGallery = runCatching { AnimeinExtraApi.profileGallery(userId) }.getOrDefault(emptyList()) }
                                        launch { colPokemon = runCatching { AnimeinExtraApi.profilePokemon(userId) }.getOrDefault(emptyList()) }
                                        launch { colWaifu = runCatching { AnimeinExtraApi.profileWaifu(userId) }.getOrDefault(emptyList()) }
                                    }
                                    colLoading = false
                                }
                            },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        ) {
                            Icon(Icons.Outlined.WorkspacePremium, contentDescription = null)
                            Text("  ${AppStrings.get(R.string.str_collection)}")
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
            onDismiss = { if (!reportBusy) reportDialog = false },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    reportReasons.forEachIndexed { index, label ->
                        DialogOptionRow(
                            label = label,
                            selected = reportReasonIndex == index,
                            onClick = { if (!reportBusy) reportReasonIndex = index },
                        )
                    }
                    if (isOther) {
                        OutlinedTextField(
                            value = reportCustomReason,
                            onValueChange = { reportCustomReason = it },
                            placeholder = { Text(AppStrings.get(R.string.str_report_reason_hint)) },
                            singleLine = false,
                            maxLines = 3,
                            enabled = !reportBusy,
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        )
                    }
                }
            },
            confirmButton = {
                DialogDestructiveButton(AppStrings.get(R.string.str_report)) {
                    if (reportBusy) return@DialogDestructiveButton
                    val reason =
                        if (isOther) {
                            reportCustomReason.trim().ifEmpty { reportReasons[reportReasonIndex] }
                        } else {
                            reportReasons[reportReasonIndex]
                        }
                    reportBusy = true
                    scope.launch {
                        try {
                            UserApi.reportOtherProfile(userId, reason)
                            reportDialog = false
                            snackbar.show(scope, AppStrings.get(R.string.str_report_sent))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            snackbar.show(scope, e.toUserMessage())
                        } finally {
                            reportBusy = false
                        }
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        enabled = !reportBusy,
                        onClick = hapticClick {
                            reportBusy = true
                            scope.launch {
                                try {
                                    AnimeinExtraApi.unblockUser(userId)
                                    reportDialog = false
                                    snackbar.show(scope, AppStrings.get(R.string.str_unblocked))
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    snackbar.show(scope, e.toUserMessage())
                                } finally {
                                    reportBusy = false
                                }
                            }
                        },
                    ) { Text(AppStrings.get(R.string.str_unblock_user)) }
                    DialogCancelButton { if (!reportBusy) reportDialog = false }
                }
            },
        )
    }
}

    if (collectionDialog) {
        AppDialog(
            icon = Icons.Outlined.WorkspacePremium,
            title = AppStrings.get(R.string.str_collection),
            onDismiss = { collectionDialog = false },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (colLoading) {
                        Text(AppStrings.get(R.string.settings_loading_wait))
                    } else {
                        Text("${AppStrings.get(R.string.str_medals)}: ${colMedals.size}")
                        Text("${AppStrings.get(R.string.str_gallery)}: ${colGallery.size}")
                        Text("Pokemon: ${colPokemon.size} • Waifu: ${colWaifu.size}")
                    }
                }
            },
            confirmButton = {
                DialogCancelButton(AppStrings.get(R.string.str_close)) { collectionDialog = false }
            },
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
