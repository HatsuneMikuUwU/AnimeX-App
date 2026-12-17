@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.uwu.animex.ui.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Recommend
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.uwu.animex.R
import com.uwu.animex.data.api.Translator
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.tracker.SyncSource
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.fmtNum
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.viewmodel.AnimeScoreInfo
import com.uwu.animex.ui.viewmodel.TrackerAiring
import com.uwu.animex.ui.viewmodel.TrackerLink
import com.uwu.animex.ui.viewmodel.TrackerPicture
import com.uwu.animex.ui.viewmodel.TrackerRanking
import com.uwu.animex.ui.viewmodel.TrackerRecommendation
import com.uwu.animex.ui.viewmodel.TrackerRelation
import com.uwu.animex.ui.viewmodel.TrackerScoreBucket
import com.uwu.animex.ui.viewmodel.TrackerStaff
import com.uwu.animex.ui.viewmodel.TrackerStatusBucket
import com.uwu.animex.ui.viewmodel.TrackerStreamingEpisode
import com.uwu.animex.ui.viewmodel.TrackerTag
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun InfoSection(
    m: Movie,
    scores: AnimeScoreInfo = AnimeScoreInfo(),
    syncSource: SyncSource = SyncSource.LOCAL,
    modifier: Modifier = Modifier,
    inset: Dp = 16.dp,
) {
    val showMal = syncSource == SyncSource.MAL
    val showAni = syncSource == SyncSource.ANILIST
    val trackerStats = buildTrackerStatEntries(scores, showMal = showMal, showAni = showAni)
    val trackerTitle = if (showMal) "MyAnimeList" else "AniList"
    val nowSec = remember(scores.nextAiring) { System.currentTimeMillis() / 1000L }
    val nextAiring = if (showAni) scores.nextAiring?.takeIf { it.airingAt > nowSec } else null
    val rankings = if (showAni) scores.rankings else emptyList()
    val scoreDist = if (showAni) scores.scoreDistribution else emptyList()
    val statusDist =
        when {
            showAni && scores.statusDistribution.isNotEmpty() -> scores.statusDistribution
            showMal -> scores.malStatusDistribution
            else -> emptyList()
        }
    val tags = if (showAni) scores.tags else emptyList()
    val staff = if (showAni) scores.staff else emptyList()
    val relations =
        when {
            showAni && scores.relations.isNotEmpty() -> scores.relations
            showMal -> scores.malRelations
            else -> emptyList()
        }
    val recommendations =
        when {
            showAni && scores.recommendations.isNotEmpty() -> scores.recommendations
            showMal -> scores.malRecommendations
            else -> emptyList()
        }
    val streamingEpisodes = if (showAni) scores.streamingEpisodes else emptyList()
    val pictures = if (showMal) scores.malPictures else emptyList()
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
        nextAiring != null ||
            trackerStats.isNotEmpty() ||
            rankings.isNotEmpty() ||
            scoreDist.isNotEmpty() ||
            statusDist.isNotEmpty() ||
            tags.isNotEmpty() ||
            staff.isNotEmpty() ||
            relations.isNotEmpty() ||
            recommendations.isNotEmpty() ||
            streamingEpisodes.isNotEmpty() ||
            pictures.isNotEmpty() ||
            background != null ||
            links.isNotEmpty()
    if (!hasAnyTracker && period == null && synonyms == null) return

    var lastNextAiring by remember { mutableStateOf<TrackerAiring?>(null) }
    if (nextAiring != null) lastNextAiring = nextAiring
    var lastTrackerStats by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    if (trackerStats.isNotEmpty()) lastTrackerStats = trackerStats
    var lastRankings by remember { mutableStateOf<List<TrackerRanking>>(emptyList()) }
    if (rankings.isNotEmpty()) lastRankings = rankings
    var lastScoreDist by remember { mutableStateOf<List<TrackerScoreBucket>>(emptyList()) }
    if (scoreDist.isNotEmpty()) lastScoreDist = scoreDist
    var lastStatusDist by remember { mutableStateOf<List<TrackerStatusBucket>>(emptyList()) }
    if (statusDist.isNotEmpty()) lastStatusDist = statusDist
    var lastTags by remember { mutableStateOf<List<TrackerTag>>(emptyList()) }
    if (tags.isNotEmpty()) lastTags = tags
    var lastStaff by remember { mutableStateOf<List<TrackerStaff>>(emptyList()) }
    if (staff.isNotEmpty()) lastStaff = staff
    var lastRelations by remember { mutableStateOf<List<TrackerRelation>>(emptyList()) }
    if (relations.isNotEmpty()) lastRelations = relations
    var lastRecommendations by remember { mutableStateOf<List<TrackerRecommendation>>(emptyList()) }
    if (recommendations.isNotEmpty()) lastRecommendations = recommendations
    var lastStreamingEpisodes by remember { mutableStateOf<List<TrackerStreamingEpisode>>(emptyList()) }
    if (streamingEpisodes.isNotEmpty()) lastStreamingEpisodes = streamingEpisodes
    var lastPictures by remember { mutableStateOf<List<TrackerPicture>>(emptyList()) }
    if (pictures.isNotEmpty()) lastPictures = pictures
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
        AnimatedVisibility(visible = nextAiring != null, enter = sectionEnter, exit = sectionExit) {
            lastNextAiring?.let { airing ->
                TrackerNextAiringCard(airing = airing, modifier = Modifier.fillMaxWidth())
            }
        }
        AnimatedVisibility(visible = trackerStats.isNotEmpty(), enter = sectionEnter, exit = sectionExit) {
            if (lastTrackerStats.isNotEmpty()) {
                TrackerStatsCard(
                    title = trackerTitle,
                    entries = lastTrackerStats,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        AnimatedVisibility(visible = rankings.isNotEmpty(), enter = sectionEnter, exit = sectionExit) {
            if (lastRankings.isNotEmpty()) {
                TrackerRankingsCard(rankings = lastRankings, modifier = Modifier.fillMaxWidth())
            }
        }
        AnimatedVisibility(
            visible = scoreDist.isNotEmpty() || statusDist.isNotEmpty(),
            enter = sectionEnter,
            exit = sectionExit,
        ) {
            if (lastScoreDist.isNotEmpty() || lastStatusDist.isNotEmpty()) {
                TrackerDistributionCard(
                    scoreDistribution = lastScoreDist,
                    statusDistribution = lastStatusDist,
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
        AnimatedVisibility(visible = relations.isNotEmpty(), enter = sectionEnter, exit = sectionExit) {
            if (lastRelations.isNotEmpty()) {
                TrackerRelationsCard(relations = lastRelations, modifier = Modifier.fillMaxWidth())
            }
        }
        AnimatedVisibility(visible = recommendations.isNotEmpty(), enter = sectionEnter, exit = sectionExit) {
            if (lastRecommendations.isNotEmpty()) {
                TrackerRecommendationsCard(
                    recommendations = lastRecommendations,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        AnimatedVisibility(visible = streamingEpisodes.isNotEmpty(), enter = sectionEnter, exit = sectionExit) {
            if (lastStreamingEpisodes.isNotEmpty()) {
                TrackerStreamingEpisodesCard(
                    episodes = lastStreamingEpisodes,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        AnimatedVisibility(visible = pictures.isNotEmpty(), enter = sectionEnter, exit = sectionExit) {
            if (lastPictures.isNotEmpty()) {
                TrackerPicturesCard(pictures = lastPictures, modifier = Modifier.fillMaxWidth())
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
private fun TrackerNextAiringCard(
    airing: TrackerAiring,
    modifier: Modifier = Modifier,
) {
    val countdown = formatCountdown(airing.airingAt)
    val localDate = remember(airing.airingAt) { formatLocalAiringDate(airing.airingAt) }
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = AppStrings.get(R.string.str_next_episode),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
                Text(
                    text = "${AppStrings.get(R.string.fmt_episode_number, airing.episode)} · $countdown",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (localDate.isNotBlank()) {
                    Text(
                        text = localDate,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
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
private fun TrackerRankingsCard(
    rankings: List<TrackerRanking>,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(AppStrings.get(R.string.str_rankings), Icons.Outlined.EmojiEvents)
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                rankings.forEach { item ->
                    val suffix =
                        buildString {
                            item.season?.let { append(" ").append(formatSeason(it)) }
                            item.year?.let { append(" ").append(it) }
                        }
                    val label =
                        item.context.replaceFirstChar {
                            if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
                        } + suffix
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color =
                            if (item.allTime) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "#${item.rank}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color =
                                    if (item.allTime) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color =
                                    if (item.allTime) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                maxLines = 1,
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
private fun TrackerDistributionCard(
    scoreDistribution: List<TrackerScoreBucket>,
    statusDistribution: List<TrackerStatusBucket>,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (scoreDistribution.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CardLabel(AppStrings.get(R.string.str_score_distribution), Icons.Outlined.BarChart)
                    val maxAmount = scoreDistribution.maxOf { it.amount }.coerceAtLeast(1)
                    Row(
                        modifier = Modifier.fillMaxWidth().height(92.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        scoreDistribution.forEach { bucket ->
                            val frac = (bucket.amount.toFloat() / maxAmount.toFloat()).coerceIn(0.06f, 1f)
                            val isPeak = bucket.amount == maxAmount
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .height((68f * frac).dp)
                                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                            .background(
                                                if (isPeak) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                                },
                                            ),
                                )
                                Text(
                                    text = bucket.score.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color =
                                        if (isPeak) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (statusDistribution.isNotEmpty()) {
                val total = statusDistribution.sumOf { it.amount }.coerceAtLeast(1)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CardLabel(AppStrings.get(R.string.str_status_distribution), Icons.Outlined.Leaderboard)
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(CircleShape),
                    ) {
                        statusDistribution.forEach { bucket ->
                            val weight = (bucket.amount.toFloat() / total.toFloat()).coerceAtLeast(0.01f)
                            Box(
                                modifier =
                                    Modifier
                                        .weight(weight)
                                        .fillMaxSize()
                                        .background(statusBucketColor(bucket.status)),
                            )
                        }
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        statusDistribution.forEach { bucket ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(statusBucketColor(bucket.status)),
                                    )
                                    Text(
                                        text = statusBucketLabel(bucket.status),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = fmtNum(bucket.amount.toString()),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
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

@Composable
private fun TrackerTagsCard(
    tags: List<TrackerTag>,
    modifier: Modifier = Modifier,
) {
    var showSpoilers by rememberSaveable { mutableStateOf(false) }
    var selectedTagName by remember { mutableStateOf<String?>(null) }
    val spoilerCount = remember(tags) { tags.count { it.isSpoiler } }
    val visibleTags = remember(tags, showSpoilers) { if (showSpoilers) tags else tags.filter { !it.isSpoiler } }
    val selectedTag = remember(visibleTags, selectedTagName) { visibleTags.firstOrNull { it.name == selectedTagName } }

    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CardLabel(AppStrings.get(R.string.str_tags), Icons.Outlined.Tag)
                if (spoilerCount > 0) {
                    Surface(
                        onClick = hapticClick { showSpoilers = !showSpoilers },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (showSpoilers) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text =
                                    if (showSpoilers) {
                                        AppStrings.get(R.string.str_hide_spoilers)
                                    } else {
                                        AppStrings.get(R.string.str_show_spoilers, spoilerCount)
                                    },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                visibleTags.forEach { tag ->
                    val isSelected = selectedTagName == tag.name
                    val chipBg =
                        when {
                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                            tag.isSpoiler -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                            else -> MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = chipBg,
                        modifier =
                            Modifier.hapticClick(role = Role.Button) {
                                if (!tag.description.isNullOrBlank()) {
                                    selectedTagName = if (isSelected) null else tag.name
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = tag.name,
                                style = MaterialTheme.typography.labelLarge,
                                color =
                                    if (tag.isSpoiler && !isSelected) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${tag.rank}%",
                                style = MaterialTheme.typography.labelSmall,
                                color =
                                    if (tag.isSpoiler && !isSelected) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
            if (selectedTag != null && !selectedTag.description.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        val header =
                            buildString {
                                append(selectedTag.name)
                                selectedTag.category?.let { append(" · ").append(it) }
                                if (selectedTag.isSpoiler) append(" · ").append(AppStrings.get(R.string.str_spoiler))
                            }
                        Text(
                            text = header,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = selectedTag.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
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
    val ctx = LocalPlatformContext.current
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
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (!member.imageUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(ctx).data(member.imageUrl).build(),
                                    contentDescription = member.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(36.dp).clip(CircleShape),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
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
}

@Composable
private fun TrackerRelationsCard(
    relations: List<TrackerRelation>,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val ctx = LocalPlatformContext.current
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
            Box(Modifier.padding(horizontal = 16.dp)) {
                CardLabel(AppStrings.get(R.string.str_relations), Icons.Outlined.AccountTree)
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(relations, key = { "${it.id}_${it.relationType}" }) { item ->
                    val targetUrl = item.siteUrl ?: "https://anilist.co/anime/${item.id}"
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier =
                            Modifier
                                .width(118.dp)
                                .hapticClick(role = Role.Button) {
                                    val _ = runCatching { uriHandler.openUri(targetUrl) }
                                },
                    ) {
                        Column {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(2f / 3f)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                            ) {
                                if (!item.coverUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(ctx).data(item.coverUrl).build(),
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                                ) {
                                    Text(
                                        text = formatRelationType(item.relationType),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val meta =
                                    listOfNotNull(
                                        item.format?.let(::formatMediaFormat),
                                        item.episodes?.let { "$it ep" },
                                    ).joinToString(" · ")
                                if (meta.isNotBlank()) {
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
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
    }
}

@Composable
private fun TrackerRecommendationsCard(
    recommendations: List<TrackerRecommendation>,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val ctx = LocalPlatformContext.current
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
            Box(Modifier.padding(horizontal = 16.dp)) {
                CardLabel(AppStrings.get(R.string.str_recommendations), Icons.Outlined.Recommend)
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(recommendations, key = { it.id }) { item ->
                    val targetUrl = item.siteUrl ?: "https://anilist.co/anime/${item.id}"
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier =
                            Modifier
                                .width(118.dp)
                                .hapticClick(role = Role.Button) {
                                    val _ = runCatching { uriHandler.openUri(targetUrl) }
                                },
                    ) {
                        Column {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(2f / 3f)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                            ) {
                                if (!item.coverUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(ctx).data(item.coverUrl).build(),
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                item.score?.let { sc ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f),
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                                    ) {
                                        Text(
                                            text = "$sc%",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val meta =
                                    listOfNotNull(
                                        item.format?.let(::formatMediaFormat),
                                        if (item.rating > 0) "+${item.rating}" else null,
                                    ).joinToString(" · ")
                                if (meta.isNotBlank()) {
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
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
    }
}

@Composable
private fun TrackerStreamingEpisodesCard(
    episodes: List<TrackerStreamingEpisode>,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val ctx = LocalPlatformContext.current
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
            Box(Modifier.padding(horizontal = 16.dp)) {
                CardLabel(AppStrings.get(R.string.str_official_streaming), Icons.Outlined.LiveTv)
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(episodes, key = { it.url }) { ep ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier =
                            Modifier
                                .width(180.dp)
                                .hapticClick(role = Role.Button) {
                                    val _ = runCatching { uriHandler.openUri(ep.url) }
                                },
                    ) {
                        Column {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                            ) {
                                if (!ep.thumbnail.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(ctx).data(ep.thumbnail).build(),
                                        contentDescription = ep.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                ep.site?.let { site ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                                    ) {
                                        Text(
                                            text = site,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = ep.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackerPicturesCard(
    pictures: List<TrackerPicture>,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val ctx = LocalPlatformContext.current
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
            Box(Modifier.padding(horizontal = 16.dp)) {
                CardLabel(AppStrings.get(R.string.str_pictures), Icons.Outlined.PhotoLibrary)
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(pictures, key = { it.large }) { pic ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier =
                            Modifier
                                .width(114.dp)
                                .aspectRatio(2f / 3f)
                                .hapticClick(role = Role.Button) {
                                    val _ = runCatching { uriHandler.openUri(pic.large) }
                                },
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(ctx).data(pic.medium).build(),
                            contentDescription = AppStrings.get(R.string.str_pictures),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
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
                    val label =
                        if (!link.language.isNullOrBlank()) {
                            "${link.site} · ${link.language}"
                        } else {
                            link.site
                        }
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
                                text = label,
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
        val aniUrl = info.aniListSiteUrl ?: info.aniListId?.takeIf { it > 0 }?.let { "https://anilist.co/anime/$it" }
        if (!aniUrl.isNullOrBlank()) {
            out.add(TrackerLink(site = "AniList", url = aniUrl))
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
    val rankVal =
        when {
            showMal -> info.malRank?.let { "#$it" }
            showAni -> info.aniListRank?.let { "#$it" }
            else -> null
        }

    val popVal =
        when {
            showMal -> info.malPopularity?.let { "#$it" }
            showAni -> info.aniListPopularityRank?.let { "#$it" }
            else -> null
        }

    val membersVal =
        when {
            showMal -> info.malMembers?.let { fmtNum(it.toString()) }
            showAni -> info.aniListMembers?.let { fmtNum(it.toString()) }
            else -> null
        }

    val scoredByVal = if (showMal) info.malScoringUsers?.let { fmtNum(it.toString()) } else null

    val rawSource =
        (if (showMal) info.malSource else null)
            ?: (if (showAni) info.aniListSource else null)
    val sourceVal = rawSource?.let(::formatTrackerSource)
    val ratingVal = if (showMal) info.malRating?.let(::formatMalRating) else null
    val nsfwVal = if (showMal) info.malNsfw?.let(::formatMalNsfw) else null

    val meanScoreVal = if (showAni) info.aniListMeanScore?.let { "$it%" } else null
    val favouritesVal = if (showAni) info.aniListFavourites?.let { fmtNum(it.toString()) } else null
    val trendingVal = if (showAni) info.aniListTrending?.let { fmtNum(it.toString()) } else null
    val countryVal = if (showAni) info.aniListCountry?.let { formatCountry(it) } else null
    val producersVal = if (showAni) info.aniListProducers.takeIf { it.isNotEmpty() }?.joinToString(", ") else null
    val hashtagVal = if (showAni) info.aniListHashtag?.takeIf { it.isNotBlank() } else null
    val licensedVal =
        if (showAni) {
            info.aniListIsLicensed?.let { licensed ->
                AppStrings.get(if (licensed) R.string.str_yes else R.string.str_no)
            }
        } else {
            null
        }
    val adultVal =
        if (showAni && info.aniListIsAdult) {
            AppStrings.get(R.string.str_yes)
        } else {
            null
        }

    return listOfNotNull(
        rankVal?.let { AppStrings.get(R.string.str_rank) to it },
        popVal?.let { AppStrings.get(R.string.str_popularity) to it },
        meanScoreVal?.let { AppStrings.get(R.string.str_mean_score) to it },
        membersVal?.let { AppStrings.get(R.string.str_members) to it },
        favouritesVal?.let { AppStrings.get(R.string.str_favorites) to it },
        trendingVal?.let { AppStrings.get(R.string.str_trending) to it },
        scoredByVal?.let { AppStrings.get(R.string.str_scored_by) to it },
        sourceVal?.let { AppStrings.get(R.string.str_source_material) to it },
        countryVal?.let { AppStrings.get(R.string.str_country_of_origin) to it },
        producersVal?.let { AppStrings.get(R.string.str_producers) to it },
        hashtagVal?.let { AppStrings.get(R.string.str_hashtag) to it },
        licensedVal?.let { AppStrings.get(R.string.str_licensed) to it },
        ratingVal?.let { AppStrings.get(R.string.str_age_rating) to it },
        nsfwVal?.let { AppStrings.get(R.string.str_content_classification) to it },
        adultVal?.let { AppStrings.get(R.string.str_adult_content) to it },
    )
}

private fun formatCountdown(airingAtSec: Long): String {
    val diff = (airingAtSec - System.currentTimeMillis() / 1000L).coerceAtLeast(0L)
    val days = diff / 86400L
    val hours = (diff % 86400L) / 3600L
    val mins = (diff % 3600L) / 60L
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${mins}m"
        else -> "${mins}m"
    }
}

private fun formatLocalAiringDate(airingAtSec: Long): String =
    runCatching {
        val fmt = SimpleDateFormat("EEE, dd MMM yyyy · HH:mm", Locale.getDefault())
        fmt.format(Date(airingAtSec * 1000L))
    }.getOrDefault("")

private fun formatMediaFormat(raw: String): String =
    when (raw.uppercase(Locale.US).trim()) {
        "TV" -> "TV"
        "TV_SHORT" -> "TV Short"
        "MOVIE" -> "Movie"
        "SPECIAL" -> "Special"
        "OVA" -> "OVA"
        "ONA" -> "ONA"
        "MUSIC" -> "Music"
        "MANGA" -> "Manga"
        "NOVEL" -> "Novel"
        "ONE_SHOT" -> "One-Shot"
        else -> raw.replace('_', ' ').toTitleCase()
    }

private fun formatSeason(raw: String): String =
    when (raw.uppercase(Locale.US).trim()) {
        "WINTER" -> AppStrings.get(R.string.str_season_winter)
        "SPRING" -> AppStrings.get(R.string.str_season_spring)
        "SUMMER" -> AppStrings.get(R.string.str_season_summer)
        "FALL" -> AppStrings.get(R.string.str_season_fall)
        else -> raw.replace('_', ' ').toTitleCase()
    }

private fun formatCountry(raw: String): String =
    when (raw.uppercase(Locale.US).trim()) {
        "JP" -> AppStrings.get(R.string.str_country_japan)
        "CN" -> AppStrings.get(R.string.str_country_china)
        "KR" -> AppStrings.get(R.string.str_country_south_korea)
        "TW" -> AppStrings.get(R.string.str_country_taiwan)
        else -> raw.uppercase(Locale.US)
    }

private fun formatRelationType(raw: String): String =
    when (raw.uppercase(Locale.US).trim()) {
        "ADAPTATION" -> "Adaptation"
        "PREQUEL" -> "Prequel"
        "SEQUEL" -> "Sequel"
        "PARENT" -> "Parent"
        "SIDE_STORY" -> "Side Story"
        "CHARACTER" -> "Character"
        "SUMMARY" -> "Summary"
        "ALTERNATIVE" -> "Alternative"
        "SPIN_OFF" -> "Spin-Off"
        "SOURCE" -> "Source"
        "COMPILATION" -> "Compilation"
        "CONTAINS" -> "Contains"
        "SAME_UNIVERSE" -> "Same Universe"
        "OTHER" -> "Other"
        else -> raw.replace('_', ' ').toTitleCase()
    }

private fun statusBucketLabel(raw: String): String =
    when (raw.uppercase(Locale.US).trim()) {
        "CURRENT" -> AppStrings.get(R.string.str_watching)
        "COMPLETED" -> AppStrings.get(R.string.str_completed)
        "PLANNING" -> AppStrings.get(R.string.str_planning)
        "PAUSED" -> AppStrings.get(R.string.str_paused)
        "DROPPED" -> AppStrings.get(R.string.str_dropped)
        else -> raw.replace('_', ' ').toTitleCase()
    }

private fun statusBucketColor(raw: String): Color =
    when (raw.uppercase(Locale.US).trim()) {
        "CURRENT" -> Color(0xFF4CAF50)
        "COMPLETED" -> Color(0xFF2196F3)
        "PLANNING" -> Color(0xFF9C27B0)
        "PAUSED" -> Color(0xFFFF9800)
        "DROPPED" -> Color(0xFFF44336)
        else -> Color(0xFF607D8B)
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
        "live_action" -> "Live Action"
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

private fun formatMalNsfw(raw: String): String? =
    when (raw.lowercase(Locale.US).trim()) {
        "gray" -> "Gray (Mild)"
        "black" -> "Black (NSFW)"
        else -> null
    }
