@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.uwu.animex.ui.anilist

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.uwu.animex.R
import com.uwu.animex.data.anilist.AniProfileFavItem
import com.uwu.animex.data.anilist.AniProfileFavourites
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.tracker.ListStats
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.profile.BarCard
import com.uwu.animex.ui.profile.DonutCard
import com.uwu.animex.ui.profile.RankCard
import com.uwu.animex.ui.profile.StatMode
import com.uwu.animex.ui.profile.StatsPlaceholder
import com.uwu.animex.ui.profile.TrackerHighlightGrid
import com.uwu.animex.ui.profile.fmt
import com.uwu.animex.ui.profile.formatLabel
import com.uwu.animex.ui.profile.statusColors
import com.uwu.animex.ui.profile.toSlices
import java.util.Locale

@Composable
internal fun AniListStatsSection(
    stats: ListStats?,
    favourites: AniProfileFavourites? = null,
    loading: Boolean,
    onRetry: () -> Unit,
    onOpenUrl: (String) -> Unit = {},
) {
    AnimatedContent(
        targetState = stats,
        contentKey = { it != null },
        transitionSpec = { AppMotion.fadeThrough() },
        label = "ani-stats",
    ) { s ->
        if (s == null) {
            StatsPlaceholder(loading, onRetry, message = AppStrings.get(R.string.str_failed_to_load_anilist_stats))
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AniHighlightGrid(s)
                if (favourites != null && !favourites.isEmpty) {
                    AniListFavouritesCard(favourites = favourites, onOpenUrl = onOpenUrl)
                }
                DonutCard(
                    AppStrings.get(R.string.str_status_distribution),
                    AppStrings.get(R.string.str_total_anime),
                    s.statuses.toSlices(::statusLabel, statusColors()),
                )
                BarCard(AppStrings.get(R.string.str_score), listOf(StatMode.TITLES, StatMode.TIME), s.scores, label = {
                    it.key
                        ?: "?"
                })
                BarCard(
                    AppStrings.get(R.string.str_episode_count),
                    StatMode.entries,
                    s.lengths,
                    label = { it.key ?: "?" },
                )
                DonutCard(
                    AppStrings.get(R.string.str_format_distribution),
                    AppStrings.get(R.string.str_total_anime),
                    s.formats.toSlices(::formatLabel, emptyMap()),
                )
                DonutCard(
                    AppStrings.get(R.string.str_country_of_origin),
                    AppStrings.get(R.string.str_total_anime),
                    s.countries.toSlices(::countryLabel, emptyMap()),
                )
                BarCard(AppStrings.get(R.string.str_release_year), StatMode.entries, s.releaseYears, label = {
                    it.key
                        ?: "?"
                })
                BarCard(
                    AppStrings.get(R.string.str_watch_year),
                    StatMode.entries,
                    s.startYears,
                    label = { it.key ?: "?" },
                )
                RankCard("Genre", s.genres)
                RankCard("Tag", s.tags)
                RankCard(AppStrings.get(R.string.str_studios), s.studios)
                RankCard(AppStrings.get(R.string.str_staff), s.staff)
                RankCard(AppStrings.get(R.string.str_voice_actors), s.voiceActors)
            }
        }
    }
}

private data class FavCategory(
    val label: String,
    val items: List<AniProfileFavItem>,
    val isTextOnly: Boolean = false,
)

@Composable
private fun AniListFavouritesCard(
    favourites: AniProfileFavourites,
    onOpenUrl: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val categories =
        remember(favourites) {
            buildList {
                if (favourites.anime.isNotEmpty()) add(FavCategory("Anime", favourites.anime))
                if (favourites.characters.isNotEmpty()) {
                    add(FavCategory(AppStrings.get(R.string.str_characters), favourites.characters))
                }
                if (favourites.staff.isNotEmpty()) {
                    add(FavCategory(AppStrings.get(R.string.str_staff), favourites.staff))
                }
                if (favourites.studios.isNotEmpty()) {
                    add(FavCategory(AppStrings.get(R.string.str_studios), favourites.studios, isTextOnly = true))
                }
            }
        }
    if (categories.isEmpty()) return
    var selected by rememberSaveable(categories.size) { mutableIntStateOf(0) }
    val active = categories[selected.coerceIn(0, categories.lastIndex)]

    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(cs.surfaceContainer)
            .padding(vertical = 20.dp),
    ) {
        Text(
            AppStrings.get(R.string.str_favorites),
            modifier = Modifier.padding(horizontal = 20.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        if (categories.size > 1) {
            Spacer(Modifier.height(12.dp))
            FlowRow(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                categories.forEachIndexed { idx, cat ->
                    val isSelected = idx == selected
                    Surface(
                        shape = CircleShape,
                        color = if (isSelected) cs.primaryContainer else cs.surfaceContainerHigh,
                        contentColor = if (isSelected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                        modifier = Modifier.hapticClick { selected = idx },
                    ) {
                        Text(
                            "${cat.label} (${cat.items.size})",
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (active.isTextOnly) {
            FlowRow(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                active.items.forEach { item ->
                    Surface(
                        shape = CircleShape,
                        color = cs.surfaceContainerHigh,
                        contentColor = cs.onSurface,
                        modifier =
                            Modifier.then(
                                item.siteUrl?.let { url -> Modifier.hapticClick { onOpenUrl(url) } } ?: Modifier,
                            ),
                    ) {
                        Text(
                            item.name,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(active.items, key = { "${active.label}-${it.id}" }) { item ->
                    Column(
                        Modifier
                            .width(92.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .then(
                                item.siteUrl?.let { url -> Modifier.hapticClick { onOpenUrl(url) } } ?: Modifier,
                            ),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.7f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(cs.surfaceContainerHigh),
                        ) {
                            if (!item.imageUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = item.imageUrl,
                                    contentDescription = item.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            item.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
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

@Composable
private fun AniHighlightGrid(s: ListStats) {
    TrackerHighlightGrid(
        meanScore = fmt(s.meanScore),
        totalAnime = s.count.toString(),
        episodes = s.episodes.toString(),
        daysWatched = "%.2f".format(Locale.US, s.minutes / 1440.0),
        daysPlanned = "%.2f".format(Locale.US, s.plannedMinutes / 1440.0),
        standardDeviation = fmt(s.standardDeviation),
        ratedAnime = s.scores.sumOf { it.count }.toString(),
        rewatches = s.totalRewatches?.toString() ?: "0",
    )
}

private fun statusLabel(key: String?) =
    when (key) {
        "CURRENT" -> AppStrings.get(R.string.str_watching)
        "COMPLETED" -> AppStrings.get(R.string.str_completed)
        "PAUSED" -> AppStrings.get(R.string.str_on_hold)
        "DROPPED" -> AppStrings.get(R.string.str_dropped)
        "PLANNING" -> AppStrings.get(R.string.episode_channel_plan_to_watch_name)
        "REPEATING" -> AppStrings.get(R.string.str_rewatching)
        else -> key ?: "?"
    }

private fun countryLabel(key: String?) =
    when (key) {
        "JP" -> AppStrings.get(R.string.str_country_japan)
        "CN" -> AppStrings.get(R.string.str_country_china)
        "KR" -> AppStrings.get(R.string.str_country_south_korea)
        "TW" -> AppStrings.get(R.string.str_country_taiwan)
        else -> key ?: "?"
    }
