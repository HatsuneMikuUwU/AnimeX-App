@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.api.AniZip
import com.uwu.animex.data.api.AniZipEpisode
import com.uwu.animex.data.api.TenraiEpisodeFlags
import com.uwu.animex.data.download.Downloads
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Progress
import com.uwu.animex.data.model.Episode
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.CompactErrorState
import com.uwu.animex.ui.common.DiscussionListPlaceholder
import com.uwu.animex.ui.common.DiscussionRowPlaceholder
import com.uwu.animex.ui.common.EpisodeMetaChip
import com.uwu.animex.ui.common.EpisodeRowPlaceholder
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.LocalOpenStatusSheet
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.UiState
import com.uwu.animex.ui.common.UiStateContent
import com.uwu.animex.ui.common.UserAvatar
import com.uwu.animex.ui.common.WaitingCardPlaceholder
import com.uwu.animex.ui.common.WavyLinearProgress
import com.uwu.animex.ui.common.animateItemExpressive
import com.uwu.animex.ui.common.coverOrPoster
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.fmtNum
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.icon
import com.uwu.animex.ui.common.rememberHideStats
import com.uwu.animex.ui.common.rememberStatusLongClick
import com.uwu.animex.ui.common.resolvedPoster
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.discussion.CommentInputBar
import com.uwu.animex.ui.discussion.DiscussionRow
import com.uwu.animex.ui.discussion.DiscussionThreadController
import com.uwu.animex.ui.viewmodel.DiscussionViewModel
import com.uwu.animex.ui.viewmodel.PlayerEpisodeList
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.ChevronsUpDown
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import io.github.wolfeleo2.solaricons.lineduotone.Dialog2
import io.github.wolfeleo2.solaricons.lineduotone.MenuDotsVertical
import io.github.wolfeleo2.solaricons.lineduotone.Play
import top.yukonga.miuix.kmp.squircle.squircleSurface

internal fun LazyListScope.watchSimilarFeedItems(
    similar: List<com.uwu.animex.data.api.SimilarMovie>,
    loading: Boolean,
    onOpenAnime: (String) -> Unit,
) {
    when {
        loading && similar.isEmpty() ->
            items(3, key = { "recs-loading-$it" }) {
                WaitingCardPlaceholder(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp))
            }
        similar.isEmpty() ->
            item(key = "recs-empty") {
                Text(
                    AppStrings.get(R.string.str_no_similar_recommendations_for_this_anime),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        else ->
            items(
                similar,
                key = { "yt-rec-${it.movie.id ?: it.movie.title.orEmpty()}" },
                contentType = { "ytRec" },
            ) { sm ->
                YouTubeRecommendationCard(
                    similar = sm,
                    onOpen = onOpenAnime,
                )
            }
    }
}

@Composable
private fun YouTubeRecommendationCard(
    similar: com.uwu.animex.data.api.SimilarMovie,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val movie = similar.movie
    val cs = MaterialTheme.colorScheme
    val statusLongClick = rememberStatusLongClick(movie)
    val openStatus = LocalOpenStatusSheet.current
    val hideStats = rememberHideStats()
    val matchLabel =
        when {
            similar.percent >= 100 -> AppStrings.get(R.string.str_suggestions)
            similar.percent > 0 -> "${similar.percent}%"
            else -> null
        }
    val scoreLabel = movie.score?.takeIf { it.isNotBlank() }?.let { "★ ${it.replace('.', ',')}" }
    val metaChips =
        listOfNotNull(
            movie.type?.takeIf { it.isNotBlank() }?.let(AppStrings::animeType),
            movie.episode_index?.takeIf { it.isNotBlank() }?.let { "Ep $it" },
            movie.year?.takeIf { it.isNotBlank() },
            movie.studio?.takeIf { it.isNotBlank() }
                ?: movie.genre
                    ?.split(',')
                    ?.firstOrNull()
                    ?.trim()
                    ?.takeIf { it.isNotBlank() },
            movie.views?.takeIf { it.isNotBlank() && !hideStats }?.let {
                AppStrings.get(R.string.fmt_views, fmtNum(it))
            },
            movie.favorites?.takeIf { it.isNotBlank() && !hideStats }?.let {
                AppStrings.get(R.string.fmt_favorites, fmtNum(it))
            },
        )
    val synopsis = movie.synopsis?.trim()?.takeIf { it.isNotEmpty() }

    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .hapticClick(
                onLongClick = statusLongClick,
                onClick = { movie.id?.let(onOpen) },
            ).squircleSurface(color = cs.surfaceContainer, cornerRadius = 20.dp)
            .padding(8.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .squircleSurface(color = cs.surfaceContainerHigh, cornerRadius = 14.dp),
        ) {
            Poster(
                movie.coverOrPoster(),
                Modifier.fillMaxSize(),
                radius = 14.dp,
                keepPrevious = true,
            )
            if (matchLabel != null) {
                Text(
                    text = matchLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSecondaryContainer,
                    modifier =
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(cs.secondaryContainer.copy(alpha = 0.94f))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
            if (scoreLabel != null) {
                Text(
                    text = scoreLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier =
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xB8000000))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 0.dp, top = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                Modifier
                    .size(42.dp, 58.dp)
                    .squircleSurface(color = cs.surfaceContainerHigh, cornerRadius = 10.dp),
            ) {
                Poster(
                    movie.resolvedPoster() ?: movie.coverOrPoster(),
                    Modifier.fillMaxSize(),
                    radius = 10.dp,
                    keepPrevious = true,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    movie.title.orEmpty(),
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, lineHeight = 20.sp),
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (metaChips.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 6.dp),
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
            IconButton(
                onClick = hapticClick { openStatus(movie) },
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    SolarIcons.LineDuotone.MenuDotsVertical.imageVector,
                    contentDescription = null,
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        if (synopsis != null) {
            Text(
                text = synopsis,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 4.dp, end = 6.dp, top = 8.dp, bottom = 2.dp),
            )
        }
    }
}

internal fun LazyListScope.watchEpisodeItems(
    movieId: String?,
    list: PlayerEpisodeList,
    currentEpId: String,
    fallbackImage: String?,
    malWatched: Int?,
    aniZip: com.uwu.animex.data.api.AniZipInfo?,
    episodeFlags: TenraiEpisodeFlags,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onDownload: (Episode) -> Unit,
    onPick: (Episode) -> Unit,
) {
    if (movieId == null) {
        item(key = "episodes-unavailable") { WatchMessage(AppStrings.get(R.string.str_episode_list_unavailable), null) }
        return
    }
    val error = list.error
    when {
        error != null && list.episodes.isEmpty() ->
            item(key = "episodes-error") { WatchMessage(error, onRetry) }
        list.loading && list.episodes.isEmpty() ->
            items(8, key = { "episode-placeholder-$it" }) { EpisodeRowPlaceholder(horizontalPadding = 12.dp) }
        else -> {
            val pinned =
                list.episodes.firstOrNull { it.id == currentEpId }
                    ?: list.pinned?.takeIf { it.id == currentEpId }
            val rest = if (pinned == null) list.episodes else list.episodes.filter { it.id != pinned.id }

            @Composable
            fun WatchYouTubeEpisodeRow(ep: Episode) {
                val epNum = ep.index?.trim()?.toIntOrNull()
                val epDownload by remember(ep.id) { Downloads.itemFlow(ep.id) }
                    .collectAsStateWithLifecycle(initialValue = Downloads.item(ep.id))
                YouTubeEpisodeListItem(
                    ep = ep,
                    fallbackImage = fallbackImage,
                    download = epDownload,
                    malWatched = malWatched,
                    meta = epNum?.let { aniZip?.episodes?.get(it) },
                    isFiller = episodeFlags.isFiller(epNum),
                    isRecap = episodeFlags.isRecap(epNum),
                    current = ep.id == currentEpId,
                    onDownload = { onDownload(ep) },
                    onClick = { onPick(ep) },
                )
            }

            if (pinned != null) {
                item(key = "episode-current", contentType = "episode") { WatchYouTubeEpisodeRow(pinned) }
            }
            items(
                rest,
                key = { it.id ?: "${it.index}-${it.title}" },
                contentType = { "episode" },
            ) { ep -> WatchYouTubeEpisodeRow(ep) }
            if (list.moreError) {
                item(key = "episodes-more-error") {
                    WatchMessage(AppStrings.get(R.string.str_failed_to_load_more_episodes), onLoadMore)
                }
            } else if (list.loadingMore) {
                items(3, key = { "episode-more-placeholder-$it" }, contentType = { "episodePlaceholder" }) {
                    EpisodeRowPlaceholder(horizontalPadding = 12.dp)
                }
            }
        }
    }
}

@Composable
private fun YouTubeEpisodeListItem(
    ep: Episode,
    fallbackImage: String?,
    download: Downloads.Item?,
    malWatched: Int?,
    meta: AniZipEpisode?,
    isFiller: Boolean,
    isRecap: Boolean,
    current: Boolean,
    onDownload: () -> Unit,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val hideStats = rememberHideStats()
    val watch by remember(ep.id) { Progress.watchFlow(ep.id) }
        .collectAsStateWithLifecycle(initialValue = Progress.watchOf(ep.id))
    val progress = Progress.fractionOf(watch)
    val doneInMal =
        malWatched != null &&
            (
                ep.index
                    ?.trim()
                    ?.toIntOrNull()
                    ?.let { it <= malWatched } ?: false
            )
    val done = Progress.isDoneWatch(watch) || doneInMal
    val rawTitle = meta?.title?.takeIf { it.isNotBlank() } ?: ep.title?.takeIf { it.isNotBlank() }
    val shownTitle = rememberAutoTranslatedText(rawTitle, debounceMs = 250L)
    val displayTitle =
        if (shownTitle == null) "Episode ${ep.index.orEmpty()}" else "${ep.index.orEmpty()}. $shownTitle"
    val metaChips =
        listOfNotNull(
            meta?.rating?.takeIf { it.isNotBlank() }?.let { AppStrings.get(R.string.fmt_score, it.replace('.', ',')) },
            meta?.runtime?.let { "${it}m" },
            AniZip.formatDate(meta?.airDate) ?: ep.key_time?.takeIf { it.isNotBlank() },
            ep.views?.takeIf { it.isNotBlank() && !hideStats }?.let { AppStrings.get(R.string.fmt_views, fmtNum(it)) },
        )
    val chipContainer = if (current) cs.onPrimaryContainer.copy(alpha = 0.12f) else cs.surfaceContainerHighest
    val chipContent = if (current) cs.onPrimaryContainer else cs.onSurfaceVariant

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .hapticClick(onClick = onClick)
            .squircleSurface(
                color = if (current) cs.primaryContainer else cs.surfaceContainer,
                cornerRadius = 20.dp,
            ).padding(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .size(126.dp, 72.dp)
                .squircleSurface(color = cs.surfaceContainerHighest, cornerRadius = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Poster(
                meta?.image ?: ep.image?.takeIf { it.isNotBlank() } ?: fallbackImage,
                Modifier.fillMaxSize(),
                radius = 10.dp,
                keepPrevious = true,
            )
            if (current) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(cs.scrim.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(cs.primary)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.Play.imageVector,
                            contentDescription = null,
                            tint = cs.onPrimary,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            AppStrings.get(R.string.str_playing_now),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.onPrimary,
                        )
                    }
                }
            } else {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0x99000000)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) {
                        Icon(
                            SolarIcons.LineDuotone.CheckCircle.imageVector,
                            contentDescription = null,
                            tint = Color.White,
                        )
                    } else {
                        Icon(
                            SolarIcons.LineDuotone.Play.imageVector,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (!done && progress > 0f) {
                    WavyLinearProgress(
                        progress = { progress },
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .fillMaxWidth(),
                        color = cs.primary,
                        trackColor = Color(0x66FFFFFF),
                    )
                }
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(
            Modifier
                .weight(1f)
                .heightIn(min = 72.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                displayTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (current) cs.onPrimaryContainer else cs.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (isFiller || isRecap || metaChips.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 6.dp),
                ) {
                    if (isFiller) {
                        EpisodeMetaChip(
                            label = AppStrings.get(R.string.str_episode_filler),
                            containerColor = cs.tertiaryContainer,
                            contentColor = cs.onTertiaryContainer,
                            emphasized = true,
                        )
                    }
                    if (isRecap) {
                        EpisodeMetaChip(
                            label = AppStrings.get(R.string.str_episode_recap),
                            containerColor = cs.secondaryContainer,
                            contentColor = cs.onSecondaryContainer,
                            emphasized = true,
                        )
                    }
                    metaChips.forEach { info ->
                        EpisodeMetaChip(
                            label = info,
                            containerColor = chipContainer,
                            contentColor = chipContent,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun WatchMessage(
    message: String,
    onRetry: (() -> Unit)?,
) {
    if (onRetry != null) {
        CompactErrorState(
            title = AppStrings.get(R.string.str_oops_something_went_wrong),
            detail = message,
            onRetry = onRetry,
        )
    } else {
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun CommentsPreviewCard(
    state: UiState<List<UserApi.Discussion>>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val session by UserSession.user.collectAsStateWithLifecycle()
    val items =
        when (state) {
            is UiState.Ready -> state.value
            else -> emptyList()
        }
    val shape = RoundedCornerShape(14.dp)
    val motion = MaterialTheme.motionScheme
    Column(
        modifier
            .fillMaxWidth()
            .animateContentSize(motion.defaultSpatialSpec())
            .hapticClick(onClick = onClick)
            .clip(shape)
            .background(cs.surfaceContainer)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                AppStrings.get(R.string.str_comments),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.weight(1f))
            Icon(
                SolarIcons.LineDuotone.ChevronsUpDown.imageVector,
                contentDescription = null,
                tint = cs.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        val phase =
            when {
                state is UiState.Loading -> 0
                state is UiState.Error -> 1
                items.isEmpty() -> 2
                else -> 3
            }
        AnimatedContent(
            targetState = phase,
            transitionSpec = { AppMotion.crossfade(motion) },
            label = "comments-preview",
        ) { p ->
            when (p) {
                0 ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(26.dp).clip(CircleShape).defaultPlaceholder())
                        Spacer(Modifier.width(10.dp))
                        Text(
                            AppStrings.get(R.string.str_loading_comments),
                            modifier = Modifier.weight(1f).defaultPlaceholder(),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                        )
                    }
                1 ->
                    Text(
                        AppStrings.get(R.string.str_failed_to_load_comments_tap_to),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                2 ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UserAvatar(session?.username, size = 26.dp, pokemon = session?.image)
                        Spacer(Modifier.width(10.dp))
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(cs.surfaceContainerHigh)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                AppStrings.get(R.string.str_add_a_comment),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                else -> {
                    val top = items.firstOrNull()
                    if (top != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            UserAvatar(top.username, size = 26.dp, pokemon = top.pokemon ?: top.image)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                buildAnnotatedString {
                                    top.username?.takeIf { it.isNotBlank() }?.let { u ->
                                        withStyle(
                                            SpanStyle(
                                                color = cs.onSurfaceVariant,
                                                fontWeight = FontWeight.Medium,
                                            ),
                                        ) {
                                            append("@$u  ")
                                        }
                                    }
                                    append(top.body())
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun EpisodeCommentsPanel(
    viewModel: DiscussionViewModel,
    onClose: () -> Unit,
    onNeedLogin: () -> Unit,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val snackbar = remember { SnackbarHostState() }
    val snackScope = rememberCoroutineScope()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sending by viewModel.sending.collectAsStateWithLifecycle()
    val actionBusy by viewModel.actionBusy.collectAsStateWithLifecycle()
    val loadingMore by viewModel.loadingMore.collectAsStateWithLifecycle()
    val hasMore by viewModel.hasMore.collectAsStateWithLifecycle()
    val loadMoreError by viewModel.loadMoreError.collectAsStateWithLifecycle()
    val session by UserSession.user.collectAsStateWithLifecycle()
    val loggedIn = session?.isAuthenticated == true
    val draftState = rememberTextFieldState()
    val threadCtrl =
        remember(viewModel, draftState) {
            DiscussionThreadController(
                viewModel = viewModel,
                getDraft = { draftState.text.toString() },
                setDraft = { draftState.setTextAndPlaceCursorAtEnd(it) },
            )
        }
    val replyTarget = threadCtrl.replyTarget
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val items =
        when (val s = state) {
            is UiState.Ready -> s.value
            else -> emptyList()
        }

    BackHandler(enabled = replyTarget != null) { threadCtrl.cancelReply() }

    LaunchedEffect(viewModel) {
        viewModel.sendError.collect { snackbar.show(snackScope, it) }
    }
    LaunchedEffect(replyTarget) {
        if (replyTarget != null) {
            val _ = runCatching { focusRequester.requestFocus() }
        }
    }

    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(nearEnd, hasMore, loadingMore, loadMoreError, items.size) {
        if (nearEnd && hasMore && !loadingMore && !loadMoreError && items.isNotEmpty()) {
            viewModel.loadMore()
        }
    }

    Column(modifier.background(cs.background)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                AppStrings.get(R.string.str_comments),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = hapticClick(block = onClose), shapes = IconButtonDefaults.shapes()) {
                Icon(SolarIcons.LineDuotone.CloseCircle.imageVector, contentDescription = null)
            }
        }
        HorizontalDivider(color = cs.outlineVariant)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            UiStateContent(
                state = state,
                onRetry = { viewModel.refresh() },
                loading = { DiscussionListPlaceholder() },
            ) { _ ->
                if (items.isEmpty()) {
                    AnimatedEmptyState(
                        icon = SolarIcons.LineDuotone.Dialog2.imageVector,
                        title = AppStrings.get(R.string.str_no_comments_yet),
                        message = AppStrings.get(R.string.str_be_the_first),
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(items, key = { index, d -> d.id ?: "item-$index" }) { _, d ->
                            val thread = d.id?.takeIf(String::isNotBlank)?.let(threadCtrl::threadOf)
                            DiscussionRow(
                                discussion = d,
                                currentUserId = session?.id,
                                loggedIn = loggedIn,
                                isEpisode = true,
                                actionBusy = actionBusy || sending,
                                thread = thread,
                                onToggleReplies = { threadCtrl.toggleThread(d) },
                                onStartReply = threadCtrl::startReply,
                                onEdit = { item, text, onComplete ->
                                    viewModel.edit(item, text) {
                                        onComplete()
                                        snackbar.show(snackScope, AppStrings.get(R.string.str_comment_updated))
                                    }
                                },
                                onDelete = { item, onComplete ->
                                    viewModel.delete(item) {
                                        onComplete()
                                        snackbar.show(snackScope, AppStrings.get(R.string.str_comment_deleted))
                                    }
                                },
                                onReport = { item, onComplete ->
                                    viewModel.report(item) {
                                        onComplete()
                                        snackbar.show(snackScope, AppStrings.get(R.string.str_report_sent))
                                    }
                                },
                                onReact = { item, type -> viewModel.react(item, type) },
                                onReplyEdit = { reply, text, onComplete ->
                                    viewModel.editReply(reply, text) {
                                        thread?.let { t ->
                                            t.replies =
                                                t.replies.map {
                                                    if (it.id == reply.id) {
                                                        it.copy(
                                                            text = text,
                                                            message = text,
                                                            content = text,
                                                            timeUpdated = "1",
                                                        )
                                                    } else {
                                                        it
                                                    }
                                                }
                                        }
                                        onComplete()
                                        snackbar.show(snackScope, AppStrings.get(R.string.str_comment_updated))
                                    }
                                },
                                onReplyDelete = { reply, onComplete ->
                                    viewModel.deleteReply(reply) {
                                        thread?.let { t ->
                                            t.replies = t.replies.filterNot { it.id == reply.id }
                                        }
                                        onComplete()
                                        snackbar.show(snackScope, AppStrings.get(R.string.str_comment_deleted))
                                    }
                                },
                                onReplyReport = { reply, onComplete ->
                                    viewModel.reportReply(reply) {
                                        onComplete()
                                        snackbar.show(snackScope, AppStrings.get(R.string.str_report_sent))
                                    }
                                },
                                onReplyReact = { reply, type ->
                                    viewModel.reactReply(reply, type) { updated ->
                                        thread?.let { t ->
                                            t.replies = t.replies.map { if (it.id == updated.id) updated else it }
                                        }
                                    }
                                },
                                onOpenProfile = onOpenProfile,
                                modifier = animateItemExpressive(),
                            )
                        }
                        if (loadMoreError) {
                            item(key = "load-more-retry") {
                                TextButton(
                                    onClick = hapticClick { viewModel.retryLoadMore() },
                                    modifier = Modifier.fillMaxWidth(),
                                    shapes = ButtonDefaults.shapes(),
                                ) { Text(AppStrings.get(R.string.str_failed_to_load_more_try_again)) }
                            }
                        } else if (loadingMore) {
                            items(
                                count = 2,
                                key = { "load-more-placeholder-$it" },
                            ) { index ->
                                DiscussionRowPlaceholder(fraction = listOf(0.7f, 0.5f)[index % 2])
                            }
                        }
                    }
                }
            }
            FloatingBulletinHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter))
        }
        CommentInputBar(
            draftState = draftState,
            loggedIn = loggedIn,
            sending = sending,
            username = session?.username,
            placeholder = if (replyTarget !=
                null
            ) {
                AppStrings.get(R.string.str_write_a_reply)
            } else {
                AppStrings.get(R.string.str_write_a_comment)
            },
            replyTo = replyTarget,
            onCancelReply = threadCtrl::cancelReply,
            focusRequester = focusRequester,
            onNeedLogin = onNeedLogin,
            onSend = { text ->
                val target = replyTarget
                draftState.clearText()
                if (target == null) {
                    viewModel.send(
                        text = text,
                        onFailure = {
                            if (draftState.text.isEmpty()) {
                                draftState.setTextAndPlaceCursorAtEnd(text)
                            }
                        },
                    ) {
                        val _ = runCatching { listState.requestScrollToItem(0) }
                    }
                } else {
                    threadCtrl.replyTarget = null
                    viewModel.reply(
                        discussion = target.parent,
                        text = text,
                        onFailure = {
                            if (draftState.text.isEmpty()) {
                                draftState.setTextAndPlaceCursorAtEnd(text)
                            }
                            if (threadCtrl.replyTarget == null) {
                                threadCtrl.replyTarget = target
                            }
                        },
                    ) {
                        snackbar.show(snackScope, AppStrings.get(R.string.str_reply_sent))
                        target.parent.id?.takeIf(String::isNotBlank)?.let { id ->
                            threadCtrl.loadThread(target.parent, threadCtrl.threadOf(id))
                        }
                    }
                }
            },
        )
    }
}
