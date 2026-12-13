@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.uwu.animex.ui.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Stars
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserProfile
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.detail.DetailActionButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

private const val FAVORITE_PAGE_MIN_SIZE = 10
private const val LOAD_MORE_THRESHOLD_PX = 400

@Composable
fun AnimeinProfileScreen(
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onOpenDetail: (String) -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val loggedIn by UserSession.loggedIn.collectAsStateWithLifecycle()
    val user by UserSession.user.collectAsStateWithLifecycle()
    var confirmLogout by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var pullRefreshing by remember { mutableStateOf(false) }
    var favorites by remember { mutableStateOf<List<Movie>>(emptyList()) }
    var favLoading by remember { mutableStateOf(false) }
    var favLoaded by remember { mutableStateOf(false) }
    var favError by remember { mutableStateOf<String?>(null) }
    var favPage by remember { mutableIntStateOf(0) }
    var favHasMore by remember { mutableStateOf(false) }
    var favLoadingMore by remember { mutableStateOf(false) }

    suspend fun loadFavorites(reset: Boolean) {
        if (!reset && (favLoading || favLoadingMore || !favHasMore)) return
        if (reset) {
            favLoading = true
            favError = null
        } else {
            favLoadingMore = true
        }
        try {
            val targetPage = if (reset) 0 else favPage + 1
            val pageItems = UserApi.favoriteMovies(targetPage)
            if (reset) {
                favorites = pageItems
                favPage = 0
            } else {
                val seen = favorites.mapNotNull { it.id }.toHashSet()
                favorites = favorites + pageItems.filter { it.id == null || it.id !in seen }
                favPage = targetPage
            }
            favHasMore = pageItems.size >= FAVORITE_PAGE_MIN_SIZE
            favLoaded = true
            favError = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (reset) {
                favError = e.toUserMessage()
            } else {
                snackbar.show(scope, AppStrings.get(R.string.str_failed_to_load_animein_favorites))
            }
        } finally {
            favLoading = false
            favLoadingMore = false
        }
    }

    LaunchedEffect(loggedIn) {
        if (loggedIn) {
            coroutineScope {
                launch { val _ = runSuspendCatching { UserApi.refreshCurrentProfile() } }
                launch { loadFavorites(reset = true) }
            }
        } else {
            favorites = emptyList()
            favLoaded = false
            favError = null
            favPage = 0
            favHasMore = false
        }
    }

    LaunchedEffect(loggedIn, tab, favHasMore, favLoading, favLoadingMore, scrollState) {
        if (!loggedIn || tab != 1 || !favHasMore || favLoading || favLoadingMore) return@LaunchedEffect
        snapshotFlow {
            scrollState.maxValue > 0 && scrollState.value >= scrollState.maxValue - LOAD_MORE_THRESHOLD_PX
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd) {
                loadFavorites(reset = false)
            }
        }
    }

    if (confirmLogout) {
        AppDialog(
            icon = Icons.AutoMirrored.Outlined.Logout,
            onDismiss = { confirmLogout = false },
            title = AppStrings.get(R.string.str_log_out_of_animein),
            text = {
                Text(AppStrings.get(R.string.str_animein_logout_desc))
            },
            confirmButton = {
                DialogDestructiveButton(AppStrings.get(R.string.str_log_out)) {
                    confirmLogout = false
                    scope.launch {
                        UserApi.logout()
                    }
                }
            },
            dismissButton = { DialogCancelButton { confirmLogout = false } },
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
        refreshing = pullRefreshing,
        onRefresh =
            if (loggedIn) {
                {
                    scope.launch {
                        pullRefreshing = true
                        try {
                            coroutineScope {
                                launch { val _ = runSuspendCatching { UserApi.refreshCurrentProfile() } }
                                launch { loadFavorites(reset = true) }
                            }
                        } finally {
                            pullRefreshing = false
                        }
                    }
                }
            } else {
                null
            },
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
                tab = tab,
                scrollState = scrollState,
                historyContent = {
                    AnimeinFavoritesSection(
                        items = favorites,
                        loading = favLoading,
                        loaded = favLoaded,
                        error = favError,
                        loadingMore = favLoadingMore,
                        onRetry = { scope.launch { loadFavorites(reset = true) } },
                        onOpenDetail = onOpenDetail,
                    )
                },
            ) {
                AnimeinStatsSection(
                    user = u,
                    favoriteCount = if (favLoaded) favorites.size else null,
                    hasMoreFavorites = favHasMore,
                )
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
    val midLeaning = RoundedCornerShape(topStart = small, topEnd = big, bottomEnd = big, bottomStart = small)
    val midMirrored = RoundedCornerShape(topStart = big, topEnd = small, bottomEnd = small, bottomStart = big)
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
                midLeaning,
                Modifier.weight(1f),
            )
            HighlightTile(
                Icons.Outlined.EmojiEvents,
                formatCount(user?.contribs ?: 0L),
                AppStrings.get(R.string.str_profile_contribs),
                cs.primaryContainer,
                cs.onPrimaryContainer,
                midMirrored,
                Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HighlightTile(
                Icons.Outlined.MonetizationOn,
                formatCount(user?.coin ?: 0L),
                AppStrings.get(R.string.str_profile_coins),
                cs.secondaryContainer,
                cs.onSecondaryContainer,
                botLeaning,
                Modifier.weight(1f),
            )
            HighlightTile(
                Icons.Outlined.Stars,
                formatCount(user?.money ?: 0L),
                AppStrings.get(R.string.str_profile_gems),
                cs.tertiaryContainer,
                cs.onTertiaryContainer,
                botMirrored,
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AnimeinFavoritesSection(
    items: List<Movie>,
    loading: Boolean,
    loaded: Boolean,
    error: String?,
    loadingMore: Boolean,
    onRetry: () -> Unit,
    onOpenDetail: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    AnimatedContent(
        targetState = Triple(items.isEmpty(), loading || (!loaded && error == null), error),
        transitionSpec = { AppMotion.fadeThrough() },
        label = "animein-favs",
    ) { (empty, isLoading, err) ->
        when {
            empty && isLoading -> {
                Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                    AppLoadingIndicator()
                }
            }
            empty && err != null -> {
                StatsPlaceholder(
                    loading = false,
                    onRetry = onRetry,
                    message = AppStrings.get(R.string.str_failed_to_load_animein_favorites),
                )
            }
            empty -> {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Outlined.FavoriteBorder,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = cs.onSurfaceVariant,
                    )
                    Text(
                        AppStrings.get(R.string.str_no_animein_favorites),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        AppStrings.get(R.string.str_no_animein_favorites_desc),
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
                        val meta =
                            listOfNotNull(
                                movie.type?.takeIf { it.isNotBlank() },
                                movie.status?.takeIf { it.isNotBlank() },
                                movie.aired?.takeIf { it.isNotBlank() },
                            ).joinToString(" • ")
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(groupedItemShape(index, items.size))
                                .background(cardBackground())
                                .clickable(
                                    onClick =
                                        hapticClick {
                                            movie.id?.takeIf { it.isNotBlank() }?.let(onOpenDetail)
                                        },
                                ).padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Poster(movie.image_poster, Modifier.size(48.dp, 68.dp), 12.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    movie.title.orEmpty(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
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
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                            AppLoadingIndicator()
                        }
                    }
                }
            }
        }
    }
}

private fun formatCount(value: Long): String =
    runCatching { NumberFormat.getIntegerInstance(Locale.getDefault()).format(value) }
        .getOrDefault(value.toString())

private fun formatAnimeinJoinDate(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return trimmed
    val patterns = listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd", "dd-MM-yyyy")
    for (p in patterns) {
        val parsed = prettyDate(trimmed, p, "MMM d, yyyy")
        if (parsed != trimmed) return parsed
    }
    return trimmed
}
