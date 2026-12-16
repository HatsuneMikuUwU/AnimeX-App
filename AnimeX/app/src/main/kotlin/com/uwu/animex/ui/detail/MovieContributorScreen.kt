@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.MovieContributor
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.UploaderAvatar
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.profile.formatCount
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val CONTRIBUTOR_LOAD_MORE_THRESHOLD = 4

private fun contributorKey(
    item: MovieContributor,
    index: Int,
): String =
    item.id_user?.takeIf { it.isNotBlank() }
        ?: item.id?.takeIf { it.isNotBlank() }
        ?: item.username?.takeIf { it.isNotBlank() }
        ?: "contributor-$index"

@Composable
fun MovieContributorScreen(
    movieId: String,
    movieTitle: String?,
    onBack: () -> Unit,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit = { _, _, _ -> },
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var items by remember(movieId) { mutableStateOf<List<MovieContributor>>(emptyList()) }
    var page by remember(movieId) { mutableIntStateOf(0) }
    var loading by remember(movieId) { mutableStateOf(true) }
    var refreshing by remember(movieId) { mutableStateOf(false) }
    var loadingMore by remember(movieId) { mutableStateOf(false) }
    var hasMore by remember(movieId) { mutableStateOf(true) }
    var loadFailed by remember(movieId) { mutableStateOf(false) }
    var activeJob by remember(movieId) { mutableStateOf<Job?>(null) }

    fun loadPage(
        targetPage: Int,
        reset: Boolean,
        isRefresh: Boolean = false,
    ) {
        if (!reset && (loading || loadingMore || !hasMore)) return
        activeJob?.cancel()
        loadFailed = false
        if (reset) {
            if (isRefresh) refreshing = true else loading = true
        } else {
            loadingMore = true
        }
        activeJob =
            scope.launch {
                val fetched =
                    runSuspendCatching {
                        Api.movieContributors(
                            movieId = movieId,
                            page = targetPage,
                            force = isRefresh || targetPage > 1,
                        )
                    }
                fetched
                    .onSuccess { list ->
                        if (reset) {
                            items = list.distinctBy { it.id_user ?: it.id ?: it.username }
                        } else {
                            val existing = items.mapTo(HashSet()) { it.id_user ?: it.id ?: it.username }
                            items = items + list.filter { existing.add(it.id_user ?: it.id ?: it.username) }
                        }
                        page = targetPage
                        hasMore = list.isNotEmpty()
                        loadFailed = false
                    }.onFailure {
                        loadFailed = true
                    }
                loading = false
                refreshing = false
                loadingMore = false
            }
    }

    LaunchedEffect(movieId) {
        loadPage(targetPage = 1, reset = true)
    }

    val nearEnd by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && lastVisible >= total - CONTRIBUTOR_LOAD_MORE_THRESHOLD
        }
    }
    LaunchedEffect(nearEnd, items.size, hasMore, loading, loadingMore, loadFailed) {
        if (nearEnd && hasMore && !loading && !loadingMore && !loadFailed && page >= 1) {
            loadPage(targetPage = page + 1, reset = false)
        }
    }

    val backdrop = rememberBlurBackdrop()
    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Column {
                        Text(
                            text = AppStrings.get(R.string.str_profile_contribs),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitle = movieTitle?.takeIf { it.isNotBlank() }
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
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
                onRefresh = {
                    if (!refreshing) loadPage(targetPage = 1, reset = true, isRefresh = true)
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                val topInset = LocalTopInset.current
                val bottomInset = LocalBottomInset.current
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                    contentPadding =
                        PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 16.dp + topInset,
                            bottom = bottomInset + 24.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (loading && items.isEmpty()) {
                        items(6) { ContributorPlaceholderCard() }
                    } else if (items.isEmpty() && !loadFailed) {
                        item(key = "empty") {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(top = 64.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                AnimatedEmptyState(
                                    icon = Icons.Outlined.EmojiEvents,
                                    title = stringResource(R.string.str_contributors_empty_title),
                                    message = stringResource(R.string.str_contributors_empty_desc),
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = items,
                            key = { index, item -> contributorKey(item, index) },
                            contentType = { _, _ -> "contributor-card" },
                        ) { _, item ->
                            ContributorCard(
                                contributor = item,
                                onOpenProfile = onOpenProfile,
                            )
                        }
                        if (loadingMore && !loadFailed) {
                            items(2) { ContributorPlaceholderCard() }
                        }
                    }

                    if (loadFailed) {
                        item(key = "retry") {
                            TextButton(
                                onClick = {
                                    loadPage(
                                        targetPage = if (items.isEmpty()) 1 else page + 1,
                                        reset = items.isEmpty(),
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    if (items.isEmpty()) {
                                        AppStrings.get(R.string.str_contributors_load_failed)
                                    } else {
                                        AppStrings.get(R.string.str_failed_to_load_more_try_again)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContributorCard(
    contributor: MovieContributor,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val userId = contributor.id_user?.trim()?.takeIf { it.isNotEmpty() }
    val displayName =
        contributor.username?.trim()?.takeIf { it.isNotEmpty() }
            ?: stringResource(R.string.gallery_unknown_user)
    val rank = contributor.rankValue.takeIf { it > 0 }
    val views = contributor.views?.trim()?.toLongOrNull() ?: 0L
    val likes = contributor.likes?.trim()?.toLongOrNull() ?: 0L
    val points = contributor.point?.trim()?.toLongOrNull() ?: 0L
    val medals = contributor.data_medal.orEmpty().filter { !it.image.isNullOrBlank() }

    val shape = RoundedCornerShape(20.dp)
    Surface(
        shape = shape,
        color = cs.surfaceContainer,
        modifier =
            Modifier
                .fillMaxWidth()
                .then(
                    if (userId != null) {
                        Modifier.hapticClick(role = Role.Button) {
                            onOpenProfile(userId, contributor.username, contributor.pokemon)
                        }
                    } else {
                        Modifier
                    },
                ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            UploaderAvatar(
                url = contributor.pokemon,
                modifier = Modifier.size(42.dp),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (rank != null) {
                        when (rank) {
                            1, 2, in 3..10 -> {
                                val (rankIcon, rankBg, rankFg) =
                                    when (rank) {
                                        1 -> Triple(
                                            Icons.Filled.EmojiEvents,
                                            cs.primaryContainer,
                                            cs.onPrimaryContainer,
                                        )
                                        2 -> Triple(
                                            Icons.Filled.WorkspacePremium,
                                            cs.secondaryContainer,
                                            cs.onSecondaryContainer,
                                        )
                                        else -> Triple(
                                            Icons.Filled.MilitaryTech,
                                            cs.tertiaryContainer,
                                            cs.onTertiaryContainer,
                                        )
                                    }
                                Surface(
                                    shape = CircleShape,
                                    color = rankBg,
                                ) {
                                    Icon(
                                        imageVector = rankIcon,
                                        contentDescription = "#$rank",
                                        tint = rankFg,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp).size(14.dp),
                                    )
                                }
                            }
                            else -> {
                                Surface(
                                    shape = CircleShape,
                                    color = cs.surfaceContainerHighest,
                                ) {
                                    Text(
                                        text = "#$rank",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Visibility,
                            contentDescription = null,
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = formatCount(views),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ThumbUp,
                            contentDescription = null,
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = formatCount(likes),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }

                if (medals.isNotEmpty()) {
                    val ctx = LocalPlatformContext.current
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        medals.take(6).forEach { medal ->
                            AsyncImage(
                                model =
                                    ImageRequest
                                        .Builder(ctx)
                                        .data(medal.image)
                                        .build(),
                                contentDescription = medal.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.primaryContainer,
            ) {
                Text(
                    text = stringResource(R.string.str_contributor_points_fmt, formatCount(points)),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onPrimaryContainer,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun ContributorPlaceholderCard() {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(42.dp).clip(CircleShape).defaultPlaceholder())
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier
                        .width(120.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .defaultPlaceholder(),
                )
                Box(
                    Modifier
                        .width(88.dp)
                        .height(11.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .defaultPlaceholder(),
                )
            }
            Box(
                Modifier
                    .width(56.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .defaultPlaceholder(),
            )
        }
    }
}
