@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.tracker.SyncSource
import com.uwu.animex.ui.viewmodel.AnimeScoreInfo
import com.uwu.animex.ui.viewmodel.TrackerAiring
import com.uwu.animex.ui.viewmodel.TrackerLink
import com.uwu.animex.ui.viewmodel.TrackerRanking
import com.uwu.animex.ui.viewmodel.TrackerRecommendation
import com.uwu.animex.ui.viewmodel.TrackerRelation
import com.uwu.animex.ui.viewmodel.TrackerScoreBucket
import com.uwu.animex.ui.viewmodel.TrackerStaff
import com.uwu.animex.ui.viewmodel.TrackerStatusBucket
import com.uwu.animex.ui.viewmodel.TrackerStreamingEpisode
import com.uwu.animex.ui.viewmodel.TrackerTag
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Calendar
import io.github.wolfeleo2.solaricons.lineduotone.ClockCircle
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.rememberCoroutineScope
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.anilist.AniList
import com.uwu.animex.data.api.TitleMatcher
import com.uwu.animex.data.mal.Mal
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import io.github.wolfeleo2.solaricons.lineduotone.Link
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun InfoSection(
    m: Movie,
    scores: AnimeScoreInfo = AnimeScoreInfo(),
    syncSource: SyncSource = SyncSource.LOCAL,
    modifier: Modifier = Modifier,
    inset: Dp = 16.dp,
    onOpen: (String) -> Unit = {},
    snackbar: SnackbarHostState? = null,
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
    val background = if (showMal) scores.malBackground?.takeIf { it.isNotBlank() } else null
    val links = buildTrackerLinks(scores, showMal = showMal, showAni = showAni)
    val aired = airedDates(m)
    val period =
        aired?.let {
            if (isAiredFinished(m.status)) {
                Triple(
                    AppStrings.get(R.string.str_airing_period),
                    "${it.first} – ${it.second}",
                    SolarIcons.LineDuotone.Calendar.imageVector,
                )
            } else {
                Triple(AppStrings.get(R.string.str_airing_start), it.first, SolarIcons.LineDuotone.Calendar.imageVector)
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
    var lastBackground by remember { mutableStateOf<String?>(null) }
    if (background != null) lastBackground = background
    var lastLinks by remember { mutableStateOf<List<TrackerLink>>(emptyList()) }
    if (links.isNotEmpty()) lastLinks = links

    val scope = rememberCoroutineScope()
    var resolvingTrackerId by remember { mutableStateOf<Int?>(null) }
    var pickingTracker by remember { mutableStateOf<Triple<Int, String, List<Movie>>?>(null) }

    val openTrackerItem: (Int, String) -> Unit = open@{ remoteId, title ->
        val cached = if (showMal) Mal.movieIdFor(remoteId) else AniList.movieIdFor(remoteId)
        if (!cached.isNullOrBlank()) {
            onOpen(cached)
            return@open
        }
        if (resolvingTrackerId != null) return@open
        resolvingTrackerId = remoteId
        scope.launch {
            try {
                val found = TitleMatcher.find(listOf(title))
                val bestId = found.best?.id
                when {
                    bestId != null -> {
                        if (showMal) Mal.link(bestId, remoteId) else AniList.link(bestId, remoteId)
                        onOpen(bestId)
                    }
                    found.ranked.isNotEmpty() -> pickingTracker = Triple(remoteId, title, found.ranked)
                    else ->
                        snackbar?.show(
                            scope,
                            AppStrings.get(R.string.fmt_was_not_found_on_animex_source, title),
                        )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                snackbar?.show(scope, AppStrings.get(R.string.fmt_search_failed, e.toUserMessage()))
            } finally {
                resolvingTrackerId = null
            }
        }
    }

    pickingTracker?.let { (remoteId, title, candidates) ->
        AppDialog(
            icon = SolarIcons.LineDuotone.Link.imageVector,
            onDismiss = { pickingTracker = null },
            title = AppStrings.get(R.string.str_pick_the_best_match),
            text = {
                Column {
                    Text(
                        title,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    candidates.take(8).forEach { cand ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .hapticClick {
                                    val movieId = cand.id ?: return@hapticClick
                                    if (showMal) Mal.link(movieId, remoteId) else AniList.link(movieId, remoteId)
                                    pickingTracker = null
                                    onOpen(movieId)
                                }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Poster(cand.image_poster, Modifier.size(40.dp, 56.dp), 8.dp)
                            Text(
                                cand.title.orEmpty(),
                                modifier = Modifier.padding(start = 12.dp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            },
            confirmButton = { DialogCancelButton(AppStrings.get(R.string.str_cancel)) { pickingTracker = null } },
        )
    }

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
                TrackerRelationsCard(
                    relations = lastRelations,
                    modifier = Modifier.fillMaxWidth(),
                    onOpenItem = openTrackerItem,
                )
            }
        }
        AnimatedVisibility(visible = recommendations.isNotEmpty(), enter = sectionEnter, exit = sectionExit) {
            if (lastRecommendations.isNotEmpty()) {
                TrackerRecommendationsCard(
                    recommendations = lastRecommendations,
                    modifier = Modifier.fillMaxWidth(),
                    onOpenItem = openTrackerItem,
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
            Box(
                modifier =
                    Modifier
                        .size(44.dp)
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    SolarIcons.LineDuotone.ClockCircle.imageVector,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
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
internal fun StaggeredTwoColumnGrid(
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
