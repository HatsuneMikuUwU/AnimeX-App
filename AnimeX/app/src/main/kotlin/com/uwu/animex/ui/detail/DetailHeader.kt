@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.uwu.animex.ui.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.ArtworkOverrides
import com.uwu.animex.data.model.Episode
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.tracker.SyncSource
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.ExpressiveChip
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.coverOrPoster
import com.uwu.animex.ui.common.formatReadableDate
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.icon
import com.uwu.animex.ui.common.isLandscape
import com.uwu.animex.ui.common.label
import com.uwu.animex.ui.common.releaseYearLabel
import com.uwu.animex.ui.common.resolvedPoster
import com.uwu.animex.ui.viewmodel.AnimeScoreInfo
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Play
import io.github.wolfeleo2.solaricons.lineduotone.Rss
import io.github.wolfeleo2.solaricons.lineduotone.Stopwatch
import io.github.wolfeleo2.solaricons.lineduotone.Tv
import kotlinx.coroutines.flow.map

@Composable
internal fun Header(
    id: String,
    m: Movie?,
    eps: List<Episode>,
    playTarget: Episode?,
    isResume: Boolean,
    isContinueNext: Boolean,
    resolving: Boolean,
    histIdx: String?,
    onPlay: (Episode) -> Unit,
    isWaiting: Boolean = false,
    onOpenPosters: () -> Unit = {},
    onOpenCovers: () -> Unit = {},
    cuplixEnabled: Boolean = true,
    onOpenMovieCuplix: () -> Unit = {},
    onOpenMovieContributors: () -> Unit = {},
    scores: AnimeScoreInfo = AnimeScoreInfo(),
    syncSource: SyncSource = SyncSource.LOCAL,
    clearLogoUrl: String? = null,
    onOpen: (String) -> Unit = {},
    snackbar: SnackbarHostState? = null,
    modifier: Modifier = Modifier,
) {
    if (m == null) return
    if (isLandscape()) {
        HeaderLandscape(
            m = m,
            eps = eps,
            playTarget = playTarget,
            isResume = isResume,
            isContinueNext = isContinueNext,
            resolving = resolving,
            histIdx = histIdx,
            onPlay = onPlay,
            isWaiting = isWaiting,
            onOpenPosters = onOpenPosters,
            onOpenCovers = onOpenCovers,
            cuplixEnabled = cuplixEnabled,
            onOpenMovieCuplix = onOpenMovieCuplix,
            onOpenMovieContributors = onOpenMovieContributors,
            scores = scores,
            syncSource = syncSource,
            onOpen = onOpen,
            snackbar = snackbar,
        )
        return
    }
    val artworkOverrides by ArtworkOverrides.overrides.collectAsStateWithLifecycle()
    val clearLogoEnabled by ArtworkOverrides.clearLogoEnabled.collectAsStateWithLifecycle()
    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(28.dp)),
        ) {
            Poster(
                m.coverOrPoster(artworkOverrides),
                Modifier.fillMaxSize(),
                28.dp,
                keepPrevious = true,
            )
            if (clearLogoEnabled && !clearLogoUrl.isNullOrBlank()) {
                val ctx = LocalContext.current
                val logoReq =
                    remember(clearLogoUrl, ctx) {
                        ImageRequest
                            .Builder(ctx)
                            .data(clearLogoUrl)
                            .crossfade(false)
                            .build()
                    }
                var logoLoaded by remember(clearLogoUrl) { mutableStateOf(false) }
                var logoFailed by remember(clearLogoUrl) { mutableStateOf(false) }
                if (!logoFailed) {
                    if (logoLoaded) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.35f to Color.Transparent,
                                        1f to Color.Black.copy(alpha = 0.62f),
                                    ),
                                ),
                        )
                    }
                    AsyncImage(
                        model = logoReq,
                        contentDescription = m.title.orEmpty(),
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.BottomCenter,
                        onSuccess = { logoLoaded = true },
                        onError = { logoFailed = true },
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .fillMaxWidth(0.68f)
                                .heightIn(max = 68.dp),
                    )
                }
            }
        }
        Row(Modifier.padding(16.dp)) {
            Poster(
                m.resolvedPoster(artworkOverrides),
                Modifier.size(120.dp, 180.dp),
                18.dp,
                keepPrevious = true,
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    m.title.orEmpty(),
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                HeaderMeta(m, eps, Modifier.padding(top = 8.dp))
            }
        }
        val genres =
            m.genre
                .orEmpty()
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        if (genres.isNotEmpty()) {
            LazyRow(
                contentPadding =
                    androidx.compose.foundation.layout
                        .PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(genres, key = { it }, contentType = { "genre" }) { g ->
                    ExpressiveChip(
                        label = g,
                        onClick = {},
                        modifier = Modifier,
                        hapticEnabled = false,
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = playTarget != null || resolving,
            enter = AppMotion.expandEnter(),
            exit = AppMotion.expandExit(),
        ) {
            Button(
                onClick = hapticClick { playTarget?.let(onPlay) },
                shapes = ButtonDefaults.shapes(),
                enabled = playTarget != null && !resolving,
                modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 56.dp),
            ) {
                if (resolving) {
                    AppLoadingIndicator(
                        Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (playTarget == null && histIdx != null) {
                            AppStrings.get(R.string.fmt_resume_episode, histIdx)
                        } else {
                            AppStrings.get(R.string.settings_loading_wait)
                        },
                    )
                } else {
                    Icon(
                        SolarIcons.LineDuotone.Play.imageVector,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            isContinueNext && playTarget != null ->
                                AppStrings.get(R.string.fmt_continue_to_episode, playTarget.index.orEmpty())
                            isResume && playTarget != null ->
                                AppStrings.get(R.string.fmt_resume_episode, playTarget.index.orEmpty())
                            playTarget != null ->
                                AppStrings.get(R.string.fmt_play_episode, playTarget.index.orEmpty())
                            else -> AppStrings.get(R.string.str_no_episodes_yet)
                        },
                    )
                }
            }
        }
        StatStrip(m, isWaiting, scores = scores, syncSource = syncSource, modifier = Modifier.padding(top = 4.dp))
        GalleryEntryRow(
            onOpenPosters = onOpenPosters,
            onOpenCovers = onOpenCovers,
        )
        CuplixEntryRow(
            cuplixEnabled = cuplixEnabled,
            onOpenCuplix = onOpenMovieCuplix,
            onOpenContributors = onOpenMovieContributors,
        )
        if (!m.synopsis.isNullOrBlank()) {
            ExpandableSynopsis(
                m.synopsis,
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
            )
        }
        InfoSection(m, scores = scores, syncSource = syncSource, onOpen = onOpen, snackbar = snackbar)
    }
}

@Composable
internal fun HeaderMeta(
    m: Movie,
    eps: List<Episode>,
    modifier: Modifier = Modifier,
) {
    val epCount = eps.mapNotNull { it.index?.toIntOrNull() }.maxOrNull() ?: eps.size
    val lines =
        listOfNotNull(
            (
                listOfNotNull(
                    m.type
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?.let(AppStrings::animeType),
                    releaseYearLabel(m),
                )
            ).joinToString(" • ")
                .takeIf { it.isNotEmpty() }
                ?.let { SolarIcons.LineDuotone.Tv.imageVector to it },
            m.status
                .cleanInfo()
                ?.let { AppStrings.airingStatus(it.toTitleCase()) }
                ?.let { SolarIcons.LineDuotone.Rss.imageVector to it },
            epCount.takeIf { it > 0 }?.let {
                SolarIcons.LineDuotone.Stopwatch.imageVector to
                    AppStrings.get(R.string.fmt_episodes_count, it)
            },
        )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        lines.forEach { (icon, text) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun HeaderLandscape(
    m: Movie,
    eps: List<Episode>,
    playTarget: Episode?,
    isResume: Boolean,
    isContinueNext: Boolean,
    resolving: Boolean,
    histIdx: String?,
    onPlay: (Episode) -> Unit,
    isWaiting: Boolean,
    onOpenPosters: () -> Unit = {},
    onOpenCovers: () -> Unit = {},
    cuplixEnabled: Boolean = true,
    onOpenMovieCuplix: () -> Unit = {},
    onOpenMovieContributors: () -> Unit = {},
    scores: AnimeScoreInfo = AnimeScoreInfo(),
    syncSource: SyncSource = SyncSource.LOCAL,
    onOpen: (String) -> Unit = {},
    snackbar: SnackbarHostState? = null,
) {
    val artworkOverrides by ArtworkOverrides.overrides.collectAsStateWithLifecycle()
    Row(Modifier.fillMaxWidth().padding(16.dp)) {
        Poster(
            m.resolvedPoster(artworkOverrides),
            Modifier
                .width(170.dp)
                .aspectRatio(2f / 3f),
            18.dp,
            keepPrevious = true,
        )
        Spacer(Modifier.width(20.dp))
        Column(Modifier.weight(1f)) {
            Text(
                m.title.orEmpty(),
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            HeaderMeta(m, eps, Modifier.padding(top = 8.dp))
            val genres =
                m.genre
                    .orEmpty()
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
            if (genres.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(genres, key = { it }, contentType = { "genre" }) { g ->
                        ExpressiveChip(label = g, onClick = {}, modifier = Modifier, hapticEnabled = false)
                    }
                }
            }
            AnimatedVisibility(
                visible = playTarget != null || resolving,
                enter = AppMotion.expandEnter(),
                exit = AppMotion.expandExit(),
            ) {
                Button(
                    onClick = hapticClick { playTarget?.let(onPlay) },
                    shapes = ButtonDefaults.shapes(),
                    enabled = playTarget != null && !resolving,
                    modifier = Modifier.widthIn(min = 220.dp).padding(top = 16.dp).heightIn(min = 56.dp),
                ) {
                    if (resolving) {
                        AppLoadingIndicator(Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (playTarget == null && histIdx != null) {
                                AppStrings.get(R.string.fmt_resume_episode, histIdx)
                            } else {
                                AppStrings.get(R.string.settings_loading_wait)
                            },
                        )
                    } else {
                        Icon(
                            SolarIcons.LineDuotone.Play.imageVector,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when {
                                isContinueNext && playTarget != null ->
                                    AppStrings.get(R.string.fmt_continue_to_episode, playTarget.index.orEmpty())
                                isResume && playTarget != null -> AppStrings.get(
                                    R.string.fmt_resume_episode,
                                    playTarget.index.orEmpty(),
                                )
                                playTarget != null -> AppStrings.get(
                                    R.string.fmt_play_episode,
                                    playTarget.index.orEmpty(),
                                )
                                else -> AppStrings.get(R.string.str_no_episodes_yet)
                            },
                        )
                    }
                }
            }
            StatStrip(
                m,
                isWaiting,
                scores = scores,
                syncSource = syncSource,
                modifier = Modifier.padding(top = 16.dp),
                inset = 0.dp,
            )
            GalleryEntryRow(
                onOpenPosters = onOpenPosters,
                onOpenCovers = onOpenCovers,
                inset = 0.dp,
            )
            CuplixEntryRow(
                cuplixEnabled = cuplixEnabled,
                onOpenCuplix = onOpenMovieCuplix,
                onOpenContributors = onOpenMovieContributors,
                inset = 0.dp,
            )
            if (!m.synopsis.isNullOrBlank()) {
                ExpandableSynopsis(
                    m.synopsis,
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
            InfoSection(m, scores = scores, syncSource = syncSource, inset = 0.dp, onOpen = onOpen, snackbar = snackbar)
        }
    }
}

internal fun airedDates(m: Movie): Pair<String, String>? {
    val start = formatReadableDate(m.aired_start) ?: return null
    val finished = isAiredFinished(m.status)
    val end =
        if (finished) {
            formatReadableDate(m.aired_end) ?: "?"
        } else {
            "?"
        }
    return start to end
}

internal fun isAiredFinished(status: String?): Boolean {
    val s = status?.lowercase()?.trim().orEmpty()
    if (s.isEmpty()) return false
    return s.contains("complete") ||
        s.contains("finished") ||
        s.contains("selesai") ||
        s.contains("ended") ||
        s == "done"
}
