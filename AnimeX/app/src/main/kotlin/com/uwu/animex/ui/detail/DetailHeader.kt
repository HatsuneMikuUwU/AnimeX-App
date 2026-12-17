@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.uwu.animex.ui.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.RssFeed
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.ui.viewmodel.AnimeScoreInfo
import com.uwu.animex.ui.viewmodel.TrackerLink
import com.uwu.animex.ui.viewmodel.TrackerStaff
import com.uwu.animex.ui.viewmodel.TrackerTag
import com.uwu.animex.data.api.Translator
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
import com.uwu.animex.ui.common.fmtNum
import com.uwu.animex.ui.common.formatReadableDate
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.icon
import com.uwu.animex.ui.common.isLandscape
import com.uwu.animex.ui.common.label
import com.uwu.animex.ui.common.releaseYearLabel
import com.uwu.animex.ui.common.resolvedPoster
import kotlinx.coroutines.flow.map
import java.util.Locale
import top.yukonga.miuix.kmp.squircle.squircleSurface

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
        )
        return
    }
    val artworkOverrides by ArtworkOverrides.overrides.collectAsState()
    Column(modifier) {
        Poster(
            m.coverOrPoster(artworkOverrides),
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp)
                .aspectRatio(16f / 9f),
            28.dp,
            keepPrevious = true,
        )
        Row(Modifier.padding(16.dp)) {
            Poster(
                m.resolvedPoster(artworkOverrides),
                Modifier.size(120.dp, 180.dp),
                18.dp,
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
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null)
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
        InfoSection(m, scores = scores, syncSource = syncSource)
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
                ?.let { Icons.Outlined.Tv to it },
            m.status
                .cleanInfo()
                ?.let { AppStrings.airingStatus(it.toTitleCase()) }
                ?.let { Icons.Outlined.RssFeed to it },
            epCount.takeIf { it > 0 }?.let { Icons.Outlined.Timer to AppStrings.get(R.string.fmt_episodes_count, it) },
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

internal val InfoCardShape = RoundedCornerShape(24.dp)

internal fun String?.cleanInfo(): String? =
    this?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) && !it.equals("unknown", true) }

internal fun String.toTitleCase(): String =
    lowercase().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.titlecase() } }

internal data class StripItem(
    val label: String,
    val value: String,
    val icon: ImageVector,
    val container: Color,
    val content: Color,
    val colored: Boolean = true,
)

@Composable
internal fun StatStrip(
    m: Movie,
    isWaiting: Boolean,
    scores: AnimeScoreInfo = AnimeScoreInfo(),
    syncSource: SyncSource = SyncSource.LOCAL,
    modifier: Modifier = Modifier,
    inset: Dp = 16.dp,
) {
    val scheme = MaterialTheme.colorScheme
    val neutral = scheme.surfaceContainer
    val onNeutral = scheme.onSurface
    val hideStats = com.uwu.animex.ui.common
        .rememberHideStats()
    val ongoing = !isWaiting && !isAiredFinished(m.status)
    val showMalScore = syncSource == SyncSource.MAL || syncSource == SyncSource.LOCAL
    val showAniScore = syncSource == SyncSource.ANILIST || syncSource == SyncSource.LOCAL
    val scorePalette =
        listOf(
            scheme.primaryContainer to scheme.onPrimaryContainer,
            scheme.secondaryContainer to scheme.onSecondaryContainer,
            scheme.tertiaryContainer to scheme.onTertiaryContainer,
        )
    val malScoreTile =
        if (showMalScore) {
            scores.malScore?.takeIf { it > 0.0 }?.let { score ->
                StripItem(
                    label = AppStrings.get(R.string.fmt_tracker_score, "MAL"),
                    value = String.format(Locale.US, "%.2f", score),
                    icon = Icons.Outlined.Star,
                    container = scheme.primaryContainer,
                    content = scheme.onPrimaryContainer,
                )
            }
        } else {
            null
        }
    val aniScoreTile =
        if (showAniScore) {
            scores.aniListScore?.takeIf { it > 0 }?.let { score ->
                val (container, content) =
                    if (malScoreTile != null) {
                        scheme.secondaryContainer to scheme.onSecondaryContainer
                    } else {
                        scheme.primaryContainer to scheme.onPrimaryContainer
                    }
                StripItem(
                    label = AppStrings.get(R.string.fmt_tracker_score, "AniList"),
                    value = "$score%",
                    icon = Icons.Outlined.Star,
                    container = container,
                    content = content,
                )
            }
        } else {
            null
        }
    val scoreCount = (if (malScoreTile != null) 1 else 0) + (if (aniScoreTile != null) 1 else 0)
    val baseItems =
        listOfNotNull(
            if (!hideStats && !isWaiting && m.views.orEmpty().isNotBlank()) {
                StripItem(
                    AppStrings.get(R.string.str_views),
                    fmtNum(m.views),
                    Icons.Outlined.PlayCircleOutline,
                    scheme.primaryContainer,
                    scheme.onPrimaryContainer,
                )
            } else {
                null
            },
            m.duration.cleanInfo()?.let {
                StripItem(
                    AppStrings.get(R.string.str_duration),
                    AppStrings.animeDuration(it),
                    Icons.Outlined.Timer,
                    neutral,
                    onNeutral,
                    colored = false,
                )
            },
            if (!hideStats && m.favorites.orEmpty().isNotBlank()) {
                StripItem(
                    AppStrings.get(R.string.str_favorites),
                    fmtNum(m.favorites),
                    Icons.Outlined.FavoriteBorder,
                    scheme.secondaryContainer,
                    scheme.onSecondaryContainer,
                )
            } else {
                null
            },
            m.season
                .cleanInfo()
                ?.let {
                    StripItem(
                        AppStrings.get(R.string.str_season),
                        AppStrings.animeSeason(it),
                        Icons.Outlined.WbSunny,
                        neutral,
                        onNeutral,
                        colored = false,
                    )
                },
            m.studio.cleanInfo()?.let {
                StripItem(
                    AppStrings.get(R.string.str_studios),
                    it,
                    Icons.Outlined.Business,
                    scheme.tertiaryContainer,
                    scheme.onTertiaryContainer,
                )
            },
            listOfNotNull(
                m.day.cleanInfo()?.let(AppStrings::dayName),
                m.time.cleanInfo()?.let(AppStrings::scheduleTime),
            ).takeIf { ongoing && it.isNotEmpty() }
                ?.let {
                    StripItem(
                        AppStrings.get(R.string.nav_schedule),
                        it.joinToString(" • "),
                        Icons.Outlined.Schedule,
                        neutral,
                        onNeutral,
                        colored = false,
                    )
                },
        )
    if (scoreCount == 0 && baseItems.isEmpty()) return
    val styledBaseItems =
        baseItems.mapIndexed { index, item ->
            val colors = scorePalette.getOrNull(scoreCount + index)
            if (colors != null) {
                item.copy(container = colors.first, content = colors.second, colored = true)
            } else {
                item.copy(container = neutral, content = onNeutral, colored = false)
            }
        }
    var lastMalTile by remember { mutableStateOf<StripItem?>(null) }
    if (malScoreTile != null) lastMalTile = malScoreTile
    var lastAniTile by remember { mutableStateOf<StripItem?>(null) }
    if (aniScoreTile != null) lastAniTile = aniScoreTile
    val scoreEnter = fadeIn(tween(240)) + expandHorizontally(tween(280), expandFrom = Alignment.Start)
    val scoreExit = fadeOut(tween(180)) + shrinkHorizontally(tween(220), shrinkTowards = Alignment.Start)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = inset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = malScoreTile != null,
            enter = scoreEnter,
            exit = scoreExit,
        ) {
            lastMalTile?.let { tile ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StripTile(tile)
                    if (aniScoreTile != null || styledBaseItems.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = aniScoreTile != null,
            enter = scoreEnter,
            exit = scoreExit,
        ) {
            lastAniTile?.let { tile ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StripTile(tile)
                    if (styledBaseItems.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                    }
                }
            }
        }
        styledBaseItems.forEachIndexed { index, item ->
            key(item.label) {
                StripTile(item)
            }
            if (index < styledBaseItems.lastIndex) {
                Spacer(Modifier.width(8.dp))
            }
        }
    }
}

@Composable
internal fun StripTile(item: StripItem) {
    val colorSpec = tween<Color>(durationMillis = 260)
    val containerColor by animateColorAsState(
        targetValue = item.container,
        animationSpec = colorSpec,
        label = "stripTileContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = item.content,
        animationSpec = colorSpec,
        label = "stripTileContent",
    )
    val iconTint by animateColorAsState(
        targetValue = if (item.colored) item.content else MaterialTheme.colorScheme.primary,
        animationSpec = colorSpec,
        label = "stripTileIcon",
    )
    val labelColor by animateColorAsState(
        targetValue =
            if (item.colored) {
                item.content.copy(alpha = 0.8f)
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        animationSpec = colorSpec,
        label = "stripTileLabel",
    )
    Box(
        modifier = Modifier.squircleSurface(color = containerColor, cornerRadius = 20.dp),
    ) {
        Column(Modifier.widthIn(max = 320.dp).padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    item.icon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = iconTint,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    item.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = labelColor,
                )
            }
            Text(
                item.value,
                color = contentColor,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
internal fun CardLabel(
    label: String,
    icon: ImageVector?,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun InfoTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(label, icon)
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
internal fun SynonymsTile(
    titles: List<String>,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(AppStrings.get(R.string.str_alternative_titles), Icons.Outlined.Translate)
            FlowRow(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                titles.forEach { t ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Text(
                            t,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }
}

internal const val SynopsisCollapsedLines = 5

@Composable
internal fun ExpandableSynopsis(
    text: String,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    var overflowing by remember(text) { mutableStateOf(false) }
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(AppStrings.get(R.string.str_synopsis), Icons.Outlined.Description)
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
                maxLines = if (expanded) Int.MAX_VALUE else SynopsisCollapsedLines,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!expanded && it.hasVisualOverflow) overflowing = true },
                modifier = Modifier.padding(top = 8.dp),
            )
            if (overflowing || expanded) {
                val rotation by animateFloatAsState(
                    targetValue = if (expanded) 180f else 0f,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "synopsis-chevron",
                )
                Surface(
                    onClick = hapticClick { expanded = !expanded },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.align(Alignment.End).padding(top = 12.dp),
                ) {
                    Row(
                        Modifier.padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (expanded) AppStrings.get(R.string.str_close) else AppStrings.get(R.string.str_more),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Icon(
                            Icons.Outlined.ExpandMore,
                            contentDescription = if (expanded) {
                                AppStrings.get(
                                    R.string.str_close_synopsis,
                                )
                            } else {
                                AppStrings.get(R.string.str_read_more)
                            },
                            modifier = Modifier.padding(start = 2.dp).size(18.dp).rotate(rotation),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun InfoSection(
    m: Movie,
    scores: AnimeScoreInfo = AnimeScoreInfo(),
    syncSource: SyncSource = SyncSource.LOCAL,
    modifier: Modifier = Modifier,
    inset: Dp = 16.dp,
) {
    val showMal = syncSource == SyncSource.MAL || syncSource == SyncSource.LOCAL
    val showAni = syncSource == SyncSource.ANILIST || syncSource == SyncSource.LOCAL
    val trackerStats = buildTrackerStatEntries(scores, showMal = showMal, showAni = showAni)
    val trackerTitle =
        when (syncSource) {
            SyncSource.MAL -> "MyAnimeList"
            SyncSource.ANILIST -> "AniList"
            SyncSource.LOCAL -> "MAL & AniList"
        }
    val tags = if (showAni) scores.tags else emptyList()
    val staff = if (showAni) scores.staff else emptyList()
    val background = if (showMal) scores.malBackground?.takeIf { it.isNotBlank() } else null
    val links = buildTrackerLinks(scores, showMal = showMal, showAni = showAni)
    val aired = airedDates(m)
    val period =
        aired?.let {
            if (isAiredFinished(m.status)) {
                Triple(
                    AppStrings.get(R.string.str_airing_period),
                    "${it.first} – ${it.second}",
                    Icons.Outlined.CalendarMonth,
                )
            } else {
                Triple(AppStrings.get(R.string.str_airing_start), it.first, Icons.Outlined.CalendarMonth)
            }
        }
    val synonyms =
        m.synonyms
            .cleanInfo()
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.takeIf { it.isNotEmpty() }
    val hasAnyTracker =
        trackerStats.isNotEmpty() || tags.isNotEmpty() || staff.isNotEmpty() || background != null || links.isNotEmpty()
    if (!hasAnyTracker && period == null && synonyms == null) return
    var lastTrackerStats by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    if (trackerStats.isNotEmpty()) lastTrackerStats = trackerStats
    var lastTags by remember { mutableStateOf<List<TrackerTag>>(emptyList()) }
    if (tags.isNotEmpty()) lastTags = tags
    var lastStaff by remember { mutableStateOf<List<TrackerStaff>>(emptyList()) }
    if (staff.isNotEmpty()) lastStaff = staff
    var lastBackground by remember { mutableStateOf<String?>(null) }
    if (background != null) lastBackground = background
    var lastLinks by remember { mutableStateOf<List<TrackerLink>>(emptyList()) }
    if (links.isNotEmpty()) lastLinks = links
    val sectionEnter = fadeIn(tween(240)) + expandVertically(tween(280))
    val sectionExit = fadeOut(tween(180)) + shrinkVertically(tween(220))
    Column(
        modifier.fillMaxWidth().padding(horizontal = inset).padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimatedVisibility(visible = trackerStats.isNotEmpty(), enter = sectionEnter, exit = sectionExit) {
            if (lastTrackerStats.isNotEmpty()) {
                TrackerStatsCard(
                    title = trackerTitle,
                    entries = lastTrackerStats,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        AnimatedVisibility(visible = tags.isNotEmpty(), enter = sectionEnter, exit = sectionExit) {
            if (lastTags.isNotEmpty()) {
                TrackerTagsCard(tags = lastTags, modifier = Modifier.fillMaxWidth())
            }
        }
        AnimatedVisibility(visible = staff.isNotEmpty(), enter = sectionEnter, exit = sectionExit) {
            if (lastStaff.isNotEmpty()) {
                TrackerStaffCard(staff = lastStaff, modifier = Modifier.fillMaxWidth())
            }
        }
        AnimatedVisibility(visible = background != null, enter = sectionEnter, exit = sectionExit) {
            lastBackground?.let { bg ->
                TrackerBackgroundCard(text = bg, modifier = Modifier.fillMaxWidth())
            }
        }
        period?.let { (label, value, icon) -> InfoTile(label, value, Modifier.fillMaxWidth(), icon) }
        synonyms?.let { SynonymsTile(it, Modifier.fillMaxWidth()) }
        AnimatedVisibility(visible = links.isNotEmpty(), enter = sectionEnter, exit = sectionExit) {
            if (lastLinks.isNotEmpty()) {
                TrackerLinksCard(links = lastLinks, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun StaggeredTwoColumnGrid(
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    content: @Composable () -> Unit,
) {
    Layout(
        content = content,
        modifier = modifier,
    ) { measurables, constraints ->
        val gapPx = spacing.roundToPx()
        val colWidth = ((constraints.maxWidth - gapPx).coerceAtLeast(0)) / 2
        val itemConstraints =
            constraints.copy(
                minWidth = colWidth,
                maxWidth = colWidth,
                minHeight = 0,
            )
        val placeables = measurables.map { it.measure(itemConstraints) }
        val colHeights = IntArray(2)
        val positions = ArrayList<Pair<Int, Int>>(placeables.size)
        for (p in placeables) {
            val col = if (colHeights[0] <= colHeights[1]) 0 else 1
            val x = col * (colWidth + gapPx)
            val y = colHeights[col]
            positions.add(x to y)
            colHeights[col] = y + p.height + gapPx
        }
        val totalHeight = (maxOf(colHeights[0], colHeights[1]) - gapPx).coerceAtLeast(0)
        layout(constraints.maxWidth, totalHeight) {
            placeables.forEachIndexed { index, p ->
                val (x, y) = positions[index]
                p.placeRelative(x, y)
            }
        }
    }
}

@Composable
private fun TrackerStatsCard(
    title: String,
    entries: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(title, Icons.Outlined.Leaderboard)
            StaggeredTwoColumnGrid(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                spacing = 8.dp,
            ) {
                entries.forEach { (label, value) ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = value,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackerTagsCard(
    tags: List<TrackerTag>,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(AppStrings.get(R.string.str_tags), Icons.Outlined.Tag)
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                tags.forEach { tag ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = tag.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${tag.rank}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackerStaffCard(
    staff: List<TrackerStaff>,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(AppStrings.get(R.string.str_main_staff), Icons.Outlined.Person)
            StaggeredTwoColumnGrid(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                spacing = 8.dp,
            ) {
                staff.forEach { member ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = member.role,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = member.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackerBackgroundCard(
    text: String,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    var showTranslated by rememberSaveable(text) { mutableStateOf(false) }
    var translated by remember(text) { mutableStateOf(Translator.cached(text)) }
    var translating by remember(text) { mutableStateOf(false) }
    var translateFailed by remember(text) { mutableStateOf(false) }

    LaunchedEffect(showTranslated, text) {
        if (!showTranslated || translated != null) return@LaunchedEffect
        translating = true
        translateFailed = false
        val result = Translator.toIndonesian(listOf(text)).firstOrNull()
        if (result != null) {
            translated = result
        } else {
            translateFailed = true
            showTranslated = false
        }
        translating = false
    }

    val shownText = if (showTranslated) translated ?: text else text
    var overflowing by remember(shownText) { mutableStateOf(false) }
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(AppStrings.get(R.string.str_background), Icons.Outlined.Info)
            Text(
                shownText,
                style = MaterialTheme.typography.bodyMedium,
                lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
                maxLines = if (expanded) Int.MAX_VALUE else SynopsisCollapsedLines,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!expanded && it.hasVisualOverflow) overflowing = true },
                modifier = Modifier.padding(top = 8.dp),
            )
            val showTranslateButton = expanded || !overflowing
            val showExpandButton = overflowing || expanded
            if (showTranslateButton || showExpandButton) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = if (showTranslateButton) 8.dp else 12.dp),
                    horizontalArrangement = if (showTranslateButton) Arrangement.SpaceBetween else Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showTranslateButton) {
                        TextButton(
                            onClick =
                                hapticClick {
                                    if (translating) return@hapticClick
                                    if (translateFailed) {
                                        translateFailed = false
                                        showTranslated = true
                                    } else {
                                        showTranslated = !showTranslated
                                    }
                                },
                            shapes = ButtonDefaults.shapes(),
                        ) {
                            if (translating) {
                                AppLoadingIndicator(Modifier.size(18.dp))
                            } else {
                                Icon(Icons.Outlined.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                when {
                                    translating -> AppStrings.get(R.string.str_translating)
                                    translateFailed -> AppStrings.get(R.string.str_failed_try_again)
                                    showTranslated -> AppStrings.get(R.string.str_show_original_text)
                                    else -> AppStrings.get(R.string.str_translate)
                                },
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    if (showExpandButton) {
                        val rotation by animateFloatAsState(
                            targetValue = if (expanded) 180f else 0f,
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                            label = "background-chevron",
                        )
                        Surface(
                            onClick = hapticClick { expanded = !expanded },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Row(
                                Modifier.padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    if (expanded) AppStrings.get(R.string.str_close) else AppStrings.get(R.string.str_more),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Icon(
                                    Icons.Outlined.ExpandMore,
                                    contentDescription =
                                        if (expanded) {
                                            AppStrings.get(R.string.str_close_synopsis)
                                        } else {
                                            AppStrings.get(R.string.str_read_more)
                                        },
                                    modifier = Modifier.padding(start = 2.dp).size(18.dp).rotate(rotation),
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
private fun TrackerLinksCard(
    links: List<TrackerLink>,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(AppStrings.get(R.string.str_external_links), Icons.Outlined.Link)
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                links.forEach { link ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier =
                            Modifier.hapticClick(role = Role.Button) {
                                val _ = runCatching { uriHandler.openUri(link.url) }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = link.site,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildTrackerLinks(
    info: AnimeScoreInfo,
    showMal: Boolean,
    showAni: Boolean,
): List<TrackerLink> {
    val out = mutableListOf<TrackerLink>()
    if (showMal) {
        info.malId?.takeIf { it > 0 }?.let { id ->
            out.add(TrackerLink(site = "MyAnimeList", url = "https://myanimelist.net/anime/$id"))
        }
    }
    if (showAni) {
        info.aniListId?.takeIf { it > 0 }?.let { id ->
            out.add(TrackerLink(site = "AniList", url = "https://anilist.co/anime/$id"))
        }
        out.addAll(info.externalLinks)
    }
    return out.distinctBy { it.url.trimEnd('/').lowercase(Locale.US) }
}

@Composable
private fun buildTrackerStatEntries(
    info: AnimeScoreInfo,
    showMal: Boolean,
    showAni: Boolean,
): List<Pair<String, String>> {
    val both = showMal && showAni
    val malRank = if (showMal) info.malRank?.let { "#$it" } else null
    val aniRank = if (showAni) info.aniListRank?.let { "#$it" } else null
    val rankVal =
        when {
            both && malRank != null && aniRank != null -> "MAL $malRank · AL $aniRank"
            malRank != null -> malRank
            else -> aniRank
        }

    val malPop = if (showMal) info.malPopularity?.let { "#$it" } else null
    val aniPop = if (showAni) info.aniListPopularityRank?.let { "#$it" } else null
    val popVal =
        when {
            both && malPop != null && aniPop != null -> "MAL $malPop · AL $aniPop"
            malPop != null -> malPop
            else -> aniPop
        }

    val malMembers = if (showMal) info.malMembers?.let { fmtNum(it.toString()) } else null
    val aniMembers = if (showAni) info.aniListMembers?.let { fmtNum(it.toString()) } else null
    val membersVal =
        when {
            both && malMembers != null && aniMembers != null -> "MAL $malMembers · AL $aniMembers"
            malMembers != null -> malMembers
            else -> aniMembers
        }

    val scoredByVal =
        if (showMal) {
            info.malScoringUsers?.let {
                val formatted = fmtNum(it.toString())
                if (both) "MAL $formatted" else formatted
            }
        } else {
            null
        }

    val rawSource =
        (if (showMal) info.malSource else null)
            ?: (if (showAni) info.aniListSource else null)
    val sourceVal = rawSource?.let(::formatTrackerSource)
    val ratingVal = if (showMal) info.malRating?.let(::formatMalRating) else null

    return listOfNotNull(
        rankVal?.let { AppStrings.get(R.string.str_rank) to it },
        popVal?.let { AppStrings.get(R.string.str_popularity) to it },
        membersVal?.let { AppStrings.get(R.string.str_members) to it },
        scoredByVal?.let { AppStrings.get(R.string.str_scored_by) to it },
        sourceVal?.let { AppStrings.get(R.string.str_source_material) to it },
        ratingVal?.let { AppStrings.get(R.string.str_age_rating) to it },
    )
}

private fun formatTrackerSource(raw: String): String =
    when (raw.lowercase(Locale.US).trim()) {
        "manga" -> "Manga"
        "light_novel" -> "Light Novel"
        "web_novel" -> "Web Novel"
        "visual_novel" -> "Visual Novel"
        "novel" -> "Novel"
        "original" -> "Original"
        "video_game", "game" -> "Video Game"
        "4_koma_manga" -> "4-Koma Manga"
        "web_manga" -> "Web Manga"
        "digital_manga" -> "Digital Manga"
        "music" -> "Music"
        "card_game" -> "Card Game"
        "mixed_media", "multimedia_project" -> "Mixed Media"
        "picture_book" -> "Picture Book"
        "book" -> "Book"
        "comic" -> "Comic"
        "other" -> "Other"
        else -> raw.replace('_', ' ').toTitleCase()
    }

private fun formatMalRating(raw: String): String =
    when (raw.lowercase(Locale.US).trim()) {
        "g" -> "G (All Ages)"
        "pg" -> "PG (Children)"
        "pg_13" -> "PG-13"
        "r" -> "R - 17+"
        "r+" -> "R+ (Mild Nudity)"
        "rx" -> "Rx (Hentai)"
        else -> raw.uppercase(Locale.US)
    }

@Composable
internal fun GalleryEntryRow(
    onOpenPosters: () -> Unit,
    onOpenCovers: () -> Unit,
    modifier: Modifier = Modifier,
    inset: androidx.compose.ui.unit.Dp = 16.dp,
) {
    val label = stringResource(R.string.gallery_section_label)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = inset)
                .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GalleryEntryCard(
            label = label,
            value = stringResource(R.string.gallery_poster_short),
            icon = Icons.Outlined.PhotoLibrary,
            onClick = onOpenPosters,
            modifier = Modifier.weight(1f),
        )
        GalleryEntryCard(
            label = label,
            value = stringResource(R.string.gallery_cover_short),
            icon = Icons.Outlined.Collections,
            onClick = onOpenCovers,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun CuplixEntryRow(
    cuplixEnabled: Boolean,
    onOpenCuplix: () -> Unit,
    onOpenContributors: () -> Unit,
    modifier: Modifier = Modifier,
    inset: androidx.compose.ui.unit.Dp = 16.dp,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = inset)
                .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (cuplixEnabled) {
            GalleryEntryCard(
                label = stringResource(R.string.str_cuplix),
                value = stringResource(R.string.str_cuplix_anime_entry),
                icon = Icons.Outlined.Movie,
                onClick = onOpenCuplix,
                modifier = Modifier.weight(1f),
            )
        }
        GalleryEntryCard(
            label = stringResource(R.string.str_profile_contribs),
            value = stringResource(R.string.str_contributors_anime_entry),
            icon = Icons.Outlined.EmojiEvents,
            onClick = onOpenContributors,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun GalleryEntryCard(
    label: String,
    value: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.hapticClick(role = Role.Button, onClick = onClick),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(label, icon)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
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
) {
    val artworkOverrides by ArtworkOverrides.overrides.collectAsState()
    Row(Modifier.fillMaxWidth().padding(16.dp)) {
        Poster(
            m.resolvedPoster(artworkOverrides),
            Modifier
                .width(170.dp)
                .aspectRatio(2f / 3f),
            18.dp,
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
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null)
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
            StatStrip(m, isWaiting, scores = scores, syncSource = syncSource, modifier = Modifier.padding(top = 16.dp), inset = 0.dp)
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
            InfoSection(m, scores = scores, syncSource = syncSource, inset = 0.dp)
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
